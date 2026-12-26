import SwiftUI

// Everything moves on two springs: `bounce` for what a finger touches, `settle` for what takes a new place.
@MainActor
enum Feel {
    static func tick() { UISelectionFeedbackGenerator().selectionChanged() }
    static func tap() { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
    static func done() { UINotificationFeedbackGenerator().notificationOccurred(.success) }
}

extension Animation {
    static let bounce = Animation.spring(response: 0.31, dampingFraction: 0.58)
    static let settle = Animation.spring(response: 0.39, dampingFraction: 0.84)
    /// Bars that grow and lines that draw themselves.
    static let grow = Animation.spring(response: 0.5, dampingFraction: 0.64)
}

// MARK: Colours of a place

extension EnvironmentValues {
    /// The colours that everything inside has.
    @Entry var ground = Ground.blank
    /// Whether the phone is dark. Apart from `colorScheme`, because a cobalt field needs light controls by day as well.
    @Entry var evening = false
    /// Lets what stands on a screen come up one after the other. Nil where things are simply there.
    @Entry var arrival: Arrival?
    /// How many rows of a long list are shown at once, with a button for more. Nil where rows are only made when they come on the screen.
    @Entry var handful: Int?
    /// True inside something that comes up as a whole.
    @Entry var carried = false
    /// The one of a part of the app, which starts again when somebody comes back to it.
    @Entry var rootArrival: Arrival?
    /// Room that the bar with the parts of the app takes at the bottom of a screen.
    @Entry var barRoom: CGFloat = 40
    /// True while a sheet lies over it. What moves all the time then stands still.
    @Entry var resting = false
}

extension View {
    func painted(_ hue: Hue) -> some View { modifier(Painted(hue: hue)) }

    /// Text, controls and pictures inside follow this ground.
    func standing(on ground: Ground) -> some View {
        environment(\.ground, ground)
            .environment(\.colorScheme, ground.dark ? .dark : .light)
            .foregroundStyle(ground.ink)
            .tint(ground.touch)
            .font(Look.body.font)
    }

    /// A sheet in the softer colour of the place that opened it.
    func sheetLook(_ ground: Ground) -> some View {
        standing(on: ground.onSheet).presentationBackground(ground.sheet).presentationCornerRadius(38)
    }

    /// Comes before `sheet`, or what is on that sheet stands still as well.
    func rests(while covered: Bool) -> some View { transformEnvironment(\.resting) { $0 = $0 || covered } }

    /// The navigation bar in the colour of the field, with a clock that can be read on it.
    func bar(_ ground: Ground) -> some View {
        toolbarBackground(ground.field, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbarColorScheme(ground.dark ? .dark : .light, for: .navigationBar)
    }
}

private struct Painted: ViewModifier {
    @Environment(\.evening) private var evening
    let hue: Hue

    func body(content: Content) -> some View { content.standing(on: hue.ground(evening: evening)) }
}

// MARK: Coming up

/// One screen that opens. What is scrolled to later is simply there.
@MainActor
final class Arrival {
    private var opened: Date?
    private var turn = 0

    var over: Bool { opened.map { Date.now.timeIntervalSince($0) > 0.45 } ?? false }

    func next() -> Int {
        if opened == nil { opened = .now }
        turn += 1
        return turn - 1
    }

    /// For a part of the app that somebody comes back to.
    func again() {
        opened = nil
        turn = 0
    }
}

private struct Arrive: ViewModifier {
    private enum Place { case unknown, below, here }

    @Environment(\.arrival) private var arrival
    @Environment(\.carried) private var carried
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var place = Place.unknown
    let far: CGFloat
    let fades: Bool

    private var moves: Bool { !still && !carried && arrival?.over == false }

