import CadansCore
import SwiftUI

/// The running workout. Typing changes the copy on screen at once, and every change is also
/// stored, so a crash loses nothing.
struct WorkoutScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var workout: Workout?
    @State private var finished: FinishedWorkout?
    @State private var adding = false
    @State private var finishing = false
    @State private var discarding = false

    var body: some View {
        let t = app.t
        Stack {
            Group {
                if let finished { WorkoutDetail(id: finished.workout.id, justFinished: true) } else if let workout { list(workout) } else { Color.clear }
            }
            .background(Palette.paper.ignoresSafeArea())
            .navigationTitle(finished == nil ? workout?.name ?? "" : t[.workoutDone])
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if finished != nil {
                    ToolbarItem(placement: .confirmationAction) { Button(t[.done]) { dismiss() } }
                } else if let workout {
                    ToolbarItem(placement: .cancellationAction) { Button(t[.close], systemImage: "chevron.down") { dismiss() } }
                    ToolbarItem(placement: .principal) {
                        VStack(spacing: 0) {
                            Text(workout.name).font(.headline).lineLimit(1)
                            Text(Date(ms: workout.startedAtMs), style: .timer).font(.caption).monospacedDigit().foregroundStyle(Palette.quiet)
                        }
                        .accessibilityElement(children: .combine)
                    }
                    ToolbarItem(placement: .confirmationAction) { Button(t[.done]) { finishing = true } }
                }
            }
        }
        .onAppear {
            guard workout == nil, finished == nil else { return }
            workout = app.core.training.activeWorkout()
            if workout == nil { dismiss() }
            UIApplication.shared.isIdleTimerDisabled = true
        }
        .onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
        .task { _ = await Reminders.ask() }
        .sheet(isPresented: $adding) {
            ExercisePicker(title: t[.addExercise]) { exercise in
                if let workout { save(workout.with(exercises: workout.exercises + [app.core.training.added(exercise: exercise)])) }
            }
        }
        .sheet(isPresented: $finishing) { if let workout { FinishSheet(workout: workout, onFinish: finish) } }
        .confirm(t[.discardWorkout], t[.discardWorkoutBody], action: t[.discardWorkout], shown: $discarding, onConfirm: discard)
    }

    private func save(_ new: Workout) {
        workout = new
        app.core.training.saveWorkout(workout: new)
        RestTimer.shared.refresh()
    }

    private func finish(effort: Int, note: String) {
        guard let workout else { return }
        RestTimer.shared.stop()
        finished = app.core.training.finish(workout: workout.with(note: note.trimmed), effort: effort.boxed)
        RestTimer.shared.refresh()
        if finished == nil { dismiss() } else { UINotificationFeedbackGenerator().notificationOccurred(.success) }
    }

    private func discard() {
        guard let workout else { return }
        RestTimer.shared.stop()
        app.core.training.discard(id: workout.id)
        RestTimer.shared.refresh()
        dismiss()
    }

    private func list(_ workout: Workout) -> some View {
        let t = app.t
        return ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(Array(workout.exercises.enumerated()), id: \.element.id) { index, entry in
                    if index > 0 { Divider().overlay(Palette.rule) }
                    ExerciseBlock(entry: entry) { change(index, $0) } onDone: { set in
                        guard let current = self.workout else { return }
                        RestTimer.shared.start(
                            seconds: Int(WorkoutSteps.shared.restAfter(workout: current, index: Int32(index))),
                            next: WorkoutSteps.shared.nextUp(workout: current, index: Int32(index), doneId: set.id)
                        )
                    }
                }
                Button { adding = true } label: { Text(t[.addExercise]).frame(maxWidth: .infinity) }
                    .buttonStyle(.bordered).controlSize(.large).padding(.top, 16)
                Button(t[.discardWorkout], role: .destructive) { discarding = true }
                    .buttonStyle(.borderless).foregroundStyle(Palette.danger).frame(maxWidth: .infinity, minHeight: 44).padding(.top, 20)
            }
            .padding(.horizontal, 16).padding(.bottom, 24)
            .frame(maxWidth: pageWidth)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom) { RestBar() }
    }

    private func change(_ index: Int, _ entry: WorkoutExercise?) {
        guard let workout, workout.exercises.indices.contains(index) else { return }
        var list = workout.exercises
        if let entry { list[index] = entry } else { list.remove(at: index) }
        save(workout.with(exercises: list))
    }
}

