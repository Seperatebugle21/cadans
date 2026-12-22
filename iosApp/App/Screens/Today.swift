import CadansCore
import SwiftUI

private struct TodayData {
    let day: Day
    let cards: [HomeCard]
    let active: Workout?
    let next: Routine?
    let plan: PlanToday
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
    let steps: [DayValue]
    let activity: CadansCore.Activity?
    let weights: [DayValue]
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
        plan = core.training.planToday()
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
        steps = core.health.daily(metric: .steps, from: day.shifted(-6), to: day)
        activity = core.health.activities(from: day.shifted(-6), to: day).first
        weights = core.health.daily(metric: .weight, from: day.shifted(-90), to: day)
        weight = core.health.latest(metric: .weight)
        weightChange = core.health.weightChangePerWeek()?.doubleValue
        muscles = core.training.muscleVolume(until: day)
        coachOff = core.profiles.consents().granted.isEmpty
        social = core.social?.state.value as? SocialState
        challenge = core.social?.boards().first { $0.phase == .running && $0.challenge.joined }
        milestones = Array(core.milestones.all().prefix(3))
    }
}

/// A deck of cards that fills the screen. Each has the colour of the part of the app that it grows into.
struct TodayScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.evening) private var evening
    @Environment(\.ground) private var ground
    @Environment(\.rootArrival) private var arrival
    @State private var data: TodayData?
    /// The card under the clock, for each deck. The one at the side of a wide window is `true`.
    @State private var tops: [Bool: HomeCard] = [:]
    @State private var scrolled: [Bool: Bool] = [:]

    var body: some View {
        let t = app.t
        let under = (tops[true] ?? data?.cards.first)?.place.hue.ground(evening: evening) ?? ground
        GeometryReader { room in
            let inset = room.safeAreaInsets.top
            HStack(spacing: 0) {
                if let data {
                    if room.size.width >= 720 {
                        // On a wide window the first card stands at the side of the others.
                        deck(Array(data.cards.prefix(1)), data, inset, leads: true)
                        deck(Array(data.cards.dropFirst()), data, inset, leads: false)
                    } else { deck(data.cards, data, inset, leads: true) }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .ignoresSafeArea(edges: .top)
        }
        .environment(\.arrival, arrival)
        .background(ground.field.ignoresSafeArea())
        .navigationTitle(t[.tabToday])
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .principal) { Text(verbatim: "").accessibilityHidden(true) }
            if scrolled[true] != true {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button(t[.customizeHome], systemImage: "slider.horizontal.3") { router.open(.arrange) }
                    Button(t[.settings], systemImage: "gearshape.fill") { router.open(.settings) }
                }
            }
        }
        .tint(under.ink)
        .toolbarBackground(.clear, for: .navigationBar)
        .toolbarBackground(.visible, for: .navigationBar)
        .toolbarColorScheme(under.dark ? .dark : .light, for: .navigationBar)
        .reads($data, key: app.social?.hash ?? 0) { TodayData($0) }
    }

    private func deck(_ cards: [HomeCard], _ data: TodayData, _ inset: CGFloat, leads: Bool) -> some View {
        GeometryReader { room in
            ScrollView {
                VStack(spacing: 0) {
                    if cards.isEmpty { Text(date(data.day)).look(.name).padding(.top, inset + 8).padding(.horizontal, 24).frame(maxWidth: .infinity, alignment: .leading) }
                    ForEach(Array(cards.enumerated()), id: \.element) { index, card in
                        DeckCard(card: card, data: data, date: leads && index == 0 ? date(data.day) : nil, inset: index == 0 ? inset : 0, lead: leads && index == 0, twin: index > 0 && cards[index - 1].place == card.place, last: index == cards.count - 1)
                            .onGeometryChange(for: Bool.self) { proxy in
                                let frame = proxy.frame(in: .global)
                                return frame.minY <= 30 && frame.maxY > 30
                            } action: { if $0 { tops[leads] = card } }
                            .onGeometryChange(for: Bool.self) { $0.frame(in: .global).minY < -20 } action: { if index == 0 { scrolled[leads] = $0 } }
                    }
                }
                .frame(minHeight: room.size.height, alignment: .top)
            }
            .plainEdge()
            .overlay(alignment: .top) { strip(cards, leads: leads, inset) }
        }
    }

    /// Keeps the clock readable while text slides underneath it. It has the colour of the card that is there.
    @ViewBuilder
    private func strip(_ cards: [HomeCard], leads: Bool, _ inset: CGFloat) -> some View {
        if let index = cards.firstIndex(where: { $0 == tops[leads] }) {
            let ground = cards[index].place.hue.ground(evening: evening)
            let field = index > 0 && cards[index - 1].place == cards[index].place ? ground.panel : ground.field
            Rectangle().fill(field)
                .mask(LinearGradient(stops: [.init(color: .black, location: 0.75), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom))
                .frame(height: inset + 6)
                .opacity(scrolled[leads] == true ? 1 : 0)
                .animation(.easeOut(duration: 0.18), value: tops[leads])
                .animation(.easeOut(duration: 0.18), value: scrolled[leads])
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
    }

    private func date(_ day: Day) -> String { app.t.with(key: .dateWithWeekday, first: app.t.weekday(day: day).capitalizedFirst, second: app.t.date(day: day)) }
}

extension View {
    /// Without the blur that iOS lays over the top of a list. The cards have a colour of their own there.
    @ViewBuilder
    func plainEdge() -> some View { if #available(iOS 26.0, *) { scrollEdgeEffectHidden(true, for: .top) } else { self } }
}

extension String {
    var capitalizedFirst: String { prefix(1).uppercased() + dropFirst() }
}

/// One card: as wide as the screen, with round corners that lie over the card before it.
private struct DeckCard: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(AppParts.self) private var parts
    @Environment(\.evening) private var evening
    @Environment(\.barRoom) private var barRoom
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var spot = Spot()
    let card: HomeCard
    let data: TodayData
    let date: String?
    let inset: CGFloat
    let lead: Bool
    /// Two neighbours of the same colour still have to look like two cards.
    let twin: Bool
    let last: Bool

    var body: some View {
        let ground = card.place.hue.ground(evening: evening)
        let field = twin ? ground.panel : ground.field
        let first = inset > 0
        let shape = UnevenRoundedRectangle(topLeadingRadius: first ? 0 : 38, topTrailingRadius: first ? 0 : 38, style: .continuous)
        VStack(alignment: .leading, spacing: 0) {
            if let date {
                Text(date).look(.name).lineLimit(1).minimumScaleFactor(0.6).frame(height: 44).padding(.trailing, 110).padding(.bottom, 14)
                    .accessibilityAddTraits(.isHeader)
            }
            CardContents(card: card, data: data, lead: lead, open: card == .water ? nil : open, openWorkout: openWorkout)
        }
        .environment(\.ground, twin || card == .water ? ground.onCard : ground)
        .frame(maxWidth: pageWidth, alignment: .leading)
        .padding(.horizontal, 24)
        .padding(.top, date != nil ? max(inset - 44, 0) : first ? inset + 8 : 26)
        .padding(.bottom, last ? barRoom + 56 : 30)
        .frame(maxWidth: .infinity, minHeight: last ? 240 : 0, alignment: .topLeading)
        .background {
            shape.fill(field)
            if card == .water { Rising(share: Double(data.water) / Double(max(data.target.waterMl, 1)), color: ground.water).clipShape(shape) }
        }
        .background(alignment: .bottom) {
            // It goes on underneath the next one.
            (card == .water && data.water > 0 ? ground.water : field).frame(height: last ? 2000 : 61).offset(y: last ? 1999 : 60).accessibilityHidden(true)
        }
        .background(alignment: .top) { if first { field.frame(height: 1000).offset(y: -999).accessibilityHidden(true) } }
        .painted(card.place.hue)
        .contentShape(Rectangle())
        .onTapGesture { if card != .water { open() } }
        .visualEffect { [still] content, proxy in
            // The card that leaves stays a little behind, so that the next one slides over it.
            content.offset(y: still ? 0 : max(0, -proxy.frame(in: .global).minY) * 0.38)
        }
        .arrive(far: 420, fades: false)
        .remembers(spot)
    }

    private func open() {
        switch card {
        case .training: parts.show(.training, from: spot.frame, corner: 38, evening: evening, app)
        case .nutrition: parts.show(.food, from: spot.frame, corner: 38, evening: evening, app)
        case .recovery: grow(into: .recovery)
        case .sleep: grow(into: .sleep)
        case .checkin: grow(into: .checkIn(data.day))
        case .activity: grow(into: .activities)
        case .weight: grow(into: .metric(.weight))
        case .muscles: grow(into: .muscles)
        case .friends: grow(into: .friends)
        case .milestones: grow(into: .milestones)
        default: parts.show(.coach, from: spot.frame, corner: 38, evening: evening, app)
        }
    }

    private func grow(into route: Route) {
        parts.curtain.draw(from: spot.frame, corner: 38, route.hue.ground(evening: evening).field) { router.open(route) }
    }

    private func openWorkout() {
        parts.curtain.draw(from: spot.frame, corner: 38, Hue.training.ground(evening: evening).field) { app.workoutOpen = true }
    }
}

/// The name of the card, its one message in large type, and a picture next to it.
private struct Told<Picture: View, Message: View>: View {
    @Environment(\.dynamicTypeSize) private var size
    let name: String
    let open: (() -> Void)?
    @ViewBuilder let message: Message
    @ViewBuilder let picture: Picture

    var body: some View {
        HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 4) {
                CardName(name: name, open: open)
                message
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if Picture.self != EmptyView.self && !size.isAccessibilitySize { picture.frame(width: 116).accessibilityHidden(true) }
        }
    }
}

