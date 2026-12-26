import CadansCore
import SwiftUI

// The pages for who runs the app. The server checks at every request who asks. Nothing on them is stored on the phone.

/// Where the notification about what waits leads.
struct DeveloperScreen: View {
    @Environment(AppModel.self) private var app

    var body: some View { Board(title: app.t[.developer]) { DeveloperPart(title: nil) } }
}

/// At the bottom of the settings, and only for who runs the app. The server checks that again at every request.
struct DeveloperPart: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let title: String?
    @State private var open: AdminState?

    var body: some View {
        if app.social?.moderator == true, let admin = app.core.admin, admin.allowed {
            Section { rows(admin) } header: { if let title { Text(title).look(.name).textCase(nil) } }
                .task { await look(admin) }
            Section {
                NotifyToggle(title: app.t[.adminNotify], note: app.t.with(key: .adminNotifyBody, first: Int(AdminBook.companion.AGAIN_HOURS)), wanted: Binding { admin.notifies } set: { admin.notifies = $0 })
            }
        }
    }

    @ViewBuilder
    private func rows(_ admin: AdminBook) -> some View {
        let t = app.t
        let waiting = admin.waiting()
        ForEach(waiting?.problems ?? [], id: \.ordinal) { Text(t.name(value: $0)).foregroundStyle(ground.error).fixedSize(horizontal: false, vertical: true) }
        if admin.ready {
            SettingLink(route: .adminReports, title: .adminReports, symbol: "flag", note: count((open?.reports.count ?? 0) + (open?.appeals.count ?? 0)))
            SettingLink(route: .adminFeedback, title: .adminFeedback, symbol: "text.bubble", note: count(open?.feedback.count ?? 0))
            SettingLink(route: .adminProducts, title: .adminProducts, symbol: "barcode.viewfinder", note: count(Int(waiting?.products ?? 0)))
            SettingLink(route: .adminPeople, title: .adminPeople, symbol: "person.3")
            SettingLink(route: .adminLetIn, title: .adminLetIn, symbol: "key")
            SettingLink(route: .adminServer, title: .adminServer, symbol: "server.rack")
        }
    }

    private func count(_ number: Int) -> String? { number == 0 ? nil : app.t.with(key: .adminOpen, first: number) }

    private func look(_ admin: AdminBook) async {
        open = admin.now
        // Who sees this part has seen what waits.
        admin.looked()
        News.clear(News.desk)
        guard admin.ready else { return }
        // The pages themselves say what is wrong.
        try? await admin.refresh()
        open = admin.now
    }
}

/// What people typed over from a label. An admin compares it, corrects it where needed, and then everybody finds it.
struct AdminProductsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var open: [AskedProduct]?
    @State private var changing: AskedProduct?

    var body: some View {
        let t = app.t
        Page(title: t[.adminProducts]) {
            Quiet(t[.adminProductsBody]).padding(.bottom, 12)
            Problem(requests: requests)
            if let open {
                if open.isEmpty { Quiet(t[.adminProductsNone]) }
                ForEach(open, id: \.id) { product in panel(product, t).padding(.bottom, 12) }
            }
        }
        .task {
            guard let admin = app.core.admin else { return }
            await requests.wait { open = try await admin.products() }
        }
        .sheet(item: $changing) { product in
            FoodForm(title: t[.adminApprove], barcode: product.code, full: true, start: product.food, shares: false) { made in
                settle { try await $0.approve(product: product, name: made.name, brand: made.brand, nutrients: made.amounts, serving: made.serving?.boxed) }
            }
        }
    }

    private func panel(_ product: AskedProduct, _ t: Texts) -> some View {
        Panel {
            Text(product.name).look(.name)
            Quiet([product.brand, product.code, t.moment(at: product.at)].compactMap { $0 }.joined(separator: " · "))
            ForEach(Nutrient.entries.filter { product.nutrients[$0] != nil }, id: \.ordinal) { nutrient in
                Line(label: t.name(value: nutrient), value: "\(t.number(value: product.nutrients[nutrient] ?? 0, decimals: 1)) \(nutrient.unit)")
            }
            if let serving = product.serving?.doubleValue { Line(label: t[.servingWeight], value: "\(t.number(value: serving, decimals: 1)) g") }
            Flow(spacing: 10) {
                Button(t[.adminApprove]) {
                    settle { try await $0.approve(product: product, name: product.name, brand: product.brand, nutrients: product.nutrients, serving: product.serving) }
                }
                .filled()
                Button(t[.edit]) { changing = product }.soft()
                Button(t[.adminRefuse]) { settle { try await $0.refuse(product: product) } }.soft()
            }
            .disabled(requests.busy)
            .padding(.top, 6)
        }
    }

    private func settle(_ action: @escaping (AdminBook) async throws -> Void) {
        guard let admin = app.core.admin else { return }
        requests.run {
            try await action(admin)
            let left = try await admin.products()
            withAnimation(.settle) { open = left }
            // This phone then finds it at once.
            try? await app.core.products.keepUp()
        }
    }
}

