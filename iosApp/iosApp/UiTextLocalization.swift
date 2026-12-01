import Foundation
import shared

// Shared Kotlin code describes user-facing text as a key plus values (UiText). The words live
// in Localizable.strings under the same keys as Android's strings.xml.

extension UiText {
    /// The text in the device's language, with times and dates in its format.
    var localized: String {
        let format = NSLocalizedString(key.resourceKey, comment: "")
        let values: [CVarArg] = args.map { Self.text(for: $0) as NSString }
        return String(format: format, arguments: values)
    }

    private static func text(for arg: TextArg) -> String {
        switch arg {
        case let plain as TextArgPlain:
            return plain.value
        case let number as TextArgNumber:
            return NumberFormatter.localizedString(from: NSNumber(value: number.value), number: .decimal)
        case let time as TextArgTime:
            // Follows the device's 12/24-hour setting
            return date(time.epochMillis).formatted(date: .omitted, time: .shortened)
        case let day as TextArgDate:
            return date(day.epochMillis).formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated).year())
        case let text as TextArgText:
            return text.value.localized
        default:
            return ""
        }
    }

    private static func date(_ epochMillis: Int64) -> Date {
        Date(timeIntervalSince1970: TimeInterval(epochMillis) / 1000)
    }
}
