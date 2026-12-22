import CadansCore
import SwiftUI

struct FriendsScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var requests = Requests()
    @State private var person: KnownPerson?

    var body: some View {
        Form {
            if let book = app.core.social { content(book) } else { EmptyNote(title: app.t[.noCloudTitle], text: app.t[.noCloudBody]) }
        }
        .navigationTitle(app.t[.friends])
        .navigationBarTitleDisplayMode(.inline)
        .task { if let book = app.core.social, book.signedIn { await requests.wait { try await book.refresh() } } }
        .sheet(item: $person) { PersonSheet(person: $0, requests: requests) }
    }

    @ViewBuilder
    private func content(_ book: SocialBook) -> some View {
        let t = app.t
        if !book.signedIn {
            EmptyNote(title: t[.socialNeedsAccount], text: t[.socialIntro], action: t[.account]) { router.open(.account) }
        } else {
            Problem(requests: requests)
            if let state = app.social {
                if let me = state.me { Overview(book: book, state: state, me: me, requests: requests, person: $person) } else { Join(book: book, requests: requests) }
            } else if requests.problem != nil {
                Button(t[.retry]) { requests.run { try await book.refresh() } }
            } else { ProgressView() }
        }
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
        Section {
            Text(t[.socialIntro])
            Text(t[.socialSees])
            if minor { Text(t[.socialMinor]) }
        } footer: { Text(t[.socialOpen]) }
        Section {
            NameField(name: $name)
            Button(t[.socialJoin]) { requests.run { try await book.join(name: name) } }.disabled(requests.busy || name.trimmed.count < 2)
        } footer: { Text(t[.socialNameHint]) }
    }
}

private struct NameField: View {
    @Environment(AppModel.self) private var app
    @Binding var name: String

    var body: some View {
        TextField(app.t[.socialName], text: $name)
            .textInputAutocapitalization(.words)
            .onChange(of: name) { name = String(name.prefix(30)) }
    }
}

private struct Overview: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let book: SocialBook
    let state: SocialState
    let me: SocialMe
    let requests: Requests
    @Binding var person: KnownPerson?

    var body: some View {
        let t = app.t
        ForEach(state.decisions, id: \.id) { DecisionSection(book: book, decision: $0, requests: requests) }
        if !state.asking.isEmpty {
            Section(t[.friendAsks]) {
                ForEach(state.asking, id: \.id) { friend in
                    VStack(alignment: .leading, spacing: 8) {
                        Text(friend.name)
                        Answer(yes: t[.acceptRequest], no: t[.declineRequest], enabled: !requests.busy) { yes in requests.run { try await book.answer(person: friend.id, agrees: yes) } }
                    }
                }
            }
        }
        Section(t[.challenges]) {
            let boards = book.boards()
            ForEach(boards, id: \.challenge.id) { board in
                if board.challenge.joined {
                    NavigationLink(value: Route.challenge(board.challenge.id)) { ChallengeEntry(board: board) }
                } else {
                    invitation(board)
                }
            }
            if boards.isEmpty { Quiet(t[.challengesNone]) }
            if !state.accepted.isEmpty, !me.suspended { NavigationLink(value: Route.newChallenge) { Label(t[.challengeNew], systemImage: "plus") } }
        }
        Section(t[.friends]) {
            ForEach(state.accepted + state.waiting, id: \.id) { friend in
                Button { person = KnownPerson(id: friend.id, name: friend.name, friend: friend) } label: {
                    Entry(title: friend.name, note: friend.state == .waiting ? t[.friendWaiting] : friend.muted ? t[.friendMuted] : nil)
                }
            }
            if state.accepted.isEmpty, state.waiting.isEmpty { Quiet(t[.friendNone]) }
            if !me.suspended { NavigationLink(value: Route.addFriend) { Label(t[.friendAdd], systemImage: "person.badge.plus") } }
        }
        Section(t[.moments]) {
            if state.moments.isEmpty { Quiet(t[.momentsNone]) }
            ForEach(state.moments, id: \.id) { MomentRow(moment: $0, mine: $0.person == me.id, book: book, requests: requests) }
        }
        Section { NavigationLink(value: Route.socialSettings) { Label(t[.socialSettings], systemImage: "eye") } }
    }

    private func invitation(_ board: ChallengeBoard) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 8) {
            Entry(title: t.title(challenge: board.challenge), note: "\(t.with(key: .challengeInvite, first: board.challenge.by ?? t[.somebodyElse])) · \(t.period(board: board))")
            Quiet(t[.challengeSees])
            Answer(yes: t[.challengeJoin], no: t[.declineRequest], enabled: !requests.busy && !me.suspended) { yes in
                requests.run { try await book.respond(challenge: board.challenge.id, joins: yes) }
            }
        }
    }
}

