import CadansCore
import SwiftUI
import UserNotifications

struct FriendsScreen: View {
    private enum Side: CaseIterable { case posts, challenges, friends }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var requests = Requests()
    @State private var feed: FeedModel?
    @State private var side = Side.posts
    @State private var person: KnownPerson?

    var body: some View {
        Page(title: app.t[.friends]) {
            if let book = app.core.social { content(book) } else { EmptyNote(title: app.t[.noCloudTitle], text: app.t[.noCloudBody]) }
        }
        .toolbar {
            if let state = app.social, state.me != nil {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button { router.open(.news) } label: { Bell(count: state.news.count) }
                    Button(app.t[.socialSettings], systemImage: "gearshape.fill") { router.open(.socialSettings) }
                }
            }
        }
        .task { await load() }
        .refreshable { await load() }
        .sheet(item: $person) { PersonSheet(person: $0, requests: requests) }
    }

    private func load() async {
        guard let book = app.core.social, book.signedIn else { return }
        let feed = feed ?? FeedModel(app.core, book)
        self.feed = feed
        await requests.wait {
            try await book.refresh()
            if (book.state.value as? SocialState)?.me != nil { try await feed.load() }
        }
    }

    @ViewBuilder
    private func content(_ book: SocialBook) -> some View {
        let t = app.t
        if !book.signedIn {
            EmptyNote(title: t[.socialNeedsAccount], text: t[.socialIntro], action: t[.account]) { router.open(.account) }
        } else {
            Problem(requests: requests)
            if let state = app.social {
                if let me = state.me {
                    Waiting(book: book, state: state, requests: requests)
                    Segments(items: Side.allCases, selected: side, name: { $0 == .posts ? t[.posts] : $0 == .challenges ? t[.challenges] : t[.friends] }) { side = $0 }.padding(.bottom, 6)
                    switch side {
                    case .posts:
                        if !me.suspended { WritePost(name: me.name, route: .newPost(group: nil, challenge: nil)) }
                        if let feed { FeedList(model: feed, book: book, requests: requests) }
                    case .challenges: ChallengeList(book: book, me: me)
                    case .friends: People(book: book, state: state, me: me, requests: requests, person: $person)
                    }
                } else { Join(book: book, requests: requests) }
            } else if requests.problem != nil {
                Button(t[.retry]) { Task { await load() } }.filled()
            } else { ProgressView().frame(maxWidth: .infinity) }
        }
    }
}

/// The bell shows that there is news, and moves when some comes in.
private struct Bell: View {
    @Environment(AppModel.self) private var app
    let count: Int

    var body: some View {
        Image(systemName: count > 0 ? "bell.badge.fill" : "bell.fill")
            .symbolEffect(.bounce, value: count)
            .accessibilityLabel(count > 0 ? "\(app.t[.news]): \(count)" : app.t[.news])
    }
}

/// Looks like the field in which the post will be written.
struct WritePost: View {
    @Environment(AppModel.self) private var app
    let name: String
    let route: Route

    var body: some View {
        NavigationLink(value: route) {
            Panel {
                HStack(spacing: 14) {
                    Initial(name: name)
                    Text(app.t[.postHint]).look(.name).frame(maxWidth: .infinity, alignment: .leading)
                    Image(systemName: "photo.fill").font(.system(size: 20, weight: .bold)).accessibilityHidden(true)
                }
            }
        }
        .pressable()
        .padding(.vertical, 6)
    }
}

private struct Join: View {
    @Environment(AppModel.self) private var app
    let book: SocialBook
    let requests: Requests
    @State private var name = ""

    var body: some View {
        let t = app.t
        let minor = app.core.profiles.profile()?.ageBandOn(day: app.core.today).isMinor ?? false
        VStack(alignment: .leading, spacing: 14) {
            Text(t[.socialIntro])
            Text(t[.socialSees])
            if minor { Text(t[.socialMinor]) }
            Quiet(t[.socialOpen])
            NameField(name: $name).framed()
            Quiet(t[.socialNameHint])
            Go(t[.socialJoin]) { requests.run { try await book.join(name: name) } }.disabled(requests.busy || name.trimmed.count < 2)
        }
        .fixedSize(horizontal: false, vertical: true)
    }
}

private struct NameField: View {
    @Environment(AppModel.self) private var app
    @Binding var name: String

