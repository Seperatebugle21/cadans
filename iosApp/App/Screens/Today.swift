import CadansCore
import SwiftUI

private struct TodayData {
    let day: Day
    let cards: [HomeCard]
    let active: Workout?
    let next: Routine?
    let rhythm: [DayValue]
    let planned: Int
    let done: Int
    let food: DayNutrition
    let target: NutritionTarget
    let water: Int
    let recovery: RecoveryEstimate?
    let night: SleepNight?
    let sleepGoal: Int32
    let checkIn: CheckIn?
    let steps: Double?
    let activity: CadansCore.Activity?
    let weight: CadansCore.Measurement?
    let weightChange: Double?
    let muscles: [MuscleVolume]
    let insight: Insight?
    let coachOff: Bool
    let social: SocialState?
    let challenge: ChallengeBoard?
    let milestones: [MilestoneProgress]

    init(_ core: AppCore) {
        let day = core.today
        self.day = day
        active = core.training.activeWorkout()
        insight = core.profiles.allows(permission: .proactive) ? core.coach.insights().first : nil
        cards = core.homeCards(workoutActive: active != nil, coachHasNews: insight != nil)
        next = core.training.nextRoutine()
        rhythm = core.weekRhythm()
        planned = Int(core.profiles.profile()?.trainingDaysPerWeek ?? 0)
        done = core.training.trainedDays(from: Days.shared.startOfWeek(day: day), to: day).count
        food = core.nutrition.summary(day: day)
        target = core.profiles.target()
        water = Int(core.nutrition.water(day: day))
        recovery = core.health.recovery(day: day)
        night = core.health.night(day: day)
        sleepGoal = core.health.sleepGoalMinutes()
        checkIn = core.health.checkIn(day: day)
        steps = core.health.daily(metric: .steps, from: day, to: day).first?.value
        activity = core.health.activities(from: day.shifted(-6), to: day).first
        weight = core.health.latest(metric: .weight)
        weightChange = core.health.weightChangePerWeek()?.doubleValue
        muscles = core.training.muscleVolume(until: day)
        coachOff = core.profiles.consents().granted.isEmpty
        social = core.social?.state.value as? SocialState
        challenge = core.social?.boards().first { $0.phase == .running && $0.challenge.joined }
        milestones = Array(core.milestones.all().prefix(3))
    }
}

