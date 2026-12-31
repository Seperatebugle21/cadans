import CadansCore
import SwiftUI

/// The widest a column of text or rows gets.
let pageWidth: CGFloat = 680
/// From this width a screen has room for a second column.
let wideFrom: CGFloat = 840
/// The same edge everywhere.
let pageEdge: CGFloat = 20

// MARK: Screens

/// A screen that is one field of colour with a large title. When that scrolls away, a small one takes its place in
/// the bar. On a phone `lead` comes before the content and `side` after it, on a wide window both stand next to it.
struct Page<Lead: View, Main: View, Side: View>: View {
    @Environment(\.ground) private var ground
    @Environment(\.barRoom) private var barRoom
    @Environment(\.rootArrival) private var root
    @State private var own = Arrival()
    @State private var away = false
    let title: String
    @ViewBuilder var lead: Lead
    @ViewBuilder var main: Main
    @ViewBuilder var side: Side

    private var twoParts: Bool { Side.self != EmptyView.self || Lead.self != EmptyView.self }

    var body: some View {
        GeometryReader { room in
            let top = room.frame(in: .global).minY
            if twoParts && room.size.width >= wideFrom {
                HStack(alignment: .top, spacing: 32) {
                    column(headline: true, top) { main }
                    column(headline: false, top) { lead; side }.frame(width: 380)
                }
                .padding(.horizontal, 12)
            } else {
                column(headline: true, top) { lead; main; side }
            }
        }
        .environment(\.arrival, root ?? own)
        .background(ground.field.ignoresSafeArea())
        .smallTitle(title, away)
        .bar(ground)
    }

    private func column(headline: Bool, _ top: CGFloat, @ViewBuilder _ content: () -> some View) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if headline {
                    Headline(title).padding(.top, 4).padding(.bottom, 16).arrive()
                        .onGeometryChange(for: Bool.self) { $0.frame(in: .global).maxY < top + 12 } action: { away = $0 }
                }
                // Not a LazyVStack: when parts of very different heights come back one by one on the way to the top, iOS can keep on
                // moving them, and the app no longer answers. A long list shows a handful of its rows, so this stays quick.
                VStack(alignment: .leading, spacing: 0) { InTurn { content() } }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .environment(\.handful, 100)
            }
            .frame(maxWidth: pageWidth, alignment: .leading)
            .padding(.horizontal, pageEdge)
            .padding(.bottom, barRoom)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
    }
}

extension Page where Lead == EmptyView, Side == EmptyView {
    init(title: String, @ViewBuilder main: () -> Main) {
        self.init(title: title, lead: { EmptyView() }, main: main, side: { EmptyView() })
    }
}

extension Page where Lead == EmptyView {
    init(title: String, @ViewBuilder main: () -> Main, @ViewBuilder side: () -> Side) {
        self.init(title: title, lead: { EmptyView() }, main: main, side: side)
    }
}

/// Everything inside comes up one after the other when the screen opens.
struct InTurn<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        if #available(iOS 18.0, *) {
            ForEach(subviews: content) { $0.arrive() }
        } else { content.arrive() }
    }
}

extension View {
    /// The name of the screen in the bar, visible only while the large one is gone. The large one is read out.
    func smallTitle(_ title: String, _ away: Bool) -> some View {
        navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    Text(title).look(.name).lineLimit(1)
                        .opacity(away ? 1 : 0).offset(y: away ? 0 : 14)
                        .animation(.settle, value: away)
                        .accessibilityHidden(true)
                }
            }
    }
}

/// A list to search in. The field to type in stays at the top.
struct SearchPage<Content: View, Beside: View>: View {
    @Environment(\.ground) private var ground
    @Environment(\.barRoom) private var barRoom
    let title: String
    let prompt: String
    @Binding var text: String
    /// Another way to find something, next to the field.
    @ViewBuilder let beside: Beside
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) { content }
                .environment(\.handful, nil)
                .frame(maxWidth: pageWidth, alignment: .leading)
                .padding(.horizontal, pageEdge)
                .padding(.bottom, barRoom)
                .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .top, spacing: 0) {
            HStack(spacing: 10) {
                SearchBox(prompt: prompt, text: $text)
                beside
            }
                .frame(maxWidth: pageWidth).padding(.horizontal, pageEdge).padding(.top, 4).padding(.bottom, 10)
                .frame(maxWidth: .infinity)
                .background(ground.field)
        }
        .background(ground.field.ignoresSafeArea())
        .smallTitle(title, true)
        .bar(ground)
    }
}

