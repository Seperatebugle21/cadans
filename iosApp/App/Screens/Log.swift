import CadansCore
import SwiftUI

/// Fills in a training afterwards. First what it was: a routine, something new, only a name or one exercise.
struct LogScreen: View {
    private struct Known {
        let routines: [Routine]
        let planned: Set<String>
        let last: [String: Int64]
        let before: [Workout]

        init(_ day: Day, _ core: AppCore) throws {
            routines = try core.logs.routines(day: day)
            planned = Set(core.training.planned(from: day, to: day).map(\.routine.id))
            var times: [String: Int64] = [:]
            for workout in core.training.history() { if let id = workout.routineId { times[id] = max(times[id] ?? 0, workout.startedAtMs) } }
            last = times
            before = try core.logs.before()
        }
    }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var day: Date
    @State private var data: Known?
    @State private var single = false
    @State private var kept = false

    init(start: Day?) { _day = State(initialValue: start?.date ?? .now) }

    var body: some View {
        let t = app.t
        let on = Day.from(day)
        Page(title: t[.logTitle]) {
            DatePicker(t[.liftWhen], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
            if let data {
                if !data.routines.isEmpty {
                    Heading(title: t[.logRoutines]).padding(.top, 12)
                    Rows(data.routines, id: \.id) { routine in
                        choice(routine.name, note(routine, data), "dumbbell.fill") { begin(try? app.core.logs.of(routine: routine, day: on)) }
                    }
                }
                Block(title: t[data.routines.isEmpty ? .logTrained : .logOther]) {
                    choice(t[.logNew], t[.logNewBody], "plus") { begin(app.core.logs.blank(day: on), adding: true) }
                    RuleLine()
                    choice(t[.logName], t[.logNameBody], "pencil") { begin(app.core.logs.blank(day: on)) }
                    RuleLine()
                    choice(t[.logOne], t[.logOneBody], "stopwatch.fill") { single = true }
                }
                if !data.before.isEmpty {
                    Heading(title: t[.logBefore])
                    Rows(data.before, id: \.id) { workout in
                        choice(workout.name, t.size(workout: workout), "arrow.triangle.2.circlepath") { begin(app.core.logs.again(workout: workout, day: on)) }
                    }
                }
            }
        }
        .reads($data, key: on) { try Known(on, $0) }
        .rests(while: single)
        .sheet(isPresented: $single) { if kept { router.back() } } content: { ExtraSheet(start: on) { kept = true } }
    }

    private func choice(_ title: String, _ note: String?, _ symbol: String, _ pick: @escaping () -> Void) -> some View {
        Button(action: pick) { Entry(title: title, note: note, symbol: symbol) }.pressable()
    }

    private func note(_ routine: Routine, _ data: Known) -> String? {
        let t = app.t
        let last = data.last[routine.id].map { t.with(key: .logLast, first: t.inLine(day: app.core.dayOf(epochMs: $0))) }
        return [data.planned.contains(routine.id) ? t[.logPlanned] : nil, last].compactMap { $0 }.joined(separator: " · ").nonEmpty
    }

    private func begin(_ draft: LogDraft?, adding: Bool = false) { if let draft { router.open(.fillIn(draft, adding: adding)) } }
}

/// What somebody really did, with everything filled in already as far as the app knows it.
struct FillInScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    @State private var draft: LogDraft
    /// Without a number nobody can save it, so that one is open already.
    @State private var opened: String?
    @State private var picking = false
    /// A new training begins with choosing the first exercise.
    @State private var asks: Bool
    @State private var names: [LogName]?
    @State private var guess: Int32?
    @State private var keeping: Workout?

    init(draft: LogDraft, adding: Bool) {
        _draft = State(initialValue: draft)
        _opened = State(initialValue: draft.lines.first { !$0.complete }?.id)
        _asks = State(initialValue: adding)
    }

