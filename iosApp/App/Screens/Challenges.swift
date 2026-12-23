import CadansCore
import SwiftUI

/// Friends, or everybody in the group of the challenge.
@MainActor
private func whoCanJoin(_ app: AppModel, group: String?) -> [Person] {
    guard let state = app.social else { return [] }
    guard let group else { return state.accepted.map { Person(id: $0.id, name: $0.name) } }
    let members = state.groups.first { $0.id == group }?.people ?? []
    return members.compactMap { person in
        guard person.joined, let id = person.id, id != state.me?.id else { return nil }
        return Person(id: id, name: person.name ?? "")
    }
}

struct ChallengeScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: String
    @State private var requests = Requests()
    /// Nil follows the round that runs now.
    @State private var round: Int?
    /// The days of the others come with a request of their own, which does not change the state.
    @State private var loaded = 0
    @State private var leaving = false
    @State private var stopping = false
    @State private var inviting = false
    @State private var pausing = false
    @State private var person: KnownPerson?
    @State private var cheering: KnownPerson?

    private var board: ChallengeBoard? {
        _ = loaded
        guard app.social != nil else { return nil }
        return app.core.social?.challenge(id: id, round: round?.boxed)
    }

    var body: some View {
        let t = app.t
        let board = board
        Page(title: board.map { t.title(challenge: $0.challenge) } ?? t[.challenges]) {
            Problem(requests: requests)
            if let board, let book = app.core.social { content(book, board) }
        }
        .task { await load() }
        .refreshable { await load() }
        .sheet(item: $person) { PersonSheet(person: $0, requests: requests, more: extras(board, $0)) }
        .sheet(item: $cheering) { who in CheerSheet(name: who.name) { words in act { try await $0.nudge(challenge: id, person: who.id, words: words) } } }
        .sheet(isPresented: $pausing) { if let board { BreakForm(board: board) { from, to, reason, note in act { try await $0.takeBreak(challenge: id, from: from, to: to, reason: reason, note: note) } } } }
        .sheet(isPresented: $inviting) {
            if let board {
                let known = Set(board.challenge.people.compactMap(\.id))
                InviteForm(people: whoCanJoin(app, group: board.challenge.group).filter { !known.contains($0.id) }) { people in act { try await $0.inviteTo(challenge: id, people: people) } }
            }
        }
        .confirm(t[.challengeStop], t.with(key: .challengeStopBody, first: board.map { t.date(day: $0.ends) } ?? ""), action: t[.challengeStop], shown: $stopping) { act { try await $0.stopRepeating(challenge: id) } }
        .confirm(t[.challengeLeave], t[.challengeLeaveBody], action: t[.challengeLeave], shown: $leaving) {
            guard let book = app.core.social else { return }
            requests.run {
                try await book.respond(challenge: id, joins: false, team: nil)
                router.back()
            }
        }
    }

    private func load() async {
        guard let book = app.core.social else { return }
        await requests.wait {
            try await book.refresh()
            _ = try await book.open(challenge: id)
        }
        loaded += 1
    }

    private func act(_ action: @escaping (SocialBook) async throws -> Void) {
        guard let book = app.core.social else { return }
        requests.run {
            try await action(book)
            withAnimation(.settle) { loaded += 1 }
        }
    }

    private func extras(_ board: ChallengeBoard?, _ person: KnownPerson) -> [PersonSheet.Extra] {
        guard board?.challenge.mine?.boolValue == true else { return [] }
        return [.init(id: app.t[.challengeRemove]) { act { try await $0.removeFrom(challenge: id, person: person.id) } }]
    }

    @ViewBuilder
    private func content(_ book: SocialBook, _ board: ChallengeBoard) -> some View {
        let t = app.t
        let challenge = board.challenge
        let suspended = app.social?.me?.suspended ?? true
        Header(board: board) { round = $0 }
        if !challenge.joined {
            if board.phase != .done { JoinPanel(challenge: challenge, enabled: !requests.busy && !suspended) { joins, team in answer(book, joins, team) } }
        } else if challenge.measure.entered, !suspended {
            EnterPanel(board: board, enabled: !requests.busy) { day, amount, camera, note, media in
                act { try await $0.enter(challenge: id, day: day, amount: Int32(amount), camera: camera, note: note, media: media) }
            }
        }
        ForEach(Array(board.breaksToAnswer.enumerated()), id: \.offset) { _, pair in
            if let who = pair.first, let pause = pair.second {
                BreakToAnswer(who: who, pause: pause, enabled: !requests.busy) { yes in act { try await $0.answerBreak(challenge: id, id: pause.id, agrees: yes) } }
            }
        }
        if !board.toConfirm.isEmpty { Heading(title: t[.confirmTitle]) }
        ForEach(Array(board.toConfirm.enumerated()), id: \.offset) { _, one in
            ConfirmPanel(book: book, board: board, one: one, enabled: !requests.busy) { yes in
                guard let who = one.person.id else { return }
                act { try await $0.confirm(challenge: id, person: who, day: one.score.day, agrees: yes) }
            }
        }
        if !board.teams.isEmpty { Teams(board: board) }
        people(board)
        if challenge.joined, !suspended { idle(book) }
        if challenge.joined { Leads(.posts(challenge: id), t[.posts], symbol: "bubble.left.fill").padding(.top, 12) }
        breaks(board, enabled: !requests.busy && !suspended)
        Block(title: t[.challengeMeasure]) {
            Quiet(t.rule(measure: challenge.measure))
            ForEach(Array(t.agreements(c: challenge).enumerated()), id: \.offset) { _, pair in Line(label: (pair.first as String?) ?? "", value: (pair.second as String?) ?? "") }
            Quiet(t[.challengeSees]).padding(.top, 8)
        }
        VStack(alignment: .leading, spacing: 6) {
            let own = challenge.mine?.boolValue == true
            if own, board.phase != .done, !suspended { Button { inviting = true } label: { Label(t[.groupInvite], systemImage: "person.2.badge.plus") }.soft() }
            if own, challenge.repeats, challenge.stopped == nil { Button(t[.challengeStop]) { stopping = true }.flush() }
            if challenge.joined { Button(t[.challengeLeave], role: .destructive) { leaving = true }.flush() }
        }
        .disabled(requests.busy)
        .padding(.top, 12)
    }

    private func answer(_ book: SocialBook, _ joins: Bool, _ team: Int?) {
        requests.run {
            try await book.respond(challenge: id, joins: joins, team: team?.boxed)
            if joins {
                Feel.done()
                loaded += 1
                await Reminders.joined(app.core)
            } else { router.back() }
        }
    }

    @ViewBuilder
    private func people(_ board: ChallengeBoard) -> some View {
        let t = app.t
        let most = Double(board.standings.map(\.total).max() ?? 1)
        Heading(title: t.name(value: board.challenge.mode))
        Rows(Array(board.standings.enumerated()), id: \.offset) { item in
            let standing = item.element
            if let who = standing.person.id, !standing.me {
                Button { person = KnownPerson(id: who, name: standing.person.name ?? "", friend: app.social?.friends.first { $0.id == who }) } label: { StandingRow(board: board, standing: standing, most: most) }.pressable()
            } else { StandingRow(board: board, standing: standing, most: most) }
        }
        if board.phase != .done {
            ForEach(Array(board.challenge.people.filter { !$0.joined }.enumerated()), id: \.offset) { _, waiting in
                RuleLine()
                PersonRow(name: waiting.name ?? t[.somebodyElse], note: t[.friendWaiting], leads: false)
            }
        }
    }

    /// Who still has something to do today, with a button to send a few words.
    @ViewBuilder
    private func idle(_ book: SocialBook) -> some View {
        let t = app.t
        let waiting = book.idle(challenge: id).compactMap { who in who.id.map { KnownPerson(id: $0, name: who.name ?? t[.somebodyElse], friend: nil) } }
        if !waiting.isEmpty {
            Block(title: t[.nudgeOpen]) {
                Rows(waiting, id: \.id) { who in
                    HStack(spacing: 14) {
                        Initial(name: who.name)
                        Text(who.name).look(.name).frame(maxWidth: .infinity, alignment: .leading)
                        if book.nudged(challenge: id, person: who.id) { Quiet(t[.nudgeSent]) } else {
                            Button(t[.nudgeSend]) { cheering = who }.soft().disabled(requests.busy)
                        }
                    }
                    .frame(minHeight: 68)
                }
            }
        }
    }

    @ViewBuilder
    private func breaks(_ board: ChallengeBoard, enabled: Bool) -> some View {
        let t = app.t
        let rule = board.challenge.breaks
        let mine = board.mine?.person.breaks ?? []
        let can = board.challenge.joined && board.challenge.mode == .each && rule != BreakRule.none && board.phase != .done
        if can || !mine.isEmpty {
            Block(title: t[.challengeBreaks]) {
                ForEach(mine, id: \.id) { pause in
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(t.span(from: pause.from, to: pause.to)).look(.name)
                            Quiet([pause.reason.map { t.name(value: $0) }, t.name(value: pause.state)].compactMap { $0 }.joined(separator: " · "))
                        }
                        .accessibilityElement(children: .combine)
                        Spacer(minLength: 0)
                        IconButton(symbol: "xmark", label: t[.breakCancel]) { act { try await $0.cancelBreak(challenge: id, id: pause.id) } }.disabled(!enabled)
                    }
                    .frame(minHeight: 60)
                }
                if can { Button(t[rule == .ask ? .breakAskFor : .breakTake]) { pausing = true }.soft().disabled(!enabled).padding(.top, 8) }
            }
        }
    }
}