extension SearchPage where Beside == EmptyView {
    init(title: String, prompt: String, text: Binding<String>, @ViewBuilder content: () -> Content) {
        self.init(title: title, prompt: prompt, text: text, beside: { EmptyView() }, content: content)
    }
}

struct SearchBox: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let prompt: String
    @Binding var text: String

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass").font(.system(size: 18, weight: .bold)).accessibilityHidden(true)
            Words(prompt, text: $text).autocorrectionDisabled().submitLabel(.search).accessibilityIdentifier("search")
            if !text.isEmpty {
                Button { text = "" } label: { Image(systemName: "xmark.circle.fill").font(.system(size: 20)).frame(width: 44, height: 44).contentShape(Rectangle()) }
                    .buttonStyle(.plain).accessibilityLabel(app.t[.clear]).padding(.trailing, -12).padding(.vertical, -12)
            }
        }
        .framed()
    }
}

/// A card in the colour of another part of the app.
struct Slab<Content: View>: View {
    @Environment(\.evening) private var evening
    let hue: Hue
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 10) { content }
            .padding(24)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(hue.ground(evening: evening).field, in: RoundedRectangle(cornerRadius: 38, style: .continuous))
            .painted(hue)
    }
}

/// Fields to fill in: the form of the system in the colours of the place.
struct Fields<Head: View, Content: View>: View {
    @Environment(\.ground) private var ground
    @ViewBuilder let content: Content
    /// Stands above the rest, without a surface behind it.
    @ViewBuilder let head: Head

    var body: some View {
        Form {
            head.listRowBackground(Color.clear).listRowInsets(EdgeInsets()).listRowSeparator(.hidden)
            Group { content }.environment(\.ground, ground.onCard).listRowBackground(ground.panel).listRowSeparatorTint(ground.rule)
        }
            .scrollContentBackground(.hidden)
            .background(ground.field.ignoresSafeArea())
            .scrollDismissesKeyboard(.interactively)
            .labeledContentStyle(PlainPair())
            .labelStyle(RowMark())
            .foregroundStyle(ground.ink)
            .font(Look.body.font)
            .buttonStyle(RowStyle())
    }
}

/// A row of a form that does something.
private struct RowStyle: ButtonStyle {
    @Environment(\.ground) private var ground
    @Environment(\.isEnabled) private var on

    func makeBody(configuration: Configuration) -> some View {
        configuration.label.look(.label)
            .foregroundStyle(!on ? ground.quiet : configuration.role == .destructive ? ground.error : ground.ink)
            .frame(maxWidth: .infinity, minHeight: 32, alignment: .leading)
            .contentShape(Rectangle())
            .opacity(configuration.isPressed ? 0.5 : 1)
    }
}

extension Fields where Head == EmptyView {
    init(@ViewBuilder content: () -> Content) { self.init(content: content) { EmptyView() } }
}

/// A symbol in a column of its own, so that the names below each other line up.
private struct RowMark: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 14) {
            configuration.icon.font(.system(size: 19, weight: .semibold)).frame(width: 28).accessibilityHidden(true)
            configuration.title
        }
    }
}

/// A name with something small at the end of the line. A long name takes a second line, and only with very large text
/// or a long answer the two stand below each other.
private struct SideBySide<Name: View, Answer: View>: View {
    @ViewBuilder let name: Name
    @ViewBuilder let answer: Answer

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 12) {
                name.fixedSize()
                Spacer(minLength: 0)
                answer.fixedSize()
            }
            HStack(spacing: 12) {
                name.frame(minWidth: 0, idealWidth: 170, maxWidth: .infinity, alignment: .leading)
                answer.fixedSize()
            }
            VStack(alignment: .leading, spacing: 2) {
                name
                answer
            }
        }
    }
}

/// One choice out of a few, as a row of a form that opens a list.
struct OneOf<Value: Hashable>: View {
    @Environment(\.ground) private var ground
    let title: String
    var symbol: String?
    @Binding var value: Value
    let options: [(value: Value, name: String)]

