import CadansCore
import SwiftUI

/// The widest a column of text or rows gets.
let pageWidth: CGFloat = 680
/// From this width a screen has room for a second column.
let wideFrom: CGFloat = 840

// MARK: Screens

/// A scrolling screen of open rows. On a wide window `lead` and `side` move to a column of their own.
struct Page<Lead: View, Main: View, Side: View>: View {
    let title: String
    var large = false
    @ViewBuilder var lead: Lead
    @ViewBuilder var main: Main
    @ViewBuilder var side: Side

    private var twoParts: Bool { Side.self != EmptyView.self || Lead.self != EmptyView.self }

    var body: some View {
        GeometryReader { room in
            if twoParts && room.size.width >= wideFrom {
                HStack(spacing: 0) {
                    rows(width: room.size.width - 400) { main }
                    rows(width: 400) { lead; side }.frame(width: 400)
                }
            } else {
                rows(width: room.size.width) { lead; main; side }
            }
        }
        .background(Palette.paper.ignoresSafeArea())
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(large ? .large : .inline)
    }

    private func rows(width: CGFloat, @ViewBuilder _ content: () -> some View) -> some View {
        List {
            Group { content() }
                .listRowBackground(Color.clear)
                .listRowSeparatorTint(Palette.rule)
                .alignmentGuide(.listRowSeparatorTrailing) { $0.width }
                .listRowInsets(EdgeInsets(top: 0, leading: 0, bottom: 0, trailing: 0))
                .listSectionSeparator(.hidden)
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .contentMargins(.horizontal, max(16, (width - pageWidth) / 2), for: .scrollContent)
        .contentMargins(.bottom, 32, for: .scrollContent)
        .environment(\.defaultMinListRowHeight, 1)
    }
}

extension Page where Lead == EmptyView, Side == EmptyView {
    init(title: String, large: Bool = false, @ViewBuilder main: () -> Main) {
        self.init(title: title, large: large, lead: { EmptyView() }, main: main, side: { EmptyView() })
    }
}

extension Page where Lead == EmptyView {
    init(title: String, large: Bool = false, @ViewBuilder main: () -> Main, @ViewBuilder side: () -> Side) {
        self.init(title: title, large: large, lead: { EmptyView() }, main: main, side: side)
    }
}

/// A sheet with its own title, a way out and one main action.
struct SheetFrame<Content: View>: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let title: String
    let action: String
    var enabled = true
    let onAction: () -> Void
    @ViewBuilder let content: Content

    var body: some View {
        NavigationStack {
            content
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(app.t[.cancel]) { dismiss() } }
                    ToolbarItem(placement: .confirmationAction) { Button(action) { onAction() }.disabled(!enabled) }
                }
        }
    }
}

// MARK: Text

/// Supporting text.
struct Quiet: View {
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        Text(text).font(.subheadline).foregroundStyle(Palette.quiet).fixedSize(horizontal: false, vertical: true)
    }
}

/// The name of a part of a screen. With `open` the whole line leads further.
struct Heading: View {
    let title: String
    var symbol: String?
    var tint = Palette.quiet

    var body: some View {
        HStack(spacing: 10) {
            if let symbol { Image(systemName: symbol).foregroundStyle(tint).font(.headline).accessibilityHidden(true) }
            Text(title).font(.headline).foregroundStyle(Palette.ink)
        }
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

/// A heading with what belongs to it, as one row without lines in between.
struct Block<Content: View>: View {
    let title: String
    var symbol: String?
    var tint = Palette.quiet
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Heading(title: title, symbol: symbol, tint: tint)
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 14)
        .padding(.bottom, 10)
        .listRowSeparator(.hidden)
    }
}

/// Text on the left, a value on the right.
struct Line: View {
    @Environment(\.dynamicTypeSize) private var size
    let label: String
    let value: String
    var note: String?

    var body: some View {
        let layout = size.isAccessibilitySize ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2)) : AnyLayout(HStackLayout(spacing: 12))
        layout {
            VStack(alignment: .leading, spacing: 2) {
                Text(label).foregroundStyle(Palette.ink)
                if let note { Quiet(note) }
            }
            if !size.isAccessibilitySize { Spacer(minLength: 0) }
            Text(value).foregroundStyle(Palette.ink).monospacedDigit().multilineTextAlignment(size.isAccessibilitySize ? .leading : .trailing)
        }
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// A row that leads somewhere: a name, a note and an optional picture.
struct Entry: View {
    let title: String
    var note: String?
    var symbol: String?
    var tint = Palette.quiet