/// Fixed sentences, so that nobody can send something mean.
private struct CheerSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let name: String
    let onSend: (Nudge) -> Void

    var body: some View {
        let t = app.t
        Drawer {
            VStack(alignment: .leading, spacing: 6) {
                Headline(t.with(key: .nudgeTo, first: name), .subhead)
                Quiet(t.with(key: .nudgeNote, first: name))
            }
            Rows(Nudge.entries, id: \.ordinal) { words in
                Button {
                    Feel.done()
                    dismiss()
                    onSend(words)
                } label: { Entry(title: t.name(value: words), symbol: "paperplane.fill", leads: false) }.pressable()
            }
        }
    }
}

/// When it runs, which round this is, and how far this person or the group is.
private struct Header: View {
    @Environment(AppModel.self) private var app
    let board: ChallengeBoard
    let onRound: (Int) -> Void

    var body: some View {
        let t = app.t
        let challenge = board.challenge
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Quiet(t.period(board: board))
                Spacer(minLength: 0)
                if board.currentRound > 0 {
                    IconButton(symbol: "chevron.left", label: t[.challengeRoundBefore]) { onRound(Int(board.round) - 1) }.disabled(board.round == 0)
                    IconButton(symbol: "chevron.right", label: t[.challengeRoundNext]) { onRound(Int(board.round) + 1) }.disabled(board.round >= board.currentRound)
                }
            }
            if challenge.isHabit, let mine = board.mine {
                if mine.streak > 0 { Rolling(t.with(key: .challengeStreak, first: Int(mine.streak)), .medium) }
            } else if challenge.target != nil, board.phase != .coming, challenge.mode == .together || board.phase == .running {
                Text(t.progress(board: board)).look(.small).fixedSize(horizontal: false, vertical: true)
                Meter(value: board.progress?.doubleValue ?? 0, goal: 1, label: t.progress(board: board))
                if let next = t.next(board: board) { Quiet(next) }
            } else if challenge.mode == .most, let mine = board.mine, mine.total > 0 {
                Rolling(t.with(key: .challengeRank, first: Int(mine.rank)), .medium)
            }
            if board.mine?.out == true { Text(t[.challengeOut]).look(.name) }
        }
    }
}