    private var chosen: String { options.first { $0.value == value }?.name ?? "–" }

    var body: some View {
        Menu {
            Picker(title, selection: $value) { ForEach(options, id: \.value) { Text($0.name).tag($0.value) } }.pickerStyle(.inline).labelsHidden()
        } label: {
            SideBySide { name } answer: { answer }
                .frame(maxWidth: .infinity, minHeight: 32, alignment: .leading)
                .foregroundStyle(ground.ink)
                .contentShape(Rectangle())
        }
        .accessibilityLabel(title)
        .accessibilityValue(chosen)
    }

    private var name: some View {
        HStack(spacing: 14) {
            if let symbol { Image(systemName: symbol).font(.system(size: 19, weight: .semibold)).frame(width: 28) }
            Text(title).look(.name).multilineTextAlignment(.leading)
        }
    }

    private var answer: some View {
        HStack(spacing: 6) {
            Text(chosen).look(.label)
            Image(systemName: "chevron.up.chevron.down").font(.system(size: 12, weight: .bold))
        }
        .foregroundStyle(ground.quiet)
    }
}

private struct PlainPair: LabeledContentStyle {
    @Environment(\.ground) private var ground

    func makeBody(configuration: Configuration) -> some View {
        SideBySide { configuration.label } answer: { configuration.content.look(.label) }
        .foregroundStyle(ground.ink)
        .accessibilityElement(children: .combine)
    }
}

/// A screen of settings: `Fields` with a large title of its own.
struct Board<Content: View>: View {
    @Environment(\.ground) private var ground
    @State private var away = false
    let title: String
    @ViewBuilder let content: Content

    var body: some View {
        GeometryReader { room in
            let top = room.frame(in: .global).minY
            Fields { content } head: {
                Section {
                    Headline(title).padding(.bottom, 4)
                        .onGeometryChange(for: Bool.self) { $0.frame(in: .global).maxY < top + 12 } action: { away = $0 }
                        .onDisappear { away = true }
                }
            }
            // The title starts as high as on every other screen.
            .contentMargins(.top, 4, for: .scrollContent)
        }
        .background(ground.field.ignoresSafeArea())
        .smallTitle(title, away)
        .bar(ground)
    }
}

/// A part of a form with its name above it.
struct Part<Content: View, Foot: View>: View {
    @Environment(\.ground) private var ground
    let title: String
    @ViewBuilder let content: Content
    @ViewBuilder let foot: Foot

    var body: some View {
        Section { content } header: {
            Text(title).look(.name).foregroundStyle(ground.ink).textCase(nil).padding(.bottom, 4)
        } footer: { foot.look(.note).foregroundStyle(ground.quiet) }
    }
}

extension View {
    /// For a row of a form that brings its own surface.
    func plainRow() -> some View {
        listRowBackground(Color.clear).listRowSeparator(.hidden).listRowInsets(EdgeInsets(top: 4, leading: 0, bottom: 4, trailing: 0))
    }
}

extension Part where Foot == EmptyView {
    init(_ title: String, @ViewBuilder content: () -> Content) { self.init(title: title, content: content) { EmptyView() } }
}

/// A sheet with its own title, a way out and one main action.
struct SheetFrame<Content: View>: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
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
                    ToolbarItem(placement: .principal) { Text(title).look(.name).lineLimit(1).minimumScaleFactor(0.7).accessibilityAddTraits(.isHeader) }
                    ToolbarItem(placement: .confirmationAction) { Button(action) { onAction() }.disabled(!enabled) }
                }
                .bar(ground.onSheet)
        }
        .forgiving()
        .sheetLook(ground)
    }
}

/// A small sheet from below, with content that explains itself. The foot stays in sight, also above the keyboard.
struct Drawer<Content: View, Foot: View>: View {
    @Environment(\.ground) private var ground
    var detents: Set<PresentationDetent> = [.medium, .large]
    @ViewBuilder let content: Content
    @ViewBuilder let foot: Foot

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) { content }
                .padding(.horizontal, pageEdge).padding(.top, 28).padding(.bottom, 24)
                .frame(maxWidth: pageWidth, alignment: .leading)
                .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom, spacing: 0) { if Foot.self != EmptyView.self { FootBar(over: ground.sheet) { foot } } }
        .presentationDetents(detents)
        .presentationDragIndicator(.visible)
        .forgiving()
        .sheetLook(ground)
    }
}

