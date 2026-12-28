import Foundation
import NuanceCore
import SwiftData

@MainActor
enum SyncService {
    static func sync(context: ModelContext, client: NuanceApiClient) async throws {
        let syncState = try currentSyncState(context: context)
        let effectiveLastSyncAt: Date? = syncState.masteryBackfilled ? syncState.lastSyncAt : nil
        let dirtyCards = try context.fetch(FetchDescriptor<CardEntity>()).filter(\.needsSync)
        let uploadedCardVersions = Dictionary(
            dirtyCards.map { ($0.id, $0.updatedAt) },
            uniquingKeysWith: { max($0, $1) }
        )
        let cards = dirtyCards.map { $0.asRecord() }

        let dirtyStates = try context.fetch(FetchDescriptor<FsrsStateEntity>()).filter(\.needsSync)
        let uploadedStateVersions = Dictionary(
            dirtyStates.map { ($0.cardId, $0.updatedAt) },
            uniquingKeysWith: { max($0, $1) }
        )
        let states = dirtyStates.map { $0.asRecord() }

        let dirtyLogs = try context.fetch(FetchDescriptor<ReviewLogEntity>()).filter { !$0.synced }
        let uploadedLogIDs = Set(dirtyLogs.map(\.id))
        let logs = dirtyLogs.map { $0.asRecord() }

        let response = try await client.sync(
            SyncRequest(
                lastSyncAt: effectiveLastSyncAt,
                upsertedCards: cards,
                upsertedFsrsStates: states,
                newReviewLogs: logs
            )
        )

        try merge(response: response, context: context)

        for card in try context.fetch(FetchDescriptor<CardEntity>()) where card.needsSync {
            if let uploadedAt = uploadedCardVersions[card.id], card.updatedAt <= uploadedAt {
                card.needsSync = false
            }
        }
        for state in try context.fetch(FetchDescriptor<FsrsStateEntity>()) where state.needsSync {
            if let uploadedAt = uploadedStateVersions[state.cardId], state.updatedAt <= uploadedAt {
                state.needsSync = false
            }
        }
        for log in try context.fetch(FetchDescriptor<ReviewLogEntity>()) where uploadedLogIDs.contains(log.id) {
            log.synced = true
        }

        syncState.lastSyncAt = response.serverTime
        syncState.masteryBackfilled = true
        try context.save()
    }

    private static func merge(response: SyncResponse, context: ModelContext) throws {
        let localCards = Dictionary(
            try context.fetch(FetchDescriptor<CardEntity>()).map { ($0.id, $0) },
            uniquingKeysWith: { first, _ in first }
        )
        for record in response.cards {
            if let local = localCards[record.id] {
                if record.updatedAt > local.updatedAt {
                    local.apply(record)
                }
            } else {
                let card = CardEntity(
                    id: record.id,
                    term: record.term,
                    ipa: record.ipa,
                    partOfSpeech: record.partOfSpeech,
                    register: record.register,
                    registerLevel: record.registerLevel,
                    nuanceVi: record.nuanceVi,
                    exampleEn: record.exampleEn,
                    exampleVi: record.exampleVi,
                    clozePrompt: record.clozePrompt,
                    cueVi: record.cueVi,
                    tagsJson: TagNormalizer.encode(record.tags),
                    audioUsKey: record.audioUsKey,
                    audioUkKey: record.audioUkKey,
                    sourceQuery: record.sourceQuery,
                    createdAt: record.createdAt,
                    updatedAt: record.updatedAt,
                    deletedAt: record.deletedAt,
                    needsSync: false
                )
                context.insert(card)
            }
        }

        let localStates = Dictionary(
            try context.fetch(FetchDescriptor<FsrsStateEntity>()).map { ($0.cardId, $0) },
            uniquingKeysWith: { first, _ in first }
        )
        for record in response.fsrsStates {
            if let local = localStates[record.cardId] {
                if record.updatedAt > local.updatedAt {
                    local.apply(record)
                } else if !local.needsSync && record.updatedAt == local.updatedAt {
                    local.masteryStage = MasteryStage.from(raw: record.masteryStage).rawValue
                    local.stageStreak = max(0, record.stageStreak)
                }
            } else {
                let state = FsrsStateEntity(
                    cardId: record.cardId,
                    dueAt: record.dueAt,
                    stability: record.stability,
                    difficulty: record.difficulty,
                    elapsedDays: record.elapsedDays,
                    scheduledDays: record.scheduledDays,
                    reps: record.reps,
                    lapses: record.lapses,
                    state: record.state,
                    lastReviewAt: record.lastReviewAt,
                    updatedAt: record.updatedAt,
                    masteryStage: MasteryStage.from(raw: record.masteryStage).rawValue,
                    stageStreak: max(0, record.stageStreak),
                    needsSync: false
                )
                context.insert(state)
            }
        }

        let existingLogs = Dictionary(
            try context.fetch(FetchDescriptor<ReviewLogEntity>()).map { ($0.id, $0) },
            uniquingKeysWith: { first, _ in first }
        )
        for record in response.reviewLogs {
            if let local = existingLogs[record.id] {
                if local.synced {
                    local.rating = record.rating
                    if let exerciseType = record.exerciseType {
                        local.exerciseType = exerciseType
                    }
                }
            } else {
                context.insert(
                    ReviewLogEntity(
                        id: record.id,
                        cardId: record.cardId,
                        mode: record.mode,
                        exerciseType: record.exerciseType,
                        rating: record.rating,
                        userSentence: record.userSentence,
                        aiFeedbackJson: record.aiFeedbackJson,
                        reviewedAt: record.reviewedAt,
                        synced: true
                    )
                )
            }
        }
    }

    private static func currentSyncState(context: ModelContext) throws -> SyncStateEntity {
        if let existing = try context.fetch(FetchDescriptor<SyncStateEntity>()).first {
            return existing
        }
        let created = SyncStateEntity()
        context.insert(created)
        try context.save()
        return created
    }
}