private struct JoinPanel: View {
    @Environment(AppModel.self) private var app
    let challenge: Challenge
    let enabled: Bool
    let onAnswer: (Bool, Int?) -> Void
    @State private var team = 0

    var body: some View {
        let t = app.t
        let teams = challenge.teams ?? []
        Panel {
            Text(t.with(key: .challengeInvite, first: challenge.by ?? t[.somebodyElse])).look(.name)
            Quiet(t[.challengeSees])
            if !teams.isEmpty {
                Text(t[.challengeTeamChoose]).look(.label).padding(.top, 6)
                Choices(items: Array(teams.indices), isOn: { $0 == team }, name: { teams[$0] }) { team = $0 }
            }
            YesNo(yes: t[.challengeJoin], no: t[.declineRequest], enabled: enabled) { yes in onAnswer(yes, teams.isEmpty ? nil : team) }.padding(.top, 6)
        }
        .padding(.top, 16)
    }
}

/// Where somebody enters repetitions or ticks off a habit, for today or a day that is still open.
private struct EnterPanel: View {
    typealias Send = (_ day: Day, _ amount: Int, _ camera: Bool, _ note: String, _ media: MediaFile?) -> Void

    @Environment(AppModel.self) private var app
    let board: ChallengeBoard
    let enabled: Bool
    let onEnter: Send
    @State private var chosen: Day?

    var body: some View {
        let today = app.core.today
        let latest = today.isAfter(board.ends) ? board.ends : today
        if board.open(day: latest) {
            let day = chosen.map { $0.isAfter(latest) || board.starts.isAfter($0) ? latest : $0 } ?? latest
            let score = board.mineOn(day: day)
            Panel {
                // Another day or a new number from the server starts the fields again.
                EnterFields(board: board, day: day, today: today, score: score, enabled: enabled, onEnter: onEnter).id("\(day.iso) \(score?.extra ?? 0) \(score?.note ?? "")")
                if latest.isAfter(board.starts) {
                    DatePicker(app.t[.dateLabel], selection: Binding { day.date } set: { chosen = Day.from($0) }, in: board.starts.date...latest.date, displayedComponents: .date).look(.name).padding(.top, 6)
                }
            }
            .padding(.top, 16)
        }
    }
}

private struct EnterFields: View {
    @Environment(AppModel.self) private var app
    let board: ChallengeBoard
    let day: Day
    let today: Day
    let score: Score?
    let enabled: Bool
    let onEnter: EnterPanel.Send
    @State private var text = ""
    @State private var note = ""
    @State private var camera = false
    @State private var counting = false
    @State private var holding = false
    @State private var picked = Picked()

    private var challenge: Challenge { board.challenge }
    private var had: Int { Int(score?.extra ?? 0) }
    private var most: Int { Int(challenge.measure.perDay) }
    private var proves: Bool { challenge.proof != ProofRule.none }

    var body: some View {
        Group { if challenge.measure == .done { habit } else { amount } }
            .onAppear {
                if had > 0 { text = "\(had)" }
                note = score?.note ?? ""
            }
        if let score, had > 0, proves || challenge.confirmations > 0 { Text(app.t.name(value: score.state)).look(.label).padding(.top, 6) }
    }

    @ViewBuilder
    private var habit: some View {
        let t = app.t
        let on = had > 0
        Button {
            Feel.done()
            send(on ? 0 : 1)
        } label: {
            HStack(spacing: 12) {
                Headline(day == today ? t[.entryDone] : t.relative(day: day).capitalizedFirst, .small)
                Tick(on: on, size: 60)
            }
            .frame(minHeight: 64)
        }
        .pressable()
        .disabled(!enabled)
        .accessibilityAddTraits(on ? .isSelected : [])
        if proves { PickMedia(picked: picked, label: t[.entryProof], rule: challenge.proof) }
        if picked.ready != nil { Go(t[.save], symbol: "checkmark") { send(1) }.disabled(!enabled) }
    }

