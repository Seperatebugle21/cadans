import CadansCore
import SwiftUI

/// Follows the posts for one audience.
@MainActor
@Observable
final class FeedModel {
    private(set) var posts: [Post] = []
    /// Nil until the first page came.
    private(set) var hasOlder: Bool?
    let feed: Feed
    @ObservationIgnored private var subscription: Subscription?

    init(_ core: AppCore, _ book: SocialBook, group: String? = nil, challenge: String? = nil) {
        feed = book.feed(audience: Audience(group: group, challenge: challenge))
        subscription = core.observeFeed(feed: feed) { [weak self] in self?.posts = $0 }
    }

    deinit { subscription?.cancel() }

    func load() async throws {
        try await feed.load()
        hasOlder = feed.hasOlder?.boolValue
    }

    func older() async throws {
        try await feed.older()
        hasOlder = feed.hasOlder?.boolValue
    }
}

/// The first letter of a name on a colour that stays the same for that name.
struct Initial: View {
    @Environment(\.evening) private var evening
    let name: String
    var size: CGFloat = 46

    private static let hues: [Hue] = [.training, .food, .sky, .blush, .health]

    var body: some View {
        let ground = Self.hues[name.utf16.reduce(0) { $0 + Int($1) } % Self.hues.count].ground(evening: evening)
        Text(name.prefix(1).uppercased()).look(size < 40 ? .label : .title)
            .dynamicTypeSize(...DynamicTypeSize.large)
            .foregroundStyle(evening ? ground.onPop : ground.ink)
            .frame(width: size, height: size)
            .background(evening ? ground.pop : ground.field, in: Circle())
            .accessibilityHidden(true)
    }
}

/// The posts for one audience, with the button for older ones.
struct FeedList: View {
    @Environment(AppModel.self) private var app
    let model: FeedModel
    let book: SocialBook
    let requests: Requests

    var body: some View {
        if model.posts.isEmpty, model.hasOlder != nil { Quiet(app.t[.postNone]).padding(.vertical, 12) }
        ForEach(model.posts, id: \.id) { post in PostView(post: post, book: book, requests: requests, feed: model.feed).padding(.vertical, 6) }
        if model.hasOlder == true, !model.posts.isEmpty {
            Button(app.t[.postMore]) { requests.run { try await model.older() } }.soft().disabled(requests.busy).padding(.top, 8)
        }
    }
}

/// One post as a card. Without `feed` it is the page of the post itself.
struct PostView: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var deleting = false
    @State private var reporting = false
    let post: Post
    let book: SocialBook
    let requests: Requests
    var feed: Feed?
    var changed: (Post) -> Void = { _ in }

    var body: some View {
        let t = app.t
        let group = feed?.audience.group == nil ? post.group.flatMap { book.group(id: $0)?.name } : nil
        Panel {
            HStack(spacing: 12) {
                HStack(spacing: 12) {
                    Initial(name: post.name)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(group.map { t.with(key: .postIn, first: post.name, second: $0) } ?? post.name).look(.name)
                        Quiet(t.moment(at: post.at))
                    }
                }
                .accessibilityElement(children: .combine)
                Spacer(minLength: 0)
                MoreMenu(label: "\(t[.more]): \(post.name)") {
                    if post.removable { Button(t[.postDelete], systemImage: "trash", role: .destructive) { deleting = true } } else {
                        Button(t[.postReport], systemImage: "flag") { reporting = true }
                    }
                }
            }
            if !post.body.isEmpty {
                Text(post.body).look(post.body.count < 60 && post.media == nil ? .title : .body).fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading).padding(.top, 6)
            }
            if let card = post.card { CardView(card: card).padding(.top, 6) }
            if let media = post.media {
                MediaView(book: book, media: media, video: post.video, width: post.width?.intValue, height: post.height?.intValue, label: post.video ? t[.videoPlay] : t.with(key: .photoOf, first: post.name))
                    .padding(.top, 6)
            }
            Flow(spacing: 8) {
                ForEach(ReactionKind.entries, id: \.ordinal) { kind in
                    let count = post.reactions[kind]?.intValue ?? 0
                    Pebble(symbol: kind.symbol, count: count, on: post.reacted == kind, label: "\(t.name(value: kind)): \(count)") {
                        requests.run { changed(try await book.react(post: post, kind: kind)) }
                    }
                }
                if feed != nil { Pebble(symbol: "bubble.left.fill", count: Int(post.comments), on: false, label: t.comments(count: post.comments)) { open() } }
            }
            .padding(.top, 6)
        }
        .contentShape(RoundedRectangle(cornerRadius: 30, style: .continuous))
        .onTapGesture { if feed != nil { open() } }
        .confirm(t[.postDelete], t[.postDeleteBody], action: t[.postDelete], shown: $deleting) {
            requests.run {
                try await book.delete(post: post)
                if feed == nil { router.back() }
            }
        }
        .sheet(isPresented: $reporting) { ContentReport(post: post.id, comment: nil, name: post.name) }
    }

    private func open() { router.open(.post(post.id)) }
}

