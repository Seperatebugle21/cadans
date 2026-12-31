import CadansCore
import SwiftUI

/// Everything of one day: the training with its exercises, the challenges and the goals.
struct DayScreen: View {
    @Environment(AppModel.self) private var app
    @State private var day: Day
    @State private var plan: DayPlan?
    @State private var work: [MuscleWork]?
    @State private var muscle: Muscle?

    init(day: Day) { _day = State(initialValue: day) }

    var body: some View {
        let t = app.t
        Page(title: t.title(day: day)) {
            WeekOfDays(shown: day, chosen: day, onMove: show) { picked in
                Feel.tick()
                show(picked)
            }
            if let plan {
                let words = t.about(plan: plan)
                if !words.isEmpty { Text(words).look(.name).padding(.top, 16).contentTransition(.opacity) }
                ForEach(plan.trainings, id: \.planned.routine.id) { TrainingOfDay(training: $0, now: app.core.today, onMoved: show) }
                if !plan.challenges.isEmpty {
                    Block(title: t[.challenges]) {
                        Rows(plan.challenges, id: \.challenge.id) { Leads(.challenge($0.challenge.id), t.title(challenge: $0.challenge), note: t.about(day: $0), symbol: "trophy") }
                    }
                }
            }
        } side: {
            if let plan {
                if !plan.others.isEmpty || !plan.activities.isEmpty || !plan.extras.isEmpty { also(plan) }
                // What is still to come cannot be done yet.
                if !day.isAfter(app.core.today) { Trained(day: day).padding(.top, 14) }
                if let work, !work.isEmpty { muscles(work) }
                goals(plan)
            }
        }
        .reads($plan, key: day) { [day] in try $0.dayPlan(day: day) }
        .reads($work, key: day) { [day] in try $0.muscles.work(from: day, to: day) }
    }

    private func show(_ picked: Day) {
        withAnimation(.settle) {
            day = picked
            plan = try? app.core.dayPlan(day: picked)
            work = try? app.core.muscles.work(from: picked, to: picked)
            muscle = nil
        }
    }

    private func muscles(_ work: [MuscleWork]) -> some View {
        Block(title: app.t[.mapDay]) {
            WorkMap(work: work, chosen: muscle) { muscle = muscle == $0 ? nil : $0 }
            NavigationLink(app.t[.mapAll], value: Route.muscles(.recovery)).flush()
        }
    }

    private func also(_ plan: DayPlan) -> some View {
        let t = app.t
        return Block(title: t[.dayAlso]) {
            Rows(plan.others, id: \.id) { Leads(.workout($0.id, justFinished: false), $0.name, note: t.size(workout: $0)) }
            Rows(plan.activities, id: \.id) { Line(label: t.name(value: $0.type), value: t.duration(minutes: $0.minutes)) }
            Rows(plan.extras, id: \.id) { ExtraRow(extra: $0) }
        }
    }

    private func goals(_ plan: DayPlan) -> some View {
        let t = app.t
        return Block(title: t[.dayGoals]) {
            if let energy = plan.target.energyKcal { Line(label: t[.tabFood], value: t.kcal(value: energy.doubleValue), note: plan.target.proteinG.map { "\(t[.nutrientProtein]) \($0) g" }) }
            Line(label: t[.cardWater], value: "\(t.number(value: Double(plan.target.waterMl), decimals: 0)) ml")
            Line(label: t[.cardSleep], value: t.duration(minutes: plan.sleepGoalMinutes))
        }
    }
}

private struct TrainingOfDay: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let training: DayTraining
    let now: Day
    let onMoved: (Day) -> Void

    var body: some View {
        let t = app.t
        let routine = training.planned.routine
        Block(title: routine.name) {
            Quiet(t.about(training: training)).padding(.bottom, 4)
            if training.planned.state == .missed { AnotherDay(routineId: routine.id, day: training.planned.day, onMoved: onMoved).id("\(routine.id) \(training.planned.day)") }
            // An own exercise can be gone from the library while the routine still has it. Then there is nothing to open.
            Rows(routine.exercises, id: \.id) { exercise in
                if (try? app.core.training.exercise(id: exercise.exerciseId)) != nil {
                    Leads(.exercise(exercise.exerciseId), exercise.name, note: t.plan(exercise: exercise))
                } else { Line(label: exercise.name, value: t.plan(exercise: exercise)) }
            }
            VStack(alignment: .leading, spacing: 8) {
                if let done = training.workout { Button(t[.dayWorkout]) { router.open(.workout(done.id, justFinished: false)) }.soft() } else if training.planned.day == now && training.planned.state != .done { start(routine) } else if now.isAfter(training.planned.day) && training.planned.state == .skipped {
                    Button(t[.undo]) { app.core.training.unskip(routineId: routine.id, day: training.planned.day) }.soft()
                }
                Button(t[.chooseDays]) { router.open(.routine(routine.id)) }.flush()
            }
            .padding(.top, 10)
        }
    }

    @ViewBuilder
    private func start(_ routine: Routine) -> some View {
        let t = app.t
        let running = app.core.training.activeWorkout() != nil
        Go(t[running ? .resumeWorkout : .startWorkout]) {
            if !running { _ = app.core.training.start(routine: routine, name: routine.name) }
            app.workoutOpen = true
        }
        if training.planned.state == .skipped {
            Button(t[.doUnskip]) { app.core.training.unskip(routineId: routine.id, day: training.planned.day) }.soft()
        } else { Button(t[.doSkip]) { app.core.training.skip(routineId: routine.id, day: training.planned.day) }.soft() }
    }
}

/// On which day a missed training still fits, and what that does to the others. Nothing moves before somebody agrees.
private struct AnotherDay: View {
    @Environment(AppModel.self) private var app
    let routineId: String
    let day: Day
    let onMoved: (Day) -> Void
    @State private var picked: Day?
    @State private var found: [CatchUp]?

    var body: some View {
        let t = app.t
        VStack(spacing: 0) {
            if let late = found?.first {
                Panel {
                    Text(t[.catchUpTitle]).look(.name).accessibilityAddTraits(.isHeader)
                    Choices(items: late.days, isOn: { $0 == late.day }, name: { t.choice(day: $0) }) { picked = $0 }
                    ForEach(t.about(catchUp: late), id: \.self) { Quiet($0) }
                    Flow(spacing: 8) {
                        if let to = late.day {
                            Button(t.with(key: .catchUpDo, first: t.soon(day: to))) {
                                app.core.training.accept(catchUp: late)
                                onMoved(to)
                            }
                            .filled()
                        }
                        Button(t[.catchUpDrop]) { app.core.training.skip(routineId: routineId, day: day) }.soft()
                    }
                    .padding(.top, 6)
                }
                .padding(.vertical, 8)
            }
        }
        .reads($found, key: picked) { [routineId, day, picked] core in try [core.training.catchUp(routineId: routineId, day: day, on: picked)].compactMap { $0 } }
    }
}