    private var amount: some View {
        let t = app.t
        let what = challenge.what ?? ""
        let number = Int(text) ?? 0
        let timed = challenge.measure == .seconds
        let move = CountSheet.available && !timed ? app.core.training.moveFor(typed: what) : nil
        let changed = number != had || picked.ready != nil || note.trimmed != (score?.note ?? "")
        return VStack(alignment: .leading, spacing: 10) {
            Text(day == today ? t[.entryToday] : t.relative(day: day).capitalizedFirst).look(.name)
            HStack(spacing: 10) {
                NumberField(label: what, text: Binding { text } set: { text = String($0.prefix(4)); camera = false }, whole: true).framed(wrong: number > most)
                if move != nil { IconButton(symbol: "camera.fill", label: t[.countWithCamera]) { counting = true } }
                if timed { IconButton(symbol: "stopwatch.fill", label: t[.holdTimer]) { holding = true } }
            }
            Flow {
                ForEach(timed ? [10, 30, 60] : [5, 10, 25], id: \.self) { more in
                    Button("+\(t.count(measure: challenge.measure, value: Int32(more)))") {
                        Feel.tick()
                        camera = false
                        add(more)
                    }
                    .soft()
                }
            }
            if proves || challenge.confirmations > 0 {
                Words(t[.entryNote], text: $note).framed().onChange(of: note) { if note.count > 200 { note = String(note.prefix(200)) } }
            }
            if proves { PickMedia(picked: picked, label: t[.entryProof], rule: challenge.proof) }
            Go(t[.save], symbol: "checkmark") {
                Feel.done()
                send(number)
            }
            .disabled(!enabled || picked.working || !changed || number > most)
        }
        .sheet(isPresented: $counting) {
            if let move {
                CountSheet(name: what, move: move) { counted in
                    counting = false
                    camera = had == 0 && number == 0
                    add(counted)
                }
            }
        }
        .sheet(isPresented: $holding) {
            HoldSheet(name: what, goal: day == today ? board.left?.intValue : nil) { seconds in
                holding = false
                add(seconds)
            }
        }
    }

    private func add(_ more: Int) { text = "\(min((Int(text) ?? 0) + more, most))" }

    private func send(_ amount: Int) {
        onEnter(day, amount, camera, note.trimmed, picked.ready?.file)
        picked.ready = nil
    }
}

private struct ConfirmPanel: View {
    @Environment(AppModel.self) private var app
    let book: SocialBook
    let board: ChallengeBoard
    let one: ToConfirm
    let enabled: Bool
    let onAnswer: (Bool) -> Void

    var body: some View {
        let t = app.t
        let name = one.person.name ?? t[.somebodyElse]
        let notes = [t.relative(day: one.score.day).capitalizedFirst, one.score.camera ? t[.entryCounted] : nil].compactMap { $0 }
        Panel {
            HStack(spacing: 12) {
                Initial(name: name)
                Outcome(name: name, note: notes.joined(separator: " · "), amount: board.challenge.measure == .done ? board.challenge.what ?? "" : t.amount(measure: board.challenge.measure, value: one.score.value))
            }
            .accessibilityElement(children: .combine)
            if let note = one.score.note, !note.isEmpty { Text(note).fixedSize(horizontal: false, vertical: true) }
            if let media = one.score.media {
                MediaView(book: book, media: media, video: one.score.video, width: nil, height: nil, label: one.score.video ? t[.videoPlay] : t.with(key: .photoOf, first: name))
            }
            YesNo(yes: t[.confirmYes], no: t[.confirmNo], enabled: enabled, onAnswer: onAnswer).padding(.top, 6)
        }
        .padding(.vertical, 6)
    }
}

private struct BreakToAnswer: View {
    @Environment(AppModel.self) private var app
    let who: ChallengePerson
    let pause: ChallengeBreak
    let enabled: Bool
    let onAnswer: (Bool) -> Void

    var body: some View {
        let t = app.t
        Panel {
            Text(t.with(key: .breakAnswer, first: who.name ?? t[.somebodyElse])).look(.name)
            Quiet([t.span(from: pause.from, to: pause.to), pause.reason.map { t.name(value: $0) }].compactMap { $0 }.joined(separator: " · "))
            if let note = pause.note, !note.isEmpty { Text(note).fixedSize(horizontal: false, vertical: true) }
            YesNo(yes: t[.breakApprove], no: t[.declineRequest], enabled: enabled, onAnswer: onAnswer).padding(.top, 6)
        }
        .padding(.top, 16)
    }
}

private struct BreakForm: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let board: ChallengeBoard
    let onSend: (Day, Day, BreakReason, String) -> Void
    @State private var from = Date.now
    @State private var to = Date.now
    @State private var reason = BreakReason.rest
    @State private var note = ""

    var body: some View {
        let t = app.t
        let ask = board.challenge.breaks == .ask
        let name = t[ask ? .breakAskFor : .breakTake]
        let first = board.starts.date
        let last = max(board.challenge.ends?.date ?? app.core.today.shifted(90).date, first)
        Drawer {
            Headline(name, .subhead)
            DatePicker(t[.breakFrom], selection: $from, in: first...last, displayedComponents: .date).look(.name)
            DatePicker(t[.breakTo], selection: $to, in: min(from, last)...last, displayedComponents: .date).look(.name)
            Choices(items: BreakReason.entries, isOn: { $0 == reason }, name: { t.name(value: $0) }) { reason = $0 }
            if ask { Words(t[.entryNote], text: $note).framed() }
            Quiet(t[.breakBody])
            Go(name) {
                dismiss()
                onSend(Day.from(from), Day.from(max(from, to)), reason, String(note.trimmed.prefix(200)))
            }
        }
        .onChange(of: from) { if to < from { to = from } }
        .onAppear {
            let today = app.core.today
            let now = board.period.flatMap { board.mine?.periods[$0.intValue] }
            from = max(today.date, first)
            to = max(now?.to.date ?? first, from)
        }
    }
}

