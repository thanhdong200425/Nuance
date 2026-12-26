import Foundation
import Testing
@testable import NuanceCore

struct DTOCodingTests {
    let decoder = NuanceJSONCoding.makeDecoder()
    let encoder = NuanceJSONCoding.makeEncoder()

    @Test func lookupResponseDecodesBackendMillisecondTimestamps() throws {
        let json = """
        {
          "id": "lookup-1",
          "query": "sự tiện lợi",
          "mode": "vi_concept",
          "candidates": [
            {
              "term": "hassle-free",
              "ipa": "/ˈhæs.əl friː/",
              "partOfSpeech": "adj",
              "register": "Tự nhiên / Gọn nhẹ",
              "nuanceVi": "Nhấn sự tiện, không phiền phức.",
              "exampleEn": "It's a hassle-free setup.",
              "exampleVi": "Cài đặt rất tiện.",
              "clozePrompt": "It's a ______ setup.",
              "cueVi": "Khi muốn nói việc gì đó rất tiện, không rắc rối.",
              "suggestedTags": ["Casual", "Work"]
            }
          ],
          "comparisonNoteVi": "hassle-free gọn hơn convenient.",
          "createdAt": "2026-12-26T03:22:00.000Z"
        }
        """.data(using: .utf8)!

        let response = try decoder.decode(LookupResponse.self, from: json)
        #expect(response.mode == .viConcept)
        #expect(response.candidates.first?.term == "hassle-free")
        #expect(response.situationSentences == nil)
        #expect(NuanceJSONCoding.encodeDate(response.createdAt).hasPrefix("2026-12-26T03:22:00"))
    }

    @Test func situationLookupDecodesHighlightedPhrases() throws {
        let json = """
        {
          "id": "lookup-2",
          "query": "xin lỗi vì trả lời muộn",
          "mode": "vi_situation",
          "candidates": [
            {
              "term": "sorry for the late reply",
              "ipa": "/ˈsɑː.ri/",
              "partOfSpeech": "idiom",
              "register": "Lịch sự",
              "nuanceVi": "Cách xin lỗi phổ biến khi phản hồi chậm.",
              "exampleEn": "Sorry for the late reply — I was in meetings.",
              "exampleVi": "Xin lỗi vì trả lời muộn.",
              "clozePrompt": "______ — I was in meetings.",
              "cueVi": "Khi trả lời tin nhắn muộn.",
              "suggestedTags": ["Work"]
            }
          ],
          "situationSentences": [
            {
              "tone": "work",
              "sentenceEn": "Sorry for the late reply — I was tied up in meetings.",
              "sentenceVi": "Xin lỗi vì trả lời muộn.",
              "highlightedPhrases": ["Sorry for the late reply", "tied up"]
            }
          ],
          "comparisonNoteVi": "Dùng late reply thay vì late answer.",
          "createdAt": "2026-12-26T03:22:00Z"
        }
        """.data(using: .utf8)!

        let response = try decoder.decode(LookupResponse.self, from: json)
        #expect(response.mode == .viSituation)
        #expect(response.situationSentences?.first?.highlightedPhrases.contains("tied up") == true)
    }

    @Test func lookupRequestEncodesCamelCaseAccent() throws {
        let data = try encoder.encode(LookupRequest(query: "come in handy", preferredAccent: .uk))
        let object = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        #expect(object?["query"] as? String == "come in handy")
        #expect(object?["preferredAccent"] as? String == "uk")
    }

    @Test func applyRequestOmitsNilCardId() throws {
        let data = try encoder.encode(
            ApplyEvaluateRequest(
                cardId: nil,
                term: "come in handy",
                contextPromptVi: "Khi một món đồ bất ngờ hữu ích",
                userSentence: "This tool come in handy yesterday."
            )
        )
        let object = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        #expect(object?["cardId"] == nil)
        #expect(object?["term"] as? String == "come in handy")
        #expect(object?["userSentence"] as? String == "This tool come in handy yesterday.")
    }

