import CadansCore
import SwiftUI

private struct TrainingData {
    let active: Workout?
    let routines: [Routine]
    let next: Routine?
    let diary: [Logged]
    let plan: PlanToday
    let goal: GoalProgress?
    let catchUp: CatchUp?
    let rearranged: Bool

    init(_ core: AppCore) throws {
        active = core.training.activeWorkout()
        routines = try core.training.ownRoutines()
        next = try core.training.nextRoutine()
        diary = try core.training.diary()
        plan = try core.training.planToday()
        goal = try core.training.goals.progress()
        catchUp = try core.training.catchUp()
        rearranged = try core.training.isRearranged()
    }
}

struct TrainingScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var data: TrainingData?
    /// The arrows go back to the weeks before.
    @State private var shown: Day?
    @State private var all = false
    @State private var deleting: Routine?

    var body: some View {
        let t = app.t
        Page(title: t[.tabTraining]) {
            if let data {
                start(data)
                week(data)
                LeadPanel(title: t[.progress], note: t[.progressLead]) { router.open(.progress) }.padding(.top, 18)
                routines(data)
                GoalCard(progress: data.goal)
                SessionCards()
                history(data)
            }
        }
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button(t[.muscleMap], systemImage: "figure.stand") { router.open(.muscles(.recovery)) }
                Button(t[.exerciseLibrary], systemImage: "books.vertical.fill") { router.open(.exercises) }
            }
        }
        .reads($data) { try TrainingData($0) }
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
        return VStack(alignment: .leading, spacing: 10) {
            if data.active != nil { Go(t[.resumeWorkout]) { app.workoutOpen = true } } else if let next = data.next {
                Go("\(t[.startWorkout]): \(next.name)") { begin(next) }
                Flow {
                    Button(t[.emptyWorkout]) { begin(nil) }.soft()
                    PlanChoice(plan: data.plan)
                    Trained()
                }
                PlanNote(plan: data.plan)
            } else { Go(t[.emptyWorkout]) { begin(nil) } }
            if data.active != nil || data.next == nil { Trained() }
        }
        .padding(.bottom, 8)
    }

    private func week(_ data: TrainingData) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 0) {
            WeekOfDays(shown: shown ?? app.core.today, onMove: { shown = $0 }, onPick: { router.open(.day($0)) })
            if let late = data.catchUp { LeadPanel(title: t.missed(catchUp: late), note: t.fits(catchUp: late)) { router.open(.day(late.missed.day)) }.padding(.top, 8) }
            if data.rearranged {
                Quiet(t[.catchUpMoved]).padding(.top, 8)
                Button(t[.catchUpBack]) { app.core.training.putBack() }.flush()
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder
    private func routines(_ data: TrainingData) -> some View {
        let t = app.t
        HStack(alignment: .bottom) {
            Heading(title: t[.routines])
            IconButton(symbol: "plus", label: t[.theNewRoutine]) { router.open(.routine(nil)) }
        }
        .padding(.bottom, 8)
        if data.routines.isEmpty { EmptyNote(text: t[.noRoutinesBody], action: t[.makePlan]) { router.open(.plan) } } else {
            // The cards run off both edges of the screen, so it is clear that there are more.
            ScrollView(.horizontal) {
                HStack(spacing: 12) {
                    ForEach(data.routines, id: \.id) { routine in
                        RoutineCard(routine: routine, canStart: data.active == nil, onStart: { begin(routine) }, onCopy: { duplicate(routine) }, onDelete: { deleting = routine })
                            .painted(routine.id == data.next?.id ? .night : .blush)
                    }
                }
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, pageEdge)
            }
            .scrollIndicators(.hidden)
            .padding(.horizontal, -pageEdge)
            Button(t[.makePlan]) { router.open(.plan) }.flush().padding(.top, 8)
        }
    }

    private func duplicate(_ routine: Routine) {
        _ = app.core.training.duplicateRoutine(id: routine.id, name: app.t.with(key: .theCopyName, first: routine.name))
    }

    @ViewBuilder
    private func history(_ data: TrainingData) -> some View {
        let t = app.t
        Heading(title: t[.history])
        if data.diary.isEmpty { Quiet(t[.noHistoryBody]) }
        Rows(all ? data.diary : Array(data.diary.prefix(8)), id: \.id) { logged in
            if let workout = logged.workout {
                Leads(.workout(workout.id, justFinished: false), workout.name, note: t.about(logged: logged))
            } else if let work = logged.work { WorkRow(work: work, note: t.about(logged: logged)) } else if let extra = logged.extra { ExtraRow(extra: extra, note: t.about(logged: logged)) }
        }
        if !all && data.diary.count > 8 { Button(t[.all]) { all = true }.flush() }
    }
}