    var body: some View {
        HStack(spacing: 14) {
            if let symbol { Image(systemName: symbol).foregroundStyle(tint).frame(width: 26).accessibilityHidden(true) }
            VStack(alignment: .leading, spacing: 2) {
                Text(title).foregroundStyle(Palette.ink)
                if let note, !note.isEmpty { Quiet(note) }
            }
            Spacer(minLength: 0)
        }
        .padding(.vertical, 10)
        .frame(minHeight: 48)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// Tells what will be here and offers the way to get there.
struct EmptyNote: View {
    var title: String?
    let text: String
    var action: String?
    var onAction: () -> Void = {}

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title { Text(title).font(.headline) }
            Quiet(text)
            if let action { Button(action, action: onAction).buttonStyle(.borderedProminent).padding(.top, 6) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 12)
        .listRowSeparator(.hidden)
    }
}

// MARK: Figures

struct Meter: View {
    @Environment(\.accessibilityReduceMotion) private var still
    let value: Double
    let goal: Double
    let color: Color
    let label: String

    var body: some View {
        let share = goal > 0 ? min(max(value / goal, 0), 1) : 0
        Capsule().fill(color.opacity(0.2)).frame(height: 8)
            .overlay(alignment: .leading) {
                GeometryReader { room in Capsule().fill(color).frame(width: room.size.width * share) }
            }
            .clipShape(Capsule())
            .animation(still ? nil : .easeOut(duration: 0.25), value: share)
            .accessibilityElement()
            .accessibilityLabel(label)
            .accessibilityValue(share.formatted(.percent.precision(.fractionLength(0))))
            .accessibilityHidden(label.isEmpty)
    }
}

struct Big: View {
    let value: String
    let note: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            Text(value).font(.figureMedium)
            Quiet(note)
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: Input

/// A number with its name, its unit and, when it cannot be right, a word about that.
/// The most important button of a screen. While it is off, its text stays readable.
/// The main button of a screen. Drawn here, because the one of the system is close to invisible while it is off.
struct FilledStyle: ButtonStyle {
    @Environment(\.isEnabled) private var on
    @Environment(\.controlSize) private var size

    func makeBody(configuration: Configuration) -> some View {
        let large = size == .large
        configuration.label
            .fontWeight(.medium)
            .multilineTextAlignment(.center)
            .foregroundStyle(on ? Palette.onAccent : Palette.quiet)
            .padding(.horizontal, large ? 20 : 16)
            .padding(.vertical, large ? 14 : 10)
            .frame(minHeight: 44)
            .background(on ? Palette.accent : Palette.rule, in: Capsule())
            .opacity(configuration.isPressed ? 0.75 : 1)
            .contentShape(Capsule())
    }
}

extension View {
    func filled() -> some View { buttonStyle(FilledStyle()) }
}

struct NumberField: View {
    let label: String
    @Binding var text: String
    var unit: String?
    var whole = false
    var problem: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                Text(label).accessibilityHidden(true)
                Spacer(minLength: 8)
                TextField(label, text: $text, prompt: Text(verbatim: "–"))
                    .accessibilityLabel(label)
                    .keyboardType(whole ? .numberPad : .decimalPad)
                    .multilineTextAlignment(.trailing)
                    .monospacedDigit()
                    .frame(maxWidth: 140)
                    .onChange(of: text) { _, new in
                        let clean = String(new.filter { $0.isNumber || (!whole && ($0 == "," || $0 == ".")) }.prefix(14))
                        if clean != new { text = clean }
                    }
                if let unit { Text(unit).foregroundStyle(Palette.quiet) }
            }
            if let problem { Text(problem).font(.footnote).foregroundStyle(Palette.danger) }
        }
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
            ForEach(items, id: \.self) { item in
                let on = isOn(item)
                Button { pick(item) } label: {
                    HStack(spacing: 6) {
                        if on { Image(systemName: "checkmark").font(.footnote.bold()).accessibilityHidden(true) }
                        Text(name(item))
                    }
                    .padding(.horizontal, 14)
                    .frame(minHeight: 44)
                    .foregroundStyle(on ? Palette.onHero : Palette.ink)
                    .background(on ? Palette.hero : .clear, in: Capsule())
                    .overlay { Capsule().strokeBorder(on ? .clear : Palette.rule) }
                    .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
        .padding(.vertical, 4)
    }
}

/// Puts views next to each other and starts a new line when one no longer fits.
struct Flow: Layout {
    var spacing: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let lines = lines(width: proposal.width ?? .infinity, subviews)
        return CGSize(width: proposal.width ?? lines.map(\.width).max() ?? 0, height: lines.map(\.height).reduce(0, +) + spacing * CGFloat(max(0, lines.count - 1)))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for line in lines(width: bounds.width, subviews) {
            var x = bounds.minX
            for index in line.items {
                let size = subviews[index].sizeThatFits(ProposedViewSize(width: bounds.width, height: nil))
                subviews[index].place(at: CGPoint(x: x, y: y + (line.height - size.height) / 2), proposal: ProposedViewSize(size))
                x += size.width + spacing
            }
            y += line.height + spacing
        }
    }