private struct InviteForm: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let people: [Person]
    let onInvite: (Set<String>) -> Void
    @State private var chosen: Set<String> = []

    var body: some View {
        Drawer {
            Headline(app.t[.groupInvite], .subhead)
            PickPeople(people: people, chosen: chosen) { chosen = $0 }
            Go(app.t[.challengeSend], symbol: "paperplane.fill") {
                dismiss()
                onInvite(chosen)
            }
            .disabled(chosen.isEmpty)
        }
    }
}

private struct Teams: View {
    @Environment(AppModel.self) private var app
    let board: ChallengeBoard

    var body: some View {
        let t = app.t
        let most = max(board.teams.map(\.average).max() ?? 1, 1)
        Block(title: t[.challengeTeams]) {
            ForEach(board.teams, id: \.index) { team in
                let amount = t.with(key: .challengeTeamAverage, first: t.amount(measure: board.challenge.measure, value: Int32(team.average.rounded())))
                VStack(alignment: .leading, spacing: 4) {
                    Text("\(team.rank). \(team.name)").look(.title)
                    Quiet("\(t.people(count: team.people)) · \(amount)")
                    Meter(value: team.average, goal: most, label: "").padding(.top, 4)
                }
                .padding(.vertical, 10)
                .accessibilityElement(children: .combine)
            }
        }
    }
}

/// A name with what that person did. The amount goes below the name when there is no room next to it.
private struct Outcome: View {
    let name: String
    let note: String
    let amount: String

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(name).look(.name).fixedSize()
                    if !note.isEmpty { Quiet(note).frame(minWidth: 110, alignment: .leading) }
                }
                Spacer(minLength: 0)
                Text(amount).look(.title).fixedSize()
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(name).look(.name)
                if !note.isEmpty { Quiet(note) }
                Text(amount).look(.title)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .multilineTextAlignment(.leading)
    }
}

private struct StandingRow: View {
    @Environment(AppModel.self) private var app
    let board: ChallengeBoard
    let standing: Standing
    let most: Double

    var body: some View {
        let t = app.t
        let challenge = board.challenge
        let name = standing.me ? t[.you] : standing.person.name ?? t[.somebodyElse]
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 14) {
                Initial(name: standing.person.name ?? name)
                Outcome(name: name, note: notes.joined(separator: " · "), amount: t.amount(measure: challenge.measure, value: standing.total))
            }
            if challenge.mode == .each { Marks(periods: standing.near) } else { Meter(value: Double(standing.total), goal: max(most, 1), label: "") }
        }
        .padding(.vertical, 14)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var notes: [String] {
        let t = app.t
        let challenge = board.challenge
        var list: [String] = []
        if challenge.mode == .most { list.append(t.with(key: .challengeRank, first: Int(standing.rank))) }
        if let team = standing.person.team?.intValue, let teams = challenge.teams, teams.indices.contains(team) { list.append(teams[team]) }
        if challenge.mode == .each, standing.streak > 1 { list.append(t.with(key: .challengeStreak, first: Int(standing.streak))) }
        if standing.out { list.append(t[.challengeOut]) }
        if standing.unusual { list.append(t[.scoreUnusual]) } else if standing.byHand, !challenge.measure.entered { list.append(t[.challengeByHand]) }
        return list
    }
}

/// One mark for each day, week or month. The shape tells the state too, not only the colour.
private struct Marks: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var width: CGFloat = 320
    let periods: [ChallengePeriod]

    var body: some View {
        let ground = ground
        let states = periods.map(\.state)
        let cell: CGFloat = states.count > 14 ? 16 : 24
        let gap: CGFloat = states.count > 14 ? 6 : 9
        let across = max(Int((width + gap) / (cell + gap)), 1)
        let down = (states.count + across - 1) / across
        Alive { context, _, grown, _, _ in
            let line: CGFloat = 2.5
            for (index, state) in states.enumerated() {
                // One after the other, from left to right.
                let part = min(max(grown * CGFloat(states.count) - CGFloat(index) * 0.6, 0), 1)
                let x = CGFloat(index % across) * (cell + gap) + cell / 2
                let y = CGFloat(index / across) * (cell + gap) + cell / 2
                let r = cell / 2 * part
                func circle(_ r: CGFloat) -> Path { Path(ellipseIn: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2)) }
                func stripe(_ off: CGFloat) {
                    let path = Path {
                        $0.move(to: CGPoint(x: x - r * 0.7, y: y + off))
                        $0.addLine(to: CGPoint(x: x + r * 0.7, y: y + off))
                    }
                    context.stroke(path, with: .color(ground.outline), style: StrokeStyle(lineWidth: line, lineCap: .round))
                }
                switch state {
                case .reached: context.fill(circle(r), with: .color(ground.mark))
                case .running: context.stroke(circle(max(r - line / 2, 0)), with: .color(ground.mark), lineWidth: line)
                case .coming: context.fill(circle(line), with: .color(ground.outline))
                case .missed: stripe(0)
                default:
                    stripe(-r * 0.3)
                    stripe(r * 0.3)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: CGFloat(down) * (cell + gap) - gap)
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
        .overlay { Color.clear.accessibilityElement().accessibilityLabel(spoken(states)) }
    }

    private func spoken(_ states: [PeriodState]) -> String {
        PeriodState.entries.filter { $0 != .coming }.compactMap { state in
            let count = states.filter { $0 == state }.count
            return count > 0 ? "\(app.t.name(value: state)): \(count)" : nil
        }
        .joined(separator: ", ")
    }
}

