import CadansCore
import SwiftUI

/// Looks at everything the user allows, says what today asks for and answers questions.
struct CoachScreen: View {
    private struct Shown {
        let day: DayAdvice?
        let parts: [CoachPart]
        let suggestions: [Topic]
        let on: Bool
        let all: Bool
        let insights: [Insight]
        let decisions: [Proposal]
        let memories: [CoachMemory]
        let mayRemember: Bool

        init(_ core: AppCore) throws {
            let granted = core.profiles.consents().granted
            let areas = CoachPermission.entries.filter { $0 != .memory && $0 != .proactive }
            day = try core.talk.day()
            parts = try core.talk.analysis()
            suggestions = try core.talk.suggestions()
            on = areas.contains { granted.contains($0) }
            all = areas.allSatisfy { granted.contains($0) }
            insights = try core.coach.insights()
            decisions = try core.coach.decisions()
            memories = try core.coach.memories()
            mayRemember = core.profiles.allows(permission: .memory)
        }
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
        Page(title: t[.tabCoach]) {
            if let data {
                if !data.on { EmptyNote(title: t[.coachOffTitle], text: t[.coachOffBody], action: t[.coachPermissions]) { router.open(.permissions) } }
                if let day = data.day { DayCard(day: day) }
                AskCoach(suggestions: data.suggestions)
                if !data.parts.isEmpty {
                    Block(title: t[.analysisTitle]) {
                        if !data.all { Quiet(t[.analysisOff]).padding(.bottom, 4) }
                        VStack(spacing: 10) { ForEach(data.parts, id: \.card) { PartCard(part: $0) } }
                        Leads(.links, t[.linksTitle])
                    }
                }
            }
        } side: {
            if let data {
                if data.on {
                    Heading(title: t[.noticedTitle])
                    if data.insights.isEmpty { EmptyNote(title: t[.coachQuietTitle], text: t[.coachQuietBody]) }
                }
                if let message { Text(message).look(.name).padding(.vertical, 10) }
                ForEach(data.insights, id: \.self) { insight in
                    InsightBlock(insight: insight) {
                        message = t[app.core.coach.approve(insight: insight) ? .decisionApproved : .proposalOutdated]
                        AccessibilityNotification.Announcement(message ?? "").post()
                    } onDecline: { app.core.coach.decline(insight: insight) }
                }
                if data.mayRemember { notes(data.memories) }
                if !data.decisions.isEmpty {
                    Heading(title: t[.decisions])
                    Rows(Array(data.decisions.prefix(20)), id: \.id) { decision in
                        Line(
                            label: t.change(change: decision.change), value: t[decision.status == .approved ? .decisionApproved : .decisionDeclined],
                            note: decision.decidedAtMs.map { t.relative(day: app.core.dayOf(epochMs: $0.int64Value)) }
                        )
                    }
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(t[.coachPermissions], systemImage: "slider.horizontal.3") { router.open(.permissions) } } }
        .reads($data) { try Shown($0) }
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
        Quiet(t[.coachNotesBody]).padding(.vertical, 8)
        Rows(memories, id: \.id) { memory in
            HStack(spacing: 12) {
                Button { write(memory) } label: { Entry(title: memory.text, note: t.relative(day: app.core.dayOf(epochMs: memory.createdAtMs)), leads: false) }.pressable()
                TrashButton(memory.text) { app.core.coach.forget(id: memory.id) }
            }
        }
        if !memories.isEmpty {
            Button(t[.forgetEverything], role: .destructive) { clearing = true }.flush().padding(.vertical, 8)
        }
    }
}

extension AppModel {
    /// Opens the workout that is going on, or starts this one.
    func train(_ routine: Routine?) {
        if core.training.activeWorkout() == nil, let routine { _ = core.training.start(routine: routine, name: routine.name) }
        if core.training.activeWorkout() != nil { workoutOpen = true }
    }
}

/// What the coach thinks of a night or an activity: a sign and a few words to see at a glance, and why in a few lines.
struct CoachSays: View {
    @Environment(AppModel.self) private var app
    let note: CoachNote

    private var symbol: String {
        switch note.rating {
        case .good: "hand.thumbsup.fill"
        case .fair: "arrow.up.right"
        default: "exclamationmark"
        }
    }

