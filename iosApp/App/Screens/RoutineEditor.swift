import CadansCore
import SwiftUI

struct RoutineEditor: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let id: String?
    @State private var routine: Routine?
    @State private var adding = false
    /// Whoever chooses days for the first time gets the reminder along with it, and can switch it off here.
    @State private var remind = true
    @State private var minute = 0
    @State private var reminded = false

    var body: some View {
        let t = app.t
        Board(title: t[id == nil ? .theNewRoutine : .edit]) {
            if let routine {
                Words(t[.routineName], text: Binding { routine.name } set: { self.routine = routine.with(name: $0) })
                Part(t[.routineWhen]) { RoutineDays(schedule: routine.schedule, minute: minute, remind: $remind) { self.routine = routine.with(schedule: $0) } }
                ForEach(Array(routine.exercises.enumerated()), id: \.element.id) { index, exercise in
                    Section { PlannedExercise(exercise: exercise) { change(index, $0) } } header: { header(routine, index) }
                }
                Button(t[.addExercise], systemImage: "plus") { adding = true }
            }
        }
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button(t[.save]) {
                    if let routine { save(routine) }
                    dismiss()
                }
                .disabled(routine?.name.trimmed.nonEmpty == nil)
            }
        }
        .sheet(isPresented: $adding) {
            ExercisePicker(title: t[.addExercise]) { exercise in
                if let routine { set(routine.exercises + [app.core.training.planned(exercise: exercise)]) }
            }
        }
        .onAppear {
            guard routine == nil else { return }
            routine = id.flatMap { app.core.training.routine(id: $0) } ?? app.core.training.doNewRoutine(name: "")
            let time = app.core.reminders.time(kind: .training)
            reminded = time != nil
            remind = reminded || !app.core.training.hasSchedule()
            minute = time?.intValue ?? Int(app.core.reminders.suggested(kind: .training))
        }
    }

    private func save(_ routine: Routine) {
        let schedule = routine.schedule.flatMap { $0.isEmpty ? nil : $0 }
        app.core.training.saveRoutine(routine: routine.with(name: routine.name.trimmed).with(schedule: schedule))
        guard schedule != nil, remind != reminded else { return }
        let (core, time) = (app.core, remind ? minute : nil)
        Task { await Reminders.set(.training, time, core) }
    }

    private func set(_ exercises: [RoutineExercise]) { routine = routine?.with(exercises: exercises) }

    private func change(_ index: Int, _ exercise: RoutineExercise) {
        guard var list = routine?.exercises, list.indices.contains(index) else { return }
        list[index] = exercise
        set(list)
    }

    private func header(_ routine: Routine, _ index: Int) -> some View {
        let t = app.t
        let list = routine.exercises
        let exercise = list[index]
        let last = index == list.count - 1
        let linked = Supersets.shared.linked(list: list, index: Int32(index))
        return HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(exercise.name).look(.name).foregroundStyle(ground.ink)
                if exercise.group != nil { Quiet(t[.superset]) }
            }
            Spacer()
            MoreMenu(label: "\(t[.more]): \(exercise.name)") {
                if index > 0 { Button(t[.moveUp], systemImage: "arrow.up") { set(Supersets.shared.move(list: list, index: Int32(index), by: -1)) } }
                if !last {
                    Button(t[.moveDown], systemImage: "arrow.down") { set(Supersets.shared.move(list: list, index: Int32(index), by: 1)) }
                    Button(t[linked ? .leaveSuperset : .supersetWithNext], systemImage: "link") { set(Supersets.shared.link(list: list, index: Int32(index), on: !linked)) }
                }
                Button(t[.removeExercise], systemImage: "trash", role: .destructive) { set(Supersets.shared.tidy(list: list.filter { $0.id != exercise.id })) }
            }
        }
        .textCase(nil)
    }
}

/// On which days a routine comes back, and whether the phone may say so.
private struct RoutineDays: View {
    @Environment(AppModel.self) private var app
    let schedule: Schedule?
    let minute: Int
    @Binding var remind: Bool
    let onChange: (Schedule?) -> Void

    private var way: Repeat {
        guard let schedule else { return Repeat.none }
        return schedule.everyDays == nil ? .weekdays : .every
    }