extension Drawer where Foot == EmptyView {
    init(detents: Set<PresentationDetent> = [.medium, .large], @ViewBuilder content: () -> Content) {
        self.init(detents: detents, content: content) { EmptyView() }
    }
}

/// The one thing to do on a page or a sheet, always in sight at the bottom.
struct FootBar<Content: View>: View {
    /// The colour of the page, so that nothing shines through.
    let over: Color
    @ViewBuilder let content: Content

    var body: some View {
        content
            .padding(.horizontal, pageEdge).padding(.vertical, 10)
            .frame(maxWidth: pageWidth)
            .frame(maxWidth: .infinity)
            .background(over)
            // The keyboard only brings the text of a field in sight. This room shows the rest of the field too.
            .padding(.top, 20)
    }
}

// MARK: Text

/// Large text that never breaks inside a word: it becomes smaller until the longest word fits.
struct Headline: View {
    @Environment(\.dynamicTypeSize) private var size
    @State private var room: CGFloat = 0
    let text: String
    var look = Look.screen

    init(_ text: String, _ look: Look = .screen) {
        self.text = text
        self.look = look
    }

    var body: some View {
        let look = fitting
        Text(text).look(look)
            .lineSpacing(0)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { room = $0 }
            .accessibilityAddTraits(.isHeader)
    }

    private var fitting: Look {
        guard room > 0, let font = UIFont(name: look.weight.rawValue, size: look.size) else { return look }
        let scaled = UIFontMetrics(forTextStyle: .largeTitle).scaledFont(for: font)
        let words = text.split(whereSeparator: \.isWhitespace)
        let widest = words.map { (String($0) as NSString).size(withAttributes: [.font: scaled, .kern: look.size * look.spacing]).width }.max() ?? 0
        guard widest > room else { return look }
        return Look(look.size * room / widest * 0.99, look.weight, look.style, look.spacing)
    }
}

/// Supporting text.
struct Quiet: View {
    @Environment(\.ground) private var ground
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        Text(text).look(.note).foregroundStyle(ground.quiet).fixedSize(horizontal: false, vertical: true)
    }
}

struct RuleLine: View {
    @Environment(\.ground) private var ground
    var body: some View { ground.rule.frame(maxWidth: .infinity).frame(height: 1.5).accessibilityHidden(true) }
}

/// The name of a part of a screen.
struct Heading: View {
    let title: String

    var body: some View {
        Text(title).look(.title)
            .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
            .padding(.top, 24)
            .accessibilityAddTraits(.isHeader)
    }
}

/// A heading with what belongs to it. Space instead of a box around it.
struct Block<Content: View>: View {
    let title: String
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Heading(title: title)
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.bottom, 8)
    }
}

/// A quiet surface for things that belong together.
struct Panel<Content: View>: View {
    @Environment(\.ground) private var ground
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 8) { content }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(ground.panel, in: RoundedRectangle(cornerRadius: 30, style: .continuous))
            .environment(\.ground, ground.onCard)
    }
}

/// A card with one line and what it is about, that leads to a page.
struct LeadPanel: View {
    let title: String
    let note: String
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            Panel {
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(title).look(.name)
                        Quiet(note)
                    }
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Image(systemName: "arrow.right").font(.system(size: 18, weight: .bold)).accessibilityHidden(true)
                }
            }
        }
        .pressable()
    }
}

/// Text on the left, a value on the right.
struct Line: View {
    @Environment(\.dynamicTypeSize) private var size
    let label: String
    let value: String
    var note: String?

    var body: some View {
        // The value goes below the name when both do not fit, instead of breaking words.
        let below = size.isAccessibilitySize || value.count > 18
        let layout = below ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2)) : AnyLayout(HStackLayout(spacing: 12))
        layout {
            VStack(alignment: .leading, spacing: 2) {
                Text(label).look(.name).fixedSize(horizontal: false, vertical: true)
                if let note { Quiet(note) }
            }
            if !below { Spacer(minLength: 0) }
            if !value.isEmpty { Text(value).look(.name).monospacedDigit().multilineTextAlignment(below ? .leading : .trailing) }
        }
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, minHeight: 56, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// A row that leads somewhere: a name, a note and an optional picture.
struct Entry: View {
    @Environment(\.ground) private var ground
    let title: String
    var note: String?
    var symbol: String?
    /// Off when another button stands at the end of the row, or when it does something instead of opening something.
    var leads = true