    var body: some View {
        Slab(hue: .night) {
            HStack(alignment: .top, spacing: 14) {
                Badge(symbol: symbol)
                VStack(alignment: .leading, spacing: 2) {
                    Quiet(app.t[.tabCoach])
                    Headline(note.title, .subhead)
                }
            }
            ForEach(note.lines, id: \.self) { Text($0).look(.body).fixedSize(horizontal: false, vertical: true) }
        }
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("coachSays")
    }

    private struct Badge: View {
        @Environment(\.ground) private var ground
        let symbol: String

        var body: some View {
            Image(systemName: symbol).font(.system(size: 20, weight: .bold)).foregroundStyle(ground.onPop)
                .frame(width: 48, height: 48).background(ground.pop, in: Circle()).accessibilityHidden(true)
        }
    }
}

// MARK: Today

/// What today asks for, why, and the button that goes with it.
private struct DayCard: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let day: DayAdvice

    private var hue: Hue {
        switch day.call {
        case .done: .friends
        case .easy, .rest, .skipped: .sky
        default: .training
        }
    }

    var body: some View {
        let t = app.t
        Slab(hue: hue) {
            Text(t[.today]).look(.name)
            Headline(day.title, .headline)
            if !day.body.isEmpty { Text(day.body).fixedSize(horizontal: false, vertical: true) }
            if !day.reasons.isEmpty { VStack(alignment: .leading, spacing: 4) { ForEach(day.reasons, id: \.self) { Quiet($0) } }.padding(.top, 4) }
            choices(t)
        }
    }

    @ViewBuilder
    private func choices(_ t: Texts) -> some View {
        switch day.call {
        case .busy: Go(t[.doContinue]) { app.train(nil) }.padding(.top, 8)
        case .go, .lighter, .free: Go(t[.doStart]) { app.train(day.routine) }.padding(.top, 8)
        case .setup: Go(t[.makePlan]) { router.open(.plan) }.padding(.top, 8)
        default: EmptyView()
        }
        if let routine = day.routine {
            switch day.call {
            case .go, .lighter: Button(t[.doSkip]) { app.core.training.skip(routineId: routine.id, day: app.core.today) }.soft()
            case .skipped: Button(t[.doUnskip]) { app.core.training.unskip(routineId: routine.id, day: app.core.today) }.soft().padding(.top, 8)
            default: EmptyView()
            }
        }
    }
}

// MARK: Questions

/// A field for a question, questions that make sense now, and the answers with the newest first. On the page of a
/// product everything is about that product.
struct AskCoach: View {
    @Environment(AppModel.self) private var app
    @Environment(\.accessibilityReduceMotion) private var still
    var suggestions: [Topic] = []
    var product: Product?
    @State private var typed = ""
    @State private var answers: [CoachAnswer] = []
    /// The question that the model on the phone is thinking about.
    @State private var asked: String?
    @State private var last: Product?

    var body: some View {
        let t = app.t
        Block(title: t[product == nil ? .askTitle : .productAskTitle]) {
            HStack(alignment: .bottom, spacing: 8) {
                Words(t[product == nil ? .askHint : .productAskHint], text: $typed, axis: .vertical).lineLimit(1...5).submitLabel(.send).padding(.vertical, 13).accessibilityIdentifier("ask")
                IconButton(symbol: "arrow.up", label: t[.askSend], strong: true, action: send).disabled(typed.trimmed.isEmpty || asked != nil).padding(.trailing, -10)
            }
            .padding(.vertical, -10)
            .framed()
            // A field of more than one line gets a new line from the key that says "send".
            .onChange(of: typed) { _, new in
                if new.contains(where: \.isNewline) { send() } else if new.count > 300 { typed = String(new.prefix(300)) }
            }
            Quiet(t[product == nil ? .askRules : .productAskRules]).padding(.vertical, 4)
            if product == nil { scan(t) }
            if answers.isEmpty && asked == nil {
                if let product { Asks(asks: app.core.talk.product.asks(product: product)) { ask($0, product) } } else {
                    Topics(topics: suggestions, pick: ask)
                    Quiet(t[.siriHint]).padding(.top, 6)
                }
            }
            VStack(spacing: 10) {
                if let asked { waiting(asked) }
                ForEach(answers, id: \.identity) { answer in
                    AnswerBlock(answer: answer, newest: answer === answers.first && asked == nil, onPage: product != nil, ask: ask, askProduct: ask).transition(.opacity)
                }
            }
            if !answers.isEmpty {
                Button(t[.askClear]) {
                    app.core.talk.clear()
                    withAnimation(still ? nil : .settle) { answers = [] }
                }
                .flush()
            }
        }
        .onAppear {
            answers = app.core.talk.answers.filter { product == nil || $0.product?.code == product?.code }
            last = app.core.products.last()
        }
    }

