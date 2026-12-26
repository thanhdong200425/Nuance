import AppKit
import NuanceCore
import SwiftUI

enum WarmEditorialTheme {
    /// AppKit version of `background`, for the window itself.
    static let nsBackground = NSColor(name: nil) { NSColor(hex: $0.isDark ? 0x181715 : 0xFAF8F4) }
    static let background = Color(nsColor: nsBackground)
    static let surface = adaptive(light: 0xFFFFFF, dark: 0x25231F)
    /// Text fields, quiet buttons and tracks that sit on `background` or `surface`.
    static let sunk = adaptive(light: 0xF0EBE2, dark: 0x322F2A)
    static let ink = adaptive(light: 0x1C1917, dark: 0xF5F2EB)
    static let muted = adaptive(light: 0x6B645C, dark: 0xA8A095)
    static let border = Color(nsColor: NSColor(name: nil) { appearance in
        appearance.isDark ? NSColor(white: 1, alpha: 0.09) : NSColor(hex: 0x1C1917, alpha: 0.10)
    })

    /// Text on top of a level color or `ink`.
    static let onStrong = adaptive(light: 0xFFFFFF, dark: 0x17181B)
    /// Due labels, counts and errors.
    static let accent = levelColor(.veryCasual)
    static let saved = levelColor(.neutral)

    /// One color per register level. The color is only a quick hint:
    /// every place that uses it also shows the level name.
    static func levelColor(_ level: RegisterLevel?) -> Color {
        switch level {
        case .veryCasual: return adaptive(light: 0xB54B29, dark: 0xEC8A64)
        case .casual: return adaptive(light: 0x966300, dark: 0xDDAA4C)
        case .neutral: return adaptive(light: 0x37754F, dark: 0x72C097)
        case .work: return adaptive(light: 0x25707C, dark: 0x62B6C2)
        case .formal: return adaptive(light: 0x3B5C98, dark: 0x93B1E8)
        case nil: return ink
        }
    }

    static let cardCornerRadius: CGFloat = 26
    static let controlCornerRadius: CGFloat = 16

    /// English words and sentences use the rounded font. Vietnamese and UI text use `bodyFont`.
    static func englishFont(size: CGFloat, weight: Font.Weight = .regular) -> Font {
        .system(size: size, weight: weight, design: .rounded)
    }

    static func bodyFont(size: CGFloat = 14, weight: Font.Weight = .regular) -> Font {
        .system(size: size, weight: weight)
    }

    static let spring = Animation.spring(response: 0.38, dampingFraction: 0.72)

    private static func adaptive(light: UInt32, dark: UInt32) -> Color {
        Color(nsColor: NSColor(name: nil) { NSColor(hex: $0.isDark ? dark : light) })
    }
}

private extension NSAppearance {
    var isDark: Bool { bestMatch(from: [.darkAqua, .aqua]) == .darkAqua }
}

private extension NSColor {
    convenience init(hex: UInt32, alpha: CGFloat = 1.0) {
        let r = CGFloat((hex >> 16) & 0xFF) / 255.0
        let g = CGFloat((hex >> 8) & 0xFF) / 255.0
        let b = CGFloat(hex & 0xFF) / 255.0
        self.init(srgbRed: r, green: g, blue: b, alpha: alpha)
    }
}