    func body(content: Content) -> some View {
        let below = place == .below || (place == .unknown && moves)
        content
            .offset(y: below ? far : 0)
            .opacity(below && fades ? 0 : 1)
            .environment(\.carried, true)
            .onAppear {
                guard moves, let arrival else { return place = .here }
                let animation = Animation.settle.delay(Double(min(arrival.next(), 9)) * 0.05)
                if place == .here {
                    place = .below
                    DispatchQueue.main.async { withAnimation(animation) { place = .here } }
                } else { withAnimation(animation) { place = .here } }
            }
    }
}

extension View {
    /// Comes up after what stands above it.
    func arrive(far: CGFloat = 56, fades: Bool = true) -> some View { modifier(Arrive(far: far, fades: fades)) }
}

// MARK: Flood

/// Colour that grows from the place that was touched until it fills the screen. Then the new screen takes over.
@MainActor
@Observable
final class Curtain {
    struct Cloth: Identifiable {
        let id = UUID()
        let from: CGRect
        let corner: CGFloat
        let color: Color
    }

    fileprivate(set) var cloth: Cloth?
    @ObservationIgnored private var swap: (() -> Void)?

    /// `swap` puts the new screen in place while nobody can see it.
    func draw(from: CGRect, corner: CGFloat? = nil, _ color: Color, swap: @escaping () -> Void) {
        guard !UIAccessibility.isReduceMotionEnabled, from.width > 0 else { return swap() }
        // Somebody who taps again while the colour still spreads, gets what was tapped last.
        guard cloth == nil else {
            if self.swap == nil { swap() } else { self.swap = swap }
            return
        }
        self.swap = swap
        cloth = Cloth(from: from, corner: corner ?? min(from.width, from.height) / 2, color: color)
    }

    fileprivate func land() {
        var quietly = Transaction()
        quietly.disablesAnimations = true
        withTransaction(quietly) { swap?() }
        swap = nil
    }
}

struct CurtainView: View {
    let curtain: Curtain

    var body: some View {
        ZStack { if let cloth = curtain.cloth { Falling(cloth: cloth, onLand: curtain.land) { curtain.cloth = nil }.id(cloth.id) } }
            .ignoresSafeArea()
            .accessibilityHidden(true)
    }
}

private struct Falling: View {
    let cloth: Curtain.Cloth
    let onLand: () -> Void
    let onGone: () -> Void
    @State private var share = 0.0
    @State private var leaving = false

    var body: some View {
        Spread(from: cloth.from, corner: cloth.corner, share: share)
            .fill(cloth.color)
            .opacity(leaving ? 0 : 1)
            .contentShape(Rectangle())
            .onAppear {
                withAnimation(.timingCurve(0.35, 0, 0.1, 1, duration: 0.44)) { share = 1 } completion: {
                    onLand()
                    Task {
                        // The new screen needs a moment to stand.
                        try? await Task.sleep(for: .milliseconds(60))
                        withAnimation(.easeOut(duration: 0.14)) { leaving = true } completion: { onGone() }
                    }
                }
            }
    }
}

/// From one rectangle to the whole screen. A round one stays a circle until it is off the screen.
private struct Spread: Shape {
    let from: CGRect
    let corner: CGFloat
    var share: Double
    var animatableData: Double {
        get { share }
        set { share = newValue }
    }

    func path(in rect: CGRect) -> Path {
        if share >= 1 { return Path(rect) }
        if corner >= min(from.width, from.height) / 2 - 0.5 {
            let middle = CGPoint(x: from.midX, y: from.midY)
            let far = hypot(max(middle.x, rect.width - middle.x), max(middle.y, rect.height - middle.y))
            let radius = max(from.width, from.height) / 2 * (1 - share) + far * share
            return Path(ellipseIn: CGRect(x: middle.x - radius, y: middle.y - radius, width: radius * 2, height: radius * 2))
        }
        func between(_ a: CGFloat, _ b: CGFloat) -> CGFloat { a + (b - a) * share }
        let now = CGRect(x: between(from.minX, rect.minX), y: between(from.minY, rect.minY), width: between(from.width, rect.width), height: between(from.height, rect.height))
        return Path(roundedRect: now, cornerRadius: corner)
    }
}

/// Remembers where a view stands, without drawing it again for every step of scrolling.
@MainActor
final class Spot {
    var frame = CGRect.zero
}

extension View {
    func remembers(_ spot: Spot) -> some View {
        onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { spot.frame = $0 }
    }
}

// MARK: Pictures that move

/// A drawing that grows from 0 to 1 when it appears, follows `share` smoothly and can drift, like water. It drifts for a
/// while when it comes into view or changes, and then lies still. For ever would only cost battery.
struct Alive: View {
    typealias Draw = (_ context: inout GraphicsContext, _ size: CGSize, _ grown: CGFloat, _ share: CGFloat, _ drift: CGFloat) -> Void