    @ViewBuilder
    private func scan(_ t: Texts) -> some View {
        Button { app.scanning = true } label: { Label(t[.scanProduct], systemImage: "barcode.viewfinder") }.soft()
        if let last { Leads(.product(last.code), last.food.name, note: t[.lastProduct]) }
    }

    private func waiting(_ question: String) -> some View {
        Panel {
            Text(question).look(.name)
            HStack(spacing: 10) {
                ProgressView()
                Quiet(app.t[.askThinking])
            }
        }
        .accessibilityElement(children: .combine)
    }

    private func ask(_ topic: Topic) { put { $0.talk.ask(topic: topic) } }
    private func ask(_ ask: ProductAsk, _ product: Product) { put { $0.talk.product.ask(ask: ask, product: product) } }

    private func send() {
        let question = typed.trimmed
        typed = asked == nil ? "" : question
        guard !question.isEmpty, asked == nil else { return }
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        if let product { put { $0.talk.product.ask(typed: question, product: product) } } else { put { $0.talk.ask(typed: question) } }
    }

    /// The fixed rules answer first. Only what they do not know goes to the model on the phone, and never for somebody under 18.
    private func put(_ find: @escaping (AppCore) -> CoachAnswer) {
        let core = app.core
        let locale = app.locale
        Task {
            var answer = await Task.detached(priority: .userInitiated) { find(core) }.value
            if answer.topic == nil, PhoneModel.isReady(locale), !core.talk.isMinor {
                withAnimation(still ? nil : .settle) { asked = answer.question }
                let about = answer.product
                let facts = await Task.detached { core.talk.facts() + (about.map { core.talk.product.facts(product: $0) } ?? "") }.value
                if let words = await PhoneModel.answer(answer.question, facts: facts, locale: locale) { answer = answer.told(words) }
            }
            core.talk.keep(answer: answer)
            withAnimation(still ? nil : .settle) {
                asked = nil
                answers = Array(([answer] + answers).prefix(20))
            }
            AccessibilityNotification.Announcement(answer.lines.joined(separator: " ")).post()
        }
    }
}

extension CoachAnswer {
    /// Two equal answers are still two answers.
    fileprivate var identity: ObjectIdentifier { ObjectIdentifier(self) }

    /// The same question with the words of the model on the phone.
    fileprivate func told(_ words: String) -> CoachAnswer {
        CoachAnswer(question: question, topic: nil, lines: [words], ideas: [], meal: meal, exercises: [], step: nil, next: next, modelled: true, product: product, asks: asks, day: nil, menu: nil)
    }
}

private struct Topics: View {
    @Environment(AppModel.self) private var app
    let topics: [Topic]
    let pick: (Topic) -> Void

    var body: some View {
        Flow { ForEach(topics, id: \.self) { topic in Button(app.t.name(value: topic)) { pick(topic) }.soft() } }
    }
}

private struct Asks: View {
    @Environment(AppModel.self) private var app
    let asks: [ProductAsk]
    let pick: (ProductAsk) -> Void

    var body: some View {
        Flow { ForEach(asks, id: \.self) { ask in Button(app.t.name(value: ask)) { pick(ask) }.soft() } }
    }
}

