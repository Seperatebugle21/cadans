import CadansCore
import SwiftUI

/// The running workout: one exercise at a time, and below it always the one thing to do now.
/// Typing changes the copy on screen at once, and every change is also stored, so a crash loses nothing.
struct WorkoutScreen: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppModel.self) private var app
    @State private var router = Router()
    @State private var arrival = Arrival()
    @State private var workout: Workout?
    @State private var finished: FinishedWorkout?
    @State private var page: String?
    @State private var adding = false
    @State private var finishing = false
    @State private var discarding = false

    var body: some View {
        let t = app.t
        Stack(router: router, arrival: arrival, place: "workout", hue: .training, barRoom: 40) {
            Group {
                if let finished { WorkoutDetail(id: finished.workout.id, justFinished: true) } else if let workout {
                    RunningWorkout(workout: workout, page: $page, onChange: save, onAdd: { adding = true }, onFinish: { finishing = true })
                } else { Color.clear }
            }
            .toolbar {
                if finished != nil {
                    ToolbarItem(placement: .confirmationAction) { Button(t[.done]) { dismiss() } }
                } else if let workout {
                    ToolbarItemGroup(placement: .topBarLeading) {
                        Button(t[.close], systemImage: "chevron.down") { dismiss() }
                        SoundButton()
                    }
                    ToolbarItem(placement: .principal) {
                        VStack(spacing: 0) {
                            Text(Date(ms: workout.startedAtMs), style: .timer).look(.title).monospacedDigit().multilineTextAlignment(.center)
                            if let live = WorkoutRecorder.shared.live { Measuring(live: live) }
                        }
                    }
                    ToolbarItemGroup(placement: .topBarTrailing) {
                        Menu {
                            Button(t[.discardWorkout], systemImage: "trash", role: .destructive) { discarding = true }
                        } label: { Label(t[.more], systemImage: "ellipsis") }
                        Button(t[.done]) { finishing = true }.fontWeight(.bold)
                    }
                }
            }
            .rests(while: adding || finishing)
            .sheet(isPresented: $adding) { ExercisePicker(title: t[.addExercise], onPick: add) }
            .sheet(isPresented: $finishing) { if let workout { FinishSheet(workout: workout, onFinish: finish) } }
            .confirm(t[.discardWorkout], t[.discardWorkoutBody], action: t[.discardWorkout], shown: $discarding, onConfirm: discard)
        }
        .onAppear {
            guard workout == nil, finished == nil else { return }
            workout = app.core.training.activeWorkout()
            guard let workout else { return dismiss() }
            let first = Int(WorkoutSteps.shared.firstOpen(workout: workout))
            page = workout.exercises.indices.contains(first) ? workout.exercises[first].id : RunningWorkout.more
            UIApplication.shared.isIdleTimerDisabled = true
        }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            if let workout, finished == nil { TrainingClock.shared.aim(workout, viewing: nil) }
        }
        .task {
            _ = await Reminders.ask()
            await WorkoutRecorder.shared.start()
        }
    }

    private func save(_ new: Workout) {
        workout = new
        app.core.training.saveWorkout(workout: new)
        TrainingClock.shared.refresh()
    }

    private func add(_ exercise: Exercise) {
        guard let workout else { return }
        let added = app.core.training.added(exercise: exercise)
        save(workout.with(exercises: workout.exercises + [added]))
        page = added.id
    }

    private func finish(effort: Int?, note: String) {
        guard let workout else { return }
        TrainingClock.shared.set(nil)
        let result = app.core.training.finish(workout: workout.with(note: note.trimmed), effort: effort?.boxed)
        TrainingClock.shared.refresh()
        guard let result else {
            WorkoutRecorder.shared.discard()
            return dismiss()
        }
        Task { await WorkoutRecorder.shared.finish(result.workout) }
        Feel.done()
        arrival.again()
        withAnimation(.settle) { finished = result }
    }

    private func discard() {
        guard let workout else { return }
        TrainingClock.shared.set(nil)
        app.core.training.discard(id: workout.id)
        TrainingClock.shared.refresh()
        WorkoutRecorder.shared.discard()
        dismiss()
    }
}

