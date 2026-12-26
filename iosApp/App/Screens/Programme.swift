import CadansCore
import OSLog
import SwiftUI

private let probe = Logger(subsystem: "app.cadans", category: "probe")

/// The programme on the Training page: how far it is, or an invitation to start one.
struct GoalCard: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let progress: GoalProgress?

    var body: some View {
        let t = app.t
        Button { router.open(.programme) } label: {
            Slab(hue: .sky) {
                if let progress {
                    let name = t.name(programme: progress.programme)
                    Headline(name, .subhead)
                    Text(progress.reached ? t[.aimReached] : t.week(progress: progress)).look(.label)
                    Meter(value: progress.share, goal: 1, label: name)
                    if !progress.reached { Quiet(t.length(progress: progress)) }
                } else {
                    Headline(t[.aimTitle], .subhead)
                    Quiet(t[.aimBody])
                }
            }
            .multilineTextAlignment(.leading)
        }
        .pressable()
        .padding(.top, 20)
    }
}

/// The programme that runs, or the page on which somebody makes one.
struct ProgrammeScreen: View {
    private struct Running {
        let progress: GoalProgress?
    }

    @State private var known: Running?
    @State private var making = false

    var body: some View {
        // Not a Group: that passes the reading on to what is inside, and it stops when one page takes the place of the other.
        ZStack {
            if let known {
                if let progress = known.progress, !making { GoalPage(progress: progress) { making = true } } else { GoalMaker(old: known.progress, making: $making) }
            } else { Page(title: "") { EmptyView() } }
        }
        .reads($known) {
            let progress = $0.training.goals.progress()
            probe.notice("PROBE read, runs: \(progress != nil)")
            return Running(progress: progress)
        }
    }
}

private struct GoalPage: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let progress: GoalProgress
    let onChange: () -> Void
    @State private var stopping = false

    var body: some View {
        let t = app.t
        let programme = progress.programme
        Page(title: t.name(programme: programme)) {
            VStack(alignment: .leading, spacing: 6) {
                if let reached = progress.state.reachedOn {
                    Rolling(t.amount(aim: programme.aim, value: progress.state.best?.doubleValue ?? programme.target), .giant)
                    Text(t[.aimReached]).look(.name)
                    Quiet(t.with(key: .aimReachedOn, first: t.dateLong(day: reached)))
                } else {
                    Rolling(t.week(progress: progress), .large)
                    Meter(value: progress.share, goal: 1, label: t.week(progress: progress)).padding(.vertical, 6)
                    if let turn = progress.state.turn { Text(t.name(value: turn)).fixedSize(horizontal: false, vertical: true) }
                    Quiet(t.length(progress: progress))
                }
            }
            .padding(.bottom, 12)
            if progress.reached { Go(t[.aimNew], action: onChange) } else { next }
            if let move = programme.aim.move { Leads(.best(move), t[.bests], note: t.name(value: move), symbol: "trophy") } else { Leads(.lift(programme.exerciseId), t[.bests], note: programme.name, symbol: "trophy") }
            Weeks(programme: programme, weeks: progress.weeks, current: progress.reached ? 0 : Int(progress.next.week))
            VStack(alignment: .leading, spacing: 4) {
                if !progress.reached { Button(t[.aimChange], action: onChange).flush() }
                Button(t[.aimStop]) { stopping = true }.flush()
            }
            .padding(.top, 8)
        }
        .confirm("\(t[.aimStop])?", t[.aimStopBody], action: t[.aimStop], shown: $stopping) {
            router.back()
            app.core.training.goals.stop()
        }
    }

    private var next: some View {
        let t = app.t
        let programme = progress.programme
        return Block(title: t[.aimNext]) {
            Quiet(t.with(key: .aimExpected, first: t.level(aim: programme.aim, week: progress.weeks[Int(progress.next.week)]))).padding(.bottom, 4)
            Rows(Array(progress.next.work.enumerated()), id: \.offset) { index, exercise in Leads(.exercise(exercise.exerciseId), exercise.name, note: t.task(programme: programme, step: progress.next, index: Int32(index))) }
            let running = app.core.training.activeWorkout() != nil
            Go(t[running ? .resumeWorkout : .startWorkout]) {
                if !running, let routine = app.core.training.routine(id: programme.id) { _ = app.core.training.start(routine: routine, name: routine.name) }
                app.workoutOpen = true
            }
            .padding(.top, 10)
        }
    }
}

/// How it builds up: a line, and below it what every week asks. Three weeks at first, from the one that is now.
private struct Weeks: View {
    @Environment(AppModel.self) private var app
    let programme: Programme
    let weeks: [GoalWeek]
    let current: Int
    @State private var all = false

    var body: some View {
        let t = app.t
        let shown = all ? weeks : Array(weeks.dropFirst(current).prefix(3))
        Block(title: t[.aimWeeks]) {
            SeriesChart(
                title: t[.aimWeeks],
                points: programme.levels.enumerated().map { Point(x: Double($0.offset), label: $0.offset == 0 ? t[.today] : t.with(key: .aimWeekNumber, first: $0.offset), value: $0.element.doubleValue) },
                format: { t.amount(aim: programme.aim, value: $0) }
            )
            Rows(shown, id: \.number) { row($0) }
            if shown.count < weeks.count { Button(t[.aimAllWeeks]) { withAnimation(.settle) { all = true } }.flush() }
        }
    }