/// The pause that is running now, at the bottom of the workout.
private struct RestBar: View {
    @Environment(AppModel.self) private var app
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let t = app.t
        let timer = RestTimer.shared
        Group {
            if let rest = timer.rest {
                HStack(spacing: 12) {
                    Text(timerInterval: rest.started...rest.ends, countsDown: true)
                        .font(.figureMedium).monospacedDigit()
                        .frame(minWidth: 84, alignment: .leading)
                        .accessibilityLabel(t[.rest])
                    Text(rest.next.map { t.with(key: .restNext, first: $0) } ?? "").font(.subheadline).lineLimit(2).frame(maxWidth: .infinity, alignment: .leading)
                    Button(t[.addThirtySeconds]) { timer.extend(30) }.frame(minHeight: 44)
                    Button(t[.skipRest]) { timer.stop() }.frame(minHeight: 44)
                }
                .buttonStyle(.borderless)
                .fontWeight(.semibold)
                .foregroundStyle(Palette.onLive)
                .padding(.horizontal, 20).padding(.vertical, 8)
                .background(Palette.live.ignoresSafeArea())
                .transition(still ? .opacity : .move(edge: .bottom))
            }
        }
        .animation(still ? nil : .snappy, value: timer.rest == nil)
    }
}

// MARK: One exercise

private struct ExerciseBlock: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let entry: WorkoutExercise
    let onChange: (WorkoutExercise?) -> Void
    let onDone: (SetEntry) -> Void

    @State private var exercise: Exercise?
    @State private var before: [SetEntry] = []
    @State private var swapping = false
    @State private var watching = false
    @State private var editing: String?

    var body: some View {
        let t = app.t
        let steps = WorkoutSteps.shared
        let counting = steps.counting(exercise: exercise, sets: entry.sets + before)
        let marks = steps.marks(sets: entry.sets)
        let joint = counting != .time && CountSheet.available ? CountedJoint.companion.of(exercise: exercise) : nil
        let open = entry.sets.first { !$0.done }
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Button { router.open(.exercise(entry.exerciseId)) } label: {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(entry.name).font(.headline).foregroundStyle(Palette.ink).multilineTextAlignment(.leading)
                        if entry.group != nil { Quiet(t[.superset]) }
                    }
                    .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                Menu {
                    if joint != nil, open != nil { Button(t[.countWithCamera], systemImage: "figure.strengthtraining.traditional") { watching = true } }
                    Button(t[.swapExercise], systemImage: "arrow.triangle.2.circlepath") { swapping = true }
                    if steps.warmupTarget(entry: entry) != nil {
                        Button(t[.addWarmup], systemImage: "flame") { onChange(app.core.training.withWarmup(entry: entry)) }
                    }
                    Button(t[.removeExercise], systemImage: "trash", role: .destructive) { onChange(nil) }
                } label: { Image(systemName: "ellipsis").frame(width: 44, height: 44).contentShape(Rectangle()) }
                    .accessibilityLabel("\(t[.more]): \(entry.name)")
            }
            if let load = steps.barLoad(exercise: exercise, entry: entry)?.doubleValue { Quiet(t.barHint(totalKg: load)) }
            SetHeader(counting: counting)
            ForEach(Array(entry.sets.enumerated()), id: \.element.id) { index, set in
                SetRow(set: set, mark: marks[index], before: before.indices.contains(index) ? before[index] : nil, counting: counting, onChange: change, onOpen: { editing = set.id }) {
                    let checked = set.with(done: !set.done)
                    change(checked)
                    UIImpactFeedbackGenerator(style: checked.done ? .medium : .light).impactOccurred()
                    if checked.countsAsWork { onDone(checked) }
                }
            }
            Button(t[.addSet], systemImage: "plus") { onChange(entry.with(sets: entry.sets + [app.core.training.doNewSet(after: entry.sets.last)])) }
                .buttonStyle(.borderless).frame(minHeight: 44)
        }
        .padding(.top, 14).padding(.bottom, 8)
        .task(id: entry.exerciseId) {
            exercise = app.core.training.exercise(id: entry.exerciseId)
            before = app.core.training.lastSets(exerciseId: entry.exerciseId)
        }
        .fullScreenCover(isPresented: $watching) {
            if let joint, let open {
                CountSheet(name: entry.name, joint: joint) { reps in
                    watching = false
                    change(open.with(reps: .some(reps)))
                }
            }
        }
        .sheet(isPresented: $swapping) { SwapSheet(entry: entry) { onChange(app.core.training.swapped(entry: entry, exercise: $0)) } }
        .sheet(isPresented: Binding { editing != nil } set: { if !$0 { editing = nil } }) {
            if let set = entry.sets.first(where: { $0.id == editing }) {
                SetSheet(set: set, onChange: change) { onChange(entry.with(sets: entry.sets.filter { $0.id != set.id })) }
            }
        }
    }

    private func change(_ set: SetEntry) { onChange(entry.with(sets: entry.sets.map { $0.id == set.id ? set : $0 })) }
}

