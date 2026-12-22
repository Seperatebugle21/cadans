import SwiftUI

/// Every part of the app fills the screen with its own colour.
enum Hue: Hashable {
    case home, training, food, health, friends, sky, blush, night

    func ground(evening: Bool) -> Ground { (evening ? Ground.evenings : Ground.days)[self] ?? Ground.blank }
}

/// The colours on one coloured field. `ink` and `quiet` are for text and were measured against `field` and `panel`
/// (at least 4.5 to 1). `mark` draws charts and meters, `pop` is the bright one that asks for attention.
struct Ground: Equatable {
    let dark: Bool
    private(set) var field: Color
    /// The full colour of the place, also on a sheet where the field is softer.
    let accent: Color
    let ink: Color
    let quiet: Color
    private(set) var panel: Color
    let outline: Color
    let rule: Color
    let mark: Color
    let pop: Color
    let onPop: Color
    let action: Color
    let onAction: Color
    let sheet: Color
    let error: Color

    /// For switches and links, where a white one would disappear behind its own white knob.
    var touch: Color { dark ? pop : action }

    /// What rises on the card about water. In the evening the soft colours are too close to the card itself.
    var water: Color { dark ? Color(hex: 0x1D4F6B) : sheet }

    /// The same place on a sheet, where the field is softer.
    var onSheet: Ground {
        var copy = self
        copy.field = sheet
        copy.panel = ink.opacity(dark ? 0.06 : 0.08)
        return copy
    }

    /// The same place on a card. Everything soft is a step darker there, otherwise it would disappear.
    var onCard: Ground {
        var copy = self
        copy.panel = ink.opacity(dark ? 0.12 : 0.1)
        return copy
    }

    /// The bar with the parts of the app, and the panel under a workout. They stay dark on every colour.
    static let night = Color(hex: 0x1C0803)
    static let blank = day(0xFFFFFF, 0x1B0F0B, 0x6B625F, 0xF1F1F0, 0x96918F, 0xDBD9D8, 0xFFFFFF, 0xB3261E, pop: 0xFF6540)

    fileprivate static let days: [Hue: Ground] = [
        .home: day(0xFFFFFF, 0x1B0F0B, 0x6B625F, 0xF1F1F0, 0x96918F, 0xDBD9D8, 0xFFFFFF, 0xB3261E, pop: 0xFF6540),
        .training: day(0xFF6540, 0x210600, 0x42140A, 0xED5D3B, 0x802F1C, 0xDB5636, 0xFFE0D6, 0x5C0A12),
        .food: day(0xFFC62E, 0x2B1D00, 0x5F460A, 0xEEB82A, 0x8F6C16, 0xDDAB27, 0xFFEBB0, 0x9A1008),
        .health: Ground(
            dark: true, field: 0x1F3FE0, ink: 0xFFFFFF, quiet: 0xE4E8FB, panel: 0x3C58E4, outline: 0x93A3F0, rule: 0x435EE5, mark: 0xFFFFFF,
            pop: 0xFFC62E, onPop: 0x2B1D00, action: 0xFFFFFF, onAction: 0x1F3FE0, sheet: 0x1733BE, error: 0xFFD0C7
        ),
        .friends: day(0x6FE3AE, 0x04251A, 0x1E533E, 0x66D4A2, 0x367E60, 0x5EC596, 0xC9F7E0, 0x8C0C10),
        .sky: day(0x93D2FF, 0x03223B, 0x254C69, 0x87C4EF, 0x457395, 0x7CB6E0, 0xD6EEFF, 0x8C0C10),
        .blush: day(0xFFD6C9, 0x2A0A02, 0x6C4940, 0xEEC6B9, 0x997469, 0xDDB5A9, 0xFFE9E2, 0x9A1008, pop: 0xFF6540),
        .night: evening(0x1C0803, 0xFFEDE6, 0xB09A92, 0x37241F, 0x75605A, 0x40302B, 0xFF7452),
    ]

