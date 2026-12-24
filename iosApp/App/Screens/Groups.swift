import CadansCore
import SwiftUI

struct GroupScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: String
    @State private var requests = Requests()
    @State private var feed: FeedModel?

    /// Reading the state makes the screen follow it.
    private var group: FriendGroup? { app.social?.groups.first { $0.id == id } }

    var body: some View {
        let t = app.t
        let group = group
        Page(title: group?.name ?? t[.groups]) {
            Problem(requests: requests)
            if let group, let book = app.core.social {
                if group.joined { content(book, group) } else {
                    Text(t[.groupInvited]).look(.name)
                    Quiet(t[.groupBody]).padding(.vertical, 8)
                    YesNo(yes: t[.challengeJoin], no: t[.declineRequest], enabled: !requests.busy) { yes in
                        requests.run {
                            try await book.answerGroup(group: id, joins: yes)
                            if yes { try await feed?.load() } else { router.back() }
                        }
                    }
                }
            }
        }
        .task { await load() }
        .refreshable { await load() }
    }

    private func load() async {
        guard let book = app.core.social else { return }
        let feed = feed ?? FeedModel(app.core, book, group: id)
        self.feed = feed
        await requests.wait {
            try await book.refresh()
            if book.group(id: id)?.joined == true { try await feed.load() }
        }
    }

    @ViewBuilder
    private func content(_ book: SocialBook, _ group: FriendGroup) -> some View {
        let t = app.t
        NavigationLink(value: Route.groupPeople(id)) { Faces(people: group.people.filter(\.joined)) }.pressable()
        ForEach(book.boards().filter { $0.challenge.group == id && $0.phase != .done }, id: \.challenge.id) { ChallengeCard(board: $0).padding(.vertical, 6) }
        if let me = app.social?.me, !me.suspended {
            Button { router.open(.newChallenge(group: id)) } label: { Label(t[.challengeNew], systemImage: "flag.fill") }.soft().padding(.vertical, 8)
            WritePost(name: me.name, route: .newPost(group: id, challenge: nil))
        }
        if let feed { FeedList(model: feed, book: book, requests: requests) }
    }
}

/// The people of a group as circles that overlap, and how many there are.
private struct Faces: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    let people: [GroupPerson]

    var body: some View {
        HStack(spacing: 14) {
            if !size.isAccessibilitySize {
                HStack(spacing: -14) {
                    ForEach(Array(people.prefix(4).enumerated()), id: \.offset) { index, person in
                        Initial(name: person.name ?? app.t[.somebodyElse]).padding(3).background(ground.field, in: Circle()).zIndex(Double(index))
                    }
                }
            }
            Text(app.t.people(count: Int32(people.count))).look(.name)
            Spacer(minLength: 0)
            Arrow()
        }
        .frame(minHeight: 64)
        .padding(.vertical, 8)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

struct GroupPeopleScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    let id: String
    @State private var requests = Requests()
    @State private var opened: KnownPerson?
    @State private var removing: KnownPerson?
    @State private var leaving = false
    @State private var chosen: Set<String> = []
    @State private var name = ""

    private var group: FriendGroup? { app.social?.groups.first { $0.id == id } }

    var body: some View {
        let t = app.t
        let group = group
        Page(title: group?.name ?? t[.groups]) {
            Problem(requests: requests)
            if let group, let book = app.core.social, let me = app.social?.me { content(book, group, me) }
        }
        .onAppear { if name.isEmpty { name = group?.name ?? "" } }
        .sheet(item: $opened) { PersonSheet(person: $0, requests: requests, more: extras($0)) }
        .confirm(t[.groupRemove], t.with(key: .groupRemoveBody, first: removing?.name ?? ""), action: t[.groupRemove], shown: Binding { removing != nil } set: { if !$0 { removing = nil } }) {
            if let removing { change(removing.id, .remove) }
        }
        .confirm(t[.groupLeave], t[.groupLeaveBody], action: t[.groupLeave], shown: $leaving) {
            guard let book = app.core.social else { return }
            requests.run {
                try await book.answerGroup(group: id, joins: false)
                router.path = router.path.filter { $0 != .groupPeople(id) && $0 != .group(id) }
            }
        }
    }

    @ViewBuilder
    private func content(_ book: SocialBook, _ group: FriendGroup, _ me: SocialMe) -> some View {
        let t = app.t
        Rows(Array(group.people.enumerated()), id: \.offset) { item in row(item.element, me) }
        let left = (app.social?.accepted ?? []).filter { friend in !group.people.contains { $0.id == friend.id } }
        if !left.isEmpty, !me.suspended {
            Block(title: t[.groupInvite]) {
                PickPeople(people: left.map { Person(id: $0.id, name: $0.name) }, chosen: chosen) { chosen = $0 }
                if !chosen.isEmpty {
                    Button(t[.challengeSend]) {
                        requests.run {
                            try await book.invite(group: id, people: chosen)
                            chosen = []
                        }
                    }
                    .filled()
                    .disabled(requests.busy)
                }
            }
        }
        if group.organizer {
            Block(title: t[.groupName]) {
                GroupNameField(name: $name)
                if name.trimmed != group.name { Button(t[.save]) { requests.run { try await book.renameGroup(group: id, name: name) } }.filled().disabled(requests.busy || name.trimmed.count < 2) }
            }
        }
        Button(t[.groupLeave], role: .destructive) { leaving = true }.flush().disabled(requests.busy).padding(.top, 20)
    }

    @ViewBuilder
    private func row(_ person: GroupPerson, _ me: SocialMe) -> some View {
        let t = app.t
        let name = person.id == me.id ? t[.you] : person.name ?? t[.somebodyElse]
        let note = !person.joined ? t[.friendWaiting] : person.organizer ? t[.groupOrganizer] : nil
        if let who = person.id, who != me.id {
            Button { opened = KnownPerson(id: who, name: name, friend: app.social?.friends.first { $0.id == who }) } label: { PersonRow(name: name, note: note) }.pressable()
        } else { PersonRow(name: name, note: note, leads: false) }
    }

    private func extras(_ person: KnownPerson) -> [PersonSheet.Extra] {
        let t = app.t
        guard let group, group.organizer, let member = group.people.first(where: { $0.id == person.id }) else { return [] }
        var list: [PersonSheet.Extra] = []
        if member.organizer { list.append(.init(id: t[.groupUnmakeOrganizer]) { change(person.id, .member) }) } else if member.joined {
            list.append(.init(id: t[.groupMakeOrganizer]) { change(person.id, .organizer) })
        }
        list.append(.init(id: t[.groupRemove]) {
            // The sheet has to be gone before the question can appear.
            Task {
                try? await Task.sleep(for: .milliseconds(600))
                removing = person
            }
        })
        return list
    }

    private func change(_ person: String, _ change: GroupChange) {
        guard let book = app.core.social else { return }
        requests.run { try await book.changePerson(group: id, person: person, change: change) }
    }
}

