import CadansCore
import SwiftUI

extension ChallengeBoard {
    /// This week's own total, or the total of the group, next to the goal.
    func progressText(_ t: Texts) -> String {
        guard let target = challenge.target else { return "" }
        let own = period.flatMap { mine?.periods[$0.intValue].total } ?? 0
        return t.with(key: .challengeProgress, first: t.number(value: Double(challenge.mode == .each ? own : challenge.total), decimals: 0), second: t.amount(measure: challenge.measure, value: target.int32Value))
    }
}

struct ChallengeScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: String
    @State private var requests = Requests()
    @State private var leaving = false
    @State private var person: KnownPerson?

    var body: some View {
        let t = app.t
        Board(title: t[.challenges]) {
            Problem(requests: requests)
            // Reading the state makes the screen follow it.
            if app.social != nil, let book = app.core.social, let board = book.challenge(id: id) { content(book, board) }
        }
        .task { if let book = app.core.social { await requests.wait { try await book.refresh() } } }
        .sheet(item: $person) { PersonSheet(person: $0, requests: requests) }
        .confirm(t[.challengeLeave], t[.challengeLeaveBody], action: t[.challengeLeave], shown: $leaving) {
            guard let book = app.core.social else { return }
            requests.run {
                try await book.respond(challenge: id, joins: false, team: nil)
                router.back()
            }
        }
    }

    @ViewBuilder
    private func content(_ book: SocialBook, _ board: ChallengeBoard) -> some View {
        let t = app.t
        let challenge = board.challenge
        Section {
            VStack(alignment: .leading, spacing: 6) {
                Headline(t.title(challenge: challenge), .subhead)
                Quiet(t.period(board: board))
                if challenge.target != nil, board.phase == .running || (board.phase == .done && challenge.mode == .together) {
                    Text(board.progressText(t)).look(.small).padding(.top, 6)
                    Meter(value: board.progress?.doubleValue ?? 0, goal: 1, label: board.progressText(t))
                }
            }
            .padding(.vertical, 6)
        }
        Part(t.name(value: challenge.mode)) {
            ForEach(Array(board.standings.enumerated()), id: \.offset) { _, standing in row(board, standing) }
            if board.phase != .done {
                ForEach(Array(challenge.people.filter { !$0.joined }.enumerated()), id: \.offset) { _, waiting in Line(label: waiting.name ?? t[.somebodyElse], value: "", note: t[.friendWaiting]) }
            }
        }
        if challenge.mode == .each, let period = board.period?.intValue, let now = board.mine?.periods[period], now.state == .running {
            Part(t[.challengeBreaks]) {
                Button(t[.breakTake]) { requests.run { try await book.takeBreak(challenge: id, from: now.from, to: now.to, reason: .rest, note: "") } }.disabled(requests.busy)
            }
        }
        Part(t[.challengeMeasure]) {
            Quiet(t.rule(measure: challenge.measure))
            Quiet(t[.challengeSees])
        }
        Section { Button(t[.challengeLeave], role: .destructive) { leaving = true }.disabled(requests.busy) }
    }

    @ViewBuilder
    private func row(_ board: ChallengeBoard, _ standing: Standing) -> some View {
        let t = app.t
        let notes = [
            board.challenge.mode == .most ? t.with(key: .challengeRank, first: Int(standing.rank)) : nil,
            board.challenge.mode == .each && standing.streak > 1 ? t.with(key: .challengeStreak, first: Int(standing.streak)) : nil,
            standing.byHand ? t[.challengeByHand] : nil,
        ].compactMap { $0 }
        let content = VStack(alignment: .leading, spacing: 0) {
            Line(label: standing.me ? t[.you] : standing.person.name ?? t[.somebodyElse], value: t.amount(measure: board.challenge.measure, value: standing.total), note: notes.isEmpty ? nil : notes.joined(separator: " · "))
            if board.challenge.mode == .each { Weeks(weeks: standing.periods).padding(.bottom, 8) }
        }
        if let id = standing.person.id, !standing.me {
            let friend = app.social?.friends.first { $0.id == id }
            Button { person = KnownPerson(id: id, name: standing.person.name ?? "", friend: friend) } label: { content }
        } else { content }
    }
}