/// The heart rate and the energy so far, while something measures them.
private struct Measuring: View {
    @Environment(AppModel.self) private var app
    let live: WorkoutRecorder.Live

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: "heart.fill").font(.system(size: 11, weight: .bold))
            Text("\(live.heartRate) · \(app.t.kcal(value: live.kcal))").look(.tiny).monospacedDigit()
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(app.t[.averageHeartRate]) \(live.heartRate), \(app.t.kcal(value: live.kcal))")
    }
}

/// What the core knows about an exercise next to the sets of today.
private struct Known {
    let exercise: Exercise?
    let drawing: Drawing?
    let before: [SetEntry]

    init(_ id: String, _ book: TrainingBook) {
        exercise = try? book.exercise(id: id)
        drawing = exercise.flatMap { try? book.drawing(exercise: $0) }
        before = book.lastSets(exerciseId: id)
    }
}

private struct RunningWorkout: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var known: [String: Known] = [:]
    @State private var party = Party()
    @State private var cheered: Set<String> = []
    /// The page after the last exercise.
    static let more = "more"
    let workout: Workout
    @Binding var page: String?
    let onChange: (Workout) -> Void
    let onAdd: () -> Void
    let onFinish: () -> Void

    private var here: Int? { workout.exercises.firstIndex { $0.id == page } }
    /// The set in seconds that runs, or that is about to start.
    private var held: WorkoutClock? { TrainingClock.shared.clock.flatMap { $0.running == .rest ? nil : $0 } }

    var body: some View {
        let t = app.t
        let all = workout.exercises.reduce(0) { $0 + $1.sets.count }
        let open = Int(WorkoutSteps.shared.openSets(workout: workout))
        VStack(spacing: 0) {
            strokes
            ScrollView(.horizontal) {
                LazyHStack(spacing: 0) {
                    ForEach(Array(workout.exercises.enumerated()), id: \.element.id) { index, entry in
                        ExercisePage(entry: entry, known: known[entry.exerciseId], place: t.with(key: .exerciseOf, first: index + 1, second: workout.exercises.count), onChange: { change(index, $0) }, onCheck: { check(index, $0) })
                            .containerRelativeFrame(.horizontal)
                    }
                    VStack(alignment: .leading, spacing: 16) {
                        Headline(workout.name)
                        Go(t[.addExercise], symbol: "plus", action: onAdd)
                        Spacer()
                    }
                    .padding(.horizontal, pageEdge).padding(.top, 8)
                    .frame(maxWidth: pageWidth)
                    .containerRelativeFrame(.horizontal)
                    .id(Self.more)
                }
                .scrollTargetLayout()
            }
            .scrollTargetBehavior(.paging)
            .scrollPosition(id: $page)
            .scrollIndicators(.hidden)
            NowPanel(workout: workout, here: here, known: here.flatMap { known[workout.exercises[$0].exerciseId] }, onSet: { if let here { check(here, $0) } }, onNext: { show($0) }, onFinish: onFinish)
        }
        .accessibilityHidden(held != nil)
        .overlay {
            if let held { Holding(clock: held, workout: workout).transition(still ? .opacity : .move(edge: .bottom)) }
        }
        .animation(still ? nil : .settle, value: held == nil)
        .environment(\.ground, ground.dark ? ground : ground.onSheet)
        .celebrates(party)
        .background {
            // The screen fills up with every set that is done.
            ZStack {
                ground.dark ? ground.field : ground.sheet
                Rising(share: all == 0 ? 0 : 1 - Double(open) / Double(all), color: ground.dark ? Color(hex: 0x6B2411) : ground.field)
            }
            .ignoresSafeArea()
        }
        .navigationTitle(workout.name)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .onChange(of: workout.exercises.map(\.exerciseId), initial: true) { _, ids in
            for id in ids where known[id] == nil { known[id] = Known(id, app.core.training) }
        }
        .sensoryFeedback(.selection, trigger: page)
        // A set in seconds is checked off by the clock itself.
        .onChange(of: TrainingClock.shared.turn?.number) {
            guard let step = TrainingClock.shared.turn?.step else { return }
            onChange(step.workout)
            if let next = step.page, next != page { show(next, after: .milliseconds(750)) }
        }
        .onChange(of: page, initial: true) { TrainingClock.shared.aim(workout, viewing: page == Self.more ? "" : page) }
        .onChange(of: workout) { before, now in
            TrainingClock.shared.aim(now, viewing: page == Self.more ? "" : page)
            celebrate(before, now)
        }
    }

    /// The sets that are done now and were not before can break a record. Each has its party once.
    private func celebrate(_ before: Workout, _ now: Workout) {
        let was = Set(before.exercises.flatMap(\.sets).filter(\.done).map(\.id))
        let new = now.exercises.flatMap(\.sets).filter(\.done).map(\.id).filter { !was.contains($0) && !cheered.contains($0) }
        guard !new.isEmpty else { return }
        let book = app.core.progress
        Task {
            let found: (set: String, record: PersonalRecord)? = await Task.detached {
                for id in new { if let record = try? book.broken(workout: now, setId: id) { return (id, record) } }
                return nil
            }.value
            guard let found, cheered.insert(found.set).inserted else { return }
            party.begin(app.t.cheer(records: [found.record]))
        }
    }

    /// One stroke for each exercise, filled as far as its sets are done.
    private var strokes: some View {
        GeometryReader { room in
            let count = CGFloat(workout.exercises.count)
            let unit = max((room.size.width - 5 * (count - 1)) / (count + 1.2), 2)
            HStack(spacing: 5) {
                ForEach(Array(workout.exercises.enumerated()), id: \.element.id) { index, entry in
                    let wide = unit * (index == here ? 2.2 : 1)
                    let done = CGFloat(entry.sets.filter(\.done).count) / CGFloat(max(entry.sets.count, 1))
                    ground.ink.opacity(0.18)
                        .overlay(alignment: .leading) { Capsule().fill(ground.ink).frame(width: wide * done) }
                        .frame(width: wide)
                        .clipShape(Capsule())
                }
            }
            .animation(still ? nil : .settle, value: here)
            .animation(still ? nil : .settle, value: workout)
        }
        .frame(height: 8)
        .padding(.horizontal, pageEdge).padding(.vertical, 10)
        .accessibilityHidden(true)
    }

    private func change(_ index: Int, _ entry: WorkoutExercise?) {
        guard workout.exercises.indices.contains(index) else { return }
        var list = workout.exercises
        if let entry { list[index] = entry } else {
            list.remove(at: index)
            page = list.indices.contains(index) ? list[index].id : list.last?.id ?? Self.more
        }
        onChange(workout.with(exercises: list))
    }

    private func check(_ index: Int, _ set: SetEntry) {
        let entry = workout.exercises[index]
        let checked = set.with(done: !set.done)
        var list = workout.exercises
        list[index] = entry.with(sets: entry.sets.map { $0.id == set.id ? checked : $0 })
        let now = workout.with(exercises: list)
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        onChange(now)
        if checked.done { Feel.done() } else { Feel.tap() }
        guard checked.countsAsWork else { return }
        TrainingClock.shared.set(app.core.training.clocks.after(workout: now, index: Int32(index), nowMs: Date.now.ms))
        if let next = WorkoutSteps.shared.goesTo(workout: now, index: Int32(index)) { show(now.exercises[next.intValue].id, after: .milliseconds(750)) }
    }

    private func show(_ id: String, after: Duration = .zero) {
        let before = page
        Task {
            try? await Task.sleep(for: after)
            // Somebody who turned the page in the meantime stays there.
            guard page == before else { return }
            withAnimation(still ? nil : .settle) { page = id }
        }
    }
}

