import Foundation

/// How casual or formal an expression is. The backend sends the raw value (1...5).
/// The names and usage notes live here, so they always read the same and work offline.
public enum RegisterLevel: Int, CaseIterable, Sendable, Identifiable {
    case veryCasual = 1
    case casual = 2
    case neutral = 3
    case work = 4
    case formal = 5

    public var id: Int { rawValue }

    public var label: String {
        switch self {
        case .veryCasual: return "Rất thân mật"
        case .casual: return "Thân mật"
        case .neutral: return "Trung tính"
        case .work: return "Công việc"
        case .formal: return "Trang trọng"
        }
    }

    public var usageNote: String {
        switch self {
        case .veryCasual: return "Nói vui với bạn thân, người nhà. Tránh dùng ở chỗ làm."
        case .casual: return "Dùng với bạn bè và đồng nghiệp thân, khi trò chuyện hoặc nhắn tin."
        case .neutral: return "Dùng được với mọi người, cả khi nói và khi viết."
        case .work: return "Dùng trong email, cuộc họp và báo cáo. Nói với bạn bè thì hơi cứng."
        case .formal: return "Dùng trong hợp đồng, thư chính thức, bài luận. Nói hằng ngày nghe xa cách."
        }
    }

    public init?(level: Int?) {
        guard let level else { return nil }
        self.init(rawValue: level)
    }

    /// Situation sentences have a tone instead of a level.
    public init?(tone: String) {
        switch tone.lowercased() {
        case "casual": self = .casual
        case "concise": self = .neutral
        case "work": self = .work
        default: return nil
        }
    }
}

public extension LookupCandidate {
    var level: RegisterLevel? { RegisterLevel(level: registerLevel) }
}

public extension Array where Element == LookupCandidate {
    /// Casual to formal. Candidates without a level go last. Equal levels keep the AI's order.
    var sortedByLevel: [LookupCandidate] {
        enumerated()
            .sorted { lhs, rhs in
                let left = lhs.element.level?.rawValue ?? .max
                let right = rhs.element.level?.rawValue ?? .max
                return left == right ? lhs.offset < rhs.offset : left < right
            }
            .map(\.element)
    }

    /// The candidate that explains a phrase highlighted in a situation sentence.
    /// The AI may inflect or extend the term ("pushed the meeting back"), so containment also counts.
    func matching(phrase: String) -> LookupCandidate? {
        let needle = phrase.foldedForMatching
        guard !needle.isEmpty else { return nil }
        return first { $0.term.foldedForMatching == needle }
            ?? first {
                let term = $0.term.foldedForMatching
                return !term.isEmpty && (needle.contains(term) || term.contains(needle))
            }
    }
}

private extension String {
    var foldedForMatching: String {
        folding(options: [.caseInsensitive, .diacriticInsensitive], locale: nil)
            .trimmingCharacters(in: .whitespacesAndNewlines.union(.punctuationCharacters))
    }
}
