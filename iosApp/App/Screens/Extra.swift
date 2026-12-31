import CadansCore
import SwiftUI

/// The button to fill in what somebody did today, or on another day.
struct Trained: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    var day: Day?

    var body: some View { Button(app.t[.logOpen], systemImage: "checkmark") { router.open(.log(day: day)) }.soft() }
}

/// The button for one exercise on its own, done without a training. Only the number is asked.
struct AddExtra: View {
    @Environment(AppModel.self) private var app
    let exercise: Exercise
    @State private var open = false

    var body: some View {
        Button(app.t[.extraAdd], systemImage: "plus") { open = true }.soft()
            .sheet(isPresented: $open) { ExtraSheet(fixed: exercise) }
    }
}

/// One of those in a list. A tap changes it or takes it away.
struct ExtraRow: View {
    @Environment(AppModel.self) private var app
    let extra: ExtraWork
    var note: String?
    @State private var open = false

    var body: some View {
        Button { open = true } label: { Entry(title: app.t.done(extra: extra), note: note, symbol: "checkmark") }.pressable()
            .sheet(isPresented: $open) { ExtraSheet(extra: extra, start: extra.day) }
    }
}

/// What it was, how many times or how long, and when.
struct ExtraSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.dismiss) private var dismiss
    var extra: ExtraWork?
    var fixed: Exercise?
    var start: Day?
    /// Comes after something is saved.
    var onKept: () -> Void = {}
    @State private var suggested: [Exercise] = []
    @State private var exercise: Exercise?
    @State private var challenge: Challenge?
    @State private var timed = false
    @State private var minutes = ""
    @State private var units = ""
    @State private var kg = ""
    @State private var day = Date.now
    @State private var searching = false
    @State private var deleting = false

    private var book: ExtraBook { app.core.training.extras }
    private var amount: Int32 {
        let last: Int32 = Int32(units) ?? 0
        let full: Int32 = Int32(minutes) ?? 0
        return timed ? full * 60 + last : last
    }
    private var heavy: Bool {
        if extra?.kg != nil { return true }
        guard let exercise else { return false }
        return book.takesWeight(exercise: exercise)
    }
    private var weight: KotlinDouble? { heavy ? app.t.parse(text: kg) : nil }
    private var ready: Bool {
        guard exercise != nil || extra != nil, !heavy || kg.isEmpty || weight != nil else { return false }
        return book.canKeep(amount: Int(amount).boxed, timed: timed, kg: weight)
    }

    var body: some View {
        let t = app.t
        Drawer(detents: extra == nil && fixed == nil ? [.large] : [.medium, .large]) {
            Headline(extra?.name ?? fixed?.name ?? t[.extraWhat], .subhead)
            if extra == nil && fixed == nil {
                VStack(alignment: .leading, spacing: 4) {
                    Choices(items: offered.map(\.id), isOn: { $0 == exercise?.id }, name: { id in offered.first { $0.id == id }?.name ?? "" }) { id in
                        if let picked = offered.first(where: { $0.id == id }) { pick(picked) }
                    }
                    Button(t[.extraOther]) { searching = true }.flush()
                }
            }
            CountIn(timed: timed) { timed = $0 }
            HStack(spacing: 10) {
                if timed { NumberField(label: t[.minutes], text: Binding { minutes } set: { minutes = String($0.prefix(3)) }, whole: true).framed() }
                NumberField(label: t[timed ? .seconds : .repsLong], text: Binding { units } set: { units = String($0.prefix(4)) }, whole: true).framed()
            }
            if heavy { NumberField(label: t[.extraKg], text: $kg).framed() }
            DatePicker(t[.liftWhen], selection: $day, in: ...app.core.today.date, displayedComponents: .date)
            if let challenge, Day.from(day) == app.core.today {
                LeadPanel(title: t.title(challenge: challenge), note: t[.extraChallenge]) {
                    dismiss()
                    router.open(.challenge(challenge.id))
                }
            }
            if extra != nil { Button(t[.delete_]) { deleting = true }.flush() }
        } foot: { Go(t[.save], symbol: "checkmark", action: save).disabled(!ready) }
        .sheet(isPresented: $searching) { ExercisePicker(title: t[.liftWhich], onPick: pick) }
        .confirm("\(t[.delete_]): \(extra.map { t.done(extra: $0) } ?? "")", t[.discardWorkoutBody], action: t[.delete_], shown: $deleting) {
            if let id = extra?.id { book.delete(id: id) }
            dismiss()
        }
        .onAppear(perform: fill)
    }

    /// What was found in the library stands in front, so that it shows what is chosen.
    private var offered: [Exercise] {
        guard let exercise, !suggested.contains(where: { $0.id == exercise.id }) else { return suggested }
        return [exercise] + suggested
    }

    private func pick(_ picked: Exercise) {
        exercise = picked
        timed = picked.timed
        // What is filled in with the challenge stands here too, so nobody has to do it twice.
        challenge = try? app.core.challengeWith(exerciseId: picked.id)
    }

    private func fill() {
        suggested = (try? book.suggested()) ?? []
        day = (start ?? app.core.today).date
        if let extra {
            exercise = try? app.core.training.exercise(id: extra.exerciseId)
            timed = extra.timed
            let count = Int(extra.amount)
            minutes = timed && count >= 60 ? "\(count / 60)" : ""
            units = "\(timed ? count % 60 : count)"
            kg = extra.kg.map { app.t.number(value: $0.doubleValue, decimals: 2) } ?? ""
        } else if let fixed { pick(fixed) }
    }

    private func save() {
        let on = Day.from(day)
        var kept = false
        if let extra { kept = book.change(extra: extra, amount: amount, timed: timed, kg: weight, day: on) } else if let exercise {
            kept = book.add(exercise: exercise, amount: amount, timed: timed, kg: weight, day: on)
        }
        guard kept else { return }
        Feel.done()
        onKept()
        dismiss()
    }
}