/// What was done for a challenge. It opens the challenge for as long as that is known.
struct WorkRow: View {
    @Environment(AppModel.self) private var app
    let work: ChallengeWork
    let note: String

    var body: some View {
        if app.social?.challenges.contains(where: { $0.id == work.challengeId }) == true {
            Leads(.challenge(work.challengeId), app.t.done(work: work), note: note, symbol: "trophy")
        } else { Entry(title: app.t.done(work: work), note: note, symbol: "trophy", leads: false) }
    }
}

/// Leaves out what is planned for today, or takes that back.
struct PlanChoice: View {
    @Environment(AppModel.self) private var app
    let plan: PlanToday

    var body: some View {
        if let id = plan.routine?.id {
            switch plan.state {
            case .open: Button(app.t[.doSkip]) { app.core.training.skip(routineId: id, day: app.core.today) }.soft()
            case .skipped: Button(app.t[.doUnskip]) { app.core.training.unskip(routineId: id, day: app.core.today) }.soft()
            default: EmptyView()
            }
        }
    }
}

extension PlanToday {
    /// Why there is nothing left to do today, or nil when there is.
    var calm: T? {
        switch state {
        case .done: .dayDone
        case .skipped: .daySkipped
        case .rest: .dayRest
        default: nil
        }
    }
}

/// Says why there is nothing left to do today, and when the next training is.
private struct PlanNote: View {
    @Environment(AppModel.self) private var app
    let plan: PlanToday

    var body: some View {
        let t = app.t
        if let calm = plan.calm { Quiet(["\(t[calm]).", plan.next.map { t.next(planned: $0) }].compactMap { $0 }.joined(separator: " ")) }
    }
}

/// A week with its days, and arrows to the weeks before. `shown` is a day in it.
struct WeekOfDays: View {
    private struct Known {
        let days: [PlannedDay]
        let before: Bool
    }

    @Environment(AppModel.self) private var app
    @State private var data: Known?
    let shown: Day
    var chosen: Day?
    let onMove: (Day) -> Void
    let onPick: (Day) -> Void

    var body: some View {
        let t = app.t
        let today = app.core.today
        let first = Days.shared.startOfWeek(day: shown)
        let last = first.shifted(6)
        let now = !today.isAfter(last)
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .bottom, spacing: 8) {
                Heading(title: now ? t[.thisWeek] : "\(t.date(day: first)) – \(t.date(day: last))")
                if data?.before == true || !now {
                    IconButton(symbol: "chevron.left", label: t[.weekBefore]) { move(shown.shifted(-7)) }.disabled(data?.before != true)
                    IconButton(symbol: "chevron.right", label: t[.weekAfter]) {
                        let next = shown.shifted(7)
                        move(next.isAfter(today) ? today : next)
                    }
                    .disabled(now)
                }
            }
            .padding(.bottom, 8)
            if let data { PlannedWeek(days: data.days, today: today, chosen: chosen, onPick: onPick) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .reads($data, key: first) { [shown] core in try Known(days: core.training.weekOf(day: shown), before: core.training.hasBefore(day: shown)) }
    }

    private func move(_ day: Day) {
        Feel.tick()
        onMove(day)
    }
}

/// The days of a week with what is planned on them. A day tells with its shape what became of it, not only with its colour.
/// A tap opens the day. The one that is open has a ring around it.
struct PlannedWeek: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let days: [PlannedDay]
    let today: Day
    var chosen: Day?
    let onPick: (Day) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(days.enumerated()), id: \.offset) { index, day in
                Button { onPick(day.day) } label: {
                    VStack(spacing: 6) {
                        // Somebody can also train on a day without a plan.
                        mark(day.trainings.map(\.state).min { $0.ordinal < $1.ordinal } ?? (day.trained ? .done : nil)).frame(width: 42, height: 42)
                            .overlay { if day.day == chosen { Circle().strokeBorder(ground.ink, lineWidth: 3) } }
                        Text(app.t.weekdayShort(iso: Int32(index + 1))).look(day.day == today ? Look(13, .bold, .footnote) : .tiny)
                            .foregroundStyle(day.day == today ? ground.ink : ground.quiet).lineLimit(1).minimumScaleFactor(0.6)
                    }
                    .frame(maxWidth: .infinity)
                    .contentShape(Rectangle())
                }
                .pressable()
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(app.t.spoken(day: day))
                .accessibilityHint(app.t[.dayOpen])
                .accessibilityAddTraits(day.day == chosen ? [.isButton, .isSelected] : .isButton)
            }
        }
        // The edges of the outer circles stand on the edge of the page.
        .padding(.horizontal, -3)
        .padding(.vertical, 4)
    }

    @ViewBuilder
    private func mark(_ state: PlannedState?) -> some View {
        switch state {
        case .some(.done): circle("checkmark", ground.action, ground.onAction)
        case .some(.open): circle("dumbbell.fill", ground.pop, ground.onPop)
        case .some(.coming): circle("dumbbell.fill", ground.panel, ground.ink)
        case .some(.skipped): circle("minus", ground.panel, ground.ink)
        case .some(.missed): circle("xmark", ground.panel, ground.ink)
        default: Circle().fill(ground.outline).frame(width: 6, height: 6)
        }
    }

    private func circle(_ symbol: String, _ back: Color, _ ink: Color) -> some View {
        Image(systemName: symbol).font(.system(size: 16, weight: .heavy)).foregroundStyle(ink).frame(width: 42, height: 42).background(back, in: Circle())
    }
}