// MARK: A new challenge

/// Ready-made challenges first. Every one of them can still be changed.
struct NewChallengeScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let group: String?

    var body: some View {
        let t = app.t
        Page(title: t[.challengeNew]) {
            SayChallenge(group: group)
            Heading(title: t[.challengeReady])
            ForEach(app.core.social?.presets() ?? [], id: \.ordinal) { preset in
                let ready = preset.draft(starts: app.core.today, what: t.what(preset: preset))
                NavigationLink(value: Route.challengeForm(preset, group: group)) {
                    Panel {
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 4) {
                                Headline(t.title(draft: ready), .small)
                                Quiet(ready.repeats ? t[.challengeRepeats] : t.length(period: ready.period, count: ready.periods))
                            }
                            .multilineTextAlignment(.leading)
                            Arrow()
                        }
                    }
                }
                .pressable()
                .padding(.vertical, 6)
            }
            Go(t[.challengeOwn]) { router.open(.challengeForm(nil, group: group)) }.padding(.top, 16)
        }
    }
}

/// What the app made of a sentence, before the person agrees with it.
struct ReadChallenge: Hashable {
    let draft: ChallengeDraft
    /// The wish went further than is sensible.
    let limited: Bool
    /// The model on the phone filled it in, and not the fixed rules.
    let byModel: Bool
}

/// Somebody says in their own words what they want, and the app fills in the form.
private struct SayChallenge: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.locale) private var locale
    let group: String?
    @State private var said = ""
    @State private var unclear = false
    @State private var reading = false
    @FocusState private var typing: Bool

    /// The model never fills in anything for somebody under 18.
    private var hasModel: Bool { app.social?.me?.minor == false && PhoneModel.isReady(locale) }

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 10) {
            Text(t[.sayTitle]).look(.title)
            TextField(t[.sayHint], text: $said, axis: .vertical).lineLimit(2...4).focused($typing).framed()
                .accessibilityLabel(t[.sayTitle])
                .accessibilityIdentifier("say-challenge")
                .onChange(of: said) { _, new in
                    if new.count > 300 { said = String(new.prefix(300)) }
                    // Return means "make it", because a sentence has one line.
                    if new.contains("\n") {
                        said = new.replacingOccurrences(of: "\n", with: " ").trimmed
                        make()
                    }
                }
            if unclear { Text(t[.sayUnclear]).look(.label).fixedSize(horizontal: false, vertical: true).transition(.opacity) }
            Go(t[reading ? .sayReading : .sayMake], symbol: "wand.and.stars") { make() }.disabled(said.trimmed.count < 3 || reading)
            Quiet(t[hasModel ? .sayRulesModel : .sayRules])
        }
    }

    private func make() {
        guard let book = app.core.social, !reading else { return }
        typing = false
        if let read = book.read(typed: said) { return open(read, byModel: false) }
        guard hasModel else { return withAnimation(.settle) { unclear = true } }
        reading = true
        Task {
            let wish = await PhoneModel.wish(said, locale: locale)
            reading = false
            if let wish, let read = book.read(wish: wish) { open(read, byModel: true) } else { withAnimation(.settle) { unclear = true } }
        }
    }

    private func open(_ read: Reading, byModel: Bool) {
        unclear = false
        Feel.tap()
        router.open(.challengeRead(ReadChallenge(draft: read.draft, limited: read.limited, byModel: byModel), group: group))
    }
}