    var body: some View {
        let t = app.t
        let today = app.core.today
        Choices(items: Repeat.entries, isOn: { $0 == way }, name: { t.name(value: $0) }) { if $0 != way { onChange(app.core.training.schedule(repeat: $0)) } }
            .listRowSeparator(.hidden)
        if let schedule {
            if let every = schedule.everyDays {
                CountStepper(title: t[.repeatDays], value: every.intValue, range: 1...30) { onChange(schedule.with(everyDays: $0)) }
                DatePicker(
                    t[.repeatFrom], selection: Binding { max(schedule.from.date, today.date) } set: { onChange(schedule.with(from: Day.from($0))) },
                    in: today.date...today.shifted(60).date, displayedComponents: .date
                )
            } else {
                WeekChoice(isOn: { schedule.weekdays.contains($0.boxed) }) { onChange(app.core.training.toggle(schedule: schedule, weekday: Int32($0))) }
                    .listRowSeparator(.hidden)
            }
            if !schedule.isEmpty {
                Toggle(isOn: $remind) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(t[.remindOpen])
                        if remind { Quiet(t.with(key: .remindAt, first: t.time(epochMs: Date.at(minuteOfDay: minute).ms))) }
                    }
                }
            }
        }
    }
}

/// The seven days of the week as buttons.
struct WeekChoice: View {
    @Environment(AppModel.self) private var app
    let isOn: (Int) -> Bool
    /// No other day can be added.
    var full = false
    let pick: (Int) -> Void

    var body: some View {
        VStack(spacing: 6) {
            ForEach([1...4, 5...7], id: \.self) { days in
                HStack(spacing: 6) {
                    ForEach(days, id: \.self) { day in
                        DayChoice(short: app.t.weekdayShort(iso: Int32(day)), name: app.t.weekday(iso: Int32(day)), on: isOn(day)) { pick(day) }
                            .disabled(full && !isOn(day))
                            .opacity(full && !isOn(day) ? 0.45 : 1)
                    }
                    // The weekend gets days as wide as the others.
                    if days.count < 4 { Color.clear.frame(maxWidth: .infinity, maxHeight: 1).accessibilityHidden(true) }
                }
            }
        }
        .padding(.vertical, 4)
    }
}

private struct DayChoice: View {
    @Environment(\.ground) private var ground
    let short: String
    let name: String
    let on: Bool
    let action: () -> Void

    var body: some View {
        Button {
            Feel.tick()
            action()
        } label: {
            Text(short).look(.label).lineLimit(1).minimumScaleFactor(0.5)
                .padding(.horizontal, 6)
                .frame(maxWidth: .infinity, minHeight: 48)
                .foregroundStyle(on ? ground.onAction : ground.ink)
                .background(on ? ground.action : ground.panel, in: Capsule())
                .contentShape(Capsule())
                .animation(.settle, value: on)
        }
        .pressable()
        .accessibilityLabel(name)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// The fields keep what was typed, also while it is not a valid number yet.
private struct PlannedExercise: View {
    @Environment(AppModel.self) private var app
    let exercise: RoutineExercise
    let onChange: (RoutineExercise) -> Void
    @State private var sets = ""
    @State private var low = ""
    @State private var high = ""
    @State private var rest = ""

    var body: some View {
        let t = app.t
        let wrong = t[.checkNumber]
        let reps = validReps
        Group {
            NumberField(label: t[.sets], text: $sets, whole: true, problem: (1...20).contains(Int(sets) ?? 0) ? nil : wrong)
            CountIn(timed: timed) { onChange(app.core.training.counted(plan: exercise, timed: $0)) }
            NumberField(label: t[timed ? .secondsFrom : .repsFrom], text: $low, unit: timed ? "s" : nil, whole: true, problem: reps == nil ? wrong : nil)
            NumberField(label: t[.repsTo], text: $high, unit: timed ? "s" : nil, whole: true)
            NumberField(label: t[.rest], text: $rest, unit: "s", whole: true)
        }
        .onChange(of: [sets, low, high, rest]) { apply() }
        .onChange(of: timed) {
            low = "\(exercise.reps.low)"
            high = "\(exercise.reps.high)"
        }
        .onAppear {
            guard sets.isEmpty else { return }
            sets = "\(exercise.sets)"
            low = "\(exercise.reps.low)"
            high = "\(exercise.reps.high)"
            rest = "\(exercise.restSeconds)"
        }
    }

    private var timed: Bool { exercise.timed?.boolValue == true }

    private var validReps: ClosedRange<Int>? {
        guard let from = Int(low), let to = Int(high), from >= 1, to >= from, to <= (timed ? 3600 : 100) else { return nil }
        return from...to
    }

    private func apply() {
        guard let reps = validReps else { return }
        let count = Int(sets).flatMap { (1...20).contains($0) ? $0 : nil }
        let pause = Int(rest).flatMap { (0...900).contains($0) ? $0 : nil }
        let new = exercise.with(sets: count, reps: RepRange(low: Int32(reps.lowerBound), high: Int32(reps.upperBound)), restSeconds: pause)
        if new != exercise { onChange(new) }
    }
}