    var body: some View {
        Words(app.t[.socialName], text: $name)
            .textInputAutocapitalization(.words)
            .onChange(of: name) { if name.count > 30 { name = String(name.prefix(30)) } }
    }
}

/// What other people wait for, above everything else.
private struct Waiting: View {
    @Environment(AppModel.self) private var app
    let book: SocialBook
    let state: SocialState
    let requests: Requests

    var body: some View {
        let t = app.t
        ForEach(state.decisions, id: \.id) { DecisionPanel(book: book, decision: $0, requests: requests).padding(.vertical, 6) }
        ForEach(state.asking, id: \.id) { friend in
            ask(friend.name, t[.friendAsks], t[.acceptRequest]) { yes in requests.run { try await book.answer(person: friend.id, agrees: yes) } }
        }
        ForEach(state.groupInvitations, id: \.id) { group in
            ask(group.name, t[.groupInvited], t[.challengeJoin]) { yes in requests.run { try await book.answerGroup(group: group.id, joins: yes) } }
        }
        ForEach(book.boards().filter { !$0.challenge.joined && $0.phase != .done }, id: \.challenge.id) { board in
            // Joining happens on the page of the challenge itself, where the rules stand.
            NavigationLink(value: Route.challenge(board.challenge.id)) {
                Panel {
                    Quiet(t.with(key: .challengeInvite, first: board.challenge.by ?? t[.somebodyElse]))
                    Headline(t.title(challenge: board.challenge), .small)
                    Quiet(t.period(board: board))
                }
                .multilineTextAlignment(.leading)
            }
            .pressable()
            .padding(.vertical, 6)
        }
    }

    private func ask(_ name: String, _ what: String, _ yes: String, onAnswer: @escaping (Bool) -> Void) -> some View {
        Panel {
            HStack(spacing: 12) {
                Initial(name: name)
                VStack(alignment: .leading, spacing: 2) {
                    Text(name).look(.name)
                    Quiet(what)
                }
            }
            .accessibilityElement(children: .combine)
            YesNo(yes: yes, no: app.t[.declineRequest], enabled: !requests.busy, onAnswer: onAnswer).padding(.top, 6)
        }
        .padding(.vertical, 6)
        .transition(.opacity)
    }
}

/// Two answers next to each other, or below each other when the words are long.
struct YesNo: View {
    let yes: String
    let no: String
    let enabled: Bool
    let onAnswer: (Bool) -> Void

    var body: some View {
        Flow(spacing: 10) {
            Button(yes) { onAnswer(true) }.filled()
            Button(no) { onAnswer(false) }.soft()
        }
        .disabled(!enabled)
    }
}

private struct ChallengeList: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let book: SocialBook
    let me: SocialMe

    var body: some View {
        let t = app.t
        let boards = book.boards().filter(\.challenge.joined)
        if !me.suspended { Button { router.open(.newChallenge(group: nil)) } label: { Label(t[.challengeNew], systemImage: "plus") }.soft().padding(.bottom, 8) }
        if boards.isEmpty { Quiet(t[.challengesNone]).padding(.vertical, 12) }
        ForEach(boards, id: \.challenge.id) { ChallengeCard(board: $0).padding(.vertical, 6) }
    }
}

struct ChallengeCard: View {
    @Environment(AppModel.self) private var app
    let board: ChallengeBoard

    var body: some View {
        let t = app.t
        let waiting = Int(board.challenge.waiting) + board.breaksToAnswer.count
        NavigationLink(value: Route.challenge(board.challenge.id)) {
            Panel {
                Headline(t.title(challenge: board.challenge), .small)
                Quiet(t.period(board: board))
                if board.phase == .running { standing }
                if waiting > 0 { Text("\(t[.confirmTitle]): \(waiting)").look(.label).padding(.top, 4) }
            }
            .multilineTextAlignment(.leading)
        }
        .pressable()
    }

    @ViewBuilder
    private var standing: some View {
        let t = app.t
        if board.challenge.isHabit {
            // A habit is done or not, so there is nothing to fill a meter with.
            Text(t.progress(board: board)).look(.name).padding(.top, 6)
        } else if board.challenge.target != nil {
            Text(t.progress(board: board)).look(.name).padding(.top, 6)
            Meter(value: board.progress?.doubleValue ?? 0, goal: 1, label: "")
        } else if let mine = board.mine {
            Text("\(t.with(key: .challengeRank, first: Int(mine.rank))) · \(t.amount(measure: board.challenge.measure, value: mine.total))").look(.name).padding(.top, 6)
        }
    }
}