/// One mark for each week. The shape tells the state too, not only the colour.
private struct Weeks: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let weeks: [ChallengePeriod]

    var body: some View {
        let t = app.t
        HStack(spacing: 8) {
            ForEach(weeks, id: \.index) { week in
                let look = look(week.state)
                Image(systemName: look.symbol).font(.system(size: 18, weight: .bold)).foregroundStyle(look.tint)
            }
        }
        .accessibilityElement()
        .accessibilityLabel(weeks.filter { $0.state != .coming }.map { "\(t.date(day: $0.from)): \(t.name(value: $0.state))" }.joined(separator: ", "))
    }

    private func look(_ state: PeriodState) -> (symbol: String, tint: Color) {
        switch state {
        case .reached: ("checkmark.circle.fill", ground.mark)
        case .running: ("circle", ground.mark)
        case .excused, .rest: ("equal.circle", ground.quiet)
        case .missed: ("minus.circle", ground.quiet)
        default: ("circle.dotted", ground.quiet)
        }
    }
}

struct NewChallengeScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var requests = Requests()
    @State private var draft: ChallengeDraft?

    var body: some View {
        Board(title: app.t[.challengeNew]) { if let draft, let book = app.core.social, let state = app.social, let me = state.me { content(book, state, me, draft) } }
            .onAppear { if draft == nil { draft = app.core.social?.draft() } }
    }

    @ViewBuilder
    private func content(_ book: SocialBook, _ state: SocialState, _ me: SocialMe, _ draft: ChallengeDraft) -> some View {
        let t = app.t
        let today = app.core.today
        let monday = Days.shared.startOfWeek(day: today).shifted(7)
        let goals = draft.goals(minor: me.minor)
        Part(t[.challengeWho]) {
            ForEach(state.accepted, id: \.id) { friend in
                Toggle(friend.name, isOn: Binding { draft.people.contains(friend.id) } set: { on in change(draft.with(people: on ? draft.people.union([friend.id]) : draft.people.subtracting([friend.id])), fresh: draft.mode == .together) })
            }
        }
        Section {
            Picker(t[.challengeMeasure], selection: Binding { draft.measure } set: { change(draft.with(measure: $0), fresh: true) }) {
                ForEach(Measure.entries.filter { !$0.entered }, id: \.ordinal) { Text(t.name(value: $0)).tag($0) }
            }
            Picker(t[.challengeMode], selection: Binding { draft.mode } set: { change(draft.with(mode: $0), fresh: true) }) {
                ForEach(ChallengeMode.entries.filter { $0 != .most || !me.minor }, id: \.ordinal) { Text(t.name(value: $0)).tag($0) }
            }
            if draft.mode != .most {
                Stepper(value: Binding { Int(draft.target) } set: { change(draft.with(target: $0), fresh: false) }, in: Int(goals.least)...Int(goals.most), step: Int(goals.step)) {
                    LabeledContent(t[draft.mode == .each ? .challengeGoal : .challengeGoalTogether], value: t.number(value: Double(draft.target), decimals: 0))
                }
            }
        } footer: { Quiet(t.rule(measure: draft.measure)) }
        Section {
            Picker(t[.startTime], selection: Binding { draft.starts } set: { change(draft.with(starts: $0), fresh: false) }) {
                Text(t[.today]).tag(today)
                Text("\(t.weekdayShort(day: monday)) \(t.date(day: monday))").tag(monday)
            }
            Stepper(value: Binding { Int(draft.periods) } set: { change(draft.with(periods: $0), fresh: draft.mode == .together) }, in: 1...Int(draft.period.most)) {
                LabeledContent(t[.challengeLength], value: t.length(period: draft.period, count: draft.periods))
            }
        }
        Section {
            Problem(requests: requests)
            Button(t[.challengeSend]) {
                requests.run {
                    _ = try await book.create(draft: draft)
                    router.back()
                }
            }
            .disabled(requests.busy || draft.people.isEmpty)
        } footer: { Quiet(t[.challengeSees]) }
    }

    /// With [fresh] the goal follows the new choice again.
    private func change(_ new: ChallengeDraft, fresh: Bool) { draft = fresh ? new.suggested() : new }
}
