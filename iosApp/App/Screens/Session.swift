import CadansCore
import SwiftUI

/// Everything that somebody can be led through, each on a card in its own colour.
struct SessionCards: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        Heading(title: app.t[.sessionsTitle]).padding(.bottom, 8)
        ScrollView(.horizontal) {
            HStack(spacing: 12) {
                ForEach(SessionKind.entries, id: \.self) { kind in SessionCard(kind: kind, drawing: app.core.sessions.cover(kind: kind)).painted(kind.place.hue) }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, pageEdge)
        }
        .scrollIndicators(.hidden)
        .padding(.horizontal, -pageEdge)
    }
}

private struct SessionCard: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.ground) private var ground
    @ScaledMetric(relativeTo: .body) private var width: CGFloat = 172
    let kind: SessionKind
    let drawing: Drawing?

    var body: some View {
        Button { router.open(.session(kind)) } label: {
            VStack(alignment: .leading, spacing: 14) {
                if let drawing { ExerciseFigure(drawing: drawing, pose: true).frame(height: 92).accessibilityHidden(true) }
                Spacer(minLength: 0)
                Text(app.t.name(value: kind)).look(.name).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(18)
            .frame(width: min(width, 232))
            .frame(minHeight: 204, maxHeight: .infinity)
            .background(ground.field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
            .contentShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
        }
        .pressable()
    }
}

/// What is in a session, and how long it takes.
struct SessionScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let kind: SessionKind
    @State private var session: Session?
    @State private var running = false

    var body: some View {
        let t = app.t
        Page(title: t.name(value: kind)) {
            if let session {
                VStack(alignment: .leading, spacing: 10) {
                    Quiet(t[.sessionsBody])
                    Segments(items: kind.minutes.map(\.intValue), selected: Int(session.minutes), name: { t.duration(minutes: Int32($0)) }) {
                        self.session = app.core.sessions.ofLength(session: session, minutes: Int32($0))
                    }
                    Go(t[.sessionStart], symbol: "play.fill") { running = true }
                    Button(t[.sessionOther], systemImage: "arrow.triangle.2.circlepath") { self.session = app.core.sessions.other(session: session) }.soft()
                }
                .padding(.bottom, 12)
                Rows(Array(session.exercises.enumerated()), id: \.offset) { _, step in
                    Button { router.open(.exercise(step.exercise.id)) } label: {
                        HStack(spacing: 16) {
                            PoseTile(exercise: step.exercise)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(step.exercise.name).look(.name)
                                Quiet(t.about(step: step))
                            }
                            .multilineTextAlignment(.leading)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .padding(.vertical, 10).contentShape(Rectangle())
                    }
                    .pressable()
                }
            }
        }
        .onAppear { if session == nil { session = app.core.sessions.make(kind: kind, minutes: app.core.sessions.usualMinutes(kind: kind)) } }
        .fullScreenCover(isPresented: $running) { if let session { SessionRun(session: session).painted(kind.place.hue) } }
    }
}

/// The pose of an exercise on a small tile.
private struct PoseTile: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let exercise: Exercise
    @State private var drawing: Drawing?

    var body: some View {
        ZStack { if let drawing { ExerciseFigure(drawing: drawing, pose: true) } }
            .padding(9)
            .frame(width: 76, height: 76)
            .background(ground.panel, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
            .accessibilityHidden(true)
            .task(id: exercise.id) { drawing = try? app.core.training.drawing(exercise: exercise) }
    }
}