    private func row(_ week: GoalWeek) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 4) {
            Text("\(t.with(key: .aimWeekNumber, first: week.number)) · \(t.level(aim: programme.aim, week: week))\(week.done ? " · \(t[.plannedDone])" : "")").look(.name)
            ForEach(Array(week.steps.enumerated()), id: \.offset) { Quiet(t.work(programme: programme, step: $0.element).joined(separator: " + ")) }
        }
        .padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// What somebody wants to reach, what they can do now, and on which days. The programme for it stands below at once.
private struct GoalMaker: View {
    @Environment(AppModel.self) private var app
    let old: GoalProgress?
    @Binding var making: Bool
    @State private var aim = Aim.pushups
    @State private var exercise: Exercise?
    @State private var able = ""
    @State private var target = ""
    @State private var days: Set<KotlinInt> = []
    @State private var picking = false
    @State private var ready = false

    private var goals: GoalBook { app.core.training.goals }
    private var known: Double? { goals.now(aim: aim, exerciseId: exercise?.id)?.doubleValue }

    var body: some View {
        let t = app.t
        let heavy = aim == .weight
        let unit = heavy ? "kg" : aim.seconds ? "s" : nil
        let proposal = goals.propose(aim: aim, exercise: exercise, able: t.parse(text: able), target: t.parse(text: target), days: days)
        Page(title: t[.aimTitle]) {
            Quiet(t[.aimBody]).padding(.bottom, 8)
            Block(title: t[.aimWhich]) {
                Choices(items: Aim.entries, isOn: { $0 == aim }, name: { t.name(value: $0) }) { choose($0) }
                if heavy { Button { picking = true } label: { Entry(title: exercise?.name ?? t[.liftWhich], symbol: "magnifyingglass") }.pressable() }
            }
            if !heavy || exercise != nil {
                Block(title: t[.aimAbleTitle]) {
                    NumberField(label: t.able(aim: aim), text: $able, unit: unit, whole: !heavy)
                    if let known, t.parse(text: able)?.doubleValue == known { Quiet(t[.aimAbleKnown]) } else if aim == .pullups || aim == .pushups { Quiet(t[.aimAbleNone]) }
                }
                Block(title: t[.aimTarget]) {
                    let typed = t.parse(text: target)?.doubleValue
                    Choices(items: goals.targets(aim: aim, now: t.parse(text: able)).map(\.doubleValue), isOn: { $0 == typed }, name: { t.amount(aim: aim, value: $0) }) { target = t.number(value: $0, decimals: 1) }
                    NumberField(label: t[.aimTarget], text: $target, unit: unit, whole: !heavy).padding(.top, 4)
                    if let problem = t.problem(aim: aim, proposal: proposal) { Text(problem).fixedSize(horizontal: false, vertical: true) }
                    if let reach = proposal.reach?.doubleValue { Button(t.with(key: .aimTakeReach, first: t.amount(aim: aim, value: reach))) { target = t.number(value: reach, decimals: 1) }.soft() }
                }
            }
            Block(title: t[.aimDays]) {
                WeekChoice(isOn: { days.contains($0.boxed) }, full: goals.full(aim: aim, days: days)) { days = goals.toggle(aim: aim, days: days, weekday: Int32($0)) }
            }
            if let programme = proposal.programme { offer(goals.preview(programme: programme)) }
        }
        .toolbar { if making { ToolbarItem(placement: .cancellationAction) { Button(t[.cancel]) { making = false } } } }
        .navigationBarBackButtonHidden(making)
        .sheet(isPresented: $picking) {
            ExercisePicker(title: t[.liftWhich]) {
                exercise = $0
                fresh()
            }
        }
        .onAppear(perform: begin)
    }

    @ViewBuilder
    private func offer(_ plan: GoalProgress) -> some View {
        let t = app.t
        Panel {
            Headline(t.name(programme: plan.programme), .subhead)
            Text(t.length(progress: plan)).look(.label)
            ForEach(t.hints(programme: plan.programme), id: \.self) { Quiet($0) }
        }
        .padding(.top, 20)
        Weeks(programme: plan.programme, weeks: plan.weeks, current: 0)
        VStack(alignment: .leading, spacing: 10) {
            if let old { Quiet(t.with(key: .aimReplaces, first: t.name(programme: old.programme))) }
            Go(t[.aimStart]) {
                probe.notice("PROBE tapped")
                goals.start(proposal: plan.programme)
                probe.notice("PROBE started, runs: \(goals.progress() != nil)")
                Feel.done()
                making = false
            }
        }
        .padding(.vertical, 12)
    }

    private func begin() {
        guard !ready else { return }
        ready = true
        if let old {
            aim = old.programme.aim
            if aim == .weight { exercise = app.core.training.exercise(id: old.programme.exerciseId) }
            days = old.programme.weekdays
        } else { days = goals.days(aim: aim) }
        fresh()
        if let old, !old.reached { target = app.t.number(value: old.programme.target, decimals: 1) }
    }

    private func choose(_ new: Aim) {
        guard new != aim else { return }
        aim = new
        fresh()
    }

    private func fresh() {
        able = known.map { app.t.number(value: $0, decimals: 1) } ?? ""
        target = ""
        if !goals.fits(aim: aim, days: days) { days = goals.days(aim: aim) }
    }
}
