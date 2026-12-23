import SwiftUI

/// Whatever can be touched gives way under the finger and springs back.
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.contentShape(Rectangle()).gives(way: configuration.isPressed)
    }
}

private struct GiveWay: ViewModifier {
    @Environment(\.accessibilityReduceMotion) private var still
    let pressed: Bool

    func body(content: Content) -> some View {
        content
            .scaleEffect(pressed && !still ? 0.955 : 1)
            .opacity(pressed && still ? 0.7 : 1)
            .animation(pressed ? .spring(response: 0.18, dampingFraction: 1) : .spring(response: 0.28, dampingFraction: 0.42), value: pressed)
    }
}

extension View {
    func gives(way pressed: Bool) -> some View { modifier(GiveWay(pressed: pressed)) }

    /// What most people came to do.
    func filled() -> some View { buttonStyle(PillStyle(kind: .strong)) }
    /// Everything else that can be done here.
    func soft() -> some View { buttonStyle(PillStyle(kind: .soft)) }
    /// Only words, that line up with the text around them.
    func flush() -> some View { buttonStyle(PillStyle(kind: .words)) }
    /// A row or a card that opens something.
    func pressable() -> some View { buttonStyle(PressStyle()) }
}

struct PillStyle: ButtonStyle {
    enum Kind { case strong, soft, words }

    @Environment(\.isEnabled) private var on
    @Environment(\.ground) private var ground
    let kind: Kind

    func makeBody(configuration: Configuration) -> some View {
        let ink = !on ? ground.quiet : kind == .strong ? ground.onAction : configuration.role == .destructive ? ground.error : ground.ink
        let back = kind == .words ? .clear : kind == .strong && on ? ground.action : ground.panel
        configuration.label
            .look(.label)
            .multilineTextAlignment(kind == .words ? .leading : .center)
            .foregroundStyle(ink)
            .padding(.horizontal, kind == .words ? 0 : 22)
            .padding(.vertical, 12)
            .frame(minHeight: 48)
            .background(back, in: Capsule())
            .contentShape(Capsule())
            .gives(way: configuration.isPressed)
    }
}

/// The one big button of a screen: wide, with an arrow in the colour of the place.
struct Go: View {
    @Environment(\.ground) private var ground
    @Environment(\.isEnabled) private var on
    let text: String
    var symbol = "arrow.forward"
    let action: () -> Void

    init(_ text: String, symbol: String = "arrow.forward", action: @escaping () -> Void) {
        self.text = text
        self.symbol = symbol
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Text(text).look(.title).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: symbol)
                    .font(.system(size: 20, weight: .bold))
                    .foregroundStyle(ground.dark ? ground.action : ground.ink)
                    .frame(width: 48, height: 48)
                    .background(ground.dark ? ground.onAction : ground.accent, in: Circle())
                    .opacity(on ? 1 : 0)
                    .accessibilityHidden(true)
            }
            .padding(.leading, 28).padding([.trailing, .vertical], 12)
            .frame(minHeight: 72)
            .foregroundStyle(on ? ground.onAction : ground.quiet)
            .background(on ? ground.action : ground.panel, in: shape)
            .contentShape(shape)
        }
        .pressable()
    }

    /// Fully round with one line, and with more lines the words still stay inside.
    private var shape: RoundedRectangle { RoundedRectangle(cornerRadius: 36, style: .circular) }
}

/// A round button with only a picture. `strong` is for the thing to do, the others stay back.
struct IconButton: View {
    @Environment(\.isEnabled) private var on
    @Environment(\.ground) private var ground
    let symbol: String
    let label: String
    var strong = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 18, weight: .bold))
                .foregroundStyle(!on ? ground.outline : strong ? ground.onAction : ground.ink)
                .frame(width: 48, height: 48)
                .background(strong && on ? ground.action : ground.panel, in: Circle())
                .contentShape(Circle())
        }
        .pressable()
        .accessibilityLabel(label)
        .accessibilityShowsLargeContentViewer { Label(label, systemImage: symbol) }
    }
}

/// One of several. The chosen one is filled.
struct Choice: View {
    @Environment(\.ground) private var ground
    let name: String
    let on: Bool
    var look = Look.label
    let action: () -> Void

