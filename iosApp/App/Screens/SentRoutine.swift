import CadansCore
import SwiftUI

/// Who gets this routine.
struct SendRoutineScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: String
    @State private var requests = Requests()
    @State private var chosen: Set<String> = []
    @State private var sent = false

    var body: some View {
        let routine = app.core.training.routine(id: id)
        Page(title: routine?.name ?? app.t[.routines]) {
            if let book = app.core.social, let routine { content(book, routine) }
        }
        .task {
            guard let book = app.core.social, book.signedIn else { return }
            await requests.wait { try await book.refresh() }
        }
    }

    @ViewBuilder
    private func content(_ book: SocialBook, _ routine: Routine) -> some View {
        let t = app.t
        let friends = app.social?.accepted ?? []
        if !book.signedIn {
            EmptyNote(title: t[.socialNeedsAccount], text: t[.socialIntro], action: t[.account]) { router.open(.account) }
        } else {
            Problem(requests: requests)
            if sent {
                EmptyNote(text: t.with(key: .routineSent, first: friends.filter { chosen.contains($0.id) }.map(\.name).joined(separator: ", ")), action: t[.done]) { router.back() }
            } else {
                Text(t[.routineSendBody]).fixedSize(horizontal: false, vertical: true)
                if let state = app.social {
                    if !book.canSend { Quiet(t[.routineSendLater]).padding(.top, 16) } else if friends.isEmpty {
                        EmptyNote(text: t[.routineSendNone], action: t[.friends]) { router.open(.friends) }
                    } else if state.me?.suspended == false {
                        PickPeople(people: friends.map { Person(id: $0.id, name: $0.name) }, chosen: chosen) { chosen = $0 }.padding(.top, 12)
                        Go(t[.send]) {
                            requests.run {
                                try await book.send(routine: routine, people: chosen)
                                Feel.done()
                                sent = true
                            }
                        }
                        .disabled(chosen.isEmpty || requests.busy)
                        .padding(.top, 16)
                    }
                }
            }
        }
    }
}

/// A routine from a friend: first a look, and then one tap.
struct SentRoutineScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let id: Int64
    @State private var requests = Requests()
    /// It stays on the page after an answer, when it is no longer with what waits.
    @State private var offer: RoutineOffer?
    @State private var taken: Routine?
    @State private var person: KnownPerson?

    var body: some View {
        let t = app.t
        let offer = offer ?? app.core.social?.offer(id: id)
        Page(title: offer?.routine.name ?? t[.routines]) {
            if let offer, let book = app.core.social {
                Quiet(t.with(key: .routineFrom, first: offer.name)).padding(.bottom, 8)
                // What the sender made opens nothing until somebody takes the routine over.
                Rows((taken ?? offer.routine).exercises, id: \.id) { exercise in
                    if (try? app.core.training.exercise(id: exercise.exerciseId)) != nil {
                        Leads(.exercise(exercise.exerciseId), exercise.name, note: t.plan(exercise: exercise))
                    } else { Line(label: exercise.name, value: t.plan(exercise: exercise)) }
                }
                Problem(requests: requests)
                answer(book, offer).padding(.top, 20)
            } else { EmptyNote(text: t[.newsNone]) }
        }
        .onAppear { if self.offer == nil { self.offer = app.core.social?.offer(id: id) } }
        .sheet(item: $person) { PersonSheet(person: $0, requests: requests) }
    }

    @ViewBuilder
    private func answer(_ book: SocialBook, _ offer: RoutineOffer) -> some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            if let taken {
                Text(t[.routineTaken])
                Button(t[.chooseDays]) { router.open(.routine(taken.id)) }.soft()
            } else {
                Go(t[.routineTake]) {
                    requests.run {
                        taken = try await book.take(offer: offer)
                        Feel.done()
                    }
                }
                .disabled(requests.busy)
                Button(t[.routineNoThanks]) {
                    requests.run {
                        try await book.decline(offer: offer)
                        router.back()
                    }
                }
                .flush()
                .disabled(requests.busy)
                // Everything about the person stands there: hiding, blocking and reporting.
                Button(t[.reportPerson]) { person = KnownPerson(id: offer.person, name: offer.name, friend: app.social?.friends.first { $0.id == offer.person }) }.flush()
            }
        }
    }
}