    var body: some View {
        let t = app.t
        let changes = draft.workoutId != nil
        Page(title: t[changes ? .logEdit : .logTitle]) {
            head
            if draft.lines.count > 1 { Quiet(t[.logTick]).padding(.vertical, 8) }
            Rows(draft.lines, id: \.id) { line in
                LineDone(
                    line: line, open: opened == line.id, onOpen: { withAnimation(.settle) { opened = opened == line.id ? nil : line.id } },
                    onRemove: { withAnimation(.settle) { draft = draft.without(line: line) } }, onChange: { draft = draft.changed(line: $0) }
                )
            }
            Button(t[.addExercise], systemImage: "plus") { picking = true }.soft().padding(.top, 10)
            LogMuscles(draft: draft) { draft = draft.tapped(muscle: $0) }
            Block(title: t[.logMinutes]) {
                NumberField(label: t[.minutes], text: Binding { draft.minutes.map { "\($0.intValue)" } ?? "" } set: { draft = draft.lasting(minutes: Int($0.prefix(3))?.boxed) }, whole: true).framed()
                if draft.minutes == nil, let guess { Quiet(t.with(key: .logGuess, first: t.duration(minutes: guess))).padding(.top, 8) }
            }
            Block(title: t[.howHard]) { EffortBars(value: Binding { draft.effort?.intValue } set: { draft = draft.rated(effort: $0?.boxed) }) }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            FootBar(over: ground.field) { Go(t[.save], symbol: "checkmark", action: save).disabled(!app.core.logs.ready(draft: draft)) }
        }
        .reads($names) { try $0.logs.names() }
        .reads($guess, key: draft) { [draft] in try $0.logs.minutes(draft: draft) }
        .rests(while: picking)
        .sheet(isPresented: $picking) { ExercisePicker(title: t[.addExercise], onPick: add) }
        .task {
            // The page has to stand before a sheet can come over it.
            guard asks else { return }
            asks = false
            try? await Task.sleep(for: .milliseconds(600))
            picking = true
        }
        .alert(t[.logKeep], isPresented: Binding { keeping != nil } set: { _ in }, presenting: keeping) { workout in
            Button(t[.logKeepYes]) {
                _ = app.core.logs.keep(workout: workout)
                show(workout.id)
            }
            Button(t[.logKeepNo], role: .cancel) { show(workout.id) }
        } message: { Text(t.with(key: .logKeepBody, first: $0.name)) }
    }

    @ViewBuilder
    private var head: some View {
        let t = app.t
        Words(t[.nameLabel], text: Binding { draft.name } set: { draft = draft.named(name: String($0.prefix(60))) }).framed()
        // A name goes with its muscles, for who does not want to fill in more.
        if draft.lines.isEmpty, let names, !names.isEmpty {
            Choices(items: names, isOn: { $0.name == draft.name }, name: { $0.name }) { draft = draft.chosen(name: $0) }.padding(.top, 10)
        }
        DatePicker(t[.liftWhen], selection: Binding { draft.day.date } set: { draft = draft.on(day: Day.from($0)) }, in: ...app.core.today.date, displayedComponents: .date).padding(.vertical, 12)
    }

    private func add(_ exercise: Exercise) {
        guard let line = try? app.core.logs.line(exercise: exercise) else { return }
        draft = draft.changed(line: line)
        opened = line.id
    }

    private func save() {
        guard let finished = try? app.core.logs.save(draft: draft) else { return }
        Feel.done()
        if draft.workoutId != nil { router.back() } else if (try? app.core.logs.offers(workout: finished.workout)) == true { keeping = finished.workout } else { show(finished.workout.id) }
    }

    /// The training takes the place of both pages of filling in.
    private func show(_ id: String) {
        keeping = nil
        router.replace(.workout(id, justFinished: true), last: 2)
    }
}

/// The muscles: those of the exercises, or without exercises the ones that somebody taps.
private struct LogMuscles: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let draft: LogDraft
    let onTap: (Muscle) -> Void
    @State private var work: [MuscleWork]?

    var body: some View {
        let t = app.t
        Block(title: t[draft.points ? .logPoint : .logTrained]) {
            VStack(alignment: .leading, spacing: 10) {
                if draft.points {
                    let chosen = draft.muscles
                    Mapped { Bodies(color: { ground.of(chosen.contains($0) ? WorkLevel.heavy : nil) }, chosen: chosen, spoken: t[.logPoint], onPick: onTap) }
                    if !chosen.isEmpty { Quiet(t.with(key: .logPointedNow, first: Muscle.entries.filter(chosen.contains).map { t.name(value: $0) }.joined(separator: ", "))) }
                } else {
                    let by = Dictionary((work ?? []).map { ($0.muscle, $0.level) }, uniquingKeysWith: { first, _ in first })
                    Mapped { Bodies(color: { ground.of(by[$0]) }) }
                    Quiet((work ?? []).map { t.name(value: $0.muscle) }.joined(separator: ", "))
                }
            }
        }
        .reads($work, key: draft) { [draft] in try $0.muscles.work(workout: $0.logs.preview(draft: draft)) }
    }
}

