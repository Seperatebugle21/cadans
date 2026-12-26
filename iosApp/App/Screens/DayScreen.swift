import CadansCore
import SwiftUI

/// Everything of one day of this week: the training with its exercises, the challenges and the goals.
struct DayScreen: View {
    @Environment(AppModel.self) private var app
    @State private var day: Day
    @State private var week: [PlannedDay]?
    @State private var plan: DayPlan?

    init(day: Day) { _day = State(initialValue: day) }

    var body: some View {
        let t = app.t
        Page(title: t.title(day: day)) {
            if let plan, let week {
                PlannedWeek(days: week, today: app.core.today, chosen: day) { picked in
                    Feel.tick()
                    withAnimation(.settle) {
                        day = picked
                        self.plan = try? app.core.dayPlan(day: picked)
                    }
                }
                let words = t.about(plan: plan)
                if !words.isEmpty { Text(words).look(.name).padding(.top, 16).contentTransition(.opacity) }
                ForEach(plan.trainings, id: \.planned.routine.id) { TrainingOfDay(training: $0, today: plan.day == app.core.today) }
                if !plan.challenges.isEmpty {
                    Block(title: t[.challenges]) {
                        Rows(plan.challenges, id: \.challenge.id) { Leads(.challenge($0.challenge.id), t.title(challenge: $0.challenge), note: t.about(day: $0), symbol: "trophy") }
                    }
                }
            }
        } side: {
            if let plan {
                if !plan.others.isEmpty || !plan.activities.isEmpty { also(plan) }
                goals(plan)
            }
        }
        .reads($plan, key: day) { [day] in try $0.dayPlan(day: day) }
        .reads($week) { try $0.training.plannedWeek() }
    }

    private func also(_ plan: DayPlan) -> some View {
        let t = app.t
        return Block(title: t[.dayAlso]) {
            Rows(plan.others, id: \.id) { Leads(.workout($0.id, justFinished: false), $0.name, note: "\(t.duration(minutes: $0.minutes)) · \(t.sets(count: $0.workingSets))") }
            Rows(plan.activities, id: \.id) { Line(label: t.name(value: $0.type), value: t.duration(minutes: $0.minutes)) }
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
    let today: Bool

    var body: some View {
        let t = app.t
        let routine = training.planned.routine
        Block(title: routine.name) {
            Quiet(t.about(training: training)).padding(.bottom, 4)
            // An own exercise can be gone from the library while the routine still has it. Then there is nothing to open.
            Rows(routine.exercises, id: \.id) { exercise in
                if (try? app.core.training.exercise(id: exercise.exerciseId)) != nil {
                    Leads(.exercise(exercise.exerciseId), exercise.name, note: t.plan(exercise: exercise))
                } else { Line(label: exercise.name, value: t.plan(exercise: exercise)) }
            }
            VStack(alignment: .leading, spacing: 8) {
                if let done = training.workout { Button(t[.dayWorkout]) { router.open(.workout(done.id, justFinished: false)) }.soft() } else if today && training.planned.state != .done { start(routine) }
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