struct TodayScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.dynamicTypeSize) private var size
    @State private var data: TodayData?

    var body: some View {
        let t = app.t
        let today = app.core.today
        GeometryReader { room in
            ScrollView {
                if let data, let first = data.cards.first {
                    VStack(alignment: .leading, spacing: 8) {
                        Card(card: first, data: data, hero: true)
                            .padding(.horizontal, 20).padding(.top, 6).padding(.bottom, 16)
                            .foregroundStyle(Palette.onHero)
                            .background(Palette.hero, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
                        rest(Array(data.cards.dropFirst()), data, columns: room.size.width >= 720 ? 2 : 1)
                    }
                    .padding(.horizontal, 16).padding(.bottom, 32)
                    .frame(maxWidth: 1120)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .background(Palette.paper.ignoresSafeArea())
        .navigationTitle(t.with(key: .dateWithWeekday, first: (size.isAccessibilitySize ? t.weekdayShort(day: today) : t.weekday(day: today)).capitalizedFirst, second: t.date(day: today)))
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button(t[.customizeHome], systemImage: "slider.horizontal.3") { router.open(.arrange) }
                Button(t[.settings], systemImage: "gearshape") { router.open(.settings) }
            }
        }
        .reads($data, key: app.social?.hash ?? 0) { TodayData($0) }
    }

    /// Two columns take turns, so the order from left to right stays the order of importance.
    @ViewBuilder
    private func rest(_ cards: [HomeCard], _ data: TodayData, columns: Int) -> some View {
        HStack(alignment: .top, spacing: 32) {
            ForEach(0..<columns, id: \.self) { column in
                let mine = cards.enumerated().filter { $0.offset % columns == column }.map(\.element)
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(mine, id: \.self) { card in
                        if card != mine.first { Divider().overlay(Palette.rule) }
                        Card(card: card, data: data, hero: false).padding(.top, 8).padding(.bottom, 14)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }
}

extension String {
    var capitalizedFirst: String { prefix(1).uppercased() + dropFirst() }
}

private struct Card: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let card: HomeCard
    let data: TodayData
    let hero: Bool

    private var look: (symbol: String, tint: Color) {
        switch card {
        case .training: ("dumbbell.fill", Palette.train)
        case .nutrition: ("fork.knife", Palette.fuel)
        case .recovery: ("waveform.path.ecg", Palette.recover)
        case .sleep: ("moon.zzz.fill", Palette.recover)
        case .checkin: ("face.smiling", Palette.recover)
        case .activity: ("figure.walk", Palette.move)
        case .water: ("drop.fill", Palette.recover)
        case .weight: ("scalemass.fill", Palette.move)
        case .muscles: ("figure.strengthtraining.traditional", Palette.train)
        case .friends: ("person.2.fill", Palette.move)
        case .milestones: ("flag.fill", Palette.move)
        default: ("lightbulb.fill", Palette.accent)
        }
    }

    private func open() {
        switch card {
        case .training: app.tab = .training
        case .nutrition: app.tab = .food
        case .recovery: router.open(.recovery)
        case .sleep: router.open(.sleep)
        case .checkin: router.open(.checkIn(data.day))
        case .activity: router.open(.activities)
        case .weight: router.open(.metric(.weight))
        case .muscles: router.open(.muscles)
        case .friends: router.open(.friends)
        case .milestones: router.open(.milestones)
        default: router.open(.coach)
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if card == .water { heading(leads: false) } else {
                Button(action: open) { heading(leads: true) }.buttonStyle(.plain)
            }
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func heading(leads: Bool) -> some View {
        HStack(spacing: 10) {
            Image(systemName: look.symbol).foregroundStyle(hero ? Palette.onHero : look.tint).accessibilityHidden(true)
            Text(app.t.name(value: card)).foregroundStyle(hero ? Palette.onHero : Palette.ink)
            Spacer(minLength: 0)
            if leads { Image(systemName: "chevron.forward").font(.footnote.bold()).foregroundStyle(hero ? Palette.onHero.opacity(0.7) : Palette.quiet).accessibilityHidden(true) }
        }
        .font(.headline)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }

    private func quiet(_ text: String) -> some View {
        Text(text).font(.subheadline).foregroundStyle(hero ? Palette.onHero : Palette.quiet).fixedSize(horizontal: false, vertical: true)
    }

    private func big(_ value: String, _ note: String) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(value).font(.figureMedium)
            quiet(note)
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder
    private var content: some View {
        let t = app.t
        switch card {
        case .training: training
        case .nutrition: nutrition
        case .recovery:
            if let estimate = data.recovery {
                Text(t.name(value: estimate.band)).font(.title2.weight(.semibold))
                quiet("\(estimate.score) \(t.outOfHundred(value: estimate.confidence))")
            } else { quiet(t[.recoveryNone]) }
        case .sleep:
            if let night = data.night {
                big(t.duration(minutes: night.asleepMinutes), t.with(key: .goalValue, first: t.duration(minutes: data.sleepGoal)))
            } else { quiet(t[.sleepEmpty]) }
        case .checkin:
            if data.checkIn != nil { quiet(t[.checkInDone]) } else {
                Text(t[.howAreYou])
                Button(t.name(value: HomeCard.checkin)) { router.open(.checkIn(data.day)) }.buttonStyle(.bordered).padding(.top, 4)
            }
        case .activity:
            if let steps = data.steps { big(t.number(value: steps, decimals: 0), t.within(noun: t.name(value: Metric.steps))) }
            if let activity = data.activity {
                Line(label: t.name(value: activity.type), value: t.duration(minutes: activity.minutes), note: t.relative(day: activity.day))
            }
            if data.steps == nil && data.activity == nil { quiet(t[.activitiesEmpty]) }
        case .water: WaterBlock(day: data.day, water: data.water, goal: Int(data.target.waterMl))
        case .weight:
            if let weight = data.weight {
                big(t.kg(value: weight.value), t.relative(day: weight.day))
                if let change = data.weightChange { quiet(t.with(key: .perWeek, first: "\(change > 0 ? "+" : "")\(t.number(value: change, decimals: 1)) kg")) }
            } else { quiet(t[.nothingLoggedYet]) }
        case .muscles:
            if data.muscles.allSatisfy({ $0.sets == 0 }) { quiet(t[.nothingLoggedYet]) } else {
                ForEach(data.muscles.filter { $0.verdict == .low }.sorted { $0.sets < $1.sets }.prefix(3), id: \.muscle) { volume in
                    Line(label: t.name(value: volume.muscle), value: t.with(key: .setCount, first: t.number(value: volume.sets, decimals: 1)), note: t.name(value: volume.verdict))
                }
            }
        case .friends: friends
        case .milestones: ForEach(data.milestones, id: \.milestone.id) { MilestoneBlock(progress: $0, color: hero ? Palette.onHero : Palette.move, quiet: hero ? Palette.onHero : Palette.quiet) }
        default:
            if let insight = data.insight {
                Text(t.title(insight: insight)).font(.headline)
                quiet(t.body(insight: insight))
            } else { quiet(t[data.coachOff ? .coachOffBody : .coachQuietTitle]) }
        }
    }

    @ViewBuilder
    private var friends: some View {
        let t = app.t
        if let asking = data.social?.asking, !asking.isEmpty { Line(label: t[.friendAsks], value: "\(asking.count)") }
        if let invitation = data.social?.invitations.first { quiet(t.with(key: .challengeInvite, first: invitation.by ?? t[.somebodyElse])) }
        if let board = data.challenge {
            Text(t.title(challenge: board.challenge)).font(.headline)
            if board.challenge.target == nil { quiet(t.period(board: board)) } else {
                quiet(board.progressText(t))
                Meter(value: board.progress?.doubleValue ?? 0, goal: 1, color: hero ? Palette.onHero : Palette.move, label: board.progressText(t))
            }
        }
        if let moment = data.social?.moments.first(where: { $0.person != data.social?.me?.id }) {
            Line(label: moment.name, value: "", note: t.text(moment: moment))
        } else if data.challenge == nil { quiet(t[.momentsNone]) }
    }

    @ViewBuilder
    private var training: some View {
        let t = app.t
        let names = data.active?.exercises.map(\.name) ?? data.next?.exercises.map(\.name) ?? []
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 4) {
                Text(data.active?.name ?? data.next?.name ?? t[.noRoutinesTitle]).font(.title2.weight(.semibold))
                quiet(names.isEmpty ? t[.noRoutinesBody] : names.prefix(4).joined(separator: ", "))
            }
            if data.active != nil {
                Button(t[.resumeWorkout]) { app.workoutOpen = true }.buttonStyle(.borderedProminent).tint(Palette.live).foregroundStyle(Palette.onLive)
            } else if let next = data.next {
                Button(t[.startWorkout]) {
                    _ = app.core.training.start(routine: next, name: next.name)
                    app.workoutOpen = true
                }
                .filled()
            } else {
                Button(t[.makePlan]) { router.open(.plan) }.filled()
            }
            WeekRhythm(days: data.rhythm, today: data.day, onHero: hero)
            if data.planned > 0 { quiet(t.with(key: .workoutsThisWeek, first: data.done, second: data.planned)) }
        }
        .controlSize(.large)
    }

    @State private var adding = false

    @ViewBuilder
    private var nutrition: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 12) {
            EnergyLine(food: data.food, target: data.target)
            if let goal = data.target.proteinG?.doubleValue {
                let protein = data.food.amount(.protein)
                let text = "\(t.number(value: protein, decimals: 0)) / \(t.number(value: goal, decimals: 0)) g"
                HStack {
                    Text(t.name(value: Nutrient.protein))
                    Spacer()
                    Text(text).monospacedDigit()
                }
                Meter(value: protein, goal: goal, color: Palette.fuel, label: "\(t.name(value: Nutrient.protein)) \(text)")
            }
            Button(t[.addFood]) { adding = true }.buttonStyle(.bordered)
        }
        .sheet(isPresented: $adding) { AddFood(day: data.day, meal: app.core.nutrition.mealNow()) }
    }
}

/// Energy so far, with what is left when there is a target.
struct EnergyLine: View {
    @Environment(AppModel.self) private var app
    let food: DayNutrition
    let target: NutritionTarget

    var body: some View {
        let t = app.t
        let energy = food.amount(.energy)
        let goal = target.energyKcal?.doubleValue
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .firstTextBaseline, spacing: 8) {
                Text(t.number(value: energy, decimals: 0)).font(.figureLarge)
                Quiet(goal.map { "\(t.with(key: .ofTarget, first: t.number(value: $0, decimals: 0))) kcal" } ?? "kcal")
            }
            .accessibilityElement(children: .combine)
            if let goal {
                Meter(value: energy, goal: goal, color: Palette.fuel, label: "\(t.number(value: energy, decimals: 0)) \(t.with(key: .ofTarget, first: t.kcal(value: goal)))")
                Quiet(energy <= goal ? t.with(key: .remaining, first: t.kcal(value: goal - energy)) : t.with(key: .overBy, first: t.kcal(value: energy - goal)))
            }
        }
    }
}