extension AskedProduct: @retroactive Identifiable {}

struct AdminReportsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var open: AdminState?

    var body: some View {
        let t = app.t
        Page(title: t[.adminReports]) {
            Problem(requests: requests)
            if let open, let admin = app.core.admin, let social = app.core.social {
                if open.reports.isEmpty { Quiet(t[.adminReportsNone]) }
                ForEach(open.reports, id: \.id) { report in
                    ReportPanel(social: social, report: report, requests: requests) { kind, reason, days in
                        try await admin.decide(report: report.id, kind: kind, reason: reason, days: Int32(days))
                        read(admin)
                    }
                    .padding(.bottom, 12)
                }
                if !open.appeals.isEmpty { Heading(title: t[.adminAppeals]) }
                ForEach(open.appeals, id: \.id) { appeal in
                    AppealPanel(social: social, appeal: appeal, requests: requests) { overturn, answer in
                        try await admin.answer(appeal: appeal.id, overturn: overturn, answer: answer)
                        read(admin)
                    }
                    .padding(.bottom, 12)
                }
            }
        }
        .task {
            guard let admin = app.core.admin else { return }
            read(admin)
            await requests.wait { try await admin.refresh() }
            read(admin)
        }
    }

    private func read(_ admin: AdminBook) { withAnimation(.settle) { open = admin.now } }
}

extension AdminBook {
    /// What was open the last time somebody looked.
    var now: AdminState? { state.value as? AdminState }
}

private struct ReportPanel: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let social: SocialBook
    let report: OpenReport
    let requests: Requests
    let decide: (DecisionKind?, String, Int) async throws -> Void
    @State private var chosen: DecisionKind?

    var body: some View {
        let t = app.t
        Panel {
            Text(report.name).look(.name)
            Quiet("\(t.name(value: report.reason)) · \(t.moment(at: report.at))")
            if let now = report.nameNow, now != report.name { Quiet(t.with(key: .adminNameNow, first: now)) }
            Reported(social: social, quote: report.quote, media: report.media, video: report.video)
            if !report.note.isEmpty { Quiet(report.note) }
            if report.minor { Text(t[.adminMinor]).look(.label).foregroundStyle(ground.error) }
            if report.earlier > 0 || report.decisions > 0 { Quiet(t.with(key: .adminEarlier, first: report.earlier, second: report.decisions)) }
            if report.gone { Quiet(t[.adminGone]) }
            if let chosen {
                Decide(kind: chosen, requests: requests, onCancel: { choose(nil) }) { try await decide(chosen, $0, $1) }
            } else {
                Flow(spacing: 10) {
                    ForEach(report.choices, id: \.ordinal) { kind in
                        if kind == .removal { Button(t.choice(kind: kind)) { choose(kind) }.filled() } else { Button(t.choice(kind: kind)) { choose(kind) }.soft() }
                    }
                    Button(t[.adminNothingWrong]) { requests.run { try await decide(nil, "", 0) } }.soft()
                }
                .disabled(requests.busy)
                .padding(.top, 6)
            }
        }
    }

    private func choose(_ kind: DecisionKind?) { withAnimation(.settle) { chosen = kind } }
}

/// The text or picture that it is about, as it was at that moment.
private struct Reported: View {
    @Environment(AppModel.self) private var app
    let social: SocialBook
    let quote: String?
    let media: String?
    let video: Bool