private struct People: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let book: SocialBook
    let state: SocialState
    let me: SocialMe
    let requests: Requests
    @Binding var person: KnownPerson?

    var body: some View {
        let t = app.t
        let groups = state.groups.filter(\.joined)
        Rows(state.accepted + state.waiting, id: \.id) { friend in
            Button { person = KnownPerson(id: friend.id, name: friend.name, friend: friend) } label: {
                PersonRow(name: friend.name, note: friend.state == .waiting ? t[.friendWaiting] : friend.muted ? t[.friendMuted] : nil)
            }
            .pressable()
        }
        if state.accepted.isEmpty, state.waiting.isEmpty { Quiet(t[.friendNone]).padding(.vertical, 12) }
        if !me.suspended { Button { router.open(.addFriend) } label: { Label(t[.friendAdd], systemImage: "person.badge.plus") }.soft().padding(.top, 8) }
        Heading(title: t[.groups])
        if groups.isEmpty { Quiet(t[.groupNone]) }
        Rows(groups, id: \.id) { group in
            NavigationLink(value: Route.group(group.id)) { PersonRow(name: group.name, note: t.people(count: Int32(group.people.filter(\.joined).count))) }.pressable()
        }
        if !me.suspended { Button { router.open(.newGroup) } label: { Label(t[.groupNew], systemImage: "person.2.badge.plus") }.soft().padding(.top, 8) }
        Heading(title: t[.moments])
        if state.moments.isEmpty { Quiet(t[.momentsNone]) }
        Rows(state.moments, id: \.id) { MomentRow(moment: $0, mine: $0.person == me.id, book: book, requests: requests) }
    }
}

/// A person or group in a list, with the first letter of the name.
struct PersonRow: View {
    let name: String
    var note: String?
    var leads = true

    var body: some View {
        HStack(spacing: 14) {
            Initial(name: name)
            VStack(alignment: .leading, spacing: 2) {
                Text(name).look(.name)
                if let note { Quiet(note) }
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            if leads { Arrow() }
        }
        .padding(.vertical, 10)
        .frame(minHeight: 68)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// People to choose from, for a group or a challenge.
struct PickPeople: View {
    @Environment(AppModel.self) private var app
    let people: [Person]
    let chosen: Set<String>
    let onChange: (Set<String>) -> Void

    var body: some View {
        if people.isEmpty { Quiet(app.t[.friendNone]).padding(.vertical, 8) }
        ForEach(people, id: \.id) { person in
            let on = chosen.contains(person.id)
            Button {
                Feel.tick()
                onChange(on ? chosen.subtracting([person.id]) : chosen.union([person.id]))
            } label: {
                HStack(spacing: 14) {
                    Initial(name: person.name)
                    Text(person.name).look(.name).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                    Tick(on: on)
                }
                .padding(.vertical, 8)
                .frame(minHeight: 64)
                .contentShape(Rectangle())
            }
            .pressable()
            .accessibilityAddTraits(on ? .isSelected : [])
        }
    }
}

private struct MomentRow: View {
    @Environment(AppModel.self) private var app
    let moment: Moment
    let mine: Bool
    let book: SocialBook
    let requests: Requests

    var body: some View {
        let t = app.t
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(mine ? t[.you] : moment.name).look(.name)
                Quiet(t.text(moment: moment))
                if mine, moment.cheers > 0 { Quiet(t.with(key: .cheeredBy, first: Int(moment.cheers))) }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            if !mine {
                IconButton(symbol: "hand.thumbsup.fill", label: "\(t[.cheer]): \(moment.name)", strong: moment.cheered) {
                    Feel.tap()
                    requests.run { try await book.cheer(moment: moment.id, active: !moment.cheered) }
                }
                .accessibilityAddTraits(moment.cheered ? .isSelected : [])
            }
        }
        .padding(.vertical, 12)
    }
}

private struct DecisionPanel: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let book: SocialBook
    let decision: Decision
    let requests: Requests
    @State private var objecting = false
    @State private var note = ""

    var body: some View {
        let t = app.t
        let over = book.isOver(decision: decision)
        let until = over ? nil : book.until(decision: decision)
        Panel {
            Text(over ? t[.suspensionOver] : t.name(value: decision.kind)).look(.name).foregroundStyle(over ? ground.ink : ground.error)
            Text(over ? t[.suspensionOverNote] : t.with(key: .decisionReason, first: decision.reason)).fixedSize(horizontal: false, vertical: true)
            if let until { Quiet(t.with(key: .challengeLastDay, first: t.date(day: until))) }
            if let answer = decision.answer {
                Text(t.with(key: decision.overturned?.boolValue == true ? .decisionOver : .decisionStands, first: answer))
            } else if decision.appealed, !over {
                Quiet(t[.decisionWaiting])
            } else if objecting, !over {
                Words(t[.decisionObjectHint], text: $note, axis: .vertical).lineLimit(3...8).framed()
                Button(t[.send]) { requests.run { try await book.appeal(decision: decision.id, note: note) } }.filled().disabled(requests.busy || note.trimmed.count < 10)
            }
            Flow(spacing: 10) {
                if !decision.appealed, !objecting, !over { Button(t[.decisionObject]) { withAnimation(.settle) { objecting = true } }.soft() }
                if until == nil { Button(t[.understood]) { requests.run { try await book.seen(decision: decision.id) } }.soft().disabled(requests.busy) }
            }
            .padding(.top, 6)
        }
    }
}

/// [friend] is nil for somebody known from a group or challenge only.
struct KnownPerson: Identifiable {
    let id: String
    let name: String
    let friend: Friend?
}

/// Everything somebody can do about another person. `more` comes first.
struct PersonSheet: View {
    struct Extra: Identifiable {
        let id: String
        let action: () -> Void
    }

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let person: KnownPerson
    let requests: Requests
    var more: [Extra] = []
    @State private var removing = false
    @State private var blocking = false