/// One exercise: a tick for whether it was done, and the numbers, that open with a tap.
private struct LineDone: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let line: LogLine
    let open: Bool
    let onOpen: () -> Void
    let onRemove: () -> Void
    let onChange: (LogLine) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                Button {
                    Feel.tap()
                    onChange(line.ticked(on: !line.on))
                } label: { Tick(on: line.on).frame(width: 48, height: 52).contentShape(Rectangle()) }
                    .buttonStyle(.plain)
                    .accessibilityLabel(line.name)
                    .accessibilityAddTraits(line.on ? .isSelected : [])
                    .accessibilityIdentifier("tick")
                Button(action: onOpen) {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(line.name).look(.name).foregroundStyle(line.on ? ground.ink : ground.quiet).fixedSize(horizontal: false, vertical: true)
                            Quiet(app.t.about(entry: line))
                        }
                        .multilineTextAlignment(.leading)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        Image(systemName: "chevron.down").font(.system(size: 15, weight: .bold)).rotationEffect(.degrees(open ? 180 : 0)).accessibilityHidden(true)
                    }
                    .padding(.vertical, 8).frame(minHeight: 68).contentShape(Rectangle())
                }
                .pressable()
            }
            if open { Numbers(line: line, onRemove: onRemove, onChange: onChange).padding(.bottom, 12).transition(.opacity) }
        }
    }
}

private struct Numbers: View {
    @Environment(AppModel.self) private var app
    let line: LogLine
    let onRemove: () -> Void
    let onChange: (LogLine) -> Void
    @State private var each: Bool

    init(line: LogLine, onRemove: @escaping () -> Void, onChange: @escaping (LogLine) -> Void) {
        self.line = line
        self.onRemove = onRemove
        self.onChange = onChange
        _each = State(initialValue: line.mixed)
    }

    var body: some View {
        let t = app.t
        Panel {
            VStack(alignment: .leading, spacing: 10) {
                CountStepper(title: t[.sets], value: line.sets.count, range: 1...Int(LogLine.companion.MOST_SETS)) { onChange(line.withSets(number: Int32($0))) }
                if each {
                    ForEach(Array(line.sets.enumerated()), id: \.offset) { index, set in
                        VStack(alignment: .leading, spacing: 4) {
                            Quiet(t.with(key: .logSetNumber, first: index + 1))
                            Amount(line: line, count: line.count(set: set), kg: set.weightKg, place: "\(index + 1)") { onChange(line.withSet(index: Int32(index), count: $0, kg: $1)) }
                        }
                    }
                } else { Amount(line: line, count: line.count, kg: line.kg, place: "") { onChange(line.withCount(count: $0).withKg(kg: $1)) } }
                Button(t[each ? .logSame : .logEach], action: turn).flush()
                Button(t.with(key: .logRemove, first: line.name), action: onRemove).flush()
            }
        }
    }

    /// Going back to one number for all takes that of the first set.
    private func turn() {
        if each, let first = line.sets.first { onChange(line.withCount(count: line.count(set: first)).withKg(kg: first.weightKg)) }
        each.toggle()
    }
}

/// What is typed stays as it is, also when it is not a number yet.
private struct Amount: View {
    @Environment(AppModel.self) private var app
    let line: LogLine
    let count: KotlinInt?
    let kg: KotlinDouble?
    let place: String
    let onChange: (KotlinInt?, KotlinDouble?) -> Void
    @State private var much: String?
    @State private var weight: String?

    var body: some View {
        let t = app.t
        let known = count.flatMap { $0.intValue > 0 ? "\($0.intValue)" : nil } ?? ""
        let lifted = kg.flatMap { $0.doubleValue > 0 ? t.number(value: $0.doubleValue, decimals: 2) : nil } ?? ""
        HStack(spacing: 10) {
            NumberField(label: t[line.timed ? .seconds : .repsLong], text: Binding { much ?? known } set: { typed in
                let short = String(typed.prefix(4))
                much = short
                tell(short, weight ?? lifted)
            }, whole: true).framed()
            if line.heavy {
                // Next to another field there is no room for more words.
                NumberField(label: "kg", text: Binding { weight ?? lifted } set: { typed in
                    weight = typed
                    tell(much ?? known, typed)
                }).framed()
            }
        }
    }

    private func tell(_ much: String, _ weight: String) { onChange(Int(much)?.boxed, line.heavy ? app.t.parse(text: weight) : kg) }
}
