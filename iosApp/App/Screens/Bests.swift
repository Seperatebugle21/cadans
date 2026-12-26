import CadansCore
import SwiftUI

/// The records, two next to each other.
struct Bests: View {
    @Environment(\.dynamicTypeSize) private var size
    @Environment(Router.self) private var router
    @Environment(AppModel.self) private var app
    let bests: [Best]
    let lifts: [LiftBest]
    @State private var picking = false
    @State private var picked: Exercise?
    @State private var lifting: Exercise?

    var body: some View {
        let t = app.t
        let across = Array(repeating: GridItem(.flexible(), spacing: 12), count: size.isAccessibilitySize ? 1 : 2)
        VStack(alignment: .leading, spacing: 14) {
            LazyVGrid(columns: across, spacing: 12) {
                ForEach(bests, id: \.move) { best in
                    let name = t.name(value: best.move)
                    let note = best.best.map { t.date(day: $0.day) } ?? t[.bestNone]
                    Button { router.open(.best(best.move)) } label: {
                        BestCard(
                            name: name, score: best.best.map { t.score(move: best.move, value: $0.value) }, note: note,
                            drawing: try? app.core.training.drawing(of: best), spoken: best.best.map { "\(t.attempt(attempt: $0)), \(note)" }
                        )
                        .painted(.blush)
                    }
                    .pressable()
                }
                ForEach(lifts, id: \.exerciseId) { lift in
                    Button { router.open(.lift(lift.exerciseId)) } label: {
                        BestCard(
                            name: lift.name, score: lift.best.map { t.kg(value: $0.kg) },
                            note: lift.best.map { ($0.reps == 1 ? "" : "× \($0.reps) · ") + t.date(day: $0.day) } ?? "",
                            drawing: try? app.core.training.exercise(id: lift.exerciseId).flatMap { try app.core.training.drawing(exercise: $0) }
                        )
                        .painted(.blush)
                    }
                    .pressable()
                }
            }
            Button(t[.liftAdd], systemImage: "plus") { picking = true }.soft()
        }
        .padding(.top, 4).padding(.bottom, 12)
        .rests(while: picking || lifting != nil)
        // The second sheet has to wait until the first one is gone.
        .sheet(isPresented: $picking) {
            lifting = picked
            picked = nil
        } content: { ExercisePicker(title: t[.liftWhich]) { picked = $0 } }
        .sheet(isPresented: Binding { lifting != nil } set: { if !$0 { lifting = nil } }) {
            if let exercise = lifting {
                FillLift(exercise: exercise) { _ in
                    lifting = nil
                    router.open(.lift(exercise.id))
                }
            }
        }
    }
}