    var body: some View {
        HStack(spacing: 14) {
            if let symbol { Image(systemName: symbol).font(.system(size: 20, weight: .bold)).frame(width: 28).accessibilityHidden(true) }
            VStack(alignment: .leading, spacing: 2) {
                Text(title).look(.name).fixedSize(horizontal: false, vertical: true)
                if let note, !note.isEmpty { Quiet(note) }
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            if leads { Arrow() }
        }
        .foregroundStyle(ground.ink)
        .padding(.vertical, 10)
        .frame(minHeight: 64)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// Tells that a row opens something.
struct Arrow: View {
    @Environment(\.ground) private var ground
    var body: some View {
        Image(systemName: "arrow.forward").font(.system(size: 14, weight: .bold)).foregroundStyle(ground.ink)
            .frame(width: 36, height: 36).background(ground.panel, in: Circle()).accessibilityHidden(true)
    }
}

/// An `Entry` that opens the next screen.
struct Leads: View {
    let route: Route
    let title: String
    var note: String?
    var symbol: String?

    init(_ route: Route, _ title: String, note: String? = nil, symbol: String? = nil) {
        self.route = route
        self.title = title
        self.note = note
        self.symbol = symbol
    }

    var body: some View { NavigationLink(value: route) { Entry(title: title, note: note, symbol: symbol) }.pressable() }
}

/// A list with thin lines between the rows.
struct Rows<Item, ID: Hashable, Row: View>: View {
    @Environment(\.handful) private var handful
    @State private var further = 0
    let items: [Item]
    let id: KeyPath<Item, ID>
    @ViewBuilder let row: (Item) -> Row

    init(_ items: [Item], id: KeyPath<Item, ID>, @ViewBuilder row: @escaping (Item) -> Row) {
        self.items = items
        self.id = id
        self.row = row
    }

    var body: some View {
        let most = handful.map { $0 * (further + 1) } ?? items.count
        ForEach(Array(items.prefix(most).enumerated()), id: (\EnumeratedSequence<ArraySlice<Item>>.Element.element).appending(path: id)) { index, item in
            VStack(spacing: 0) {
                if index > 0 { RuleLine() }
                row(item)
            }
            .transition(.opacity)
        }
        if items.count > most { More { further += 1 } }
    }
}

private struct More: View {
    @Environment(AppModel.self) private var app
    let action: () -> Void

    var body: some View { Button(app.t[.more], action: action).soft().padding(.vertical, 12) }
}

/// Tells what will be here and offers the way to get there.
struct EmptyNote: View {
    @Environment(\.ground) private var ground
    var title: String?
    let text: String
    var action: String?
    var onAction: () -> Void = {}

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title { Text(title).look(.name) }
            Text(text).look(.body).foregroundStyle(ground.quiet).fixedSize(horizontal: false, vertical: true)
            if let action { Button(action, action: onAction).filled().padding(.top, 8) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 16)
    }
}

// MARK: Input

/// A field to type in, with a line that springs around it.
private struct Framed: ViewModifier {
    @Environment(\.ground) private var ground
    @FocusState private var typing: Bool
    let wrong: Bool

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: 24, style: .continuous)
        content
            .focused($typing)
            .look(.body)
            .padding(.horizontal, 18).padding(.vertical, 14)
            .frame(minHeight: 56)
            .background(ground.ink.opacity(0.1), in: shape)
            .overlay { shape.strokeBorder(wrong ? ground.error : ground.ink, lineWidth: typing || wrong ? 2.5 : 0) }
            .animation(.settle, value: typing)
    }
}

extension View {
    func framed(wrong: Bool = false) -> some View { modifier(Framed(wrong: wrong)) }
}

/// Words to fill in. The name of the field stays readable on every colour.
struct Words: View {
    @Environment(\.ground) private var ground
    let label: String
    @Binding var text: String
    var axis = Axis.horizontal

