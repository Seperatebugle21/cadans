import CadansCore
import CoreImage.CIFilterBuiltins
import SwiftUI

/// Two people who stand next to each other: one shows a code and the other scans it. It also works with a message in between.
struct AddFriendScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    /// The code of a link that somebody opened outside the app.
    let given: String?
    @State private var requests = Requests()
    @State private var mine: FriendCode?
    @State private var theirs = ""
    @State private var scanning = false
    @State private var wrong = false
    @State private var friend: String?

    var body: some View {
        let t = app.t
        Page(title: t[.friendAdd]) {
            if let book = app.core.social { content(book) } else { EmptyNote(title: t[.noCloudTitle], text: t[.noCloudBody]) }
        }
        .task {
            if let given, theirs.isEmpty { theirs = given }
            guard let book = app.core.social, book.signedIn, app.social?.me == nil else { return }
            await requests.wait { try await book.refresh() }
        }
        .sheet(isPresented: $scanning) { ScannerSheet(square: true, onCode: scanned) }
    }

    @ViewBuilder
    private func content(_ book: SocialBook) -> some View {
        let t = app.t
        if !book.signedIn {
            EmptyNote(title: t[.socialNeedsAccount], text: t[.socialIntro], action: t[.account]) { router.open(.account) }
        } else {
            Problem(requests: requests)
            if let state = app.social {
                if state.me == nil { Join(book: book, requests: requests) } else {
                    // Whoever used the code stands here at once, so nobody has to look for the question on another page.
                    ForEach(state.asking, id: \.id) { person in
                        PersonAsks(name: person.name, what: t[.friendAsks], yes: t[.acceptRequest], enabled: !requests.busy) { yes in
                            requests.run {
                                try await book.answer(person: person.id, agrees: yes)
                                if yes { friend = person.name }
                            }
                        }
                    }
                    if let friend { Text(t.with(key: .noticeFriendYes, first: friend)).look(.name).padding(.vertical, 8) }
                    own(book)
                    other(book)
                }
            }
        }
    }

    @ViewBuilder
    private func own(_ book: SocialBook) -> some View {
        let t = app.t
        if let mine {
            OwnCode(book: book, code: mine, enabled: !requests.busy) { make(book) }.padding(.top, 8)
        } else {
            VStack(alignment: .leading, spacing: 12) {
                Text(t[.friendCodeBody]).fixedSize(horizontal: false, vertical: true)
                Button(t[.friendMakeCode]) { make(book) }.filled().disabled(requests.busy)
            }
            .padding(.top, 8)
        }
    }

    private func other(_ book: SocialBook) -> some View {
        let t = app.t
        return Block(title: t[.friendHaveCode]) {
            VStack(alignment: .leading, spacing: 12) {
                Button {
                    wrong = false
                    scanning = true
                } label: { Label(t[.friendScan], systemImage: "qrcode.viewfinder") }
                    .soft()
                    .disabled(requests.busy)
                if wrong { Text(t[.friendScanWrong]).look(.label).foregroundStyle(ground.error) }
                Words(t[.friendCode], text: $theirs)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .accessibilityIdentifier("friend-code")
                    .framed()
                    .onChange(of: theirs) {
                        // A whole message can stand here too. Somebody who types it has not come to the code yet.
                        if theirs.count > 11 { theirs = book.codeIn(text: theirs) ?? String(theirs.prefix(200)) }
                    }
                Button(t[.friendAsk]) { ask(book, theirs) }.filled().disabled(requests.busy || book.codeIn(text: theirs) == nil)
            }
        }
    }

    private func make(_ book: SocialBook) { requests.run { mine = try await book.code() } }

    private func ask(_ book: SocialBook, _ code: String) {
        requests.run {
            try await book.ask(code: code)
            Feel.done()
            router.back()
        }
    }

    private func scanned(_ text: String) {
        scanning = false
        guard let book = app.core.social else { return }
        guard let code = book.codeIn(text: text) else { return wrong = true }
        theirs = code
        // The page can only close once the camera has gone.
        Task {
            try? await Task.sleep(for: .milliseconds(450))
            ask(book, code)
        }
    }
}

/// The code as a picture and in letters, with how long it still works.
private struct OwnCode: View {
    @Environment(AppModel.self) private var app
    let book: SocialBook
    let code: FriendCode
    let enabled: Bool
    let onNew: () -> Void
    @State private var left: Int32?

    var body: some View {
        let t = app.t
        let left = left ?? book.secondsLeft(code: code)
        VStack(spacing: 12) {
            if left == 0 {
                Text(t[.friendCodeOver]).look(.name)
                Button(t[.friendCodeNew], action: onNew).filled().disabled(!enabled)
            } else {
                Squares(content: code.link).frame(maxWidth: 300).accessibilityLabel(t[.friendCodePicture])
                VStack(spacing: 2) {
                    Text(code.text).font(.system(.title, design: .monospaced, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.5).textSelection(.enabled)
                    Quiet(t.with(key: .friendCodeLeft, first: t.clock(seconds: left)))
                }
                Flow(spacing: 10) {
                    ShareLink(item: t.with(key: .friendCodeText, first: code.text)) { Text(t[.share]) }.filled()
                    Button(t[.friendCodeNew], action: onNew).soft().disabled(!enabled)
                }
                .fixedSize()
            }
        }
        .frame(maxWidth: .infinity)
        .task(id: code) { await follow() }
    }

    private func follow() async {
        left = book.secondsLeft(code: code)
        while let now = left, now > 0 {
            try? await Task.sleep(for: .seconds(1))
            if Task.isCancelled { return }
            left = book.secondsLeft(code: code)
            // Asks now and then whether somebody used it. It costs almost nothing, and without a connection it just waits.
            if now % 4 == 0 { try? await book.peek() }
        }
    }
}

/// A QR code. Always dark on white, because not every camera reads the other way around.
struct Squares: View {
    let content: String

    var body: some View {
        Group {
            if let picture = Self.picture(of: content) { Image(decorative: picture, scale: 1).interpolation(.none).resizable() } else { Color.white }
        }
        .aspectRatio(1, contentMode: .fit)
        .padding(24)
        .background(.white, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
        .accessibilityElement()
        .accessibilityAddTraits(.isImage)
    }

    static func picture(of content: String) -> CGImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(content.utf8)
        filter.correctionLevel = "M"
        guard let image = filter.outputImage else { return nil }
        return CIContext().createCGImage(image, from: image.extent)
    }
}