    @Test func syncPayloadRoundTripPreservesNullableFieldsAndDates() throws {
        let created = NuanceJSONCoding.decodeDate("2026-01-02T03:04:05.678Z")!
        let card = CardRecord(
            id: "card-1",
            term: "come in handy",
            ipa: "/kʌm/",
            partOfSpeech: "idiom",
            register: "Casual",
            nuanceVi: "Hữu ích đúng lúc.",
            exampleEn: "This will come in handy.",
            exampleVi: "Cái này sẽ hữu ích.",
            clozePrompt: "This will ______.",
            cueVi: "Khi một thứ trở nên hữu ích.",
            tags: ["Casual"],
            audioUsKey: "tts/us/abc.mp3",
            audioUkKey: nil,
            sourceQuery: "hữu ích",
            createdAt: created,
            updatedAt: created,
            deletedAt: nil
        )
        let state = FsrsStateRecord(
            cardId: "card-1",
            dueAt: created,
            stability: 3.173,
            difficulty: 5.28243442,
            elapsedDays: 0,
            scheduledDays: 0,
            reps: 1,
            lapses: 0,
            state: 1,
            lastReviewAt: created,
            updatedAt: created
        )
        let log = ReviewLogRecord(
            id: "log-1",
            cardId: "card-1",
            mode: "cloze",
            rating: 3,
            userSentence: nil,
            aiFeedbackJson: nil,
            reviewedAt: created
        )
        let request = SyncRequest(
            lastSyncAt: nil,
            upsertedCards: [card],
            upsertedFsrsStates: [state],
            newReviewLogs: [log]
        )

        let encoded = try encoder.encode(request)
        let decoded = try decoder.decode(SyncRequest.self, from: encoded)
        #expect(decoded.upsertedCards.first?.audioUkKey == nil)
        #expect(decoded.upsertedFsrsStates.first?.state == 1)
        #expect(decoded.newReviewLogs.first?.rating == 3)
        #expect(decoded.lastSyncAt == nil)

        let encodedDate = NuanceJSONCoding.encodeDate(created)
        #expect(encodedDate.contains("."))
        #expect(encodedDate.hasSuffix("Z"))
    }

    @Test func ttsAndHealthResponsesDecode() throws {
        let ttsJSON = """
        {"audioKey":"tts/us/abc.mp3","audioUrl":"/v1/audio/tts%2Fus%2Fabc.mp3","cached":true,"contentType":"audio/mpeg"}
        """.data(using: .utf8)!
        let tts = try decoder.decode(TtsResponse.self, from: ttsJSON)
        #expect(tts.cached)
        #expect(tts.audioUrl.contains("/v1/audio/"))

        let healthJSON = """
        {"status":"ok","service":"nuance-api","aiProvider":"claude","applyAiProvider":"claude","ttsProvider":"elevenlabs","timestamp":"2026-12-26T03:22:00.123Z"}
        """.data(using: .utf8)!
        let health = try decoder.decode(HealthResponse.self, from: healthJSON)
        #expect(health.status == "ok")
        #expect(health.ttsProvider == "elevenlabs")
    }

    @Test func urlResolverPreservesPreEncodedAudioPath() throws {
        let baseURL = try #require(URL(string: "https://nuance-api.thanhdong200425.workers.dev"))
        let audioURL = try #require(
            NuanceURLResolver.resolve(path: "/v1/audio/tts%2Fus%2Fabc.mp3", relativeTo: baseURL)
        )
        #expect(audioURL.absoluteString == "https://nuance-api.thanhdong200425.workers.dev/v1/audio/tts%2Fus%2Fabc.mp3")
        #expect(!audioURL.absoluteString.contains("%252F"))

        let healthURL = try #require(NuanceURLResolver.resolve(path: "/v1/health", relativeTo: baseURL))
        #expect(healthURL.absoluteString == "https://nuance-api.thanhdong200425.workers.dev/v1/health")

        let absoluteURL = try #require(
            NuanceURLResolver.resolve(path: "https://cdn.example.com/a%2Fb.mp3", relativeTo: baseURL)
        )
        #expect(absoluteURL.absoluteString == "https://cdn.example.com/a%2Fb.mp3")
    }
}
