import CadansCore
import SwiftUI
import UIKit

/// Goes to the people behind the app for who is signed in, and to the public list on GitHub for others.
struct FeedbackScreen: View {
    @Environment(AppModel.self) private var app
    @State private var requests = Requests()
    @State private var kind = FeedbackKind.problem
    @State private var message = ""
    @State private var sent = false

    private var about: String {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? ""
        return "Cadans \(version), \(UIDevice.current.systemName) \(UIDevice.current.systemVersion), \(UIDevice.current.model)"
    }

    var body: some View {
        let t = app.t
        Form {
            if let book = app.core.social, book.signedIn {
                if sent { Text(t[.feedbackSent]) } else {
                    Problem(requests: requests)
                    Section {
                        Picker(t[.feedbackTitle], selection: $kind) { ForEach(FeedbackKind.entries, id: \.ordinal) { Text(t.name(value: $0)).tag($0) } }
                            .pickerStyle(.inline).labelsHidden()
                    }
                    Section {
                        TextField(t[.feedbackMessage], text: $message, axis: .vertical).lineLimit(5...12)
                        Button(t[.send]) {
                            requests.run {
                                try await book.feedback(kind: kind, message: message, about: about)
                                sent = true
                            }
                        }
                        .disabled(requests.busy || message.trimmed.count < 5)
                    } footer: { Text(t.with(key: .feedbackAlso, first: about)) }
                }
            } else {
                Text(t[.feedbackPublic])
                if let url = URL(string: "https://github.com/Seperatebugle21/Cadans/issues/new") { SwiftUI.Link(t[.feedbackOpen], destination: url) }
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle(t[.feedbackTitle])
        .navigationBarTitleDisplayMode(.inline)
    }
}