private struct Answer: View {
    let yes: String
    let no: String
    let enabled: Bool
    let onAnswer: (Bool) -> Void

    var body: some View {
        HStack(spacing: 12) {
            Button(yes) { onAnswer(true) }.buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent)
            Button(no) { onAnswer(false) }.buttonStyle(.bordered)
        }
        .disabled(!enabled)
    }
}

private struct ChallengeEntry: View {
    @Environment(AppModel.self) private var app
    let board: ChallengeBoard

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Entry(title: app.t.title(challenge: board.challenge), note: app.t.period(board: board))
            if board.phase == .running, board.challenge.target != nil {
                Meter(value: board.progress?.doubleValue ?? 0, goal: 1, color: Palette.move, label: board.progressText(app.t)).padding(.bottom, 8)
            }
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
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(mine ? t[.you] : moment.name)
                Quiet(t.text(moment: moment))
                if mine, moment.cheers > 0 { Quiet(t.with(key: .cheeredBy, first: Int(moment.cheers))) }
            }
            Spacer(minLength: 8)
            if !mine {
                Button(t[.cheer], systemImage: moment.cheered ? "hand.thumbsup.fill" : "hand.thumbsup") { requests.run { try await book.cheer(moment: moment.id, active: !moment.cheered) } }
                    .labelStyle(.iconOnly)
                    .buttonStyle(.borderless)
                    .frame(minWidth: 44, minHeight: 44)
                    .disabled(requests.busy)
                    .accessibilityLabel("\(t[.cheer]): \(moment.name)")
                    .accessibilityAddTraits(moment.cheered ? .isSelected : [])
            }
        }
    }
}

private struct DecisionSection: View {
    @Environment(AppModel.self) private var app
    let book: SocialBook
    let decision: Decision
    let requests: Requests
    @State private var objecting = false
    @State private var note = ""

    var body: some View {
        let t = app.t
        let until = book.until(decision: decision)
        Section {
            Text(t.with(key: .decisionReason, first: decision.reason))
            if let until { Quiet(t.with(key: .challengeLastDay, first: t.date(day: until))) }
            if let answer = decision.answer {
                Text(t.with(key: decision.overturned?.boolValue == true ? .decisionOver : .decisionStands, first: answer))
            } else if decision.appealed {
                Quiet(t[.decisionWaiting])
            } else if objecting {
                TextField(t[.decisionObjectHint], text: $note, axis: .vertical).lineLimit(3...8)
                Button(t[.send]) { requests.run { try await book.appeal(decision: decision.id, note: note) } }.disabled(requests.busy || note.trimmed.count < 10)
            }
            if !decision.appealed, !objecting { Button(t[.decisionObject]) { objecting = true } }
            if until == nil || decision.answer != nil { Button(t[.understood]) { requests.run { try await book.seen(decision: decision.id) } }.disabled(requests.busy) }
        } header: { Text(t.name(value: decision.kind)).foregroundStyle(Palette.danger) }
    }
}

/// [friend] is nil for somebody known from a challenge only.
struct KnownPerson: Identifiable {
    let id: String
    let name: String
    let friend: Friend?
}