extension ReactionKind {
    fileprivate var symbol: String {
        switch self {
        case .strong: "dumbbell.fill"
        case .heart: "heart.fill"
        default: "hand.thumbsup.fill"
        }
    }
}

/// A small pill with a picture and a number. The picture jumps when it is touched.
private struct Pebble: View {
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var jumps = 0
    let symbol: String
    let count: Int
    let on: Bool
    let label: String
    let action: () -> Void

    var body: some View {
        Button {
            Feel.tap()
            if !still { jumps += 1 }
            action()
        } label: {
            HStack(spacing: 8) {
                Image(systemName: symbol).font(.system(size: 17, weight: .bold)).symbolEffect(.bounce, value: jumps)
                if count > 0 { Text("\(count)").look(.label).monospacedDigit().contentTransition(.numericText(value: Double(count))) }
            }
            .padding(.horizontal, 14)
            .frame(minHeight: 48)
            .foregroundStyle(on ? ground.onAction : ground.ink)
            .background(on ? ground.action : ground.panel, in: Capsule())
            .contentShape(Capsule())
            .animation(still ? nil : .settle, value: on)
        }
        .pressable()
        .accessibilityLabel(label)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// What somebody shows from the app, in the colour of the part it comes from.
struct CardView: View {
    let card: PostCard
    var onRemove: (() -> Void)?

    var body: some View {
        Inside(card: card, onRemove: onRemove)
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .modifier(OnField())
            .painted(hue)
    }

    private var hue: Hue {
        switch card.kind {
        case .record: .food
        case .milestone: .sky
        default: .training
        }
    }

    private struct OnField: ViewModifier {
        @Environment(\.ground) private var ground
        func body(content: Content) -> some View { content.background(ground.field, in: RoundedRectangle(cornerRadius: 24, style: .continuous)) }
    }

    private struct Inside: View {
        @Environment(AppModel.self) private var app
        @Environment(\.ground) private var ground
        let card: PostCard
        let onRemove: (() -> Void)?

        var body: some View {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Headline(card.title, .small)
                    Quiet(app.t.text(card: card))
                }
                .accessibilityElement(children: .combine)
                if let onRemove { IconButton(symbol: "xmark", label: app.t[.remove], strong: true, action: onRemove) } else {
                    Image(systemName: card.kind == .record ? "trophy.fill" : card.kind == .milestone ? "flag.fill" : "dumbbell.fill")
                        .font(.system(size: 22, weight: .bold)).frame(width: 52, height: 52).background(ground.panel, in: Circle()).accessibilityHidden(true)
                }
            }
        }
    }
}

