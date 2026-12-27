import Foundation

public enum ReviewSource: Sendable, Equatable {
    case learn
    case flashcard
    case manualApply
}

public struct MasteryTransition: Equatable, Sendable {
    public var previousStage: MasteryStage
    public var newStage: MasteryStage
    public var previousStreak: Int
    public var newStreak: Int

    public init(
        previousStage: MasteryStage,
        newStage: MasteryStage,
        previousStreak: Int,
        newStreak: Int
    ) {
        self.previousStage = previousStage
        self.newStage = newStage
        self.previousStreak = previousStreak
        self.newStreak = newStreak
    }

    public var promoted: Bool {
        newStage.rank > previousStage.rank
    }

    public var demoted: Bool {
        newStage.rank < previousStage.rank
    }
}

public enum MasteryEngine {
    public static let requiredStreak = 2
    public static let applyPromotionMinScore = 8.0

    public static func transition(
        currentStage: MasteryStage,
        currentStreak: Int,
        rating: FsrsRating,
        exerciseType: LearnExerciseType? = nil,
        source: ReviewSource = .learn,
        applyScore: Double? = nil
    ) -> MasteryTransition {
        let safeStreak = max(0, currentStreak)

        // Any Again resets streak and demotes by 1 stage.
        if rating == .again {
            let demotedStage: MasteryStage
            switch currentStage {
            case .active:
                demotedStage = .prompted
            case .prompted:
                demotedStage = .passive
            case .passive:
                demotedStage = .passive
            }
            return MasteryTransition(
                previousStage: currentStage,
                newStage: demotedStage,
                previousStreak: safeStreak,
                newStreak: 0
            )
        }

        // Manual Flashcard never increments streak or promotes.
        if source == .flashcard {
            return MasteryTransition(
                previousStage: currentStage,
                newStage: currentStage,
                previousStreak: safeStreak,
                newStreak: safeStreak
            )
        }

        // Hard keeps stage and streak unchanged.
        if rating == .hard {
            return MasteryTransition(
                previousStage: currentStage,
                newStage: currentStage,
                previousStreak: safeStreak,
                newStreak: safeStreak
            )
        }

        // Good or Easy.
        switch currentStage {
        case .passive:
            let nextStreak = safeStreak + 1
            if nextStreak >= requiredStreak {
                return MasteryTransition(
                    previousStage: currentStage,
                    newStage: .prompted,
                    previousStreak: safeStreak,
                    newStreak: 0
                )
            }
            return MasteryTransition(
                previousStage: currentStage,
                newStage: currentStage,
                previousStreak: safeStreak,
                newStreak: nextStreak
            )

        case .prompted:
            if safeStreak == 0 {
                return MasteryTransition(
                    previousStage: currentStage,
                    newStage: currentStage,
                    previousStreak: safeStreak,
                    newStreak: 1
                )
            }
            let isApplyPass =
                (exerciseType == .contextualApply || source == .manualApply)
                    && (applyScore ?? 0.0) >= applyPromotionMinScore
            if isApplyPass {
                return MasteryTransition(
                    previousStage: currentStage,
                    newStage: .active,
                    previousStreak: safeStreak,
                    newStreak: 0
                )
            }
            return MasteryTransition(
                previousStage: currentStage,
                newStage: currentStage,
                previousStreak: safeStreak,
                newStreak: 1
            )

        case .active:
            return MasteryTransition(
                previousStage: currentStage,
                newStage: .active,
                previousStreak: safeStreak,
                newStreak: min(safeStreak + 1, requiredStreak)
            )
        }
    }
}