struct ChallengeForm: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    /// Nil for somebody who starts from nothing.
    let preset: ChallengePreset?
    let group: String?
    var read: ReadChallenge?
    @State private var requests = Requests()
    @State private var draft: ChallengeDraft?
    @State private var more = false

    var body: some View {
        let t = app.t
        Page(title: draft.map { t.title(draft: $0) } ?? t[.challengeNew]) {
            if let draft, let book = app.core.social, let me = app.social?.me {
                if let read {
                    Quiet(t[read.byModel ? .sayModel : .sayCheck])
                    if read.limited { Text(t[.sayLimits]).look(.name).fixedSize(horizontal: false, vertical: true).padding(.top, 8) }
                }
                fields(draft, me, book)
                Problem(requests: requests)
                Go(t[draft.people.isEmpty ? .challengeStart : .challengeSend], symbol: draft.people.isEmpty ? "flag.fill" : "paperplane.fill") {
                    requests.run {
                        let id = try await book.create(draft: draft)
                        Feel.done()
                        Task { await Reminders.joined(app.core) }
                        // The list of ready-made challenges below goes too.
                        router.replace(.challenge(id), last: 2)
                    }
                }
                .disabled(requests.busy || !draft.complete)
                .padding(.top, 20)
            }
        }
        .onAppear {
            guard draft == nil, let book = app.core.social else { return }
            let start = read?.draft ?? preset.map { $0.draft(starts: app.core.today, what: t.what(preset: $0)) } ?? book.draft()
            // A challenge that starts in a group is for everybody there, until somebody chooses otherwise.
            draft = book.tidy(draft: start.with(people: group == nil ? start.people : Set(whoCanJoin(app, group: group).map(\.id)), group: group, growth: book.canGrow ? nil : .some(nil)))
        }
    }

    /// Some changes make the old goal meaningless. Then the app suggests a new one.
    private func set(_ new: ChallengeDraft, goalToo: Bool = false) {
        guard let book = app.core.social else { return }
        withAnimation(.settle) { draft = book.tidy(draft: goalToo ? new.suggested() : new) }
    }

    @ViewBuilder
    private func fields(_ draft: ChallengeDraft, _ me: SocialMe, _ book: SocialBook) -> some View {
        let t = app.t
        let others = whoCanJoin(app, group: group)
        let together = draft.mode == .together
        Block(title: t[.challengeWho]) {
            PickPeople(people: others, chosen: draft.people) { set(draft.with(people: $0), goalToo: together) }
            if draft.people.isEmpty, !others.isEmpty { Quiet(t[.challengeAlone]) }
        }
        Block(title: t[.challengeMeasure]) {
            Choices(items: book.measures, isOn: { $0 == draft.measure }, name: { t.name(value: $0) }) { set(draft.with(measure: $0), goalToo: true) }
            if draft.measure.entered { Words(t.question(measure: draft.measure), text: text(draft.what, most: 60) { draft.with(what: $0) }).framed().padding(.vertical, 6) }
            Quiet(t.rule(measure: draft.measure))
        }
        goal(draft, me)
        length(draft)
        if draft.canGrow { GrowBlock(draft: draft, minor: me.minor, can: book.canGrow) { set($0) } }
        Button { withAnimation(.settle) { more.toggle() } } label: {
            HStack {
                Text(t[.more]).look(.title)
                Spacer(minLength: 0)
                Image(systemName: "chevron.down").font(.system(size: 18, weight: .bold)).rotationEffect(.degrees(more ? 180 : 0)).accessibilityHidden(true)
            }
            .frame(minHeight: 64)
            .contentShape(Rectangle())
        }
        .pressable()
        .padding(.top, 12)
        if more { MoreRules(draft: draft, minor: me.minor, text: text) { set($0) }.transition(.opacity) }
        Quiet(t[.challengeSees]).padding(.top, 12)
    }

    /// Typing changes the draft as it is. Tidying in between would take away a space that somebody just typed.
    private func text(_ value: String, most: Int, _ change: @escaping (String) -> ChallengeDraft) -> Binding<String> {
        Binding { value } set: { draft = change(String($0.prefix(most))) }
    }

    @ViewBuilder
    private func goal(_ draft: ChallengeDraft, _ me: SocialMe) -> some View {
        let t = app.t
        let goals = draft.goals(minor: me.minor)
        Block(title: t[.challengeMode]) {
            Choices(items: ChallengeMode.entries.filter { $0 != .most || !me.minor }, isOn: { $0 == draft.mode }, name: { t.name(value: $0) }) { set(draft.with(mode: $0), goalToo: true) }
            Text(t[.challengeEach]).look(.name).padding(.top, 14)
            Segments(items: Period.entries, selected: draft.period, name: { t.name(value: $0) }) { set(draft.with(period: $0, periods: Int($0.suggestion)), goalToo: true) }
            if draft.mode != .most, goals.most > goals.least {
                CountStepper(title: t[draft.mode == .together ? .challengeGoalTogether : draft.growth != nil ? .challengeGrowFirst : .challengeGoal], value: Int(draft.target), range: Int(goals.least)...Int(goals.most), step: Int(goals.step), format: { t.count(measure: draft.measure, value: Int32($0)) }) { set(draft.with(target: $0)) }
            }
            if draft.period == .day { restDays(draft) }
        }
    }

    @ViewBuilder
    private func restDays(_ draft: ChallengeDraft) -> some View {
        let t = app.t
        let monday = Days.shared.startOfWeek(day: draft.starts)
        let free = Set(draft.restDays.map(\.intValue))
        Text(t[.challengeRestDays]).look(.name).padding(.top, 14)
        Choices(items: Array(1...7), isOn: { free.contains($0) }, name: { t.weekdayShort(day: monday.shifted($0 - 1)) }) { day in
            let new = free.symmetricDifference([day])
            if new.count < 7 { set(draft.with(restDays: new)) }
        }
        if draft.measure.needsRest(period: draft.period) { Quiet(t[.challengeRestNeeded]) }
    }

    private func length(_ draft: ChallengeDraft) -> some View {
        let t = app.t
        let today = app.core.today
        let monday = Days.shared.startOfWeek(day: today).shifted(7)
        let month = Period.month.after(start: Days.shared.of(year: today.year, month: Days.shared.month(day: today), day: 1), count: 1)
        let later = monday == month ? [monday] : month.isAfter(monday) ? [monday, month] : [month, monday]
        return Block(title: t[.challengeLength]) {
            CountStepper(title: t.length(period: draft.period, count: draft.periods), value: Int(draft.periods), range: 1...Int(draft.period.most)) { set(draft.with(periods: $0), goalToo: draft.mode == .together) }
            Choices(items: draft.period.lengths.map(\.intValue), isOn: { $0 == Int(draft.periods) }, name: { t.length(period: draft.period, count: Int32($0)) }) { set(draft.with(periods: $0), goalToo: draft.mode == .together) }.padding(.bottom, 12)
            Choices(items: [today] + later, isOn: { $0 == draft.starts }, name: { $0 == today ? t[.today] : "\(t.weekdayShort(day: $0)) \(t.date(day: $0))" }) { set(draft.with(starts: $0)) }
            if draft.growth == nil { Toggle(t[.challengeRepeats], isOn: Binding { draft.repeats } set: { set(draft.with(repeats: $0)) }).look(.name).frame(minHeight: 56) }
        }
    }
}