// MARK: What to do now

/// Always in the same place: slide to finish the set, rest, go on or stop.
private struct NowPanel: View {
    private enum Step { case rest, set, next }

    @Environment(AppModel.self) private var app
    @Environment(\.evening) private var evening
    @Environment(\.accessibilityReduceMotion) private var still
    let workout: Workout
    let here: Int?
    let known: Known?
    let onSet: (SetEntry) -> Void
    let onNext: (String) -> Void
    let onFinish: () -> Void

    var body: some View {
        let night = Hue.night.ground(evening: evening)
        let entry = here.map { workout.exercises[$0] }
        let open = entry?.sets.first { !$0.done }
        let rest = TrainingClock.shared.clock.flatMap { $0.running == .rest ? $0 : nil }
        let step: Step = rest != nil ? .rest : open != nil ? .set : .next
        ZStack(alignment: .bottom) {
            Group {
                switch step {
                case .rest: if let rest { Resting(rest: rest) }
                case .set: if let entry, let open { slide(entry, open).id(open.id) }
                case .next: next
                }
            }
            .frame(maxWidth: pageWidth)
            .transition(still ? .opacity : .asymmetric(insertion: .move(edge: .bottom).combined(with: .opacity), removal: .opacity))
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .background(night.field)
        .clipShape(UnevenRoundedRectangle(topLeadingRadius: 36, topTrailingRadius: 36, style: .continuous))
        .background { night.field.padding(.top, 60).ignoresSafeArea(.container, edges: .bottom) }
        .standing(on: night)
        .animation(still ? nil : .settle, value: step)
        .animation(still ? nil : .settle, value: open?.id)
    }

    @ViewBuilder
    private func slide(_ entry: WorkoutExercise, _ open: SetEntry) -> some View {
        let t = app.t
        let steps = WorkoutSteps.shared
        let mark = steps.marks(sets: entry.sets)[entry.sets.firstIndex { $0.id == open.id } ?? 0]
        let counting = steps.counting(exercise: known?.exercise, entry: entry, before: known?.before ?? [])
        let ready = steps.canCheck(set: open, counting: counting)
        if counting.timed {
            let goal = app.core.training.clocks.planned(workout: workout, entryId: entry.id)
            Go(goal.map { t.with(key: .holdStart, first: t.held(seconds: $0.int32Value)) } ?? t[.holdTimer], symbol: "timer") { TrainingClock.shared.begin(workout, entry) }
        } else { SlideToFinish(label: t.with(key: ready ? .slideToFinish : .fillInFirst, first: mark), detail: ready ? t.set(entry: open) : nil, enabled: ready) { onSet(open) } }
    }

    @ViewBuilder
    private var next: some View {
        let t = app.t
        let steps = WorkoutSteps.shared
        let index = here.map { steps.goesTo(workout: workout, index: Int32($0))?.intValue } ?? (steps.openSets(workout: workout) > 0 ? Int(steps.firstOpen(workout: workout)) : nil)
        if let index { Go(t[.nextExercise]) { onNext(workout.exercises[index].id) } } else { Go(t[.finishWorkout], symbol: "checkmark", action: onFinish) }
    }
}

private struct Resting: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let rest: WorkoutClock