/// The whole card can be touched. A screen reader finds this button.
private struct CardName: View {
    let name: String
    let open: (() -> Void)?

    var body: some View {
        if let open {
            Button(action: open) { Text(name).look(.name).multilineTextAlignment(.leading) }.buttonStyle(.plain).accessibilityAddTraits(.isHeader)
        } else { Text(name).look(.name).accessibilityAddTraits(.isHeader) }
    }
}

private struct CardContents: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    @State private var adding = false
    let card: HomeCard
    let data: TodayData
    let lead: Bool
    let open: (() -> Void)?
    let openWorkout: () -> Void

    var body: some View {
        let t = app.t
        let name = t.name(value: card)
        switch card {
        case .training: training
        case .nutrition: nutrition(name)
        case .recovery:
            if let estimate = data.recovery {
                Told(name: name, open: open) {
                    Rolling("\(estimate.score)")
                    Text(t.name(value: estimate.band)).look(.name)
                } picture: {
                    Ring(share: Double(estimate.score) / 100, line: 18) { Image(systemName: "waveform.path.ecg").font(.system(size: 30, weight: .bold)) }
                }
            } else { Told(name: name, open: open) { Quiet(t[.recoveryNone]) } picture: { EmptyView() } }
        case .sleep:
            if let night = data.night {
                Told(name: name, open: open) {
                    Headline(t.duration(minutes: night.asleepMinutes), .headline)
                    Quiet(t.with(key: .goalValue, first: t.duration(minutes: data.sleepGoal)))
                } picture: { Moon(share: Double(night.asleepMinutes) / Double(max(data.sleepGoal, 1))) }
            } else { Told(name: name, open: open) { Quiet(t[.sleepEmpty]) } picture: { EmptyView() } }
        case .checkin:
            Told(name: name, open: open) { Headline(t[data.checkIn == nil ? .howAreYou : .checkInDone], .subhead) } picture: { Face(mood: Int(data.checkIn?.mood ?? 3)) }
        case .activity: activity(name)
        case .water: Told(name: name, open: nil) { WaterBlock(day: data.day, water: data.water, goal: Int(data.target.waterMl)) } picture: { EmptyView() }
        case .weight: weight(name)
        case .muscles:
            Told(name: name, open: open) {
                if data.muscles.allSatisfy({ $0.sets == 0 }) { Quiet(t[.nothingLoggedYet]) } else {
                    ForEach(data.muscles.filter { $0.verdict == .low }.sorted { $0.sets < $1.sets }.prefix(3), id: \.muscle) { volume in
                        Line(label: t.name(value: volume.muscle), value: t.with(key: .setCount, first: t.number(value: volume.sets, decimals: 1)), note: t.name(value: volume.verdict))
                    }
                }
            } picture: { EmptyView() }
        case .friends: friends(name)
        case .milestones:
            Told(name: name, open: open) { ForEach(data.milestones, id: \.milestone.id) { MilestoneBlock(progress: $0) } } picture: { EmptyView() }
        default:
            Told(name: name, open: open) {
                Headline(data.insight.map { t.title(insight: $0) } ?? t[.coachQuietTitle], .subhead)
                Quiet(data.insight.map { t.body(insight: $0) } ?? t[data.coachOff ? .coachOffBody : .coachQuietBody]).padding(.top, 2)
            } picture: { EmptyView() }
        }
    }

    @ViewBuilder
    private var training: some View {
        let t = app.t
        let names = data.active?.exercises.map(\.name) ?? data.next?.exercises.map(\.name) ?? []
        // On a day without an open training the card says so, and what comes after it.
        let calm = data.active == nil ? data.plan.calm : nil
        CardName(name: data.planned > 0 ? t.with(key: .workoutsThisWeek, first: data.done, second: data.planned) : t.name(value: HomeCard.training), open: open)
        Headline(data.active?.name ?? calm.map { t[$0] } ?? data.next?.name ?? t[.noRoutinesTitle], lead ? .lead : .headline).padding(.vertical, 6)
        if calm == nil { Quiet(names.isEmpty ? t[.noRoutinesBody] : names.prefix(4).joined(separator: ", ")) } else if let next = data.plan.next { Quiet(t.next(planned: next)) }
        WeekRhythm(days: data.rhythm, today: data.day, height: lead ? 132 : 76).padding(.vertical, 24)
        if data.active != nil { Go(t[.resumeWorkout], action: openWorkout) } else if calm != nil {
            PlanChoice(plan: data.plan)
        } else if let next = data.next {
            Go(t[.startWorkout]) {
                _ = app.core.training.start(routine: next, name: next.name)
                openWorkout()
            }
            PlanChoice(plan: data.plan).padding(.top, 10)
        } else { Go(t[.makePlan]) { router.open(.plan) } }
    }

    @ViewBuilder
    private func nutrition(_ name: String) -> some View {
        let t = app.t
        let left = t.energyLeft(data.food, data.target)
        Told(name: name, open: open) {
            Rolling(left.number)
            Quiet(left.words)
        } picture: { FoodPlate(share: data.target.energyKcal.map { data.food.amount(.energy) / max($0.doubleValue, 1) } ?? 0) }
        Button(t[.addFood]) { adding = true }.filled().padding(.top, 18)
            .sheet(isPresented: $adding) { AddFood(day: data.day, meal: app.core.nutrition.mealNow()) }
    }

    @ViewBuilder
    private func activity(_ name: String) -> some View {
        let t = app.t
        let steps = data.steps.last { $0.day == data.day }?.value
        Told(name: name, open: open) {
            if let steps {
                Rolling(t.number(value: steps, decimals: 0), .medium)
                Quiet(t.within(noun: t.name(value: Metric.steps)))
            } else if data.activity == nil { Quiet(t[.activitiesEmpty]) }
        } picture: { Bars(values: data.steps.map(\.value)) }
        if let activity = data.activity { Line(label: t.name(value: activity.type), value: t.duration(minutes: activity.minutes), note: t.relative(day: activity.day)) }
    }

    @ViewBuilder
    private func weight(_ name: String) -> some View {
        let t = app.t
        Told(name: name, open: open) {
            if let weight = data.weight {
                let change = data.weightChange.map { t.with(key: .perWeek, first: "\($0 > 0 ? "+" : "")\(t.number(value: $0, decimals: 1)) kg") }
                Rolling(t.kg(value: weight.value))
                Quiet([t.relative(day: weight.day), change].compactMap { $0 }.joined(separator: " · "))
            } else { Quiet(t[.nothingLoggedYet]) }
        } picture: { EmptyView() }
        if data.weights.count > 2 { Spark(values: data.weights.map(\.value), color: ground.pop).frame(height: 84).padding(.top, 16) }
    }

    @ViewBuilder
    private func friends(_ name: String) -> some View {
        let t = app.t
        let best = data.challenge?.standings.first { !$0.me }
        Told(name: name, open: open) {
            if let board = data.challenge {
                Headline(t.title(challenge: board.challenge), .subhead)
                Quiet(t.progress(board: board))
            } else if let moment = data.social?.moments.first(where: { $0.person != data.social?.me?.id }) {
                Headline(moment.name, .subhead)
                Quiet(t.text(moment: moment))
            } else { Quiet(t[.momentsNone]) }
        } picture: { Together(mine: share(data.challenge?.mine), theirs: share(best)) }
        if let asking = data.social?.asking, !asking.isEmpty { Line(label: t[.friendAsks], value: "\(asking.count)") }
        if let invitation = data.social?.invitations.first { Quiet(t.with(key: .challengeInvite, first: invitation.by ?? t[.somebodyElse])).padding(.top, 8) }
    }

    /// How far somebody is: towards the goal of this period, or next to who has the most.
    private func share(_ standing: Standing?) -> Double {
        guard let board = data.challenge, let standing else { return 0.5 }
        guard let target = board.challenge.target?.doubleValue else {
            return Double(standing.total) / Double(max(board.standings.map(\.total).max() ?? 1, 1))
        }
        let period = Int(truncating: board.period ?? -1)
        return standing.periods.indices.contains(period) ? Double(standing.periods[period].total) / max(target, 1) : 0
    }
}