/// A routine as a card that opens. The next one is the bright one.
private struct RoutineCard: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    @ScaledMetric(relativeTo: .body) private var width: CGFloat = 248
    let routine: Routine
    let canStart: Bool
    let onStart: () -> Void
    let onCopy: () -> Void
    let onDelete: () -> Void

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 6) {
            Button { router.open(.routine(routine.id)) } label: {
                VStack(alignment: .leading, spacing: 6) {
                    Headline(routine.name, .subhead)
                    if let schedule = routine.schedule { Text(app.t.of(schedule: schedule)).look(.label) }
                    Quiet(routine.exercises.isEmpty ? t.with(key: .exerciseCount, first: 0) : routine.exercises.prefix(4).map(\.name).joined(separator: ", "))
                }
                .multilineTextAlignment(.leading)
                .accessibilityElement(children: .combine)
            }
            .buttonStyle(.plain)
            Spacer(minLength: 16)
            HStack {
                if canStart { IconButton(symbol: "play.fill", label: "\(t[.startWorkout]): \(routine.name)", strong: true, action: onStart) }
                Spacer(minLength: 0)
                MoreMenu(label: "\(t[.more]): \(routine.name)") {
                    Button(t[.edit], systemImage: "pencil") { router.open(.routine(routine.id)) }
                    Button(t[.chooseDays], systemImage: "calendar") { router.open(.routine(routine.id)) }
                    if app.core.social?.canSend == true, !routine.exercises.isEmpty { Button(t[.routineSend], systemImage: "paperplane") { router.open(.sendRoutine(routine.id)) } }
                    Button(t[.duplicateRoutine], systemImage: "plus.square.on.square", action: onCopy)
                    Button(t[.delete_], systemImage: "trash", role: .destructive, action: onDelete)
                }
            }
        }
        .padding(22)
        .frame(width: min(width, 335))
        .frame(minHeight: 268, maxHeight: .infinity)
        .background(ground.field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
        .contentShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
        .onTapGesture { router.open(.routine(routine.id)) }
    }
}

struct PlanPreview: View {
    @Environment(AppModel.self) private var app
    let plan: TrainingPlan

