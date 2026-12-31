import CadansCore
import SwiftUI

/// The records, two next to each other. What is pinned stands on top, and darker.
struct RecordGrid: View {
    @Environment(\.dynamicTypeSize) private var size
    let cards: [RecordCard]

    var body: some View {
        let across = Array(repeating: GridItem(.flexible(), spacing: 12), count: size.isAccessibilitySize ? 1 : 2)
        LazyVGrid(columns: across, spacing: 12) {
            ForEach(cards, id: \.exerciseId) { RecordTile(card: $0).painted($0.pinned ? .night : .blush) }
        }
    }
}

private struct RecordTile: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    let card: RecordCard

    var body: some View {
        let t = app.t
        let drawing = try? app.core.training.exercise(id: card.exerciseId).flatMap { try app.core.training.drawing(exercise: $0) }
        let spoken: [String?] = [card.name, t.score(card: card), t.about(card: card), card.pinned ? t[.recordPinned] : nil]
        Button { router.open(.record(card.exerciseId)) } label: {
            VStack(alignment: .leading, spacing: 0) {
                if let drawing { ExerciseFigure(drawing: drawing).frame(height: 84).padding(.trailing, 26).padding(.bottom, 14) }
                Spacer(minLength: drawing == nil ? 40 : 0)
                Text(card.name).look(.name).lineLimit(2).minimumScaleFactor(0.7)
                Text(t.score(card: card) ?? "–").look(.large).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
                Quiet(t.about(card: card))
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .padding(18)
            .background(ground.field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
        }
        .pressable()
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(.isButton)
        .accessibilityLabel(spoken.compactMap { $0 }.joined(separator: ", "))
        .overlay(alignment: .topTrailing) {
            IconButton(symbol: card.pinned ? "pin.fill" : "pin", label: "\(t[card.pinned ? .recordUnpin : .recordPin]): \(card.name)") { pin() }.padding(8)
        }
    }

    private func pin() {
        Feel.tap()
        app.core.progress.pin(exerciseId: card.exerciseId, on: !card.pinned)
    }
}

/// Everything about the record of one exercise: do it again, write one down, how it went, and every time so far.
struct RecordScreen: View {
    private struct Known {
        let records: ExerciseRecords
        let exercise: Exercise?
        let drawing: Drawing?
        /// For an exercise that the camera or the timer can do.
        let best: Best?
    }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: String
    @State private var data: Known?
    @State private var party = Party()
    @State private var watching = false
    @State private var timing = false
    @State private var filling = false
    @State private var deleting: RecordMark?

    var body: some View {
        let t = app.t
        let name = (data?.records.name).flatMap { $0.isEmpty ? nil : $0 } ?? data?.exercise?.name ?? ""
        Page(title: name) {
            if let data {
                if let drawing = data.drawing {
                    // Somebody who lies down needs less height than somebody who stands.
                    ExerciseFigure(drawing: drawing).frame(height: drawing.width > drawing.height ? 120 : 200).padding(.vertical, 12).accessibilityHidden(true)
                }
                best(data.records)
                ways(data)
                if data.records.marks.count > 1 { Block(title: t[.progress]) { ExerciseLine(id: id) } }
                if !data.records.marks.isEmpty {
                    Heading(title: t[.recordAll])
                    Rows(data.records.marks, id: \.id) { row($0) }
                }
            }
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                let on = data?.records.pinned == true
                Button(t[on ? .recordUnpin : .recordPin], systemImage: on ? "pin.fill" : "pin") {
                    Feel.tap()
                    app.core.progress.pin(exerciseId: id, on: !on)
                }
            }
        }
        .reads($data) { core in
            let exercise = try core.training.exercise(id: id)
            return try Known(
                records: core.progress.records(exerciseId: id), exercise: exercise, drawing: exercise.flatMap { try core.training.drawing(exercise: $0) },
                best: core.training.bests().first { $0.exerciseId == id }
            )
        }
        .celebrates(party)
        .rests(while: filling)
        .fullScreenCover(isPresented: $watching) {
            if let counted = data?.best?.counted { CountSheet(name: name, move: counted) { keep($0, byCamera: true) } } else { PlankSheet(name: name) { keep($0, byCamera: true) } }
        }
        .fullScreenCover(isPresented: $timing) { HoldSheet(name: name) { keep($0, byCamera: false) } }
        .sheet(isPresented: $filling) {
            if let exercise = data?.exercise {
                FillRecord(exercise: exercise) { record in
                    filling = false
                    if let record { party.begin(app.t.cheer(card: record)) }
                }
            }
        }
        .confirm(
            "\(t[.delete_]): \(deleting.map { t.mark(mark: $0) } ?? "")", t[.discardWorkoutBody], action: t[.delete_],
            shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }
        ) { if let mark = deleting { app.core.progress.delete(mark: mark) } }
    }

    private func best(_ records: ExerciseRecords) -> some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 0) {
            Rolling(records.best.flatMap { t.score(card: $0) } ?? "–", .giant)
            Text(records.best.map { t.about(card: $0) } ?? t[.bestNone]).look(.name).fixedSize(horizontal: false, vertical: true)
            ForEach(Array(records.kinds.dropFirst()), id: \.kind) { card in Quiet("\(t.name(value: card.kind)): \(t.score(card: card) ?? "–")") }
        }
        .padding(.bottom, 14)
    }

    private func ways(_ data: Known) -> some View {
        let t = app.t
        let camera = data.best != nil && CountSheet.available
        let timer = data.best?.move.seconds == true
        return VStack(alignment: .leading, spacing: 10) {
            if camera { Go(t[.countWithCamera], symbol: "camera.fill") { watching = true } } else if timer { Go(t[.holdTimer], symbol: "stopwatch.fill") { timing = true } } else if data.exercise != nil {
                Go(t[.liftAdd], symbol: "plus") { filling = true }
            }
            if data.exercise != nil {
                Flow {
                    if camera, timer { Button(t[.bestTimer]) { timing = true }.soft() }
                    if camera || timer { Button(t[.bestFill]) { filling = true }.soft() }
                    Button(t[.howTo]) { router.open(.exercise(id)) }.soft()
                }
            }
        }
        .padding(.bottom, 8)
    }

    @ViewBuilder
    private func row(_ mark: RecordMark) -> some View {
        let t = app.t
        let line = Line(label: t.mark(mark: mark), value: t.relative(day: mark.day), note: t.source(mark: mark))
        if let workout = mark.workoutId { NavigationLink(value: Route.workout(workout, justFinished: false)) { line }.pressable() } else {
            HStack(spacing: 12) {
                line
                IconButton(symbol: "trash", label: "\(t[.delete_]): \(t.mark(mark: mark))") { deleting = mark }
            }
        }
    }

    private func keep(_ value: Int, byCamera: Bool) {
        watching = false
        timing = false
        guard let move = data?.best?.move, app.core.training.addAttempt(move: move, value: Int32(value), byCamera: byCamera) else { return }
        if let card = try? app.core.progress.records(exerciseId: id).best { party.begin(app.t.cheer(card: card)) }
    }
}