extension Texts {
    /// The number that matters now, and what it says: what is left, what was too much, or without a goal what was eaten.
    func energyLeft(_ food: DayNutrition, _ target: NutritionTarget) -> (number: String, words: String) {
        let energy = food.amount(.energy)
        guard let goal = target.energyKcal?.doubleValue else { return (number(value: energy, decimals: 0), self[.kcalEaten]) }
        return energy <= goal ? (number(value: goal - energy, decimals: 0), self[.kcalLeft]) : (number(value: energy - goal, decimals: 0), self[.kcalOver])
    }
}

struct WaterBlock: View {
    @Environment(AppModel.self) private var app
    let day: Day
    let water: Int
    let goal: Int

    var body: some View {
        let t = app.t
        let drunk = t.number(value: Double(water) / 1000, decimals: 2)
        let words = "\(t.with(key: .ofTarget, first: t.number(value: Double(goal) / 1000, decimals: 2))) l"
        VStack(alignment: .leading, spacing: 6) {
            VStack(alignment: .leading, spacing: 6) {
                Rolling(drunk)
                Text(words).look(.name)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(drunk) \(words)")
            Flow {
                ForEach([250, 500], id: \.self) { amount in
                    Button(t.with(key: .addWater, first: amount)) {
                        app.core.nutrition.addWater(millilitres: Int32(amount), day: day)
                        Feel.tap()
                    }
                    .filled()
                }
                if water > 0 { Button(t[.undo]) { app.core.nutrition.undoWater(day: day) }.soft() }
            }
            .padding(.top, 14)
        }
    }
}

/// Buttons instead of dragging, so it works the same with a screen reader.
struct ArrangeScreen: View {
    @Environment(AppModel.self) private var app
    @State private var layout: HomeLayout?