    var body: some View {
        let t = app.t
        let started = Date(ms: rest.startedMs)
        let ends = max(rest.endsMs.map { Date(ms: $0.int64Value) } ?? started, started)
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 16) {
                Text(timerInterval: started...ends, countsDown: true)
                    .look(.giant).monospacedDigit().foregroundStyle(.white)
                    .lineLimit(1).minimumScaleFactor(0.5)
                    .contentTransition(.numericText(countsDown: true))
                    .fixedSize()
                    .accessibilityLabel(t[.rest])
                VStack(alignment: .leading, spacing: 2) {
                    Text(t.next(clock: rest).map { t.with(key: .restNext, first: $0) } ?? "").look(.label).foregroundStyle(ground.quiet).lineLimit(3)
                    if rest.leadsOn { Text(t[.startsItself]).look(.label).foregroundStyle(ground.pop) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .dynamicTypeSize(...DynamicTypeSize.xxLarge)
            TimelineView(.periodic(from: .now, by: 0.5)) { time in
                Meter(value: max(ends.timeIntervalSince(time.date), 0), goal: ends.timeIntervalSince(started), label: "", color: ground.pop)
            }
            HStack(spacing: 8) {
                Button(t[.addThirtySeconds]) { TrainingClock.shared.longer(30) }.soft()
                Button { TrainingClock.shared.stop() } label: { Text(t[.skipRest]).frame(maxWidth: .infinity) }.filled()
            }
        }
        .padding(.horizontal, 8)
    }
}

/// A set in seconds takes the whole screen, because the phone lies on the floor next to somebody.
private struct Holding: View {
    @Environment(AppModel.self) private var app
    @Environment(\.evening) private var evening
    @ScaledMetric(relativeTo: .largeTitle) private var figure = 140.0
    let clock: WorkoutClock
    let workout: Workout

