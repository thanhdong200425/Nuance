import Foundation

public enum FsrsRating: Int, Codable, Sendable, CaseIterable, Identifiable {
    case again = 1
    case hard = 2
    case good = 3
    case easy = 4

    public var id: Int { rawValue }

    public var title: String {
        switch self {
        case .again: return "Again"
        case .hard: return "Hard"
        case .good: return "Good"
        case .easy: return "Easy"
        }
    }
}

public enum FsrsCardState: Int, Codable, Sendable {
    case new = 0
    case learning = 1
    case review = 2
    case relearning = 3
}

public struct FsrsCard: Equatable, Sendable {
    public var dueAt: Date
    public var stability: Double
    public var difficulty: Double
    public var elapsedDays: Int
    public var scheduledDays: Int
    public var reps: Int
    public var lapses: Int
    public var state: FsrsCardState
    public var lastReviewAt: Date?

    public init(
        dueAt: Date = .now,
        stability: Double = 0,
        difficulty: Double = 0,
        elapsedDays: Int = 0,
        scheduledDays: Int = 0,
        reps: Int = 0,
        lapses: Int = 0,
        state: FsrsCardState = .new,
        lastReviewAt: Date? = nil
    ) {
        self.dueAt = dueAt
        self.stability = stability
        self.difficulty = difficulty
        self.elapsedDays = elapsedDays
        self.scheduledDays = scheduledDays
        self.reps = reps
        self.lapses = lapses
        self.state = state
        self.lastReviewAt = lastReviewAt
    }

    public static func newCard(now: Date = .now) -> FsrsCard {
        FsrsCard(dueAt: now)
    }
}

/// FSRS-5 scheduler matching ts-fsrs v4.7.1 default short-term parameters.
public struct FSRSScheduler: Sendable {
    public static let defaultWeights: [Double] = [
        0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046,
        1.54575, 0.1192, 1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315,
        2.9898, 0.51655, 0.6621
    ]

    public static let decay = 0.5
    public static let factor = 19.0 / 81.0
    public static let sMin = 0.01
    public static let requestRetention = 0.97
    public static let maximumInterval = 180

    public var weights: [Double]
    public var requestRetention: Double
    public var enableShortTerm: Bool

    public init(
        weights: [Double] = FSRSScheduler.defaultWeights,
        requestRetention: Double = FSRSScheduler.requestRetention,
        enableShortTerm: Bool = true
    ) {
        self.weights = weights
        self.requestRetention = requestRetention
        self.enableShortTerm = enableShortTerm
    }

    public func review(_ card: FsrsCard, rating: FsrsRating, now: Date) -> FsrsCard {
        var current = card
        let previousLastReview = card.lastReviewAt
        let previousElapsed = card.elapsedDays
        let previousScheduled = card.scheduledDays
        let previousState = card.state

        var elapsedDays = 0
        if previousState != .new, let previousLastReview {
            elapsedDays = Self.utcDayDiff(from: previousLastReview, to: now)
        }
        current.elapsedDays = elapsedDays
        current.lastReviewAt = now
        current.reps += 1

        switch previousState {
        case .new:
            return scheduleNew(current, rating: rating, now: now)
        case .learning, .relearning:
            return scheduleLearning(current, rating: rating, now: now, previousState: previousState)
        case .review:
            return scheduleReview(
                current,
                rating: rating,
                now: now,
                previousElapsed: previousElapsed,
                previousScheduled: previousScheduled
            )
        }
    }

    public func previewIntervals(for card: FsrsCard, now: Date) -> [FsrsRating: String] {
        var result: [FsrsRating: String] = [:]
        for rating in FsrsRating.allCases {
            let next = review(card, rating: rating, now: now)
            result[rating] = Self.formatInterval(from: now, to: next.dueAt)
        }
        return result
    }

    public func retrievability(of card: FsrsCard, now: Date) -> Double {
        guard card.state != .new, card.stability > 0, let last = card.lastReviewAt else {
            return 0
        }
        let elapsed = Self.utcDayDiff(from: last, to: now)
        return forgettingCurve(elapsedDays: Double(elapsed), stability: card.stability)
    }

    public func forgettingCurve(elapsedDays: Double, stability: Double) -> Double {
        guard stability > 0 else { return 0 }
        return roundTo(pow(1 + (Self.factor * elapsedDays) / stability, -Self.decay), 8)
    }