/// Everything somebody can do about another person.
struct PersonSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let person: KnownPerson
    let requests: Requests
    @State private var removing = false
    @State private var blocking = false

    var body: some View {
        let t = app.t
        NavigationStack {
            Form {
                if let friend = person.friend {
                    Section {
                        Button(t[friend.muted ? .friendUnmute : .friendMute]) { leave { try await $0.mute(person: person.id, active: !friend.muted) } }
                        Button(t[.friendRemove], role: .destructive) { removing = true }
                    }
                }
                Section {
                    Button(t[.blockPerson], role: .destructive) { blocking = true }
                    NavigationLink(t[.reportPerson]) { ReportForm(name: person.name) { reason, note, block in leave { try await $0.report(person: person.id, reason: reason, note: note, block: block) } } }
                }
            }
            .navigationTitle(person.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { CloseButton() }
            .confirm(t[.friendRemove], t.with(key: .friendRemoveBody, first: person.name), action: t[.friendRemove], shown: $removing) { leave { try await $0.answer(person: person.id, agrees: false) } }
            .confirm(t[.blockPerson], t.with(key: .blockBody, first: person.name), action: t[.blockPerson], shown: $blocking) { leave { try await $0.block(person: person.id, active: true) } }
        }
        .presentationDetents([.medium, .large])
    }

    private func leave(_ action: @escaping (SocialBook) async throws -> Void) {
        guard let book = app.core.social else { return }
        dismiss()
        requests.run { try await action(book) }
    }
}

private struct ReportForm: View {
    @Environment(AppModel.self) private var app
    let name: String
    let onSend: (ReportReason, String, Bool) -> Void
    @State private var reason: ReportReason?
    @State private var note = ""
    @State private var block = true

    var body: some View {
        let t = app.t
        Form {
            Section {
                Picker(t[.reportPerson], selection: $reason) {
                    ForEach(ReportReason.entries, id: \.ordinal) { Text(t.name(value: $0)).tag(Optional($0)) }
                }
                .pickerStyle(.inline).labelsHidden()
            } footer: { Text(t.with(key: .reportPersonBody, first: name)) }
            Section {
                TextField(t[.reportNote], text: $note, axis: .vertical).lineLimit(2...6)
                Toggle(t[.reportBlockToo], isOn: $block)
            }
        }
        .navigationTitle(t[.reportPerson])
        .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t[.send]) { if let reason { onSend(reason, note, block) } }.disabled(reason == nil) } }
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
        Form {
            if let book = app.core.social {
                Problem(requests: requests)
                Section {
                    if let mine {
                        Text(mine).font(.title.monospaced()).textSelection(.enabled).padding(.vertical, 4)
                        ShareLink(item: t.with(key: .friendCodeText, first: mine)) { Text(t[.share]) }
                    } else {
                        Button(t[.friendMakeCode]) { requests.run { mine = try await book.code() } }.disabled(requests.busy)
                    }
                } footer: { Text(t[.friendCodeBody]) }
                Section(t[.friendHaveCode]) {
                    TextField(t[.friendCode], text: $theirs).textInputAutocapitalization(.characters).autocorrectionDisabled().monospaced()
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
        .navigationTitle(t[.friendAdd])
        .navigationBarTitleDisplayMode(.inline)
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
        Form {
            if let book = app.core.social, let me = app.social?.me {
                Problem(requests: requests)
                Section {
                    NameField(name: $name)
                    if name.trimmed != me.name { Button(t[.save]) { requests.run { try await book.update(name: name, shares: me.shares) } }.disabled(requests.busy || name.trimmed.count < 2) }
                } footer: { Text(t[.socialNameHint]) }
                Section {
                    Toggle(t[.socialShare], isOn: Binding { me.shares } set: { on in requests.run { try await book.update(name: me.name, shares: on) } }).disabled(requests.busy)
                } footer: { Text([t[.socialSees], me.minor ? t[.socialMinor] : nil, t[.socialOpen]].compactMap { $0 }.joined(separator: "\n\n")) }
                if let blocked = app.social?.blocked, !blocked.isEmpty {
                    Section(t[.blocked]) {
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
        .navigationTitle(t[.socialSettings])
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { if name.isEmpty { name = app.social?.me?.name ?? "" } }
    }
}
