import CadansCore
import SwiftUI

/// The records, two next to each other.
struct Bests: View {
    @Environment(\.dynamicTypeSize) private var size
    @Environment(Router.self) private var router
    let bests: [Best]

    var body: some View {
        let across = Array(repeating: GridItem(.flexible(), spacing: 12), count: size.isAccessibilitySize ? 1 : 2)
        LazyVGrid(columns: across, spacing: 12) {
            ForEach(bests, id: \.move) { best in
                Button { router.open(.best(best.move)) } label: { BestCard(best: best).painted(.blush) }.pressable()
            }
        }
        .padding(.top, 4).padding(.bottom, 12)
    }
}

private struct BestCard: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let best: Best

    var body: some View {
        let t = app.t
        let name = t.name(value: best.move)
        let note = best.best.map { t.date(day: $0.day) } ?? t[.bestNone]
        VStack(alignment: .leading, spacing: 0) {
            if let drawing = app.core.training.drawing(of: best) { ExerciseFigure(drawing: drawing).frame(height: 84).padding(.bottom, 14) }
            Text(name).look(.name).lineLimit(1).minimumScaleFactor(0.6)
            Text(best.best.map { t.score(move: best.move, value: $0.value) } ?? "–").look(.large).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
            Quiet(note)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
        .background(ground.field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(best.best.map { "\(t.attempt(attempt: $0)), \(note)" } ?? "\(name), \(note)")
    }
}

/// Everything about one record: do it again, and every attempt so far.
struct BestScreen: View {
    @Environment(AppModel.self) private var app
    let move: Move
    @State private var best: Best?
    @State private var watching = false
    @State private var timing = false
    @State private var filling = false
    @State private var broken = false
    @State private var deleting: Attempt?

    var body: some View {
        let t = app.t
        let name = t.name(value: move)
        Page(title: name) {
            if let best {
                if let drawing = app.core.training.drawing(of: best) { 
                    // Somebody who lies down needs less height than somebody who stands.
                    ExerciseFigure(drawing: drawing).frame(height: drawing.width > drawing.height ? 120 : 200).padding(.vertical, 12).accessibilityHidden(true)
                }
                VStack(alignment: .leading, spacing: 0) {
                    Rolling(best.best.map { t.score(move: move, value: $0.value) } ?? "–", .giant)
                    Text(broken && best.best != nil ? t[.bestNew] : best.best.map { t.dateLong(day: $0.day) } ?? t[.bestNone]).look(.name)
                }
                .padding(.bottom, 14)
                ways(best)
                if best.attempts.count > 1 {
                    Block(title: t[.progress]) {
                        SeriesChart(
                            title: name,
                            points: best.attempts.reversed().enumerated().map { Point(x: Double($0.offset), label: t.date(day: $0.element.day), value: Double($0.element.value)) },
                            format: { amount(Int32($0.rounded())) }
                        )
                    }
                }
                if !best.attempts.isEmpty {
                    Heading(title: t[.bestAttempts])
                    Rows(best.attempts, id: \.id) { attempt in
                        HStack(spacing: 12) {
                            Line(label: amount(attempt.value), value: t.relative(day: attempt.day), note: attempt.byCamera ? t[.bestByCamera] : nil)
                            IconButton(symbol: "trash", label: "\(t[.delete_]): \(t.attempt(attempt: attempt))") { deleting = attempt }
                        }
                    }
                }
            }
        }
        .reads($best) { $0.training.best(move: move) }
        .fullScreenCover(isPresented: $watching) {
            if let counted = best?.counted { CountSheet(name: name, move: counted) { keep($0, byCamera: true) } } else { PlankSheet(name: name) { keep($0, byCamera: true) } }
        }
        .fullScreenCover(isPresented: $timing) { HoldSheet(name: name) { keep($0, byCamera: false) } }
        .sheet(isPresented: $filling) { FillIn(move: move) { keep($0, byCamera: false) } }
        .confirm(
            "\(t[.delete_]): \(deleting.map { t.attempt(attempt: $0) } ?? "")", t[.discardWorkoutBody], action: t[.delete_],
            shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }
        ) { if let id = deleting?.id { app.core.training.deleteAttempt(id: id) } }
    }

    private func amount(_ value: Int32) -> String { move.seconds ? app.t.held(seconds: value) : app.t.with(key: .repsCount, first: value) }

    private func ways(_ best: Best) -> some View {
        let t = app.t
        let camera = CountSheet.available
        return VStack(alignment: .leading, spacing: 10) {
            if camera { Go(t[.countWithCamera], symbol: "camera.fill") { open($watching) } } else if move.seconds { Go(t[.holdTimer], symbol: "stopwatch.fill") { open($timing) } }
            Flow {
                if camera, move.seconds { Button(t[.bestTimer]) { open($timing) }.soft() }
                Button(t[.bestFill]) { open($filling) }.soft()
            }
        }
        .padding(.bottom, 8)
    }

    private func open(_ way: Binding<Bool>) {
        broken = false
        way.wrappedValue = true
    }

    private func keep(_ value: Int, byCamera: Bool) {
        watching = false
        timing = false
        filling = false
        broken = app.core.training.addAttempt(move: move, value: Int32(value), byCamera: byCamera)
        if broken {
            Feel.done()
            Sounds.shared.play(.done)
        }
    }
}

/// For somebody who counted it without the phone.
private struct FillIn: View {
    @Environment(AppModel.self) private var app
    let move: Move
    let onSave: (Int) -> Void
    @State private var minutes = ""
    @State private var units = ""

    var body: some View {
        let t = app.t
        let value = (Int(minutes) ?? 0) * 60 + (Int(units) ?? 0)
        Drawer(detents: [.medium]) {
            Headline(t[move.seconds ? .bestHeld : .bestReps], .subhead)
            HStack(spacing: 10) {
                if move.seconds { NumberField(label: t[.minutes], text: Binding { minutes } set: { minutes = String($0.prefix(3)) }, whole: true).framed() }
                NumberField(label: t[move.seconds ? .seconds : .repsLong], text: Binding { units } set: { units = String($0.prefix(4)) }, whole: true).framed()
            }
            Go(t[.save], symbol: "checkmark") { onSave(value) }.disabled(value < 1 || value > app.core.training.most(move: move))
        }
    }
}
