import SwiftUI

/// One colour for each part of life, used for marks and icons and never for text.
/// The set was checked for colour blindness, and a label or icon always says the same thing.
enum Palette {
    static let train = Color(light: 0xA8321A, dark: 0xE0533A)
    static let fuel = Color(light: 0xA87900, dark: 0xC79400)
    static let recover = Color(light: 0x2B4C9B, dark: 0x6F92F0)
    static let move = Color(light: 0x0F8F74, dark: 0x1FA98C)

    /// A running workout or pause.
    static let live = Color(light: 0xC4390F, dark: 0xFF8A66)
    static let onLive = Color(light: 0xFFFFFF, dark: 0x2B0A02)

    static let accent = Color(light: 0x0A5C66, dark: 0x5CC4CC)
    static let onAccent = Color(light: 0xFFFFFF, dark: 0x00363C)
    static let hero = Color(light: 0xCFE6E8, dark: 0x0F4A52)
    static let onHero = Color(light: 0x05343A, dark: 0xC6EEF1)

    static let paper = Color(light: 0xF4F6F5, dark: 0x0C1315)
    static let raised = Color(light: 0xFFFFFF, dark: 0x152024)
    static let well = Color(light: 0xE4E9E8, dark: 0x1F2D32)
    static let ink = Color(light: 0x0E1719, dark: 0xEDF2F1)
    static let quiet = Color(light: 0x4A585C, dark: 0xA9B8BC)
    static let rule = Color(light: 0xCBD3D3, dark: 0x334145)
    static let danger = Color(light: 0xB3261E, dark: 0xF2B8B5)
}

extension Color {
    init(light: UInt32, dark: UInt32) {
        self.init(uiColor: UIColor { $0.userInterfaceStyle == .dark ? UIColor(hex: dark) : UIColor(hex: light) })
    }
}

private extension UIColor {
    convenience init(hex: UInt32) {
        self.init(red: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
    }
}

/// Wide figures for the few numbers that lead a screen. Everything else uses the system font.
extension Font {
    static let figureLarge = Font.custom("CadansDisplay", size: 44, relativeTo: .largeTitle)
    static let figureMedium = Font.custom("CadansDisplay", size: 28, relativeTo: .title)
    static let figureSmall = Font.custom("CadansDisplay", size: 20, relativeTo: .title3)
}
