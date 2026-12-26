import CadansCore
import SwiftUI

/// Which version this is, whether there is a newer one, and where to get it.
struct UpdatesScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @State private var requests = Requests()
    @State private var newer: [Version]?
    @State private var looks: Bool?
    @State private var failed = false

    var body: some View {
        let t = app.t
        let updates = app.core.updates
        Board(title: t[.updates]) {
            Section {
                if let version = newer?.first { UpdateCard(version: version).plainRow() } else if newer != nil {
                    let version = t.with(key: .versionLabel, first: updates.now.name)
                    let sure = updates.looked && !failed
                    VStack(alignment: .leading, spacing: 4) {
                        Text(sure ? t[.updateNewest] : version).look(.name)
                        if sure { Quiet(version) }
                    }
                    .padding(.vertical, 6)
                    Button(t[.updateLook]) { requests.run { failed = try await updates.look() == .failed } }.disabled(requests.busy)
                    if failed { Text(t[.updateFailed]).look(.note).foregroundStyle(ground.error) }
                }
            }
            if !updates.now.news.isEmpty {
                Part(t.with(key: .updateNewsIn, first: updates.now.name)) { NewsList(news: updates.now.news).padding(.vertical, 6) }
            }
            Section {
                Toggle(isOn: Binding { looks ?? updates.looks } set: { on in
                    looks = on
                    updates.looks = on
                }) { Text(t[.updateLooks]).look(.name) }
                    .padding(.vertical, 6)
            } footer: { Quiet(t[.updateLooksBody]) }
        }
        .reads($newer) { [$0.updates.newer()].compactMap { $0 } }
    }
}

/// There is a newer version, with the way to it. With `news` what is new stands on another page, without it here.
struct UpdateCard: View {
    @Environment(AppModel.self) private var app
    @Environment(\.openURL) private var openURL
    let version: Version
    var news: (() -> Void)?

    var body: some View {
        let t = app.t
        Panel {
            Text(t.with(key: .updateReady, first: version.name)).look(.name)
            Quiet(t[.updateReadyBody])
            if news == nil, !version.news.isEmpty { NewsList(news: version.news).padding(.top, 4) }
            Flow(spacing: 8) {
                Button(t[.updateDownload]) { if let url = URL(string: version.page) { openURL(url) } }.filled()
                if let news, !version.news.isEmpty { Button(t[.updateNews], action: news).soft() }
            }
            .padding(.top, 6)
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("update")
    }
}