/// A goal that goes up, and where that leads to.
private struct GrowBlock: View {
    @Environment(AppModel.self) private var app
    let draft: ChallengeDraft
    let minor: Bool
    let can: Bool
    let onChange: (ChallengeDraft) -> Void

    var body: some View {
        let t = app.t
        let steps = draft.steps(minor: minor)
        VStack(alignment: .leading, spacing: 0) {
            Toggle(t[.challengeGrow], isOn: Binding { draft.growth != nil } set: { on in onChange(draft.with(growth: .some(on ? Growth(step: steps.suggestion, every: 1, top: nil) : nil))) })
                .look(.name).frame(minHeight: 56).disabled(!can)
            if !can { Quiet(t[.challengeGrowOld]) }
            if let growth = draft.growth {
                CountStepper(title: t[.challengeGrowStep], value: Int(growth.step), range: Int(steps.least)...Int(steps.most), step: Int(steps.step), format: { t.count(measure: draft.measure, value: Int32($0)) }) { onChange(draft.with(growth: growth.with(step: $0, top: .some(nil)))) }
                Text(t[.challengeGrowWhen]).look(.name).padding(.top, 10)
                Choices(items: draft.rhythms.map(\.intValue), isOn: { $0 == Int(growth.every) }, name: { t.every(period: draft.period, count: Int32($0)) }) { onChange(draft.with(growth: growth.with(every: $0, top: .some(nil)))) }
                VStack(spacing: 0) {
                    ForEach(Array(t.path(draft: draft).enumerated()), id: \.offset) { _, stop in Line(label: (stop.first as String?) ?? "", value: (stop.second as String?) ?? "") }
                }
                .padding(.top, 8)
                if let top = growth.top { Quiet("\(t[.challengeGrowTop]) \(t.count(measure: draft.measure, value: top.int32Value))") }
                Quiet(t.sum(draft: draft)).padding(.top, 4)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct MoreRules: View {
    typealias Typed = (_ value: String, _ most: Int, _ change: @escaping (String) -> ChallengeDraft) -> Binding<String>

    @Environment(AppModel.self) private var app
    let draft: ChallengeDraft
    let minor: Bool
    let text: Typed
    let onChange: (ChallengeDraft) -> Void

    var body: some View {
        let t = app.t
        let misses: [Int?] = [nil, 3, 2, 1, 0]
        VStack(alignment: .leading, spacing: 0) {
            Words(t[.challengeName], text: text(draft.title, 60) { draft.with(title: $0) }).framed()
            if draft.mode == .each {
                Block(title: t[.challengeMisses]) {
                    Choices(items: misses, isOn: { $0 == draft.misses?.intValue }, name: { t.misses(allowed: $0?.boxed) }) { onChange(draft.with(misses: .some($0))) }
                }
                Block(title: t[.challengeBreaks]) { Choices(items: BreakRule.entries, isOn: { $0 == draft.breaks }, name: { t.name(value: $0) }) { onChange(draft.with(breaks: $0)) } }
            }
            if !minor { Block(title: t[.challengeProof]) { Choices(items: ProofRule.entries, isOn: { $0 == draft.proof }, name: { t.name(value: $0) }) { onChange(draft.with(proof: $0)) } } }
            Block(title: t[.challengeConfirm]) {
                Choices(items: Array(0...3), isOn: { $0 == Int(draft.confirmations) }, name: { t.confirmations(count: Int32($0)) }) { onChange(draft.with(confirmations: $0)) }
            }
            if draft.mode == .most { teams }
        }
    }

    private var teams: some View {
        let t = app.t
        let names = draft.teams
        return VStack(alignment: .leading, spacing: 8) {
            Toggle(t[.challengeTeams], isOn: Binding { !names.isEmpty } set: { on in onChange(draft.with(teams: on ? [1, 2].map { t.with(key: .challengeTeam, first: $0) } : [])) }).look(.name).frame(minHeight: 56)
            ForEach(Array(names.enumerated()), id: \.offset) { index, name in
                HStack(spacing: 8) {
                    Words(t.with(key: .challengeTeam, first: index + 1), text: text(name, 30) { new in
                        var all = names
                        all[index] = new
                        return draft.with(teams: all)
                    })
                    .framed()
                    if names.count > 2 { IconButton(symbol: "xmark", label: "\(t[.remove]): \(name)") { onChange(draft.with(teams: names.enumerated().filter { $0.offset != index }.map(\.element))) } }
                }
            }
            if (2...3).contains(names.count) {
                let next = t.with(key: .challengeTeam, first: names.count + 1)
                Button { onChange(draft.with(teams: names + [next])) } label: { Label(next, systemImage: "plus") }.soft()
            }
        }
        .padding(.top, 12)
    }
}