    var body: some View {
        if let quote, !quote.isEmpty { Text("“\(quote)”").fixedSize(horizontal: false, vertical: true) }
        if let media { MediaView(book: social, media: media, video: video, width: nil, height: nil, label: app.t[video ? .videoPlay : .postPhoto]) }
    }
}

/// The person who it is about reads the reason, so it can be changed before it goes.
private struct Decide: View {
    @Environment(AppModel.self) private var app
    let kind: DecisionKind
    let requests: Requests
    let onCancel: () -> Void
    let send: (String, Int) async throws -> Void
    @State private var reason = ""
    @State private var days = 7

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 10) {
            if kind == .suspension { CountStepper(title: t[.adminDays], value: days, range: 1...365) { days = $0 } }
            Reason(label: t[.adminReason], text: $reason)
            Flow(spacing: 10) {
                Button(t.choice(kind: kind)) {
                    requests.run {
                        try await send(reason, days)
                        onCancel()
                    }
                }
                .filled().disabled(requests.busy || !Reason.fits(reason))
                Button(t[.cancel], action: onCancel).soft()
            }
        }
        .padding(.top, 6)
        .onAppear { if reason.isEmpty { reason = t.reason(kind: kind) } }
    }
}

private struct Reason: View {
    @Environment(AppModel.self) private var app
    let label: String
    @Binding var text: String

    static func fits(_ text: String) -> Bool { text.trimmed.count >= Int(AdminBook.companion.SHORTEST_REASON) }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Quiet(label).accessibilityHidden(true)
            Words(label, text: $text, axis: .vertical).lineLimit(3...8).framed()
                .onChange(of: text) { _, new in if new.count > 1000 { text = String(new.prefix(1000)) } }
            if !Self.fits(text) { Quiet(app.t.with(key: .adminShort, first: AdminBook.companion.SHORTEST_REASON)) }
        }
    }
}

private struct AppealPanel: View {
    @Environment(AppModel.self) private var app
    let social: SocialBook
    let appeal: OpenAppeal
    let requests: Requests
    let send: (Bool, String) async throws -> Void
    @State private var answer = ""

    var body: some View {
        let t = app.t
        Panel {
            Text(t.name(value: appeal.kind)).look(.name)
            Quiet(t.moment(at: appeal.at))
            Quiet(t.with(key: .decisionReason, first: appeal.reason))
            Reported(social: social, quote: appeal.quote, media: appeal.media, video: appeal.video)
            Text(appeal.appeal).fixedSize(horizontal: false, vertical: true)
            Reason(label: t[.adminAnswer], text: $answer)
            Flow(spacing: 10) {
                Button(t[.adminStands]) { requests.run { try await send(false, answer) } }.soft()
                Button(t[.adminTakeBack]) { requests.run { try await send(true, answer) } }.soft()
            }
            .disabled(requests.busy || !Reason.fits(answer))
            .padding(.top, 6)
        }
    }
}

struct AdminFeedbackScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.openURL) private var openURL
    @State private var requests = Requests()
    @State private var open: [OpenFeedback]?

    var body: some View {
        let t = app.t
        Page(title: t[.adminFeedback]) {
            Problem(requests: requests)
            if let open, let admin = app.core.admin {
                if open.isEmpty { Quiet(t[.adminFeedbackNone]) }
                ForEach(open, id: \.id) { feedback in
                    Panel {
                        let trouble = Trouble.companion.ofMessage(message: feedback.message, about: feedback.about)
                        Text(trouble.map { t.title(trouble: $0) } ?? t.name(value: feedback.kind)).look(.name)
                        Quiet(t.moment(at: feedback.at))
                        if let trouble { TroubleLines(trouble: trouble) } else { Text(feedback.message).fixedSize(horizontal: false, vertical: true) }
                        Quiet([feedback.about, feedback.email].compactMap { $0 }.joined(separator: "\n"))
                        Flow(spacing: 10) {
                            if let email = feedback.email, let url = URL(string: "mailto:\(email)?subject=Cadans") { Button(t[.adminMail]) { openURL(url) }.soft() }
                            Button(t[.done]) {
                                requests.run {
                                    try await admin.close(feedback: feedback.id)
                                    read(admin)
                                }
                            }
                            .soft().disabled(requests.busy)
                        }
                        .padding(.top, 6)
                    }
                    .padding(.bottom, 12)
                }
            }
        }
        .task {
            guard let admin = app.core.admin else { return }
            read(admin)
            await requests.wait { try await admin.refresh() }
            read(admin)
        }
    }

    private func read(_ admin: AdminBook) { withAnimation(.settle) { open = admin.now?.feedback } }
}

