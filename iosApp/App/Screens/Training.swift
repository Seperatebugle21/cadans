import CadansCore
import SwiftUI

private struct TrainingData {
    let active: Workout?
    let routines: [Routine]
    let next: Routine?
    let weeks: [WeekTotal]
    let history: [Workout]

    init(_ core: AppCore) {
        active = core.training.activeWorkout()
        routines = core.training.routines()
        next = core.training.nextRoutine()
        weeks = core.training.weeks(count: 12)
        history = core.training.history()
    }
}

struct TrainingScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var data: TrainingData?
    @State private var all = false
    @State private var deleting: Routine?

    var body: some View {
        let t = app.t
        Page(title: t[.tabTraining], large: true) {
            if let data {
                start(data)
                routines(data)
                history(data)
            }
        } side: {
            if let data { overview(data) }
        }
        .toolbar { Button(t[.exerciseLibrary], systemImage: "books.vertical") { router.open(.exercises) } }
        .reads($data) { TrainingData($0) }
        .confirm(
            "\(t[.delete_]): \(deleting?.name ?? "")", t[.discardWorkoutBody], action: t[.delete_],
            shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }
        ) { if let id = deleting?.id { app.core.training.deleteRoutine(id: id) } }
    }

    private func begin(_ routine: Routine?) {
        if app.core.training.activeWorkout() == nil {
            _ = app.core.training.start(routine: routine, name: routine?.name ?? app.t[.workoutDefaultName])
        }
        app.workoutOpen = true
    }

    private func start(_ data: TrainingData) -> some View {
        let t = app.t
        return Flow {
            if data.active != nil {
                Button(t[.resumeWorkout]) { app.workoutOpen = true }.buttonStyle(.borderedProminent).tint(Palette.live).foregroundStyle(Palette.onLive)
            } else {
                if let next = data.next {
                    Button("\(t[.startWorkout]): \(next.name)") { begin(next) }.buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent)
                }
                Button(t[.emptyWorkout]) { begin(nil) }.buttonStyle(.bordered)
            }
        }
        .controlSize(.large)
        .padding(.vertical, 8)
        .listRowSeparator(.hidden)
    }

    @ViewBuilder
    private func routines(_ data: TrainingData) -> some View {
        let t = app.t
        HStack {
            Heading(title: t[.routines])
            IconButton(symbol: "plus", label: t[.theNewRoutine]) { router.open(.routine(nil)) }
        }
        .padding(.top, 14)
        .listRowSeparator(.hidden)
        if data.routines.isEmpty { EmptyNote(text: t[.noRoutinesBody], action: t[.makePlan]) { router.open(.plan) } }
        ForEach(data.routines, id: \.id) { routine in
            HStack(spacing: 0) {
                Button { router.open(.routine(routine.id)) } label: {
                    Entry(title: routine.name, note: routine.exercises.isEmpty ? t.with(key: .exerciseCount, first: 0) : routine.exercises.map(\.name).joined(separator: ", "))
                }
                .buttonStyle(.plain)
                if data.active == nil { IconButton(symbol: "play.fill", label: "\(t[.startWorkout]): \(routine.name)") { begin(routine) } }
                Menu {
                    Button(t[.edit], systemImage: "pencil") { router.open(.routine(routine.id)) }
                    Button(t[.duplicateRoutine], systemImage: "plus.square.on.square") { duplicate(routine) }
                    Button(t[.delete_], systemImage: "trash", role: .destructive) { deleting = routine }
                } label: { Image(systemName: "ellipsis").frame(width: 44, height: 44).contentShape(Rectangle()) }
                    .accessibilityLabel("\(t[.more]): \(routine.name)")
            }
            .swipeActions { Button(t[.delete_], systemImage: "trash") { deleting = routine }.tint(Palette.danger) }
        }
        if !data.routines.isEmpty { Button(t[.makePlan]) { router.open(.plan) }.buttonStyle(.borderless).padding(.vertical, 12).listRowSeparator(.hidden) }
    }

    private func duplicate(_ routine: Routine) {
        _ = app.core.training.duplicateRoutine(id: routine.id, name: app.t.with(key: .theCopyName, first: routine.name))
    }

    @ViewBuilder
    private func history(_ data: TrainingData) -> some View {
        let t = app.t
        Heading(title: t[.history]).padding(.top, 14).listRowSeparator(.hidden)
        if data.history.isEmpty { Quiet(t[.noHistoryBody]).listRowSeparator(.hidden) }
        ForEach(all ? data.history : Array(data.history.prefix(8)), id: \.id) { workout in
            NavigationLink(value: Route.workout(workout.id, justFinished: false)) {
                Entry(
                    title: workout.name,
                    note: [t.relative(day: app.core.dayOf(epochMs: workout.startedAtMs)), t.duration(minutes: workout.minutes), t.with(key: .setCount, first: workout.workingSets)].joined(separator: " · ")
                )
            }
        }
        if !all && data.history.count > 8 { Button(t[.all]) { all = true }.buttonStyle(.borderless).padding(.vertical, 12).listRowSeparator(.hidden) }
    }

    @ViewBuilder
    private func overview(_ data: TrainingData) -> some View {
        let t = app.t
        if !data.history.isEmpty {
            Block(title: t[.workoutsPerWeek]) {
                SeriesChart(
                    title: t[.workoutsPerWeek],
                    points: data.weeks.enumerated().map { Point(x: Double($0.offset), label: t.date(day: $0.element.weekStart), value: Double($0.element.workouts)) },
                    color: Palette.train, format: { t.number(value: $0, decimals: 0) }, bars: true
                )
            }
        }
        NavigationLink(value: Route.muscles) {
            Entry(title: t[.muscleVolumeTitle], symbol: "figure.strengthtraining.traditional", tint: Palette.train)
        }
    }
}