    var body: some View {
        let t = app.t
        Page(title: t[.customizeHome]) {
            Quiet(t[.customizeHomeBody]).padding(.bottom, 12)
            if let layout {
                VStack(spacing: 8) {
                    ForEach(Array(layout.order.enumerated()), id: \.element) { index, card in row(layout, card, index) }
                }
                .animation(.settle, value: layout.order)
            }
            Button(t[.letAppDecide]) { app.core.profiles.resetHomeLayout() }.flush().padding(.top, 12)
        }
        .reads($layout) { $0.homeArrangement() }
    }

    private func row(_ layout: HomeLayout, _ card: HomeCard, _ index: Int) -> some View {
        ArrangeRow(
            card: card, shown: !layout.hidden.contains(card), first: index == 0, last: index == layout.order.count - 1,
            onMove: { by in
                var order = layout.order
                order.insert(order.remove(at: index), at: index + by)
                app.core.profiles.saveHomeLayout(order: order, hidden: layout.hidden)
            },
            onShow: { shown in
                var hidden = layout.hidden
                if shown { hidden.remove(card) } else { hidden.insert(card) }
                app.core.profiles.saveHomeLayout(order: layout.order, hidden: hidden)
            }
        )
    }
}

private struct ArrangeRow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.evening) private var evening
    let card: HomeCard
    let shown: Bool
    let first: Bool
    let last: Bool
    let onMove: (Int) -> Void
    let onShow: (Bool) -> Void

    var body: some View {
        let t = app.t
        let name = t.name(value: card)
        let home = Hue.home.ground(evening: evening)
        let ground = card.place.hue.ground(evening: evening)
        let shape = RoundedRectangle(cornerRadius: 30, style: .continuous)
        HStack(spacing: 6) {
            Text(name).look(.name).foregroundStyle(shown ? ground.ink : home.quiet).minimumScaleFactor(0.6).frame(maxWidth: .infinity, alignment: .leading)
            IconButton(symbol: "chevron.up", label: "\(t[.moveUp]): \(name)") { move(-1) }.disabled(first)
            IconButton(symbol: "chevron.down", label: "\(t[.moveDown]): \(name)") { move(1) }.disabled(last)
            Toggle("\(t[.showCard]): \(name)", isOn: Binding { shown } set: { onShow($0) }).labelsHidden().padding(.leading, 6)
        }
        .padding(.leading, 20).padding(.trailing, 14).padding(.vertical, 10)
        .background(ground.field.opacity(shown ? 1 : 0.25), in: shape)
        .overlay { if card.place == .home { shape.strokeBorder(ground.rule, lineWidth: 2) } }
        .painted(shown ? card.place.hue : .home)
        .animation(.settle, value: shown)
    }

    private func move(_ by: Int) {
        Feel.tick()
        onMove(by)
    }
}