/// Leads somebody through a session. It only goes on while the screen is there, and what was done is kept.
private struct SessionRun: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase
    @ScaledMetric(relativeTo: .largeTitle) private var figure = 120.0
    let session: Session
    @State private var player: SessionPlayer
    @State private var moment: SessionMoment
    @State private var running = true
    @State private var began = Int64(Date.now.timeIntervalSince1970 * 1000)
    @State private var kept: Int?
    @State private var stopping = false

    init(session: Session) {
        self.session = session
        let player = SessionPlayer(session: session, elapsed: 0)
        _player = State(initialValue: player)
        _moment = State(initialValue: player.moment(now: 0))
    }

    /// Milliseconds that only go up, also when somebody changes the clock of the phone.
    private var now: Int64 { Int64(ProcessInfo.processInfo.systemUptime * 1000) }

    var body: some View {
        let t = app.t
        VStack(spacing: 12) {
            HStack(spacing: 14) {
                IconButton(symbol: "xmark", label: t[.close], action: leave)
                Meter(value: Double(session.passed(moment: moment)), goal: Double(session.seconds), label: t.name(value: session.kind))
                IconButton(symbol: Sounds.shared.on ? "speaker.wave.2.fill" : "speaker.slash.fill", label: t[Sounds.shared.on ? .soundOff : .soundOn]) {
                    Sounds.shared.toggle()
                    if !Sounds.shared.on { Voice.shared.hush() }
                }
            }
            if moment.done { finished } else { doing }
        }
        .padding(.horizontal, 20).padding(.vertical, 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(ground.field.ignoresSafeArea())
        .onAppear {
            Sounds.shared.prepare()
            player.resume(now: now)
            UIApplication.shared.isIdleTimerDisabled = true
        }
        .onDisappear {
            Voice.shared.hush()
            UIApplication.shared.isIdleTimerDisabled = false
        }
        .task { await play() }
        .onChange(of: phase) { _, phase in if phase == .background { pause() } }
        .confirm(t[.sessionStop], t[.sessionStopBody], action: t[.holdStop], shown: $stopping) {
            _ = app.core.sessions.finish(session: session, elapsedMs: player.at(now: now), startedAtMs: began)
            dismiss()
        }
    }

    // MARK: Doing it

    private var doing: some View {
        GeometryReader { room in
            // On its side or on a tablet the drawing stands next to the time.
            let wide = room.size.width > room.size.height
            let layout = wide ? AnyLayout(HStackLayout(spacing: 24)) : AnyLayout(VStackLayout(spacing: 8))
            layout {
                SessionFigure(exercise: session.steps[Int(moment.index)].exercise).frame(maxWidth: .infinity, maxHeight: .infinity)
                words.frame(maxWidth: .infinity)
            }
            .frame(width: room.size.width, height: room.size.height)
        }
    }

    private var words: some View {
        let t = app.t
        let step = session.steps[Int(moment.index)]
        let next = Int(moment.index) + 1
        let label = [step.side == .both ? nil : t.name(value: step.side), moment.lead > 0 ? t[.holdReady] : nil].compactMap { $0 }.joined(separator: " · ")
        let left = moment.lead > 0 ? moment.lead : moment.left
        return VStack(spacing: 4) {
            Text(step.exercise.name).look(.title).multilineTextAlignment(.center).minimumScaleFactor(0.7).accessibilityAddTraits(.isHeader)
            Quiet(label.isEmpty ? t.with(key: .holdGoal, first: t.held(seconds: step.hold)) : label)
            // Has to be readable from the floor.
            Text(left < 120 ? "\(left)" : t.clock(seconds: left))
                .font(.custom(Look.Weight.heavy.rawValue, fixedSize: min(figure, 170))).monospacedDigit().lineLimit(1).minimumScaleFactor(0.4)
                .foregroundStyle(moment.lead > 0 ? ground.quiet : ground.ink)
                .contentTransition(.numericText(value: -Double(left)))
                .animation(.snappy, value: left)
                .accessibilityAddTraits(.updatesFrequently)
            Quiet(next < session.steps.count ? t.with(key: .sessionNext, first: session.steps[next].exercise.name) : " ")
            HStack(spacing: 24) {
                IconButton(symbol: "backward.end.fill", label: t[.sessionBackOne]) { jump { player.previous(now: now) } }
                Button { running ? pause() : resume() } label: {
                    Image(systemName: running ? "pause.fill" : "play.fill")
                        .font(.system(size: 32, weight: .bold)).foregroundStyle(ground.onAction)
                        .contentTransition(.symbolEffect(.replace))
                        .frame(width: 84, height: 84).background(ground.action, in: Circle()).contentShape(Circle())
                }
                .pressable()
                .accessibilityLabel(t[running ? .sessionPause : .sessionResume])
                IconButton(symbol: "forward.end.fill", label: t[.sessionNextOne]) { jump { player.next(now: now) } }
            }
            .padding(.top, 10).padding(.bottom, 8)
        }
    }

    private var finished: some View {
        let t = app.t
        return VStack(spacing: 8) {
            Spacer()
            Headline(t[.sessionDone]).multilineTextAlignment(.center)
            Text("\(t.name(value: session.kind)) · \(t.duration(minutes: Int32(kept ?? Int(session.minutes))))").look(.title).multilineTextAlignment(.center)
            if kept != nil { Quiet(t[.sessionSaved]).multilineTextAlignment(.center) }
            Spacer()
            Go(t[.done], symbol: "checkmark") { dismiss() }
        }
        .frame(maxWidth: 520)
    }

    // MARK: The time

    private func play() async {
        while !Task.isCancelled {
            let time = now
            for cue in player.hear(now: time) { hear(cue, time) }
            show(time)
            try? await Task.sleep(for: .milliseconds(50))
        }
    }

    private func hear(_ cue: SessionCue, _ time: Int64) {
        switch cue.kind {
        case .go:
            Sounds.shared.play(.go)
            Feel.tick()
        case .tick: Sounds.shared.play(.tick)
        case .done:
            Sounds.shared.play(.done)
            Feel.done()
            kept = app.core.sessions.finish(session: session, elapsedMs: player.at(now: time), startedAtMs: began).map { Int($0.minutes) }
        default: break
        }
        if let words = app.core.sessions.spoken(session: session, cue: cue) { Voice.shared.say(words, language: app.t.language) }
    }

    /// Only what changed is drawn again.
    private func show(_ time: Int64) {
        let next = player.moment(now: time)
        if next != moment { moment = next }
        if running != player.running { running = player.running }
    }

    private func pause() {
        player.pause(now: now)
        Voice.shared.hush()
        show(now)
        UIApplication.shared.isIdleTimerDisabled = false
    }

    private func resume() {
        player.resume(now: now)
        show(now)
        UIApplication.shared.isIdleTimerDisabled = true
    }

    private func jump(_ go: () -> Void) {
        go()
        show(now)
    }

    private func leave() {
        if moment.done { return dismiss() }
        pause()
        stopping = true
    }
}

private struct SessionFigure: View {
    @Environment(AppModel.self) private var app
    let exercise: Exercise
    @State private var drawing: Drawing?

    var body: some View {
        ZStack { if let drawing { ExerciseFigure(drawing: drawing).id(exercise.id).transition(.opacity) } }
            .padding(8)
            .accessibilityHidden(true)
            .task(id: exercise.id) {
                let next = try? app.core.training.drawing(exercise: exercise)
                withAnimation(.settle) { drawing = next }
            }
    }
}