    public func initStability(_ rating: FsrsRating) -> Double {
        max(weights[rating.rawValue - 1], 0.1)
    }

    public func initDifficulty(_ rating: FsrsRating) -> Double {
        constrainDifficulty(weights[4] - exp(Double(rating.rawValue - 1) * weights[5]) + 1)
    }

    public func nextInterval(stability: Double) -> Int {
        let modifier = intervalModifier()
        let raw = max(1, Int((stability * modifier).rounded()))
        return min(raw, Self.maximumInterval)
    }

    /// Keeps `interval` at least one day past `shorter`, except where both sit at `maximumInterval`.
    private func longerInterval(_ interval: Int, than shorter: Int) -> Int {
        min(Self.maximumInterval, max(interval, shorter + 1))
    }

    public func nextDifficulty(_ difficulty: Double, rating: FsrsRating) -> Double {
        let delta = -weights[6] * Double(rating.rawValue - 3)
        let next = difficulty + linearDamping(delta, oldDifficulty: difficulty)
        return constrainDifficulty(meanReversion(init: initDifficulty(.easy), current: next))
    }

    public func nextRecallStability(difficulty: Double, stability: Double, retrievability: Double, rating: FsrsRating) -> Double {
        let hardPenalty = rating == .hard ? weights[15] : 1
        let easyBound = rating == .easy ? weights[16] : 1
        let growth = 1
            + exp(weights[8])
            * (11 - difficulty)
            * pow(stability, -weights[9])
            * (exp((1 - retrievability) * weights[10]) - 1)
            * hardPenalty
            * easyBound
        return roundTo(clamp(stability * growth, Self.sMin, 36_500), 8)
    }

    public func nextForgetStability(difficulty: Double, stability: Double, retrievability: Double) -> Double {
        let value = weights[11]
            * pow(difficulty, -weights[12])
            * (pow(stability + 1, weights[13]) - 1)
            * exp((1 - retrievability) * weights[14])
        return roundTo(clamp(value, Self.sMin, 36_500), 8)
    }

    public func nextShortTermStability(stability: Double, rating: FsrsRating) -> Double {
        let value = stability * exp(weights[17] * (Double(rating.rawValue) - 3 + weights[18]))
        return roundTo(clamp(value, Self.sMin, 36_500), 8)
    }