    var body: some View {
        let t = app.t
        NavigationStack {
            Fields {
                if !more.isEmpty {
                    Section {
                        ForEach(more) { extra in
                            Button(extra.id) {
                                dismiss()
                                extra.action()
                            }
                        }
                    }
                }
                if let friend = person.friend {
                    Section {
                        Button(t[friend.muted ? .friendUnmute : .friendMute]) { leave { try await $0.mute(person: person.id, active: !friend.muted) } }
                        Button(t[.friendRemove], role: .destructive) { removing = true }
                    }
                }
                Section {
                    Button(t[.blockPerson], role: .destructive) { blocking = true }
                    NavigationLink(t[.reportPerson]) {
                        ReportForm(title: t[.reportPerson], name: person.name, reasons: ReportReason.entries.filter { $0 != .content }, canBlock: true) { reason, note, block in
                            leave { try await $0.report(person: person.id, reason: reason, note: note, block: block) }
                        }
                    }
                }
            }
            .smallTitle(person.name, true)
            .toolbar { CloseButton() }
            .bar(ground.onSheet)
            .confirm(t[.friendRemove], t.with(key: .friendRemoveBody, first: person.name), action: t[.friendRemove], shown: $removing) { leave { try await $0.answer(person: person.id, agrees: false) } }
            .confirm(t[.blockPerson], t.with(key: .blockBody, first: person.name), action: t[.blockPerson], shown: $blocking) { leave { try await $0.block(person: person.id, active: true) } }
        }
        .presentationDetents([.medium, .large])
        .sheetLook(ground)
    }

    private func leave(_ action: @escaping (SocialBook) async throws -> Void) {
        guard let book = app.core.social else { return }
        dismiss()
        requests.run { try await action(book) }
    }
}

private struct ReportForm: View {
    @Environment(AppModel.self) private var app
    let title: String
    let name: String
    let reasons: [ReportReason]
    let canBlock: Bool
    var requests: Requests?
    let onSend: (ReportReason, String, Bool) -> Void
    @State private var reason: ReportReason?
    @State private var note = ""
    @State private var block = true

    var body: some View {
        let t = app.t
        Fields {
            if let requests { Problem(requests: requests) }
            Section {
                ForEach(reasons, id: \.ordinal) { value in Pick(title: t.name(value: value), on: reason == value) { reason = value } }.plainRow()
            } footer: { Quiet(t.with(key: .reportPersonBody, first: name)) }
            Section {
                Words(t[.reportNote], text: $note, axis: .vertical).lineLimit(2...6)
                if canBlock { Toggle(t[.reportBlockToo], isOn: $block) }
            }
        }
        .smallTitle(title, true)
        .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t[.send]) { if let reason { onSend(reason, note, block) } }.disabled(reason == nil || requests?.busy == true) } }
    }
}