    private struct Row {
        var items: [Int] = []
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    private func lines(width: CGFloat, _ subviews: Subviews) -> [Row] {
        var rows: [Row] = []
        for index in subviews.indices {
            let size = subviews[index].sizeThatFits(ProposedViewSize(width: width, height: nil))
            if let last = rows.last, last.width + spacing + size.width <= width {
                rows[rows.count - 1].items.append(index)
                rows[rows.count - 1].width += spacing + size.width
                rows[rows.count - 1].height = max(last.height, size.height)
            } else {
                rows.append(Row(items: [index], width: size.width, height: size.height))
            }
        }
        return rows
    }
}

/// How hard something was, from 1 to 10.
struct EffortSlider: View {
    @Environment(AppModel.self) private var app
    @Binding var value: Int

    var body: some View {
        let t = app.t
        let spoken = t.with(key: .effortValue, first: value)
        VStack(alignment: .leading, spacing: 6) {
            Text(spoken).font(.figureSmall)
            Slider(value: Binding { Double(value) } set: { value = Int($0.rounded()) }, in: 1...10, step: 1)
                .accessibilityLabel(t[.howHard])
                .accessibilityValue(spoken)
            Quiet(t[.effortScale])
        }
    }
}

/// A name to fill in, in an alert.
struct NameAlert: ViewModifier {
    @Environment(AppModel.self) private var app
    let title: String
    @Binding var shown: Bool
    @Binding var text: String
    let onSave: (String) -> Void

    func body(content: Content) -> some View {
        content.alert(title, isPresented: $shown) {
            TextField(app.t[.nameLabel], text: $text)
            Button(app.t[.cancel], role: .cancel) {}
            Button(app.t[.save]) { if let name = text.trimmed.nonEmpty { onSave(name) } }
        }
    }
}

/// Asks before something that is hard to take back.
struct Confirm: ViewModifier {
    @Environment(AppModel.self) private var app
    let title: String
    let text: String
    let action: String
    @Binding var shown: Bool
    let onConfirm: () -> Void

    func body(content: Content) -> some View {
        content.alert(title, isPresented: $shown) {
            Button(app.t[.cancel], role: .cancel) {}
            Button(action, role: .destructive, action: onConfirm)
        } message: { Text(text) }
    }
}

extension View {
    func nameAlert(_ title: String, shown: Binding<Bool>, text: Binding<String>, onSave: @escaping (String) -> Void) -> some View {
        modifier(NameAlert(title: title, shown: shown, text: text, onSave: onSave))
    }

    func confirm(_ title: String, _ text: String, action: String, shown: Binding<Bool>, onConfirm: @escaping () -> Void) -> some View {
        modifier(Confirm(title: title, text: text, action: action, shown: shown, onConfirm: onConfirm))
    }
}

/// A round button with a picture. Its name is for screen readers and long presses.
struct IconButton: View {
    let symbol: String
    let label: String
    var tint = Palette.accent
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol).font(.body.weight(.semibold)).foregroundStyle(tint).frame(width: 44, height: 44).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}