    var body: some View {
        let night = Hue.night.ground(evening: evening)
        TimelineView(.periodic(from: .now, by: 0.1)) { time in
            content(night, Int(clock.shown(nowMs: time.date.ms)))
        }
        .padding(16)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { UnevenRoundedRectangle(topLeadingRadius: 36, topTrailingRadius: 36, style: .continuous).fill(night.field).ignoresSafeArea(.container, edges: .bottom) }
        .standing(on: night)
        // Somebody may still be typing when the pause ends.
        .onAppear { UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil) }
    }

    private func content(_ night: Ground, _ second: Int) -> some View {
        let t = app.t
        let ready = clock.running == .ready
        let goal = ready ? nil : clock.total?.intValue
        let entry = workout.exercises.first { $0.id == clock.entryId }
        return VStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Headline(clock.next ?? "", .subhead)
                if let entry, let index = entry.sets.firstIndex(where: { !$0.done }) { Quiet(t.with(key: .setLabel, first: WorkoutSteps.shared.marks(sets: entry.sets)[index])) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Spacer(minLength: 0)
            Text(ready ? t[.holdReady] : goal.map { t.with(key: .holdGoal, first: t.held(seconds: Int32($0))) } ?? "").look(.title).foregroundStyle(night.quiet)
            // Has to be readable from the floor.
            Text(second < 120 ? "\(second)" : t.clock(seconds: Int32(second)))
                .font(.custom(Look.Weight.heavy.rawValue, fixedSize: min(figure, 190))).monospacedDigit().lineLimit(1).minimumScaleFactor(0.4)
                .foregroundStyle(ready ? night.pop : .white)
                .contentTransition(.numericText(value: Double(second)))
                .animation(.snappy, value: second)
                .accessibilityAddTraits(.updatesFrequently)
            if let goal { Meter(value: Double(goal - second), goal: Double(goal), label: t[.seconds], color: night.pop) }
            Spacer(minLength: 0)
            HStack(spacing: 8) {
                if goal != nil { Button(t[.addTenSeconds]) { TrainingClock.shared.longer(10) }.soft() }
                Button { TrainingClock.shared.stop() } label: { Text(t[.holdStop]).frame(maxWidth: .infinity) }.filled()
            }
        }
        .frame(maxWidth: pageWidth)
    }
}

/// A handle that has to go all the way. A screen reader and a keyboard can simply press it.
private struct SlideToFinish: View {
    @Environment(\.ground) private var ground
    @State private var far: CGFloat = 0
    @State private var width: CGFloat = 320
    let label: String
    let detail: String?
    let enabled: Bool
    let onDone: () -> Void
    private let handle: CGFloat = 64