    init(_ label: String, text: Binding<String>, axis: Axis = .horizontal) {
        self.label = label
        _text = text
        self.axis = axis
    }

    var body: some View {
        TextField(label, text: $text, prompt: Text(label).foregroundStyle(ground.quiet), axis: axis)
            .foregroundStyle(ground.ink)
            .accessibilityLabel(label)
    }
}

/// A number with its name, its unit and, when it cannot be right, a word about that.
struct NumberField: View {
    @Environment(\.ground) private var ground
    let label: String
    @Binding var text: String
    var unit: String?
    var whole = false
    var problem: String?
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                Text(label).accessibilityHidden(true)
                Spacer(minLength: 8)
                TextField(label, text: $text, prompt: Text(verbatim: "–").foregroundStyle(ground.quiet))
                    .accessibilityLabel(label)
                    .fixedSize()
                    .keyboardType(whole ? .numberPad : .decimalPad)
                    .focused($focused)
                    .replacesAll(focused)
                    .multilineTextAlignment(.trailing)
                    .look(.name)
                    .monospacedDigit()
                    .frame(minWidth: 44, alignment: .trailing)
                    .onChange(of: text) { _, new in
                        let clean = String(new.filter { $0.isNumber || (!whole && ($0 == "," || $0 == ".")) }.prefix(14))
                        if clean != new { text = clean }
                    }
                if let unit { Text(unit).foregroundStyle(ground.quiet) }
            }
            if let problem { Text(problem).look(.tiny).foregroundStyle(ground.error) }
        }
        .foregroundStyle(ground.ink)
        // The whole row leads to the number, not only the number itself.
        .contentShape(Rectangle())
        .onTapGesture { focused = true }
    }
}

extension View {
    /// Selects what is in the field as soon as somebody taps it, so that typing replaces it.
    func replacesAll(_ focused: Bool) -> some View {
        onChange(of: focused) { _, now in
            guard now else { return }
            DispatchQueue.main.async { UIApplication.shared.sendAction(#selector(UIResponder.selectAll(_:)), to: nil, from: nil, for: nil) }
        }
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

/// How hard something felt, from 1 to 10: ten bars that grow taller. Tap or drag. Without an answer nothing is chosen.
struct EffortBars: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var width: CGFloat = 1
    @Binding var value: Int?

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            Rolling(value.map(String.init) ?? "–").accessibilityHidden(true)
            HStack(alignment: .bottom, spacing: 6) {
                ForEach(1..<11) { step in
                    Capsule().fill(step <= value ?? 0 ? ground.mark : ground.ink.opacity(0.14))
                        .frame(height: 96 * (0.3 + 0.07 * CGFloat(step)) * (step == value ? 1 : 0.86))
                        .frame(maxWidth: .infinity)
                }
            }
            .frame(height: 96, alignment: .bottom)
            .contentShape(Rectangle())
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = max($0, 1) }
            .gesture(DragGesture(minimumDistance: 0).onChanged { set(Int($0.location.x / width * 10) + 1) })
            .animation(still ? nil : .bounce, value: value)
            .accessibilityElement()
            .accessibilityLabel(t[.howHard])
            .accessibilityValue(value.map { t.with(key: .effortValue, first: $0) } ?? t[.notAnswered])
            .accessibilityAdjustableAction { set((value ?? 5) + ($0 == .increment ? 1 : -1)) }
            Quiet(t[.effortScale])
        }
    }

    private func set(_ new: Int) {
        let clean = min(max(new, 1), 10)
        guard clean != value else { return }
        value = clean
        Feel.tick()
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

/// The button that deletes one entry. It asks first, and only a second tap deletes.
struct TrashButton: View {
    @Environment(AppModel.self) private var app
    @State private var asking = false
    let name: String
    let onDelete: () -> Void

    init(_ name: String, onDelete: @escaping () -> Void) {
        self.name = name
        self.onDelete = onDelete
    }

    var body: some View {
        let t = app.t
        IconButton(symbol: "trash", label: "\(t[.delete_]): \(name)") { asking = true }
            .confirm("\(t[.delete_]): \(name)", t[.deleteBody], action: t[.delete_], shown: $asking, onConfirm: onDelete)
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