    var body: some View {
        Rows(plan.routines, id: \.id) { routine in
            VStack(alignment: .leading, spacing: 4) {
                Text(routine.name).look(.name)
                ForEach(routine.exercises, id: \.id) { Quiet("\($0.name), \(app.t.plan(exercise: $0))") }
            }
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

// MARK: One workout

struct WorkoutDetail: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.dismiss) private var dismiss
    let id: String
    let justFinished: Bool
    @State private var data: Known?
    @State private var party = Party()
    @State private var celebrated = false
    @State private var muscle: Muscle?
    @State private var deleting = false

    private struct Known {
        let workout: Workout?
        let records: [PersonalRecord]
        let challenges: [ChallengeWork]
        let extras: [ExtraWork]
        let muscles: [MuscleWork]
        /// What was trained with the app had its party when the set was done.
        let party: [PersonalRecord]

        init(_ id: String, justFinished: Bool, _ core: AppCore) throws {
            workout = try core.training.workout(id: id)
            let day = workout.map { core.dayOf(epochMs: $0.startedAtMs) }
            records = try workout.map { try core.training.records(workout: $0) } ?? []
            challenges = try day.map { try core.training.challengeWork(from: $0, to: $0) } ?? []
            extras = try day.map { try core.training.extras.between(from: $0, to: $0) } ?? []
            muscles = try workout.map { try core.muscles.work(workout: $0) } ?? []
            if let workout, justFinished, workout.byHand { party = try core.training.toCelebrate(finished: FinishedWorkout(workout: workout, records: records)) } else { party = [] }
        }
    }

    var body: some View {
        let t = app.t
        Page(title: justFinished ? t[.workoutDone] : data?.workout?.name ?? "") {
            if let workout = data?.workout {
                summary(workout)
                if let records = data?.records, !records.isEmpty {
                    Block(title: t[.records]) {
                        Rows(records, id: \.self) { record in
                            Line(label: record.name, value: t.record(record: record), note: [t.name(value: record.kind), t.recordBefore(record: record)].compactMap { $0 }.joined(separator: ", "))
                        }
                    }
                }
                if let work = data?.muscles, !work.isEmpty {
                    Block(title: t[.logTrained]) { WorkMap(work: work, chosen: muscle) { muscle = muscle == $0 ? nil : $0 } }
                }
                if !workout.exercises.isEmpty { RuleLine() }
                Rows(workout.exercises, id: \.id) { exercise in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(exercise.name).look(.name)
                        ForEach(exercise.sets, id: \.id) { set in
                            Quiet(set.kind == .working ? t.set(entry: set) : "\(t.set(entry: set)) · \(t.name(value: set.kind))")
                        }
                    }
                    .padding(.vertical, 14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                if let challenges = data?.challenges, !challenges.isEmpty {
                    Block(title: t[.alsoThatDay]) { Rows(challenges, id: \.id) { WorkRow(work: $0, note: t.why(work: $0)) } }
                }
                if let extras = data?.extras, !extras.isEmpty {
                    Block(title: t[.dayAlso]) { Rows(extras, id: \.id) { ExtraRow(extra: $0) } }
                }
                if justFinished {
                    let stretching = app.core.sessions.after(workout: workout)
                    Button(t.name(value: stretching)) { router.open(.session(stretching)) }.soft().padding(.vertical, 12)
                } else if !workout.exercises.isEmpty {
                    Button(t[.repeatWorkout]) {
                        if app.core.training.activeWorkout() == nil { _ = app.core.training.repeatWorkout(id: id) }
                        app.workoutOpen = true
                    }
                    .filled().padding(.vertical, 12)
                }
            }
        }
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                if data?.workout?.byHand == true { Button(t[.logEdit], systemImage: "pencil", action: edit) }
                Button(t[.delete_], systemImage: "trash") { deleting = true }
            }
        }
        .reads($data) { try Known(id, justFinished: justFinished, $0) }
        .onChange(of: data?.party) { _, records in
            guard !celebrated, let records else { return }
            celebrated = true
            if !records.isEmpty { party.begin(t.cheer(records: records)) }
        }
        .celebrates(party)
        .confirm(t[.delete_], t[.discardWorkoutBody], action: t[.delete_], shown: $deleting) {
            let byHand = data?.workout?.byHand == true
            app.core.training.discard(id: id)
            // What somebody filled in afterwards never went to Apple Health.
            if !byHand { WorkoutRecorder.shared.remove(id) }
            dismiss()
        }
    }

    private func edit() {
        guard let workout = data?.workout, let draft = try? app.core.logs.edit(workout: workout) else { return }
        router.open(.fillIn(draft, adding: false))
    }

    private func summary(_ workout: Workout) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 8) {
            if justFinished { Text(workout.name).look(.title) }
            Quiet("\(t.dateLong(day: app.core.dayOf(epochMs: workout.startedAtMs))), \(t.time(epochMs: workout.startedAtMs))")
            Flow(spacing: 28) {
                total(t.duration(minutes: workout.minutes), t[.duration])
                if workout.workingSets > 0 { total("\(workout.workingSets)", t[.sets]) }
                if workout.volumeKg > 0 { total("\(t.number(value: workout.volumeKg, decimals: 0)) kg", t[.volume]) }
                if let kcal = workout.energyKcal { total(t.kcal(value: kcal.doubleValue), t[workout.energyEstimated ? .burnedAbout : .burned]) }
                if let heart = workout.averageHeartRate { total("\(heart.intValue)", t[.averageHeartRate]) }
            }
            .padding(.vertical, 8)
            if let effort = workout.effort { Quiet(t.with(key: .effortValue, first: effort)) }
            if !workout.note.isEmpty { Text(workout.note) }
            switch WorkoutRecorder.shared.outcomes[workout.id] {
            case .kept: Label(t[.healthKept], systemImage: "heart.fill").look(.label)
            case .refused: Quiet(t[.healthNotKept])
            case .waiting: Quiet(t[.healthWaiting])
            case nil: EmptyView()
            }
        }
        .padding(.bottom, 16)
    }

    private func total(_ value: String, _ label: String) -> some View {
        VStack(alignment: .leading) {
            Rolling(value, .medium)
            Quiet(label)
        }
        .accessibilityElement(children: .combine)
    }
}