    var body: some View {
        let room = max(width - handle - 16, 1)
        ZStack(alignment: .leading) {
            VStack(alignment: .leading, spacing: 2) {
                if let detail { Text(detail).look(.title).foregroundStyle(.white) }
                Text(label).look(.label).foregroundStyle(ground.quiet)
            }
            .lineLimit(2).minimumScaleFactor(0.7)
            .padding(.leading, handle + 12).padding(.trailing, 20)
            .opacity(1 - far)
            Circle().fill(enabled ? ground.pop : ground.panel).frame(width: handle, height: handle)
                .overlay {
                    Image(systemName: far > 0.72 ? "checkmark" : "arrow.forward").font(.system(size: 24, weight: .bold))
                        .foregroundStyle(enabled ? ground.onPop : ground.outline)
                }
                .offset(x: room * far)
        }
        .padding(8)
        .frame(maxWidth: .infinity, minHeight: handle + 16, alignment: .leading)
        .background(alignment: .leading) { Capsule().fill(ground.pop.opacity(0.32)).frame(width: handle + 16 + room * far) }
        .background(ground.panel, in: Capsule())
        .contentShape(Capsule())
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
        .gesture(
            DragGesture(minimumDistance: 4)
                .onChanged { far = min(max($0.translation.width / room, 0), 1) }
                .onEnded { drag in
                    if far > 0.72 || (far > 0.3 && drag.velocity.width > 900) { finish() } else { withAnimation(.bounce) { far = 0 } }
                }
        )
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { if enabled { finish() } }
        .disabled(!enabled)
    }

    private func finish() {
        withAnimation(.settle) { far = 1 }
        onDone()
    }
}

// MARK: One exercise