struct AdminPeopleScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var search = ""
    @State private var people: [Member]?
    @State private var more = false
    /// As many people as the server sends at once.
    private static let page = 50

    var body: some View {
        let t = app.t
        Page(title: t[.adminPeople]) {
            Words(t[.adminSearch], text: $search).framed()
                .autocorrectionDisabled().textInputAutocapitalization(.never).submitLabel(.search)
                .onSubmit { load(next: false) }
            Button(t[.search]) { load(next: false) }.soft().disabled(requests.busy).padding(.vertical, 10)
            Problem(requests: requests)
            if people?.isEmpty == true { Quiet(t[.adminPeopleNone]) }
            Rows(people ?? [], id: \.id) { member in Leads(.adminPerson(member.id), t.name(member: member), note: t.about(member: member)) }
            if more { Button(t[.more]) { load(next: true) }.flush().disabled(requests.busy) }
            Quiet(t[.adminCannotSee]).padding(.top, 16)
        }
        .onAppear { if people == nil { load(next: false) } }
    }

    private func load(next: Bool) {
        guard let admin = app.core.admin else { return }
        requests.run {
            let before = next ? people ?? [] : []
            let page = try await admin.people(search: search, skip: Int32(before.count))
            more = page.count == Self.page
            withAnimation(.settle) { people = before + page.filter { new in !before.contains { $0.id == new.id } } }
        }
    }
}

struct AdminPersonScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var member: Member?
    @State private var pausing = false
    @State private var confirming = false
    @State private var said: String?
    let id: String

    var body: some View {
        let t = app.t
        Page(title: member.map { t.name(member: $0) } ?? t[.adminPeople]) {
            Problem(requests: requests)
            if let member, let admin = app.core.admin {
                VStack(alignment: .leading, spacing: 4) {
                    if member.name != nil, let email = member.email { Text(email).textSelection(.enabled) }
                    ForEach(t.notes(member: member), id: \.self) { Quiet($0) }
                }
                .padding(.bottom, 12)
                ForEach(Array(t.facts(member: member).enumerated()), id: \.offset) { _, fact in
                    Line(label: (fact.first as String?) ?? "", value: (fact.second as String?) ?? "")
                    RuleLine()
                }
                if let said { Text(said).padding(.top, 12) }
                if member.locked, !admin.isMe(member: member) { LetIn(admin: admin, member: member, requests: requests) { change($0) }.padding(.top, 20) }
                Flow(spacing: 10) {
                    if !member.confirmed { Button(t[.adminConfirm]) { confirming = true }.soft() }
                    if member.hasPassword {
                        Button(t[.adminPassword]) {
                            requests.run {
                                try await admin.mailPassword(member: member)
                                said = t.with(key: .adminPasswordSent, first: member.email ?? "")
                            }
                        }
                        .soft()
                    }
                    if member.paused != nil {
                        Button(t[.adminResume]) { requests.run { change(try await admin.resume(member: member)) } }.soft()
                    } else if member.name != nil, !member.helper, !pausing {
                        Button(t.choice(kind: .suspension)) { withAnimation(.settle) { pausing = true } }.soft()
                    }
                }
                .disabled(requests.busy)
                .padding(.top, 20)
                if pausing {
                    Decide(kind: .suspension, requests: requests, onCancel: { withAnimation(.settle) { pausing = false } }) { reason, days in
                        change(try await admin.pause(member: member, reason: reason, days: Int32(days)))
                    }
                }
                Quiet(t[.adminCannotSee]).padding(.top, 20)
            }
        }
        .confirm(t[.adminConfirm], t[.adminConfirmBody], action: t[.adminConfirm], shown: $confirming) {
            guard let admin = app.core.admin, let member else { return }
            requests.run { change(try await admin.confirm(member: member)) }
        }
        .task {
            guard let admin = app.core.admin else { return }
            if member == nil { member = admin.known(id: id) }
            await requests.wait { if let found = try await admin.person(id: id) { change(found) } }
        }
    }

    private func change(_ new: Member) { withAnimation(.settle) { member = new } }
}