private struct GroupNameField: View {
    @Environment(AppModel.self) private var app
    @Binding var name: String

    var body: some View {
        Words(app.t[.groupName], text: $name).framed()
            .onChange(of: name) { if name.count > 40 { name = String(name.prefix(40)) } }
    }
}

struct NewGroupScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var requests = Requests()
    @State private var name = ""
    @State private var chosen: Set<String> = []

    var body: some View {
        let t = app.t
        let ready = name.trimmed.count >= 2
        Page(title: t[.groupNew]) {
            Problem(requests: requests)
            GroupNameField(name: $name)
            Quiet(t[.groupBody]).padding(.top, 12)
            Block(title: t[.groupInvite]) { PickPeople(people: (app.social?.accepted ?? []).map { Person(id: $0.id, name: $0.name) }, chosen: chosen) { chosen = $0 } }
            Go(ready ? t.with(key: .createNamed, first: name.trimmed) : t[.groupNew]) {
                guard let book = app.core.social else { return }
                requests.run {
                    let id = try await book.createGroup(name: name, people: chosen)
                    router.replace(.group(id))
                }
            }
            .disabled(!ready || requests.busy)
            .padding(.top, 16)
        }
    }
}

struct NewsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    /// What was new when the page opened keeps its mark until it closes.
    @State private var fresh: Set<Int64> = []

    var body: some View {
        let t = app.t
        let notices = app.social?.notices ?? []
        let calls = app.social == nil ? [] : app.core.social?.calls() ?? []
        let offers = app.social == nil ? [] : app.core.social?.offers() ?? []
        Page(title: t[.news]) {
            Problem(requests: requests)
            if notices.isEmpty, calls.isEmpty, offers.isEmpty { EmptyNote(text: t[.newsNone]) }
            Rows(offers, id: \.id) { offer in
                NavigationLink(value: Route.sentRoutine(offer.id)) { NewsRow(symbol: "dumbbell.fill", text: t.text(offer: offer), at: offer.at, fresh: true) }.pressable()
            }
            if !offers.isEmpty, !(calls.isEmpty && notices.isEmpty) { RuleLine() }
            Rows(calls, id: \.id) { call in
                NavigationLink(value: Route.challenge(call.challenge)) {
                    NewsRow(symbol: call.kind == .done ? "checkmark" : "star.fill", text: t.text(call: call, challenge: app.core.social?.nameOf(call: call) ?? ""), at: call.at, fresh: true)
                }
                .pressable()
            }
            if !calls.isEmpty, !notices.isEmpty { RuleLine() }
            Rows(notices, id: \.id) { notice in
                NavigationLink(value: notice.route) { NewsRow(symbol: notice.symbol, text: t.text(notice: notice), at: notice.at, fresh: fresh.contains(notice.id)) }.pressable()
            }
        }
        .task { await load() }
        .refreshable { await load() }
    }

    private func load() async {
        guard let book = app.core.social else { return }
        fresh.formUnion((app.social?.news ?? []).map(\.id))
        await requests.wait {
            try await book.refresh()
            fresh.formUnion((book.state.value as? SocialState)?.news.map(\.id) ?? [])
            try await book.seenNews()
            News.clear()
        }
    }
}

extension Notice {
    /// The page where somebody can do something with the news.
    var route: Route {
        if let post { return .post(post) }
        if let challenge { return .challenge(challenge) }
        if let group { return .group(group) }
        return .friends
    }

    fileprivate var symbol: String {
        switch kind {
        case .groupinvite: "person.2.fill"
        case .challengeinvite: "flag.fill"
        case .reaction: "hand.thumbsup.fill"
        case .comment: "bubble.left.fill"
        case .proof, .proofyes, .proofno: "checkmark"
        case .breakask, .breakyes, .breakno: "pause.fill"
        default: "person.fill"
        }
    }
}

private struct NewsRow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let symbol: String
    let text: String
    let at: String
    let fresh: Bool

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: symbol).font(.system(size: 18, weight: .bold))
                .foregroundStyle(fresh ? ground.onPop : ground.ink)
                .frame(width: 46, height: 46)
                .background(fresh ? ground.pop : ground.panel, in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(text).look(fresh ? .name : .body).fixedSize(horizontal: false, vertical: true)
                Quiet(app.t.moment(at: at))
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
        }
        .padding(.vertical, 12)
        .frame(minHeight: 72)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}
