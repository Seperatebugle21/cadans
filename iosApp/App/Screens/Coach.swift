import CadansCore
import SwiftUI

struct CoachScreen: View {
    private struct Shown {
        let on: Bool
        let insights: [Insight]
        let decisions: [Proposal]
        let memories: [CoachMemory]
        let mayRemember: Bool
    }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var data: Shown?
    @State private var writing = false
    @State private var editing: CoachMemory?
    @State private var clearing = false
    @State private var text = ""
    @State private var message: String?

    var body: some View {
        let t = app.t
        Page(title: t.name(value: HomeCard.coach)) {
            if let data {
                if !data.on {
                    EmptyNote(title: t[.coachOffTitle], text: t[.coachOffBody], action: t[.coachPermissions]) { router.open(.permissions) }
                } else if data.insights.isEmpty {
                    EmptyNote(title: t[.coachQuietTitle], text: t[.coachQuietBody])
                }
                if let message { Text(message).font(.headline).foregroundStyle(Palette.accent).padding(.vertical, 10).listRowSeparator(.hidden) }
                ForEach(data.insights, id: \.self) { insight in
                    InsightBlock(insight: insight) {
                        message = t[app.core.coach.approve(insight: insight) ? .decisionApproved : .proposalOutdated]
                        AccessibilityNotification.Announcement(message ?? "").post()
                    } onDecline: { app.core.coach.decline(insight: insight) }
                }
                if data.mayRemember { notes(data.memories) }
                if !data.decisions.isEmpty {
                    Heading(title: t[.decisions]).padding(.top, 14).listRowSeparator(.hidden)
                    ForEach(data.decisions.prefix(20), id: \.id) { decision in
                        Line(
                            label: t.change(change: decision.change), value: t[decision.status == .approved ? .decisionApproved : .decisionDeclined],
                            note: decision.decidedAtMs.map { t.relative(day: app.core.dayOf(epochMs: $0.int64Value)) }
                        )
                    }
                }
            }
        }
        .toolbar { Button(t[.coachPermissions], systemImage: "slider.horizontal.3") { router.open(.permissions) } }
        .reads($data) { core in
            Shown(
                on: core.profiles.consents().granted.contains { $0 != .memory && $0 != .proactive }, insights: core.coach.insights(),
                decisions: core.coach.decisions(), memories: core.coach.memories(), mayRemember: core.profiles.allows(permission: .memory)
            )
        }
        .alert(t[.coachNotes], isPresented: $writing) {
            TextField(t[.noteLabel], text: $text)
            Button(t[.cancel], role: .cancel) {}
            Button(t[.save], action: saveNote)
        }
        .confirm(t[.forgetEverything], t[.discardWorkoutBody], action: t[.forgetEverything], shown: $clearing) { app.core.coach.forgetEverything() }
    }

    private func write(_ memory: CoachMemory?) {
        editing = memory
        text = memory?.text ?? ""
        writing = true
    }

    private func saveNote() {
        guard let words = text.trimmed.nonEmpty else { return }
        if let editing { app.core.coach.editMemory(memory: editing.with(text: words)) } else { _ = app.core.coach.remember(text: words) }
    }

    @ViewBuilder
    private func notes(_ memories: [CoachMemory]) -> some View {
        let t = app.t
        HStack {
            Heading(title: t[.coachNotes])
            IconButton(symbol: "plus", label: "\(t[.add]): \(t[.coachNotes])") { write(nil) }
        }
        .padding(.top, 14)
        .listRowSeparator(.hidden)
        Quiet(t[.coachNotesBody]).padding(.bottom, 8).listRowSeparator(.hidden)
        ForEach(memories, id: \.id) { memory in
            HStack(spacing: 0) {
                Button { write(memory) } label: { Entry(title: memory.text, note: t.relative(day: app.core.dayOf(epochMs: memory.createdAtMs))) }.buttonStyle(.plain)
                IconButton(symbol: "trash", label: "\(t[.delete_]): \(memory.text)", tint: Palette.quiet) { app.core.coach.forget(id: memory.id) }
            }
        }
        if !memories.isEmpty {
            Button(t[.forgetEverything], role: .destructive) { clearing = true }.buttonStyle(.borderless).foregroundStyle(Palette.danger).padding(.vertical, 12).listRowSeparator(.hidden)
        }
    }
}

private struct InsightBlock: View {
    @Environment(AppModel.self) private var app
    let insight: Insight
    let onApprove: () -> Void
    let onDecline: () -> Void
    @State private var why = false

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            Text(t.title(insight: insight)).font(.headline).accessibilityAddTraits(.isHeader)
            Text(t.body(insight: insight)).fixedSize(horizontal: false, vertical: true)
            if let change = insight.proposal {
                VStack(alignment: .leading, spacing: 8) {
                    Text(t[.proposalTitle]).font(.subheadline)
                    Text(t.change(change: change)).font(.headline)
                    Flow {
                        Button(t[.approve], action: onApprove).buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent)
                        Button(t[.decline], action: onDecline).buttonStyle(.bordered)
                    }
                }
                .foregroundStyle(Palette.onHero)
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Palette.hero, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            }
            if why { ForEach(insight.facts, id: \.self) { Line(label: t.label(fact: $0), value: t.value(fact: $0)) } }
            if !insight.facts.isEmpty { Button(t[why ? .close : .whyThis]) { why.toggle() }.buttonStyle(.borderless).frame(minHeight: 44) }
        }
        .padding(.vertical, 14)
    }
}
