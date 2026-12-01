import SwiftUI
import UIKit

/// Brand colours shared with Android (same Material palette), in light and dark.
enum AppColors {
    static let primary = Color(light: 0x006685, dark: 0x6CD2FF)
    static let onPrimary = Color(light: 0xFFFFFF, dark: 0x003547)
    static let primaryContainer = Color(light: 0xBFE9FF, dark: 0x004D65)
    static let onPrimaryContainer = Color(light: 0x001F2A, dark: 0xBFE9FF)
    static let background = Color(light: 0xFBFCFE, dark: 0x191C1E)
    static let surfaceVariant = Color(light: 0xDCE3E9, dark: 0x40484C)
    static let onSurface = Color(light: 0x191C1E, dark: 0xE1E2E5)
    static let onSurfaceVariant = Color(light: 0x40484C, dark: 0xC0C8CD)
    static let outline = Color(light: 0x70787D, dark: 0x8A9297)
    static let outlineVariant = Color(light: 0xC0C8CD, dark: 0x40484C)
    /// Sign-in brand panel: dark enough for white text in both themes
    static let brandPanel = Color(light: 0x006685, dark: 0x004D65)
    static let onBrandPanelMuted = Color(UIColor(hex: 0xBFE9FF))
    static let error = Color(light: 0xBA1A1A, dark: 0xFFB4AB)
    static let inverseSurface = Color(light: 0x2E3133, dark: 0xE1E2E5)
    static let inverseOnSurface = Color(light: 0xF0F1F3, dark: 0x191C1E)
    static let card = surfaceVariant.opacity(0.45)
    // The "ready to check in" card, same greens as Android. The fill is dark enough for white
    // text (WCAG AA); the brighter green is only for the glow.
    static let readyGreenTop = Color(UIColor(hex: 0x1A7A3D))
    static let readyGreenBottom = Color(UIColor(hex: 0x145C2E))
    static let readyGlow = Color(UIColor(hex: 0x2EB85C))
    // Day timeline: time in the office (the "ready" green, brighter in dark mode) and time away
    static let inOffice = Color(light: 0x1A7A3D, dark: 0x2EB85C)
    static let away = Color(light: 0x5E5B7D, dark: 0xC7C2EA)
    static let tertiaryContainer = Color(light: 0xE4DFFF, dark: 0x464364)
    static let onTertiaryContainer = Color(light: 0x1A1836, dark: 0xE4DFFF)
    static let errorContainer = Color(light: 0xFFDAD6, dark: 0x93000A)
    static let onErrorContainer = Color(light: 0x410002, dark: 0xFFDAD6)
    // The "in office" status chip
    static let inOfficeChip = Color(light: 0xE3F1E8, dark: 0x1D3B27)
    static let onInOfficeChip = Color(light: 0x145C2E, dark: 0x9BE3B3)
}

extension Color {
    /// A colour that follows the current light or dark appearance.
    init(light: UInt32, dark: UInt32) {
        self.init(UIColor { traits in
            UIColor(hex: traits.userInterfaceStyle == .dark ? dark : light)
        })
    }
}

extension UIColor {
    convenience init(hex: UInt32) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: 1
        )
    }
}