private struct ExercisePage: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    let entry: WorkoutExercise
    let known: Known?
    let place: String
    let onChange: (WorkoutExercise?) -> Void
    let onCheck: (SetEntry) -> Void

    @State private var swapping = false
    @State private var watching = false
    @State private var removing = false
    @State private var editing: String?

    var body: some View {
        let t = app.t
        let steps = WorkoutSteps.shared
        let before = known?.before ?? []
        let counting = steps.counting(exercise: known?.exercise, entry: entry, before: before)
        let marks = steps.marks(sets: entry.sets)
        let move = !counting.timed && CountSheet.available ? CountedMove.companion.of(exercise: known?.exercise) : nil
        let open = entry.sets.first { !$0.done }
        ScrollViewReader { scroll in
            ScrollView {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text([place, entry.group == nil ? nil : t[.superset]].compactMap { $0 }.joined(separator: " · ")).look(.name).frame(maxWidth: .infinity, alignment: .leading)
                        MoreMenu(label: "\(t[.more]): \(entry.name)") {
                            if move != nil, open != nil { Button(t[.countWithCamera], systemImage: "figure.strengthtraining.traditional") { watching = true } }
                            if steps.canSwitch(entry: entry) {
                                Button(t[counting.timed ? .countInReps : .countInSeconds], systemImage: counting.timed ? "number" : "timer") {
                                    onChange(app.core.training.counted(entry: entry, timed: !counting.timed))
                                }
                            }
                            Button(t[.swapExercise], systemImage: "arrow.triangle.2.circlepath") { swapping = true }
                            if steps.warmupTarget(entry: entry) != nil {
                                Button(t[.addWarmup], systemImage: "flame") { onChange(app.core.training.withWarmup(entry: entry)) }
                            }
                            Button(t[.removeExercise], systemImage: "trash", role: .destructive) { if entry.sets.contains(where: \.done) { removing = true } else { onChange(nil) } }
                        }
                        .confirm("\(t[.removeExercise]): \(entry.name)", t[.deleteDoneBody], action: t[.removeExercise], shown: $removing) { onChange(nil) }
                    }
                    Button { router.open(.exercise(entry.exerciseId)) } label: {
                        HStack(alignment: .top, spacing: 12) {
                            Headline(entry.name).frame(maxWidth: .infinity, alignment: .leading)
                            if let drawing = known?.drawing, !size.isAccessibilitySize { ExerciseTile(drawing: drawing) }
                        }
                    }
                    .pressable()
                    if let load = steps.barLoad(exercise: known?.exercise, entry: entry)?.doubleValue { bar(load) }
                    ForEach(Array(entry.sets.enumerated()), id: \.element.id) { index, set in
                        SetRow(set: set, mark: marks[index], before: before.indices.contains(index) ? before[index] : nil, counting: counting, onChange: change, onOpen: { editing = set.id }, onCheck: { onCheck(set) }) {
                            // The keyboard has to stand before there is a middle to scroll to.
                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { withAnimation(.settle) { scroll.scrollTo(set.id, anchor: .center) } }
                        }
                        .id(set.id)
                    }
                    Flow(spacing: 8) {
                        Button(t[.addSet]) { onChange(entry.with(sets: entry.sets + [app.core.training.doNewSet(after: entry.sets.last)])) }.soft()
                        Button(t[.howTo]) { router.open(.exercise(entry.exerciseId)) }.soft()
                    }
                }
                .animation(.settle, value: entry.sets.map(\.id))
                .padding(.horizontal, pageEdge).padding(.bottom, 24)
                .frame(maxWidth: pageWidth)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .rests(while: swapping || editing != nil)
        .fullScreenCover(isPresented: $watching) {
            if let move, let open {
                CountSheet(name: entry.name, move: move) { reps in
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

    /// The plates that have to go on the bar.
    private func bar(_ load: Double) -> some View {
        HStack(spacing: 14) {
            Barbell(plates: WorkoutSteps.shared.platesPerSide(totalKg: load).map(\.doubleValue)).frame(width: 148)
            Text(app.t.barHint(totalKg: load)).look(.label).foregroundStyle(ground.quiet)
        }
        .frame(minHeight: 72)
        .accessibilityElement(children: .combine)
    }

    private func change(_ set: SetEntry) { onChange(entry.with(sets: entry.sets.map { $0.id == set.id ? set : $0 })) }
}

private struct SetRow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let set: SetEntry
    let mark: String
    let before: SetEntry?
    let counting: Counting
    let onChange: (SetEntry) -> Void
    let onOpen: () -> Void
    let onCheck: () -> Void
    let onTyping: () -> Void

    var body: some View {
        let t = app.t
        let name = t.with(key: .setLabel, first: mark)
        let ready = WorkoutSteps.shared.canCheck(set: set, counting: counting)
        HStack(spacing: 0) {
            Button(action: onOpen) {
                Text(mark + (set.kind == .drop ? "↓" : set.kind == .failure ? "!" : "")).look(.name)
                    .frame(width: 52).frame(minHeight: 60).contentShape(Rectangle())
            }
            .pressable()
            .accessibilityLabel("\(t[.setKindLabel]): \(t.name(value: set.kind)), \(name)")
            VStack(spacing: 0) {
                HStack(spacing: 4) {
                    if counting.weighed {
                        Cell(label: "\(t[.weightKg]), \(name)", value: set.weightKg.map { t.number(value: $0.doubleValue, decimals: 2) } ?? "", unit: "kg", decimals: true, onTyping: onTyping) {
                            onChange(set.with(weightKg: .some(t.parse(text: $0)?.doubleValue)))
                        }
                        Text(verbatim: "×").look(.title).accessibilityHidden(true)
                    }
                    if counting.timed {
                        Cell(label: "\(t[.seconds]), \(name)", value: set.seconds.map { "\($0)" } ?? "", unit: "s", onTyping: onTyping) { onChange(set.with(seconds: .some(Int($0)))) }
                    } else {
                        Cell(label: "\(t[.reps]), \(name)", value: set.reps.map { "\($0)" } ?? "", onTyping: onTyping) { onChange(set.with(reps: .some(Int($0)))) }
                    }
                }
                if let before { Text("\(t[.previous]): \(t.set(entry: before))").look(.tiny).foregroundStyle(ground.quiet).lineLimit(1).minimumScaleFactor(0.7) }
            }
            .padding(.vertical, 6)
            Button(action: onCheck) { Tick(on: set.done, size: 44).opacity(ready ? 1 : 0.35).frame(width: 68).frame(minHeight: 60).contentShape(Rectangle()) }
                .pressable()
                .disabled(!ready)
                .accessibilityLabel(t.with(key: .markDone, first: mark))
                .accessibilityAddTraits(set.done ? .isSelected : [])
                .accessibilityIdentifier("check")
        }
        .frame(minHeight: 68)
        .background(ground.ink.opacity(set.done ? 0.2 : 0.1), in: RoundedRectangle(cornerRadius: 34, style: .continuous))
        .animation(still ? nil : .settle, value: set.done)
    }
}

/// A number in the table. Entering it selects everything, so typing replaces the old value.
private struct Cell: View {
    @Environment(\.ground) private var ground
    let label: String
    let value: String
    var unit: String?
    var decimals = false
    let onTyping: () -> Void
    let onChange: (String) -> Void
    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        HStack(spacing: 4) {
            TextField(label, text: $text, prompt: Text(verbatim: "–").foregroundStyle(ground.quiet))
                .keyboardType(decimals ? .decimalPad : .numberPad)
                .multilineTextAlignment(unit == nil ? .leading : .trailing)
                .look(.small).monospacedDigit()
                .focused($focused)
                .accessibilityLabel(label)
            if let unit { Text(unit).look(.label).foregroundStyle(ground.quiet).accessibilityHidden(true) }
        }
        .padding(.horizontal, 8)
        .frame(maxWidth: .infinity, minHeight: 48)
        .background(ground.ink.opacity(focused ? 0.18 : 0), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .contentShape(Rectangle())
        .onTapGesture { focused = true }
        .onAppear { text = value }
        .onChange(of: value) { _, new in
            // Follow changes from outside, without fighting the person who is typing "82,".
            if number(text) != number(new) { text = new }
        }
        .onChange(of: text) { _, new in
            let clean = String(new.filter { $0.isNumber || (decimals && ($0 == "," || $0 == ".")) }.prefix(6))
            if clean != new { text = clean } else if number(clean) != number(value) { onChange(clean) }
        }
        .replacesAll(focused)
        .onChange(of: focused) { _, now in if now { onTyping() } }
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
    @State private var removing = false

    var body: some View {
        let t = app.t
        Drawer {
            Text(t[.setKindLabel]).look(.name).accessibilityAddTraits(.isHeader)
            Choices(items: SetKind.entries, isOn: { $0 == set.kind }, name: { t.name(value: $0) }) { onChange(set.with(kind: $0)) }
            Text(t[.rirLabel]).look(.name).accessibilityAddTraits(.isHeader)
            Choices(items: Array(0...5), isOn: { $0 == set.rir?.intValue }, name: { $0 == 5 ? "5+" : "\($0)" }) {
                onChange(set.with(rir: .some(set.rir?.intValue == $0 ? nil : $0)))
            }
            let gone = {
                dismiss()
                onRemove()
            }
            Button(t[.removeSet], role: .destructive) { if set.done { removing = true } else { gone() } }
                .flush()
                .confirm(t[.removeSet], t[.deleteDoneBody], action: t[.removeSet], shown: $removing, onConfirm: gone)
        }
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
            Drawer {
                Headline(t[.alternatives], .subhead)
                VStack(spacing: 0) {
                    Rows(options, id: \.id) { option in
                        Button {
                            onPick(option)
                            dismiss()
                        } label: { Entry(title: option.name, note: option.equipment.map { t.name(value: $0) }, leads: false) }.pressable()
                    }
                }
                Button(t[.search]) { searching = true }.soft()
            }
            .onAppear {
                options = ((try? app.core.training.alternatives(id: entry.exerciseId)) ?? []).prefix(6).map { $0 }
                searching = options.isEmpty
            }
        }
    }
}

private struct FinishSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let workout: Workout
    let onFinish: (Int?, String) -> Void
    @State private var effort: Int?
    @State private var note = ""

    var body: some View {
        let t = app.t
        let open = WorkoutSteps.shared.openSets(workout: workout)
        Drawer(detents: [.large]) {
            Headline(t[.howHard], .subhead)
            EffortBars(value: $effort)
            Words(t[.noteLabel], text: $note, axis: .vertical).framed()
            if open > 0 { Quiet(t.with(key: .finishOpenSets, first: open)) }
            Go(t[.finishWorkout], symbol: "checkmark") {
                dismiss()
                onFinish(effort, note)
            }
        }
        .onAppear { note = workout.note }
    }
}