/// The way back for somebody without a code. First it says who it is, and what is lost.
private struct LetIn: View {
    @Environment(AppModel.self) private var app
    let admin: AdminBook
    let member: Member
    let requests: Requests
    let onDone: (Member) -> Void
    @State private var asking = false

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 10) {
            Quiet(t[.adminLetInBody])
            Button(t[.adminLetInGo]) { asking = true }.filled().disabled(requests.busy)
        }
        .confirm(t[.adminLetInGo], t.with(key: member.kept ? .adminLetInMail : .adminLetInSure, first: t.name(member: member)), action: t[.adminLetInGo], shown: $asking) {
            requests.run {
                let free = try await admin.letIn(member: member)
                Feel.done()
                onDone(free)
            }
        }
    }
}

struct AdminLetInScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var email = ""
    @State private var member: Member?
    @State private var said: String?

    var body: some View {
        let t = app.t
        Page(title: t[.adminLetIn]) {
            Text(t[.adminLetInBody]).fixedSize(horizontal: false, vertical: true).padding(.bottom, 12)
            Words(t[.email], text: $email).framed()
                .keyboardType(.emailAddress).autocorrectionDisabled().textInputAutocapitalization(.never).submitLabel(.search)
                .onSubmit(look)
            Button(t[.search], action: look).soft().disabled(requests.busy || !email.contains("@")).padding(.vertical, 10)
            Problem(requests: requests)
            if let said { Text(said).fixedSize(horizontal: false, vertical: true) }
            if let member, let admin = app.core.admin {
                Panel {
                    Text(t.name(member: member)).look(.name)
                    Quiet(t.about(member: member))
                    if admin.isMe(member: member) { Text(t[.adminLetInSelf]) } else if !member.locked { Text(t.with(key: .adminLetInFree, first: t.name(member: member))) } else {
                        LetIn(admin: admin, member: member, requests: requests) { free in show(nil, t.with(key: .adminLetInDone, first: t.name(member: free))) }
                    }
                }
            }
        }
    }

    private func look() {
        guard let admin = app.core.admin, email.contains("@") else { return }
        show(nil, nil)
        requests.run {
            let found = try await admin.find(email: email)
            show(found, found == nil ? app.t[.adminLetInNobody] : nil)
        }
    }

    private func show(_ found: Member?, _ text: String?) {
        withAnimation(.settle) {
            member = found
            said = text
        }
        if let text { AccessibilityNotification.Announcement(text).post() }
    }
}

struct AdminServerScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var numbers: ServerNumbers?

    var body: some View {
        let t = app.t
        Page(title: t[.adminServer]) {
            Problem(requests: requests)
            if let numbers {
                ForEach(Array(t.numbers(server: numbers).enumerated()), id: \.offset) { _, fact in
                    Line(label: (fact.first as String?) ?? "", value: (fact.second as String?) ?? "")
                    RuleLine()
                }
                Quiet(t[.adminCannotSee]).padding(.top, 16)
            }
        }
        .task {
            guard let admin = app.core.admin else { return }
            numbers = admin.now?.numbers
            await requests.wait { try await admin.refresh() }
            withAnimation(.settle) { numbers = admin.now?.numbers }
        }
    }
}

/// A fault that a phone sent: which error, on which page, and where in the code.
private struct TroubleLines: View {
    let trouble: Trouble

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text([trouble.what, trouble.place].compactMap { $0 }.joined(separator: " · "))
            if !trouble.lines.isEmpty { Text(trouble.lines.joined(separator: "\n")).font(.system(.footnote, design: .monospaced)) }
        }
        .fixedSize(horizontal: false, vertical: true)
    }
}