struct PlanPreview: View {
    @Environment(AppModel.self) private var app
    let plan: TrainingPlan

    var body: some View {
        ForEach(plan.routines, id: \.id) { routine in
            VStack(alignment: .leading, spacing: 4) {
                Text(routine.name).font(.headline)
                ForEach(routine.exercises, id: \.id) { Quiet("\($0.name), \(app.t.plan(exercise: $0))") }
            }
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

struct PlanScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var plan: TrainingPlan?
    @State private var existing = false

    var body: some View {
        let t = app.t
        Page(title: t[.planTitle]) {
            Quiet(t[.planBody]).padding(.vertical, 8).listRowSeparator(.hidden)
            if let plan {
                PlanPreview(plan: plan)
                Flow {
                    Button(t[existing ? .replaceRoutines : .usePlan]) { accept(plan, replace: existing) }.buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent)
                    if existing { Button(t[.keepRoutines]) { accept(plan, replace: false) }.buttonStyle(.bordered) }
                }
                .controlSize(.large)
                .padding(.vertical, 12)
                .listRowSeparator(.hidden)
            }
        }
        .onAppear {
            guard plan == nil else { return }
            plan = app.core.proposePlan()
            existing = !app.core.training.routines().isEmpty
        }
    }

    private func accept(_ plan: TrainingPlan, replace: Bool) {
        app.core.training.acceptPlan(plan: plan, replace: replace)
        router.back()
    }
}

struct MusclesScreen: View {
    @Environment(AppModel.self) private var app
    @State private var volumes: [MuscleVolume]?

    var body: some View {
        let t = app.t
        let range = VolumeGuide.shared.range(experience: app.core.profiles.profile()?.experience ?? .beginner)
        Page(title: t[.muscleVolumeTitle]) {
            Quiet(t.with(key: .muscleVolumeBody, first: range.first, second: range.last)).padding(.vertical, 8).listRowSeparator(.hidden)
            ForEach((volumes ?? []).sorted { $0.sets > $1.sets }, id: \.muscle) { volume in
                RangeBar(
                    label: t.name(value: volume.muscle), value: volume.sets, range: Double(range.first)...Double(range.last),
                    amount: t.with(key: .setCount, first: t.number(value: volume.sets, decimals: 1)), verdict: t.name(value: volume.verdict)
                )
            }
        }
        .reads($volumes) { $0.training.muscleVolume(until: $0.today) }
    }
}

// MARK: One workout

struct WorkoutDetail: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let id: String
    let justFinished: Bool
    @State private var data: (workout: Workout?, records: [PersonalRecord])?
    @State private var deleting = false

    var body: some View {
        let t = app.t
        Page(title: justFinished ? t[.workoutDone] : data?.workout?.name ?? "") {
            if let workout = data?.workout {
                summary(workout)
                if let records = data?.records, !records.isEmpty {
                    Block(title: t[.records], symbol: "star.fill", tint: Palette.train) {
                        ForEach(records, id: \.self) { record in
                            Line(label: record.name, value: t.record(record: record), note: [t.name(value: record.kind), t.recordBefore(record: record)].compactMap { $0 }.joined(separator: ", "))
                        }
                    }
                }
                ForEach(workout.exercises, id: \.id) { exercise in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(exercise.name).font(.headline)
                        ForEach(exercise.sets, id: \.id) { set in
                            Quiet(set.kind == .working ? t.set(entry: set) : "\(t.set(entry: set)) · \(t.name(value: set.kind))")
                        }
                    }
                    .padding(.vertical, 12)
                }
                if !justFinished {
                    Button(t[.repeatWorkout]) {
                        if app.core.training.activeWorkout() == nil { _ = app.core.training.repeatWorkout(id: id) }
                        app.workoutOpen = true
                    }
                    .buttonStyle(.bordered).controlSize(.large).padding(.vertical, 12).listRowSeparator(.hidden)
                }
            }
        }
        .toolbar { Button(t[.delete_], systemImage: "trash") { deleting = true } }
        .reads($data) { core in
            let workout = core.training.workout(id: id)
            return (workout, workout.map { core.training.records(workout: $0) } ?? [])
        }
        .confirm(t[.delete_], t[.discardWorkoutBody], action: t[.delete_], shown: $deleting) {
            app.core.training.discard(id: id)
            dismiss()
        }
    }

    private func summary(_ workout: Workout) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 8) {
            Text(workout.name).font(.title2.weight(.semibold))
            Quiet("\(t.dateLong(day: app.core.dayOf(epochMs: workout.startedAtMs))), \(t.time(epochMs: workout.startedAtMs))")
            Flow(spacing: 28) {
                total(t.duration(minutes: workout.minutes), t[.duration])
                total("\(workout.workingSets)", t[.sets])
                if workout.volumeKg > 0 { total("\(t.number(value: workout.volumeKg, decimals: 0)) kg", t[.volume]) }
            }
            .padding(.vertical, 8)
            if let effort = workout.effort { Quiet(t.with(key: .effortValue, first: effort)) }
            if !workout.note.isEmpty { Text(workout.note) }
        }
        .padding(.vertical, 8)
        .listRowSeparator(.hidden)
    }

    private func total(_ value: String, _ label: String) -> some View {
        VStack(alignment: .leading) {
            Text(value).font(.figureMedium)
            Quiet(label)
        }
        .accessibilityElement(children: .combine)
    }
}