struct PostScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let id: String
    @State private var requests = Requests()
    @State private var post: Post?
    @State private var talk: [Comment] = []
    @State private var gone = false
    @State private var words = ""
    @State private var reporting: Comment?
    @State private var removing: Comment?

    var body: some View {
        let t = app.t
        let post = post ?? app.core.social?.knownPost(id: id)
        Page(title: t[.comments]) {
            Problem(requests: requests)
            if gone { Quiet(t[.postGone]) } else if let book = app.core.social, let post {
                PostView(post: post, book: book, requests: requests) { self.post = $0 }.padding(.bottom, 10)
                // All of them, so that what somebody just wrote is always there. The server sends at most 200.
                Rows(talk, id: \.id) { comment in row(comment, book) }.environment(\.handful, nil)
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) { if let book = app.core.social, post != nil, !gone { writing(book) } }
        .task {
            guard let book = app.core.social else { return }
            await requests.wait { show(try await book.post(id: id)) }
        }
        .sheet(item: $reporting) { ContentReport(post: nil, comment: $0.id, name: $0.name) }
        .confirm(t[.commentDelete], t[.commentDeleteBody], action: t[.commentDelete], shown: Binding { removing != nil } set: { if !$0 { removing = nil } }) {
            guard let book = app.core.social, let comment = removing?.id else { return }
            requests.run { show(try await book.deleteComment(post: id, comment: comment)) }
        }
    }

    private func show(_ found: Post?) {
        withAnimation(.settle) {
            post = found
            talk = found?.talk ?? []
            gone = found == nil
        }
    }

    private func writing(_ book: SocialBook) -> some View {
        HStack(alignment: .bottom, spacing: 10) {
            Words(app.t[.commentHint], text: $words, axis: .vertical).lineLimit(1...5).framed()
                .onChange(of: words) { if words.count > 500 { words = String(words.prefix(500)) } }
            IconButton(symbol: "paperplane.fill", label: app.t[.commentSend], strong: true) {
                requests.run {
                    show(try await book.comment(post: id, body: words))
                    words = ""
                }
            }
            .disabled(requests.busy || words.trimmed.isEmpty)
            .padding(.bottom, 4)
        }
        .frame(maxWidth: pageWidth)
        .padding(.horizontal, pageEdge).padding(.vertical, 10)
        .frame(maxWidth: .infinity)
        .background(ground.field)
    }

    private func row(_ comment: Comment, _ book: SocialBook) -> some View {
        let t = app.t
        return HStack(alignment: .top, spacing: 12) {
            Initial(name: comment.name, size: 36)
            VStack(alignment: .leading, spacing: 2) {
                Text(comment.name).look(.label)
                Text(comment.body).look(.body).fixedSize(horizontal: false, vertical: true)
                Quiet(t.moment(at: comment.at))
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            MoreMenu(label: "\(t[.more]): \(comment.name)") {
                if comment.removable {
                    Button(t[.commentDelete], systemImage: "trash", role: .destructive) { removing = comment }
                } else { Button(t[.commentReport], systemImage: "flag") { reporting = comment } }
            }
        }
        .padding(.vertical, 12)
    }
}

extension Comment: @retroactive Identifiable {}

/// The posts of a challenge. Those of a group stand on the page of the group.
struct PostsScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let challenge: String
    @State private var requests = Requests()
    @State private var model: FeedModel?

    var body: some View {
        Page(title: app.t[.posts]) {
            Problem(requests: requests)
            if let model, let book = app.core.social { FeedList(model: model, book: book, requests: requests) }
        }
        .toolbar { Button(app.t[.postNew], systemImage: "plus") { router.open(.newPost(group: nil, challenge: challenge)) } }
        .task {
            guard model == nil, let book = app.core.social else { return }
            let model = FeedModel(app.core, book, challenge: challenge)
            self.model = model
            await requests.wait { try await model.load() }
        }
        .refreshable { if let model { await requests.wait { try await model.load() } } }
    }
}

struct NewPostScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    let challenge: String?
    @State private var group: String?
    @State private var requests = Requests()
    @State private var picked = Picked()
    @State private var words = ""
    @State private var card: PostCard?
    @State private var choosing = false

    init(group: String?, challenge: String?, card: PostCard?) {
        self.challenge = challenge
        _group = State(initialValue: group)
        _card = State(initialValue: card)
    }

    var body: some View {
        let t = app.t
        let groups = app.social?.groups.filter(\.joined) ?? []
        let places: [String?] = [nil] + groups.map { Optional($0.id) }
        Page(title: t[.postNew]) {
            Problem(requests: requests)
            Words(t[.postHint], text: $words, axis: .vertical).lineLimit(4...12).framed()
                .onChange(of: words) { if words.count > 1000 { words = String(words.prefix(1000)) } }
            if let card {
                CardView(card: card) { withAnimation(.settle) { self.card = nil } }.padding(.top, 16)
                Quiet(t[.postShows]).padding(.top, 8)
            } else {
                Button { choosing = true } label: { Label(t[.postWorkout], systemImage: "dumbbell.fill") }.soft().padding(.top, 16)
            }
            if app.social?.me?.minor == true { Quiet(t[.postNoPhotos]).padding(.top, 16) } else { PickMedia(picked: picked, label: t[.postPhoto]).padding(.top, 8) }
            if challenge == nil, !groups.isEmpty {
                Block(title: t[.postFor]) {
                    Choices(items: places, isOn: { $0 == group }, name: { id in groups.first { $0.id == id }?.name ?? t[.postForFriends] }) { group = $0 }
                }
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Go(t[requests.busy ? .postSending : .postSend], symbol: "paperplane.fill", action: send)
                .disabled(requests.busy || picked.working || (words.trimmed.isEmpty && card == nil && picked.ready == nil))
                .frame(maxWidth: pageWidth)
                .padding(.horizontal, pageEdge).padding(.vertical, 10)
                .frame(maxWidth: .infinity)
                .background(ground.field)
        }
        .sheet(isPresented: $choosing) {
            Drawer {
                Headline(t[.postWorkout], .subhead)
                let cards = app.core.postCards().prefix(8)
                if cards.isEmpty { EmptyNote(text: t[.noHistoryBody]) }
                ForEach(Array(cards.enumerated()), id: \.offset) { _, one in
                    Button {
                        withAnimation(.settle) { card = one }
                        choosing = false
                    } label: { CardView(card: one) }.pressable()
                }
            }
        }
    }

    private func send() {
        guard let book = app.core.social else { return }
        requests.run {
            _ = try await book.publish(body: words, card: card, media: picked.ready?.file, audience: Audience(group: group, challenge: challenge))
            Feel.done()
            router.back()
        }
    }
}
