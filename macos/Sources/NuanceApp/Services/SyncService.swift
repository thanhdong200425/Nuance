import Foundation
import NuanceCore
import SwiftData

@MainActor
enum SyncService {
    static func sync(context: ModelContext, client: NuanceApiClient) async throws {
        let lastSyncAt = try currentSyncState(context: context).lastSyncAt
        let cards = try context.fetch(FetchDescriptor<CardEntity>()).filter(\.needsSync).map { $0.asRecord() }
        let states = try context.fetch(FetchDescriptor<FsrsStateEntity>()).filter(\.needsSync).map { $0.asRecord() }
        let logs = try context.fetch(FetchDescriptor<ReviewLogEntity>()).filter { !$0.synced }.map { $0.asRecord() }

        let response = try await client.sync(
            SyncRequest(
                lastSyncAt: lastSyncAt,
                upsertedCards: cards,
                upsertedFsrsStates: states,
                newReviewLogs: logs
            )
        )

        try merge(response: response, context: context)

        for card in try context.fetch(FetchDescriptor<CardEntity>()) where card.needsSync {
            if let remote = response.cards.first(where: { $0.id == card.id }), remote.updatedAt >= card.updatedAt {
                card.needsSync = false
            } else if lastSyncAt == nil || card.updatedAt <= response.serverTime {
                card.needsSync = false
            }
        }
        for state in try context.fetch(FetchDescriptor<FsrsStateEntity>()) where state.needsSync {
            if let remote = response.fsrsStates.first(where: { $0.cardId == state.cardId }), remote.updatedAt >= state.updatedAt {
                state.needsSync = false
            } else {
                state.needsSync = false
            }
        }
        let uploadedIDs = Set(logs.map(\.id))
        for log in try context.fetch(FetchDescriptor<ReviewLogEntity>()) where uploadedIDs.contains(log.id) {
            log.synced = true
        }

        let syncState = try currentSyncState(context: context)
        syncState.lastSyncAt = response.serverTime
        try context.save()
    }

    private static func merge(response: SyncResponse, context: ModelContext) throws {
        let localCards = Dictionary(uniqueKeysWithValues: try context.fetch(FetchDescriptor<CardEntity>()).map { ($0.id, $0) })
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

        let localStates = Dictionary(uniqueKeysWithValues: try context.fetch(FetchDescriptor<FsrsStateEntity>()).map { ($0.cardId, $0) })
        for record in response.fsrsStates {
            if let local = localStates[record.cardId] {
                if record.updatedAt > local.updatedAt {
                    local.apply(record)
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
                    needsSync: false
                )
                context.insert(state)
            }
        }

        let existingLogs = Set(try context.fetch(FetchDescriptor<ReviewLogEntity>()).map(\.id))
        for record in response.reviewLogs where !existingLogs.contains(record.id) {
            context.insert(
                ReviewLogEntity(
                    id: record.id,
                    cardId: record.cardId,
                    mode: record.mode,
                    rating: record.rating,
                    userSentence: record.userSentence,
                    aiFeedbackJson: record.aiFeedbackJson,
                    reviewedAt: record.reviewedAt,
                    synced: true
                )
            )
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