/// Tells the people behind the app about a post, or about one comment.
struct ContentReport: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    @State private var requests = Requests()
    let post: String?
    let comment: Int64?
    let name: String

    var body: some View {
        NavigationStack {
            ReportForm(title: app.t[comment == nil ? .postReport : .commentReport], name: name, reasons: ReportReason.entries.filter { $0 != .badname }, canBlock: false, requests: requests) { reason, note, _ in
                guard let book = app.core.social else { return }
                requests.run {
                    try await book.reportContent(post: comment == nil ? post : nil, comment: comment.map { KotlinLong(value: $0) }, reason: reason, note: note)
                    dismiss()
                }
            }
            .toolbar { CloseButton() }
            .bar(ground.onSheet)
        }
        .sheetLook(ground)
    }
}

struct AddFriendScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var requests = Requests()
    @State private var mine: String?
    @State private var theirs = ""

    var body: some View {
        let t = app.t
        Board(title: t[.friendAdd]) {
            if let book = app.core.social {
                Problem(requests: requests)
                Section {
                    if let mine {
                        Text(mine).look(.headline).textSelection(.enabled).padding(.vertical, 4)
                        ShareLink(item: t.with(key: .friendCodeText, first: mine)) { Text(t[.share]) }
                    } else {
                        Button(t[.friendMakeCode]) { requests.run { mine = try await book.code() } }.disabled(requests.busy)
                    }
                } footer: { Quiet(t[.friendCodeBody]) }
                Part(t[.friendHaveCode]) {
                    Words(t[.friendCode], text: $theirs).textInputAutocapitalization(.characters).autocorrectionDisabled().monospaced()
                    Button(t[.friendAsk]) {
                        requests.run {
                            try await book.ask(code: theirs)
                            router.back()
                        }
                    }
                    .disabled(requests.busy || theirs.filter { $0.isLetter || $0.isNumber }.count != 10)
                }
            }
        }
    }
}

struct SocialSettingsScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var requests = Requests()
    @State private var name = ""
    @State private var leaving = false

    var body: some View {
        let t = app.t
        Board(title: t[.socialSettings]) {
            if let book = app.core.social, let me = app.social?.me {
                Problem(requests: requests)
                Section {
                    NameField(name: $name)
                    if name.trimmed != me.name { Button(t[.save]) { requests.run { try await book.update(name: name, shares: me.shares) } }.disabled(requests.busy || name.trimmed.count < 2) }
                } footer: { Quiet(t[.socialNameHint]) }
                Section {
                    Toggle(t[.socialShare], isOn: Binding { me.shares } set: { on in requests.run { try await book.update(name: me.name, shares: on) } }).disabled(requests.busy)
                    NotifyToggle(title: t[.newsNotify], note: t[.newsNotifyBody], wanted: Binding { book.notifies } set: { book.notifies = $0 })
                } footer: { Quiet([t[.socialSees], me.minor ? t[.socialMinor] : nil, t[.socialOpen]].compactMap { $0 }.joined(separator: "\n\n")) }
                if let blocked = app.social?.blocked, !blocked.isEmpty {
                    Part(t[.blocked]) {
                        ForEach(blocked, id: \.id) { person in
                            LabeledContent(person.name) { Button(t[.unblock]) { requests.run { try await book.block(person: person.id, active: false) } }.accessibilityLabel("\(t[.unblock]): \(person.name)") }
                        }
                    }
                }
                Section { Button(t[.socialLeave], role: .destructive) { leaving = true }.disabled(requests.busy) }
                    .confirm(t[.socialLeave], t[.socialLeaveBody], action: t[.socialLeave], shown: $leaving) {
                        requests.run {
                            try await book.leave()
                            router.back()
                        }
                    }
            }
        }
        .onAppear { if name.isEmpty { name = app.social?.me?.name ?? "" } }
    }
}

/// Switches a kind of notifications that come from the server. The phone asks for permission when that is still needed.
struct NotifyToggle: View {
    @Environment(AppModel.self) private var app
    @State private var on = false
    @State private var allowed = true
    let title: String
    let note: String
    @Binding var wanted: Bool

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 4) {
            Toggle(title, isOn: Binding { on && allowed } set: { set($0) })
            Quiet(on && !allowed ? t[.notificationsOff] : note)
        }
        .task {
            on = wanted
            allowed = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus == .authorized
        }
    }

    private func set(_ new: Bool) {
        on = new
        wanted = new
        if new { Task { allowed = await Reminders.ask() } }
    }
}