private enum SetColumns {
    static let mark: CGFloat = 40
    static let check: CGFloat = 48
}

private struct SetHeader: View {
    @Environment(AppModel.self) private var app
    let counting: Counting

    var body: some View {
        let t = app.t
        HStack(spacing: 8) {
            Color.clear.frame(width: SetColumns.mark, height: 1)
            name(t[.previous])
            if counting == .weightandreps { name(t[.weightKg]) }
            name(t[counting == .time ? .seconds : .reps])
            Color.clear.frame(width: SetColumns.check, height: 1)
        }
        .padding(.top, 6)
        .accessibilityHidden(true)
    }

    private func name(_ text: String) -> some View {
        Text(text).font(.caption).foregroundStyle(Palette.quiet).lineLimit(1).minimumScaleFactor(0.7).frame(maxWidth: .infinity)
    }
}

private struct SetRow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.accessibilityReduceMotion) private var still
    let set: SetEntry
    let mark: String
    let before: SetEntry?
    let counting: Counting
    let onChange: (SetEntry) -> Void
    let onOpen: () -> Void
    let onCheck: () -> Void

    var body: some View {
        let t = app.t
        let name = t.with(key: .setLabel, first: mark)
        let ready = WorkoutSteps.shared.canCheck(set: set, counting: counting)
        HStack(spacing: 8) {
            Button(action: onOpen) {
                Text(mark + (set.kind == .drop ? "↓" : set.kind == .failure ? "!" : ""))
                    .font(.headline).foregroundStyle(set.kind == .warmup ? Palette.quiet : Palette.ink)
                    .frame(width: SetColumns.mark).frame(minHeight: 48).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("\(t[.setKindLabel]): \(t.name(value: set.kind)), \(name)")
            Text(before.map { t.set(entry: $0) } ?? "–").font(.subheadline).foregroundStyle(Palette.quiet).lineLimit(2).minimumScaleFactor(0.8).multilineTextAlignment(.center).frame(maxWidth: .infinity)
            if counting == .weightandreps {
                Cell(label: "\(t[.weightKg]), \(name)", value: set.weightKg.map { t.number(value: $0.doubleValue, decimals: 2) } ?? "", decimals: true) {
                    onChange(set.with(weightKg: .some(t.parse(text: $0)?.doubleValue)))
                }
            }
            if counting == .time {
                Cell(label: "\(t[.seconds]), \(name)", value: set.seconds.map { "\($0)" } ?? "", decimals: false) { onChange(set.with(seconds: .some(Int($0)))) }
            } else {
                Cell(label: "\(t[.reps]), \(name)", value: set.reps.map { "\($0)" } ?? "", decimals: false) { onChange(set.with(reps: .some(Int($0)))) }
            }
            Button(action: onCheck) {
                Image(systemName: set.done ? "checkmark.square.fill" : "square")
                    .font(.system(size: 28)).foregroundStyle(set.done ? Palette.train : ready ? Palette.quiet : Palette.rule)
                    .frame(width: SetColumns.check, height: 48).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(!ready)
            .accessibilityLabel(t.with(key: .markDone, first: mark))
            .accessibilityAddTraits(set.done ? .isSelected : [])
            .accessibilityIdentifier("check")
        }
        .background(set.done ? Palette.train.opacity(0.14) : .clear, in: RoundedRectangle(cornerRadius: 8))
        .animation(still ? nil : .easeOut(duration: 0.15), value: set.done)
    }
}

/// A number in the table. Entering it selects everything, so typing replaces the old value.
private struct Cell: View {
    let label: String
    let value: String
    let decimals: Bool
    let onChange: (String) -> Void
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        TextField(label, text: $text, prompt: Text(verbatim: ""))
            .keyboardType(decimals ? .decimalPad : .numberPad)
            .multilineTextAlignment(.center)
            .font(.headline).monospacedDigit()
            .focused($focused)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(Palette.well, in: RoundedRectangle(cornerRadius: 8))
            .contentShape(Rectangle())
            .onTapGesture { focused = true }
            .accessibilityLabel(label)
            .onAppear { text = value }
            .onChange(of: value) { _, new in
                // Follow changes from outside, without fighting the person who is typing "82,".
                if number(text) != number(new) { text = new }
            }
            .onChange(of: text) { _, new in
                let clean = String(new.filter { $0.isNumber || (decimals && ($0 == "," || $0 == ".")) }.prefix(6))
                if clean != new { text = clean } else if number(clean) != number(value) { onChange(clean) }
            }
            .onChange(of: focused) { _, now in
                guard now else { return }
                DispatchQueue.main.async { UIApplication.shared.sendAction(#selector(UIResponder.selectAll(_:)), to: nil, from: nil, for: nil) }
            }
    }

    private func number(_ text: String) -> Double? { Double(text.replacingOccurrences(of: ",", with: ".")) }
}

// MARK: Sheets

private struct SetSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let set: SetEntry
    let onChange: (SetEntry) -> Void
    let onRemove: () -> Void

    var body: some View {
        let t = app.t
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text(t[.setKindLabel]).font(.headline)
                Choices(items: SetKind.entries, isOn: { $0 == set.kind }, name: { t.name(value: $0) }) { onChange(set.with(kind: $0)) }
                Text(t[.rirLabel]).font(.headline)
                Choices(items: Array(0...5), isOn: { $0 == set.rir?.intValue }, name: { $0 == 5 ? "5+" : "\($0)" }) {
                    onChange(set.with(rir: .some(set.rir?.intValue == $0 ? nil : $0)))
                }
                Button(t[.removeSet], systemImage: "trash", role: .destructive) {
                    dismiss()
                    onRemove()
                }
                .foregroundStyle(Palette.danger).frame(minHeight: 44)
            }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }
}

