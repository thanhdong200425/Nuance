import Foundation

public struct HotkeyBinding: Codable, Sendable, Equatable {
    public var keyCode: UInt32
    public var carbonModifiers: UInt32
    public var display: String

    public init(keyCode: UInt32, carbonModifiers: UInt32, display: String) {
        self.keyCode = keyCode
        self.carbonModifiers = carbonModifiers
        self.display = display
    }

    /// Product default from SPEC.md: ⌘⇧Space
    public static let `default` = HotkeyBinding(
        keyCode: 49,
        carbonModifiers: cmdKey | shiftKey,
        display: "⌘⇧Space"
    )

    public static let cmdKey: UInt32 = 256
    public static let shiftKey: UInt32 = 512
    public static let optionKey: UInt32 = 2048
    public static let controlKey: UInt32 = 4096

    public static func displayString(keyCode: UInt32, carbonModifiers: UInt32, characters: String?) -> String {
        var parts = ""
        if carbonModifiers & controlKey != 0 { parts += "⌃" }
        if carbonModifiers & optionKey != 0 { parts += "⌥" }
        if carbonModifiers & shiftKey != 0 { parts += "⇧" }
        if carbonModifiers & cmdKey != 0 { parts += "⌘" }
        parts += keyName(keyCode: keyCode, characters: characters)
        return parts
    }

    public static func keyName(keyCode: UInt32, characters: String?) -> String {
        switch keyCode {
        case 49: return "Space"
        case 36: return "Return"
        case 48: return "Tab"
        case 51: return "Delete"
        case 53: return "Esc"
        case 123: return "←"
        case 124: return "→"
        case 125: return "↓"
        case 126: return "↑"
        default:
            if let characters, let first = characters.uppercased().first, first.isLetter || first.isNumber {
                return String(first)
            }
            return "Key\(keyCode)"
        }
    }
}

public enum TagNormalizer {
    public static func normalize(_ tags: [String]) -> [String] {
        var seen = Set<String>()
        var result: [String] = []
        for tag in tags {
            let trimmed = tag.trimmingCharacters(in: .whitespacesAndNewlines)
                .trimmingCharacters(in: CharacterSet(charactersIn: "#"))
            guard !trimmed.isEmpty else { continue }
            let key = trimmed.lowercased()
            if seen.insert(key).inserted {
                result.append(trimmed)
            }
        }
        return result
    }

    public static func encode(_ tags: [String]) -> String {
        let data = (try? JSONEncoder().encode(normalize(tags))) ?? Data("[]".utf8)
        return String(decoding: data, as: UTF8.self)
    }

    public static func decode(_ json: String) -> [String] {
        guard let data = json.data(using: .utf8),
              let tags = try? JSONDecoder().decode([String].self, from: data) else {
            return []
        }
        return normalize(tags)
    }
}