/// A record that somebody writes down: a weight, how many times or how long, and when.
struct FillRecord: View {
    @Environment(AppModel.self) private var app
    let exercise: Exercise
    /// Hears which record it is, or nil when it is not the best.
    let onSaved: (RecordCard?) -> Void
    @State private var kg = ""
    @State private var minutes = ""
    @State private var units: String?
    @State private var day = Date.now

    var body: some View {
        let t = app.t
        let book = app.core.progress
        let weight = book.isWeight(exercise: exercise)
        let lifted = weight ? t.parse(text: kg) : nil
        // With a weight, once is what most people write down.
        let typed = units ?? (weight ? "1" : "")
        let seconds = exercise.timed ? (Int32(minutes) ?? 0) * 60 : 0
        let count = seconds + (Int32(typed) ?? 0)
        Drawer(detents: [.medium, .large]) {
            VStack(alignment: .leading, spacing: 4) {
                Headline(exercise.name, .subhead)
                if let now = try? book.records(exerciseId: exercise.id).best {
                    Quiet(t.with(key: .liftNow, first: [t.score(card: now), t.about(card: now)].compactMap { $0 }.joined(separator: " · ")))
                }
            }
            HStack(spacing: 10) {
                if weight { NumberField(label: "kg", text: $kg).framed() }
                if exercise.timed { NumberField(label: t[.minutes], text: Binding { minutes } set: { minutes = String($0.prefix(3)) }, whole: true).framed() }
                NumberField(label: t[exercise.timed ? .seconds : .repsLong], text: Binding { typed } set: { units = String($0.prefix(4)) }, whole: true).framed()
            }
            DatePicker(t[.liftWhen], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
        } foot: {
            Go(t[.save], symbol: "checkmark") { onSaved(book.fill(exercise: exercise, kg: lifted, count: count, day: Day.from(day))) }
                .disabled(!book.canFill(exercise: exercise, kg: lifted, count: Int(count).boxed))
        }
        .onAppear { day = app.core.today.date }
    }
}