    fileprivate static let evenings: [Hue: Ground] = [
        .home: evening(0x120D0B, 0xF6ECE7, 0x9F9793, 0x292321, 0x66605C, 0x36312E, 0xFF7452),
        .training: evening(0x260B04, 0xFFD9CC, 0xAE8D82, 0x3C2018, 0x7B5B52, 0x492C24, 0xFF7452),
        .food: evening(0x241800, 0xFFE9B0, 0xAE9B6F, 0x3A2D12, 0x756541, 0x47391C, 0xFFC62E),
        .health: evening(0x0B1445, 0xE3E8FF, 0x969CBD, 0x212958, 0x5D658C, 0x2E3663, 0x8FA2FF),
        .friends: evening(0x04231A, 0xCFF7E4, 0x84A899, 0x18382E, 0x4F7165, 0x24453A, 0x5FDCA4),
        .sky: evening(0x04202F, 0xD3EEFF, 0x88A4B4, 0x193544, 0x536E7E, 0x254150, 0x7CC7FA),
        .blush: evening(0x33170E, 0xFFDDD2, 0xB8988D, 0x472B22, 0x83645A, 0x54372D, 0xFF9B80),
        .night: evening(0x000000, 0xFFEDE6, 0x9E8F89, 0x1F1512, 0x6B5E59, 0x2E2320, 0xFF7452),
    ]

    private init(dark: Bool, field: UInt32, ink: UInt32, quiet: UInt32, panel: UInt32, outline: UInt32, rule: UInt32, mark: UInt32, pop: UInt32, onPop: UInt32, action: UInt32, onAction: UInt32, sheet: UInt32, error: UInt32) {
        self.dark = dark
        self.field = Color(hex: field)
        self.accent = Color(hex: field)
        self.ink = Color(hex: ink)
        self.quiet = Color(hex: quiet)
        self.panel = Color(hex: panel)
        self.outline = Color(hex: outline)
        self.rule = Color(hex: rule)
        self.mark = Color(hex: mark)
        self.pop = Color(hex: pop)
        self.onPop = Color(hex: onPop)
        self.action = Color(hex: action)
        self.onAction = Color(hex: onAction)
        self.sheet = Color(hex: sheet)
        self.error = Color(hex: error)
    }

    private static func day(_ field: UInt32, _ ink: UInt32, _ quiet: UInt32, _ panel: UInt32, _ outline: UInt32, _ rule: UInt32, _ sheet: UInt32, _ error: UInt32, pop: UInt32 = 0xFFFFFF) -> Ground {
        Ground(dark: false, field: field, ink: ink, quiet: quiet, panel: panel, outline: outline, rule: rule, mark: ink, pop: pop, onPop: ink, action: ink, onAction: 0xFFFFFF, sheet: sheet, error: error)
    }

    private static func evening(_ field: UInt32, _ ink: UInt32, _ quiet: UInt32, _ panel: UInt32, _ outline: UInt32, _ rule: UInt32, _ bright: UInt32) -> Ground {
        Ground(dark: true, field: field, ink: ink, quiet: quiet, panel: panel, outline: outline, rule: rule, mark: bright, pop: bright, onPop: field, action: bright, onAction: field, sheet: panel, error: 0xFFB4A8)
    }
}

extension Color {
    init(hex: UInt32) { self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255) }
}

// MARK: Letters

/// One typeface in three weights. All sizes follow the text size that somebody chose for the phone.
struct Look {
    enum Weight: String { case medium = "FunnelDisplay-Medium", bold = "FunnelDisplay-Bold", heavy = "FunnelDisplay-ExtraBold" }

    let size: CGFloat
    let weight: Weight
    let style: Font.TextStyle
    /// Between letters, as a part of the size.
    let spacing: CGFloat

    init(_ size: CGFloat, _ weight: Weight, _ style: Font.TextStyle, _ spacing: CGFloat = 0) {
        self.size = size
        self.weight = weight
        self.style = style
        self.spacing = spacing
    }

    var font: Font { .custom(weight.rawValue, size: size, relativeTo: style) }

    /// The numbers and names that lead a screen.
    static let giant = Look(92, .heavy, .largeTitle, -0.04)
    static let score = Look(128, .heavy, .largeTitle, -0.045)
    static let large = Look(60, .heavy, .largeTitle, -0.035)
    static let medium = Look(36, .heavy, .largeTitle, -0.03)
    static let small = Look(24, .bold, .title2, -0.02)

    static let lead = Look(58, .heavy, .largeTitle, -0.035)
    static let screen = Look(46, .heavy, .largeTitle, -0.035)
    static let headline = Look(34, .heavy, .largeTitle, -0.025)
    static let subhead = Look(28, .heavy, .title, -0.02)
    static let title = Look(23, .bold, .title2, -0.015)
    static let name = Look(18, .bold, .headline, -0.01)
    static let label = Look(16, .bold, .callout)
    static let body = Look(17, .medium, .body)
    static let note = Look(15, .medium, .subheadline)
    static let tiny = Look(13, .medium, .footnote)
}

extension View {
    func look(_ look: Look) -> some View { font(look.font).tracking(look.size * look.spacing) }
}