    public static func utcDayDiff(from last: Date, to current: Date) -> Int {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0) ?? .gmt
        let start = calendar.startOfDay(for: last)
        let end = calendar.startOfDay(for: current)
        return max(0, calendar.dateComponents([.day], from: start, to: end).day ?? 0)
    }

    /// Vietnamese text for the time until a card is due, for example "10 phút" or "3 ngày".
    public static func formatInterval(from now: Date, to due: Date) -> String {
        let minutes = due.timeIntervalSince(now) / 60
        if minutes < 60 { return "\(max(1, Int(minutes.rounded()))) phút" }
        if minutes < 24 * 60 { return "\(Int((minutes / 60).rounded())) giờ" }
        return "\(Int((minutes / (24 * 60)).rounded())) ngày"
    }

    private func scheduleNew(_ card: FsrsCard, rating: FsrsRating, now: Date) -> FsrsCard {
        var next = card
        next.difficulty = initDifficulty(rating)
        next.stability = initStability(rating)

        switch rating {
        case .again:
            next.scheduledDays = 0
            next.dueAt = now.addingTimeInterval(10 * 60)
            next.state = .learning
        case .hard:
            next.scheduledDays = 0
            next.dueAt = now.addingTimeInterval(60 * 60)
            next.state = .learning
        case .good:
            next.scheduledDays = 0
            next.dueAt = now.addingTimeInterval(4 * 60 * 60)
            next.state = .learning
        case .easy:
            let interval = nextInterval(stability: next.stability)
            next.scheduledDays = interval
            next.dueAt = now.addingTimeInterval(TimeInterval(interval) * 86_400)
            next.state = .review
        }
        return next
    }

    private func scheduleLearning(
        _ card: FsrsCard,
        rating: FsrsRating,
        now: Date,
        previousState: FsrsCardState
    ) -> FsrsCard {
        var next = card
        next.difficulty = nextDifficulty(card.difficulty, rating: rating)
        next.stability = nextShortTermStability(stability: card.stability, rating: rating)

        switch rating {
        case .again:
            next.scheduledDays = 0
            next.dueAt = now.addingTimeInterval(10 * 60)
            next.state = previousState
        case .hard:
            next.scheduledDays = 0
            next.dueAt = now.addingTimeInterval(2 * 60 * 60)
            next.state = previousState
        case .good:
            let interval = nextInterval(stability: next.stability)
            next.scheduledDays = interval
            next.dueAt = now.addingTimeInterval(TimeInterval(interval) * 86_400)
            next.state = .review
        case .easy:
            let goodStability = nextShortTermStability(stability: card.stability, rating: .good)
            let goodInterval = nextInterval(stability: goodStability)
            let easyInterval = longerInterval(nextInterval(stability: next.stability), than: goodInterval)
            next.scheduledDays = easyInterval
            next.dueAt = now.addingTimeInterval(TimeInterval(easyInterval) * 86_400)
            next.state = .review
        }
        return next
    }

    private func scheduleReview(
        _ card: FsrsCard,
        rating: FsrsRating,
        now: Date,
        previousElapsed: Int,
        previousScheduled: Int
    ) -> FsrsCard {
        _ = previousElapsed
        _ = previousScheduled
        let retrievability = forgettingCurve(elapsedDays: Double(card.elapsedDays), stability: card.stability)

        var again = card
        var hard = card
        var good = card
        var easy = card

        again.difficulty = nextDifficulty(card.difficulty, rating: .again)
        let nextSMin = card.stability / exp(weights[17] * weights[18])
        let failed = nextForgetStability(
            difficulty: card.difficulty,
            stability: card.stability,
            retrievability: retrievability
        )
        again.stability = clamp(roundTo(nextSMin, 8), Self.sMin, failed)

        hard.difficulty = nextDifficulty(card.difficulty, rating: .hard)
        hard.stability = nextRecallStability(
            difficulty: card.difficulty,
            stability: card.stability,
            retrievability: retrievability,
            rating: .hard
        )

        good.difficulty = nextDifficulty(card.difficulty, rating: .good)
        good.stability = nextRecallStability(
            difficulty: card.difficulty,
            stability: card.stability,
            retrievability: retrievability,
            rating: .good
        )

        easy.difficulty = nextDifficulty(card.difficulty, rating: .easy)
        easy.stability = nextRecallStability(
            difficulty: card.difficulty,
            stability: card.stability,
            retrievability: retrievability,
            rating: .easy
        )

        var hardInterval = nextInterval(stability: hard.stability)
        var goodInterval = nextInterval(stability: good.stability)
        hardInterval = min(hardInterval, goodInterval)
        goodInterval = longerInterval(goodInterval, than: hardInterval)
        let easyInterval = longerInterval(nextInterval(stability: easy.stability), than: goodInterval)

        again.scheduledDays = 0
        again.dueAt = now.addingTimeInterval(10 * 60)
        again.state = .relearning
        again.lapses += 1

        hard.scheduledDays = hardInterval
        hard.dueAt = now.addingTimeInterval(TimeInterval(hardInterval) * 86_400)
        hard.state = .review

        good.scheduledDays = goodInterval
        good.dueAt = now.addingTimeInterval(TimeInterval(goodInterval) * 86_400)
        good.state = .review

        easy.scheduledDays = easyInterval
        easy.dueAt = now.addingTimeInterval(TimeInterval(easyInterval) * 86_400)
        easy.state = .review

        switch rating {
        case .again: return again
        case .hard: return hard
        case .good: return good
        case .easy: return easy
        }
    }

    private func intervalModifier() -> Double {
        roundTo((pow(requestRetention, 1 / -Self.decay) - 1) / Self.factor, 8)
    }

    private func linearDamping(_ delta: Double, oldDifficulty: Double) -> Double {
        roundTo((delta * (10 - oldDifficulty)) / 9, 8)
    }

    private func meanReversion(init initial: Double, current: Double) -> Double {
        roundTo(weights[7] * initial + (1 - weights[7]) * current, 8)
    }

    private func constrainDifficulty(_ difficulty: Double) -> Double {
        min(max(roundTo(difficulty, 8), 1), 10)
    }

    private func roundTo(_ value: Double, _ places: Int) -> Double {
        let power = pow(10.0, Double(places))
        return (value * power).rounded() / power
    }

    private func clamp(_ value: Double, _ minValue: Double, _ maxValue: Double) -> Double {
        min(max(value, minValue), maxValue)
    }
}