private struct SwapSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let entry: WorkoutExercise
    let onPick: (Exercise) -> Void
    @State private var searching = false
    @State private var options: [Exercise] = []

    var body: some View {
        let t = app.t
        if searching { ExercisePicker(title: t[.swapExercise], onPick: onPick) } else {
            NavigationStack {
                List {
                    Section(t[.alternatives]) {
                        ForEach(options, id: \.id) { option in
                            Button {
                                onPick(option)
                                dismiss()
                            } label: { ExerciseRow(exercise: option) }.buttonStyle(.plain)
                        }
                    }
                    Button(t[.search], systemImage: "magnifyingglass") { searching = true }
                }
                .navigationTitle(t[.swapExercise])
                .navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t[.cancel]) { dismiss() } } }
            }
            .presentationDetents([.medium, .large])
            .onAppear {
                options = Array(app.core.training.alternatives(id: entry.exerciseId).prefix(6))
                searching = options.isEmpty
            }
        }
    }
}

private struct FinishSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let workout: Workout
    let onFinish: (Int, String) -> Void
    @State private var effort = 6
    @State private var note = ""

    var body: some View {
        let t = app.t
        let open = WorkoutSteps.shared.openSets(workout: workout)
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(t[.howHard]).font(.title2.weight(.semibold)).accessibilityAddTraits(.isHeader)
                EffortSlider(value: $effort)
                TextField(t[.noteLabel], text: $note, axis: .vertical).textFieldStyle(.roundedBorder)
                if open > 0 { Quiet(t.with(key: .finishOpenSets, first: open)) }
                Button {
                    dismiss()
                    onFinish(effort, note)
                } label: { Text(t[.finishWorkout]).frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).controlSize(.large).foregroundStyle(Palette.onAccent)
            }
            .padding(20)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .onAppear { note = workout.note }
    }
}