struct WaterBlock: View {
    @Environment(AppModel.self) private var app
    let day: Day
    let water: Int
    let goal: Int

    var body: some View {
        let t = app.t
        let text = "\(t.number(value: Double(water) / 1000, decimals: 2)) / \(t.number(value: Double(goal) / 1000, decimals: 2)) l"
        VStack(alignment: .leading, spacing: 10) {
            Text(text).font(.figureSmall)
            Meter(value: Double(water), goal: Double(goal), color: Palette.recover, label: text)
            Flow {
                ForEach([250, 500], id: \.self) { amount in
                    Button(t.with(key: .addWater, first: amount)) {
                        app.core.nutrition.addWater(millilitres: Int32(amount), day: day)
                        UIImpactFeedbackGenerator(style: .light).impactOccurred()
                    }
                    .buttonStyle(.bordered)
                }
                if water > 0 { Button(t[.undo]) { app.core.nutrition.undoWater(day: day) }.buttonStyle(.borderless).padding(8) }
            }
        }
    }
}

/// Buttons as well as dragging, so it works the same with a screen reader.
struct ArrangeScreen: View {
    @Environment(AppModel.self) private var app
    @State private var layout: HomeLayout?

    var body: some View {
        let t = app.t
        List {
            Section {
                if let layout {
                    ForEach(layout.order, id: \.self) { card in
                        let index = layout.order.firstIndex(of: card) ?? 0
                        Toggle(t.name(value: card), isOn: Binding { !layout.hidden.contains(card) } set: { shown in
                            var hidden = layout.hidden
                            if shown { hidden.remove(card) } else { hidden.insert(card) }
                            app.core.profiles.saveHomeLayout(order: layout.order, hidden: hidden)
                        })
                        .accessibilityAction(named: t[.moveUp]) { move(layout, from: index, to: index - 1) }
                        .accessibilityAction(named: t[.moveDown]) { move(layout, from: index, to: index + 1) }
                    }
                    .onMove { from, to in
                        var order = layout.order
                        order.move(fromOffsets: from, toOffset: to)
                        app.core.profiles.saveHomeLayout(order: order, hidden: layout.hidden)
                    }
                }
            } header: { Text(t[.customizeHomeBody]).textCase(nil) }
            Button(t[.letAppDecide]) { app.core.profiles.resetHomeLayout() }
        }
        .environment(\.editMode, .constant(.active))
        .navigationTitle(t[.customizeHome])
        .navigationBarTitleDisplayMode(.inline)
        .reads($layout) { $0.homeArrangement() }
    }

    private func move(_ layout: HomeLayout, from: Int, to: Int) {
        guard layout.order.indices.contains(to) else { return }
        var order = layout.order
        order.swapAt(from, to)
        app.core.profiles.saveHomeLayout(order: order, hidden: layout.hidden)
    }
}