private struct BestCard: View {
    @Environment(\.ground) private var ground
    let name: String
    let score: String?
    let note: String
    let drawing: Drawing?
    var spoken: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let drawing { ExerciseFigure(drawing: drawing).frame(height: 84).padding(.bottom, 14) }
            Spacer(minLength: 0)
            Text(name).look(.name).lineLimit(1).minimumScaleFactor(0.6)
            Text(score ?? "–").look(.large).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
            Quiet(note)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .padding(18)
        .background(ground.field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken ?? [name, score, note].compactMap { $0 }.joined(separator: ", "))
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
                if let drawing = try? app.core.training.drawing(of: best) { 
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
                            format: { amount(Int32($0.rounded())) },
                            scale: move.seconds ? .seconds : .whole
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
        .reads($best) { try $0.training.best(move: move) }
        .rests(while: filling)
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

/// Everything about the heaviest weight of one exercise: how it grew, and a new one.
struct LiftScreen: View {
    private struct Known {
        let lift: LiftBest?
    }

    @Environment(AppModel.self) private var app
    let id: String
    @State private var known: Known?
    @State private var filling = false
    @State private var broken = false
    @State private var deleting: LiftMark?

    var body: some View {
        let t = app.t
        let exercise = try? app.core.training.exercise(id: id)
        let lift = known?.lift
        Page(title: lift?.name ?? exercise?.name ?? "") {
            if let exercise, let drawing = try? app.core.training.drawing(exercise: exercise) {
                ExerciseFigure(drawing: drawing).frame(height: drawing.width > drawing.height ? 120 : 200).padding(.vertical, 12).accessibilityHidden(true)
            }
            if let lift {
                VStack(alignment: .leading, spacing: 0) {
                    Rolling(lift.best.map { t.kg(value: $0.kg) } ?? "–", .giant)
                    if let best = lift.best {
                        Text(broken ? t[.bestNew] : [best.reps == 1 ? nil : t.with(key: .repsCount, first: best.reps), t.dateLong(day: best.day)].compactMap { $0 }.joined(separator: " · ")).look(.name)
                        if let one = t.oneRep(mark: best) { Quiet(one) }
                    }
                }
                .padding(.bottom, 14)
            }
            VStack(alignment: .leading, spacing: 10) {
                Go(t[.liftAdd], symbol: "plus") {
                    broken = false
                    filling = true
                }
                if exercise != nil { Leads(.exercise(id), t[.howTo]) }
            }
            .padding(.bottom, 8)
            if let lift {
                if lift.marks.count > 1 {
                    Block(title: t[.progress]) {
                        SeriesChart(
                            title: lift.name,
                            points: lift.marks.reversed().enumerated().map { Point(x: Double($0.offset), label: t.date(day: $0.element.day), value: $0.element.kg) },
                            format: { t.kg(value: $0) },
                            scale: .tenths
                        )
                    }
                }
                Heading(title: t[.liftAll])
                Rows(Array(lift.marks.enumerated()), id: \.offset) { _, mark in
                    HStack(spacing: 12) {
                        Line(label: t.lift(kg: mark.kg, reps: mark.reps), value: t.relative(day: mark.day), note: mark.id == nil ? t[.liftTrained] : nil)
                        if mark.id != nil { IconButton(symbol: "trash", label: "\(t[.delete_]): \(t.lift(kg: mark.kg, reps: mark.reps))") { deleting = mark } }
                    }
                }
            }
        }
        .reads($known) { try Known(lift: $0.training.lift(exerciseId: id)) }
        .rests(while: filling)
        .sheet(isPresented: $filling) {
            if let exercise {
                FillLift(exercise: exercise) {
                    filling = false
                    broken = $0
                }
            }
        }
        .confirm(
            "\(t[.delete_]): \(deleting.map { t.lift(kg: $0.kg, reps: $0.reps) } ?? "")", t[.discardWorkoutBody], action: t[.delete_],
            shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }
        ) { if let id = deleting?.id { app.core.training.deleteLift(id: id) } }
    }
}

/// The weight, how many times, and when.
private struct FillLift: View {
    @Environment(AppModel.self) private var app
    let exercise: Exercise
    /// Whether it is a new record.
    let onSave: (Bool) -> Void
    @State private var kg = ""
    @State private var reps = "1"
    @State private var day = Date.now

    var body: some View {
        let t = app.t
        let book = app.core.training
        let weight = t.parse(text: kg)
        let ready = book.canLift(kg: weight, reps: Int(reps)?.boxed)
        Drawer(detents: [.medium, .large]) {
            VStack(alignment: .leading, spacing: 4) {
                Headline(exercise.name, .subhead)
                if let now = (try? book.lift(exerciseId: exercise.id))?.best { Quiet(t.with(key: .liftNow, first: t.lift(kg: now.kg, reps: now.reps))) }
            }
            HStack(spacing: 10) {
                NumberField(label: "kg", text: $kg).framed()
                NumberField(label: t[.repsLong], text: Binding { reps } set: { reps = String($0.prefix(3)) }, whole: true).framed()
            }
            DatePicker(t[.liftWhen], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
            Go(t[.save], symbol: "checkmark") {
                guard let weight, let count = Int32(reps) else { return }
                let record = book.addLift(exercise: exercise, kg: weight.doubleValue, reps: count, day: Day.from(day))
                if record {
                    Feel.done()
                    Sounds.shared.play(.done)
                }
                onSave(record)
            }
            .disabled(!ready)
        }
        .onAppear { day = app.core.today.date }
    }
}