private struct AnswerBlock: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(AppParts.self) private var parts
    @Environment(\.evening) private var evening
    let answer: CoachAnswer
    let newest: Bool
    /// On the page of the product itself, so there is no need to lead to it.
    let onPage: Bool
    let ask: (Topic) -> Void
    let askProduct: (ProductAsk, Product) -> Void
    @State private var logged: Set<Int> = []
    @State private var spot = Spot()

    var body: some View {
        let t = app.t
        Panel {
            Text(answer.question).look(.name).accessibilityAddTraits(.isHeader)
            ForEach(Array(answer.lines.enumerated()), id: \.offset) { Text($0.element).fixedSize(horizontal: false, vertical: true) }
            if answer.modelled { Quiet(t[.askModel]) }
            ForEach(Array(answer.ideas.enumerated()), id: \.offset) { index, idea in
                let done = logged.contains(index)
                HStack(spacing: 12) {
                    Entry(title: idea.name, note: t.about(idea: idea), leads: false)
                    let words: T = answer.day == nil ? (done ? .doLogged : .doLogIdea) : (done ? .productAdded : .productTomorrow)
                    IconButton(symbol: done ? "checkmark" : "plus", label: "\(t[words]): \(idea.name)", strong: !done) {
                        Feel.done()
                        app.core.nutrition.logIdea(idea: idea, meal: answer.meal, day: answer.day ?? app.core.today)
                        logged.insert(index)
                    }
                    .disabled(done)
                }
            }
            if let menu = answer.menu { MenuBlock(menu: menu) { app.core.talk.keep(answer: answer, menu: $0) } }
            ForEach(answer.exercises, id: \.id) { Leads(.exercise($0.id), $0.name) }
            if let step = answer.step { Button(t.name(value: step)) { follow(step) }.filled().remembers(spot).padding(.top, 6) }
            if let product = answer.product {
                if !onPage { Leads(.product(product.code), product.food.name) }
                if newest && !answer.asks.isEmpty { Asks(asks: answer.asks) { askProduct($0, product) }.padding(.top, 6) }
            }
            if newest && !answer.next.isEmpty { Topics(topics: answer.next, pick: ask).padding(.top, 6) }
        }
    }

    private func follow(_ step: CoachStep) {
        switch step {
        case .food: parts.show(.food, from: spot.frame, evening: evening, app)
        case .targets: router.open(.targets)
        case .recovery: router.open(.recovery)
        case .sleep: router.open(.sleep)
        case .checkin: router.open(.checkIn(app.core.today))
        case .training: parts.show(.training, from: spot.frame, evening: evening, app)
        case .weight: router.open(.metric(.weight))
        case .links: router.open(.links)
        case .permissions: router.open(.permissions)
        default: app.train(try? app.core.training.nextRoutine())
        }
    }
}

// MARK: The analysis

/// One part of the analysis, in the colour of the part of the app that it opens.
private struct PartCard: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(AppParts.self) private var parts
    @Environment(\.evening) private var evening
    @State private var spot = Spot()
    let part: CoachPart

    var body: some View {
        Button(action: open) {
            Slab(hue: part.card.place.hue) {
                Text(part.title).look(.name)
                Headline(part.value, .subhead).padding(.vertical, -4)
                ForEach(part.lines, id: \.self) { Quiet($0) }
            }
            .multilineTextAlignment(.leading)
            .accessibilityElement(children: .combine)
        }
        .pressable()
        .remembers(spot)
    }

    private func open() {
        switch part.card {
        case .training: parts.show(.training, from: spot.frame, corner: 38, evening: evening, app)
        case .nutrition: parts.show(.food, from: spot.frame, corner: 38, evening: evening, app)
        case .recovery: grow(into: .recovery)
        case .sleep: grow(into: .sleep)
        case .activity: grow(into: .activities)
        default: grow(into: .metric(.weight))
        }
    }

    private func grow(into route: Route) {
        parts.curtain.draw(from: spot.frame, corner: 38, route.hue.ground(evening: evening).field) { router.open(route) }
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
            Headline(t.title(insight: insight), .subhead)
            Text(t.body(insight: insight)).fixedSize(horizontal: false, vertical: true)
            if let change = insight.proposal {
                // The page itself is dark, so what can be decided stands on a lighter surface.
                Panel {
                    Quiet(t[.proposalTitle])
                    Text(t.change(change: change)).look(.title)
                    Flow {
                        Button(t[.approve], action: onApprove).filled()
                        Button(t[.decline], action: onDecline).soft()
                    }
                    .padding(.top, 6)
                }
                .padding(.vertical, 8)
            }
            if why { ForEach(insight.facts, id: \.self) { Line(label: t.label(fact: $0), value: t.value(fact: $0)) } }
            if !insight.facts.isEmpty { Button(t[why ? .close : .whyThis]) { withAnimation(.settle) { why.toggle() } }.flush() }
        }
        .padding(.vertical, 14)
    }
}
