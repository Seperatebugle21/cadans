import CadansCore
import SwiftUI

/// What somebody wants to train, how hard, how long and how often.
struct PlanScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var wish: PlanWish?

    var body: some View {
        let t = app.t
        Page(title: t[.makePlan]) {
            Quiet(t[.planBody]).padding(.bottom, 8)
            if let wish { form(wish) }
        }
        .onAppear { if wish == nil { wish = app.core.training.planWish() } }
    }

    @ViewBuilder
    private func form(_ wish: PlanWish) -> some View {
        let t = app.t
        Block(title: t[.planMuscles]) {
            Choices(items: MuscleFocus.entries, isOn: { wish.focus.contains($0) }, name: { t.name(value: $0) }) { self.wish = wish.with(focus: wish.focus.symmetricDifference([$0])) }
            if wish.focus.isEmpty { Quiet(t[.planWholeBody]).transition(.opacity) }
        }
        .animation(.settle, value: wish.focus.isEmpty)
        Block(title: t[.planIntensity]) {
            Segments(items: PlanIntensity.entries, selected: wish.intensity, name: { t.name(value: $0) }) { self.wish = wish.with(intensity: $0) }
            Quiet(t.effort(value: wish.intensity)).padding(.top, 4)
        }
        Block(title: t[.planTime]) {
            CountStepper(title: t[.minutesPerSession], value: Int(wish.minutes), range: 20...120, step: 5) { self.wish = wish.with(minutes: $0) }
            CountStepper(title: t[.daysPerWeek], value: Int(wish.days), range: 1...6) { self.wish = wish.with(days: $0) }
        }
        Block(title: t[.equipmentTitle]) {
            Choices(items: Equipment.entries, isOn: { wish.equipment.contains($0) }, name: { t.name(value: $0) }) {
                self.wish = wish.with(equipment: wish.equipment.symmetricDifference([$0]))
            }
            Quiet(t[.planEquipmentNote]).padding(.top, 4)
        }
        Go(t[.planShow]) { router.open(.proposal(wish)) }.padding(.vertical, 12)
    }
}

/// The plan with the days for it. Nothing is saved until somebody agrees.
struct ProposalScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let wish: PlanWish
    @State private var proposal: PlanProposal?
    /// Days that somebody picked instead of the suggested ones.
    @State private var chosen: Set<KotlinInt>?
    @State private var fixedDays = true
    @State private var replaces = false
    @State private var existing = false

    var body: some View {
        let t = app.t
        Page(title: t[.planTitle]) {
            if let proposal {
                days(proposal)
                Rows(Array(proposal.sessions.enumerated()), id: \.offset) { session($0.element) }
                let notes = t.notes(proposal: proposal, fixedDays: fixedDays)
                if !notes.isEmpty {
                    Block(title: t[.planGood]) { ForEach(notes, id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) } }
                }
                if existing { others }
                Go(t[.usePlan]) { accept(proposal) }.padding(.vertical, 12)
            }
        }
        .onAppear {
            guard proposal == nil else { return }
            existing = (try? app.core.training.ownRoutines())?.isEmpty == false
            make()
        }
    }

    private func days(_ proposal: PlanProposal) -> some View {
        let t = app.t
        let most = Int(proposal.most)
        return Panel {
            Toggle(isOn: $fixedDays.animation(.settle)) { Text(t[.planDays]).look(.name) }
            if fixedDays {
                let full = proposal.weekdays.count >= most
                WeekChoice(isOn: { proposal.weekdays.contains($0.boxed) }, full: full) { day in
                    chosen = app.core.training.toggle(proposal: proposal, weekday: Int32(day))
                    make()
                }
                if chosen == nil { Quiet(t.daysWhy(proposal: proposal)) } else {
                    Button(t[.planDaysBack]) {
                        chosen = nil
                        make()
                    }
                    .flush()
                }
                if full { Quiet(t.with(key: .planDaysMost, first: most)) }
            } else { Quiet(t[.planFree]) }
        }
        .padding(.bottom, 8)
    }

    private func session(_ session: PlanSession) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(session.routine.name).look(.name)
            Text(app.t.about(session: session, fixedDays: fixedDays)).look(.label)
            ForEach(session.routine.exercises, id: \.id) { Quiet("\($0.name), \(app.t.plan(exercise: $0))") }
        }
        .padding(.vertical, 12)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var others: some View {
        let t = app.t
        return Block(title: t[.planOthers]) {
            Pick(title: t[.keepRoutines], on: !replaces) { decide(false) }
            Pick(title: t[.replaceRoutines], on: replaces) { decide(true) }
            Quiet(t[replaces ? .planReplaced : .planKept]).padding(.top, 4)
        }
    }

    private func decide(_ replaces: Bool) {
        self.replaces = replaces
        make()
    }

    /// The days depend on what is already planned, so another answer can give other days.
    private func make() {
        let new = app.core.training.propose(wish: wish, chosen: chosen, replace: replaces || !existing, texts: app.t)
        if proposal == nil { proposal = new } else { withAnimation(.settle) { proposal = new } }
    }

    private func accept(_ proposal: PlanProposal) {
        app.core.training.accept(proposal: proposal, replace: replaces, fixedDays: fixedDays)
        Feel.done()
        router.path = Array(router.path.dropLast(2))
    }
}