    var body: some View {
        Button {
            Feel.tick()
            action()
        } label: {
            Text(name).look(look).multilineTextAlignment(.center)
                .padding(.horizontal, 18).padding(.vertical, 11)
                .frame(minWidth: 48, minHeight: 48)
                .foregroundStyle(on ? ground.onAction : ground.ink)
                .background(on ? ground.action : ground.panel, in: Capsule())
                .contentShape(Capsule())
                .animation(.settle, value: on)
        }
        .pressable()
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

/// Loose choices that wrap to as many lines as they need.
struct Choices<Item: Hashable>: View {
    let items: [Item]
    let isOn: (Item) -> Bool
    let name: (Item) -> String
    let pick: (Item) -> Void

    var body: some View {
        Flow(spacing: 8) {
            ForEach(items, id: \.self) { item in Choice(name: name(item), on: isOn(item)) { pick(item) } }
        }
        .padding(.vertical, 4)
    }
}

/// A few choices next to each other. The filled pill slides to the chosen one.
struct Segments<Item: Hashable>: View {
    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    @Environment(\.accessibilityReduceMotion) private var still
    @Namespace private var space
    let items: [Item]
    let selected: Item
    let name: (Item) -> String
    let pick: (Item) -> Void

    var body: some View {
        // Next to each other only while the words fit.
        if size.isAccessibilitySize { Choices(items: items, isOn: { $0 == selected }, name: name, pick: pick) } else {
            HStack(spacing: 0) {
                ForEach(items, id: \.self) { item in
                    let on = item == selected
                    Button {
                        Feel.tick()
                        withAnimation(still ? nil : .settle) { pick(item) }
                    } label: {
                        Text(name(item)).look(.label).lineLimit(1).minimumScaleFactor(0.6)
                            .foregroundStyle(on ? ground.onAction : ground.ink)
                            .padding(.horizontal, 6)
                            .frame(maxWidth: .infinity, minHeight: 48)
                            .background { if on { Capsule().fill(ground.action).matchedGeometryEffect(id: "pill", in: space) } }
                            .contentShape(Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            .padding(4)
            .background(ground.panel, in: Capsule())
            .animation(still ? nil : .settle, value: selected)
            .padding(.vertical, 8)
        }
    }
}

/// A round mark that jumps in when something is done.
struct Tick: View {
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let on: Bool
    var size: CGFloat = 32

    var body: some View {
        Circle().strokeBorder(ground.ink, lineWidth: 2.5)
            .overlay {
                Image(systemName: "checkmark")
                    .font(.system(size: size * 0.44, weight: .heavy))
                    .foregroundStyle(ground.onAction)
                    .frame(width: size, height: size)
                    .background(ground.action, in: Circle())
                    .scaleEffect(on ? 1 : 0.001)
            }
            .frame(width: size, height: size)
            .animation(still ? nil : .bounce, value: on)
            .accessibilityHidden(true)
    }
}

/// An answer to choose: a large pill with a round mark, or with its rank when the order matters.
struct Pick: View {
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let title: String
    var note: String?
    let on: Bool
    var mark: String?
    let action: () -> Void

    var body: some View {
        Button {
            Feel.tick()
            action()
        } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).look(.name)
                    if let note { Text(note).look(.note).foregroundStyle(on ? ground.onAction : ground.quiet) }
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                Circle().strokeBorder(on ? ground.onAction : ground.outline, lineWidth: 2.5)
                    .overlay {
                        Group { if let mark { Text(mark).look(.label) } else { Image(systemName: "checkmark").font(.system(size: 15, weight: .heavy)) } }
                            .foregroundStyle(ground.action)
                            .frame(width: 36, height: 36)
                            .background(ground.onAction, in: Circle())
                            .scaleEffect(on ? 1 : 0.001)
                    }
                    .frame(width: 36, height: 36)
                    .accessibilityHidden(mark == nil)
            }
            .padding(.leading, 22).padding(.trailing, 12).padding(.vertical, 12)
            .frame(minHeight: 60)
            .foregroundStyle(on ? ground.onAction : ground.ink)
            .background(on ? ground.action : ground.panel, in: RoundedRectangle(cornerRadius: 30, style: .continuous))
            .animation(still ? nil : .bounce, value: on)
        }
        .pressable()
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }
}

/// A number with a round button at each side. The digits turn.
struct CountStepper: View {
    @Environment(AppModel.self) private var app
    let title: String
    let value: Int
    let range: ClosedRange<Int>
    var step = 1
    var unit = ""
    /// How the number reads, when that is not the number alone.
    var format: ((Int) -> String)?
    let onChange: (Int) -> Void

    var body: some View {
        let shown = format?(value) ?? app.t.number(value: Double(value), decimals: 0) + unit
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 12) {
                Text(title).look(.name).fixedSize()
                Spacer(minLength: 0)
                buttons(shown)
            }
            VStack(alignment: .leading, spacing: 10) {
                Text(title).look(.name).fixedSize(horizontal: false, vertical: true)
                buttons(shown)
            }
        }
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityValue(shown)
        .accessibilityAdjustableAction { change($0 == .increment ? step : -step) }
    }

    private func buttons(_ shown: String) -> some View {
        HStack(spacing: 12) {
            IconButton(symbol: "minus", label: "\(title) −\(step)") { change(-step) }.disabled(value <= range.lowerBound)
            Rolling(shown, .small).frame(minWidth: 52)
            IconButton(symbol: "plus", label: "\(title) +\(step)") { change(step) }.disabled(value >= range.upperBound)
        }
    }

    private func change(_ by: Int) {
        let new = min(max(value + by, range.lowerBound), range.upperBound)
        guard new != value else { return }
        Feel.tick()
        onChange(new)
    }
}

/// A round button with three dots that opens a menu.
struct MoreMenu<Items: View>: View {
    @Environment(\.ground) private var ground
    let label: String
    var symbol = "ellipsis"
    @ViewBuilder let items: Items

    var body: some View {
        Menu { items } label: {
            Image(systemName: symbol).font(.system(size: 18, weight: .bold)).foregroundStyle(ground.ink)
                .frame(width: 48, height: 48).background(ground.panel, in: Circle()).contentShape(Circle())
        }
        .accessibilityLabel(label)
    }
}