    @Environment(\.arrival) private var arrival
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var grown = 0.0
    @State private var rounds = 0.0
    var share = 1.0
    var order = 0
    /// Seconds for one round, or nil for a drawing that only grows.
    var drifts: Double?
    let draw: Draw

    var body: some View {
        Drifting(rounds: rounds, grown: grown, share: min(max(share.isFinite ? share : 0, 0), 1), draw: draw)
            .animation(still ? nil : .settle, value: share)
            .onGeometryChange(for: Bool.self) { proxy in
                proxy.bounds(of: .scrollView).map { $0.intersects(CGRect(origin: .zero, size: proxy.size)) } ?? true
            } action: { if $0 { drift() } }
            .onChange(of: share) { drift() }
            .onAppear {
                if still { return grown = 1 }
                guard grown == 0 || arrival?.over == false else { return }
                grown = 0
                DispatchQueue.main.async { withAnimation(.grow.delay(0.12 + Double(order) * 0.045)) { grown = 1 } }
            }
            .accessibilityHidden(true)
    }

    private func drift() {
        guard let drifts, !still else { return }
        // Whole rounds, so that it always ends in the same place. It starts at full speed and slows down.
        let more = max((12 / drifts).rounded(), 1)
        withAnimation(.timingCurve(0.3, 0.4, 0.6, 1, duration: more * drifts * 1.35)) { rounds += more }
    }

    /// Apart from the frame, so that a change of the level does not hurry the waves.
    private struct Drifting: View, Animatable {
        var rounds: Double
        let grown: Double
        let share: Double
        let draw: Draw
        var animatableData: Double {
            get { rounds }
            set { rounds = newValue }
        }

        var body: some View { Frame(grown: grown, share: share, drift: rounds.truncatingRemainder(dividingBy: 1), draw: draw) }
    }

    private struct Frame: View, Animatable {
        var grown: Double
        var share: Double
        let drift: Double
        let draw: Draw
        var animatableData: AnimatablePair<Double, Double> {
            get { AnimatablePair(grown, share) }
            set {
                grown = newValue.first
                share = newValue.second
            }
        }

        var body: some View { Canvas { context, size in draw(&context, size, CGFloat(grown), CGFloat(share), CGFloat(drift)) } }
    }
}

/// A number whose digits turn when it changes and when it first appears. It becomes smaller when there is no room.
struct Rolling: View {
    @Environment(\.arrival) private var arrival
    @Environment(\.accessibilityReduceMotion) private var still
    let text: String
    var look = Look.large
    /// Only whether the digits have turned, never the text itself: that can already be another one by then.
    @State private var turned = false

    init(_ text: String, _ look: Look = .large) {
        self.text = text
        self.look = look
    }

    var body: some View {
        Text(still || turned ? text : String(text.map { $0.isNumber ? "0" : $0 }))
            .look(look)
            .monospacedDigit()
            .contentTransition(.numericText())
            .lineLimit(1)
            .minimumScaleFactor(0.3)
            .onAppear {
                guard !turned || arrival?.over == false else { return }
                turned = false
                DispatchQueue.main.async { withAnimation(.spring(duration: 0.7).delay(0.18)) { turned = true } }
            }
            .animation(.spring(duration: 0.45), value: text)
            .accessibilityLabel(text)
    }
}
