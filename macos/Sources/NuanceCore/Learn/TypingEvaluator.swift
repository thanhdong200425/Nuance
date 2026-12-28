import Foundation

public enum TypingCheckResult: Equatable, Sendable {
    case exactMatch
    case needsInflection
    case incorrect
}

public enum TypingEvaluator {
    private static let edgeTrimSet = CharacterSet.whitespacesAndNewlines.union(
        CharacterSet(charactersIn: "\"'\u{201C}\u{201D}\u{2018}\u{2019}.,!?;:()[]")
    )

    public static func normalize(_ text: String) -> String {
        let straightQuotes = text
            .replacingOccurrences(of: "\u{2019}", with: "'")
            .replacingOccurrences(of: "\u{2018}", with: "'")
        let trimmed = straightQuotes
            .lowercased()
            .trimmingCharacters(in: edgeTrimSet)
        return trimmed
            .components(separatedBy: .whitespacesAndNewlines)
            .filter { !$0.isEmpty }
            .joined(separator: " ")
    }

    public static func check(
        userInput: String,
        expectedAnswer: String,
        acceptedAnswers: [String],
        baseTerm: String
    ) -> TypingCheckResult {
        let normalizedInput = normalize(userInput)
        guard !normalizedInput.isEmpty else { return .incorrect }

        var validTargets = Set<String>()
        let normalizedExpected = normalize(expectedAnswer)
        if !normalizedExpected.isEmpty {
            validTargets.insert(normalizedExpected)
        }
        for answer in acceptedAnswers {
            let norm = normalize(answer)
            if !norm.isEmpty {
                validTargets.insert(norm)
            }
        }

        if validTargets.contains(normalizedInput) {
            return .exactMatch
        }

        let normalizedBase = normalize(baseTerm)
        if !normalizedBase.isEmpty
            && normalizedBase != normalizedExpected
            && normalizedInput == normalizedBase
        {
            return .needsInflection
        }

        return .incorrect
    }

    /// Reveals the first letter of each word (keeping spaces, hyphens, apostrophes),
    /// then unlocks `extraRevealedLetters` additional letters left-to-right.
    public static func buildGuidedMask(
        expectedAnswer: String,
        extraRevealedLetters: Int = 0
    ) -> String {
        let trimmed = expectedAnswer.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }

        var remainingExtra = max(0, extraRevealedLetters)
        var atWordStart = true
        var result = ""
        result.reserveCapacity(trimmed.count)

        for ch in trimmed {
            if ch.isLetter || ch.isNumber {
                if atWordStart {
                    result.append(ch)
                    atWordStart = false
                } else if remainingExtra > 0 {
                    result.append(ch)
                    remainingExtra -= 1
                } else {
                    result.append("_")
                }
            } else {
                result.append(ch)
                atWordStart = (ch == " " || ch == "-" || ch == "/")
            }
        }

        return result
    }

    public static func autoGrade(
        exerciseType: LearnExerciseType,
        isCorrect: Bool = true,
        hintsUsed: Int = 0,
        neededGrammarRetry: Bool = false,
        applyScore: Double? = nil,
        aiRecommendedRating: FsrsRating? = nil,
        usedFramePeek: Bool = false
    ) -> FsrsRating {
        if exerciseType.isApply {
            let base: FsrsRating
            if let score = applyScore {
                if score >= 9.0 { base = .easy }
                else if score >= 8.0 { base = .good }
                else if score >= 5.0 { base = .hard }
                else { base = .again }
            } else {
                base = aiRecommendedRating ?? .again
            }
            if usedFramePeek && base.rawValue > FsrsRating.hard.rawValue {
                return .hard
            }
            return base
        }

        if !isCorrect { return .again }
        if neededGrammarRetry || hintsUsed >= 2 { return .hard }
        if hintsUsed == 1 { return .good }

        switch exerciseType {
        case .listenChoice, .guidedCloze, .contextualApply, .guidedFrameApply, .blindFrameApply:
            return .good
        case .typingCloze, .listenType, .frameCloze:
            return .easy
        }
    }

    public static func toRetryExerciseType(_ original: LearnExerciseType) -> LearnExerciseType {
        switch original {
        case .blindFrameApply:
            return .guidedFrameApply
        case .guidedFrameApply:
            return .frameCloze
        case .frameCloze:
            return .frameCloze
        case .contextualApply:
            return .typingCloze
        case .typingCloze, .listenType, .listenChoice, .guidedCloze:
            return .guidedCloze
        }
    }

    public static func toMutedExerciseType(_ original: LearnExerciseType) -> LearnExerciseType {
        switch original {
        case .listenChoice:
            return .guidedCloze
        case .listenType:
            return .typingCloze
        case .guidedCloze, .typingCloze, .contextualApply, .frameCloze, .guidedFrameApply, .blindFrameApply:
            return original
        }
    }
}
