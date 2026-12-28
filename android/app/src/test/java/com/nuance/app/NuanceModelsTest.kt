package com.nuance.app

import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.FsrsStateRecord
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.LearnSessionResponse
import com.nuance.app.data.model.LookupMode
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.SyncResponse
import com.nuance.app.data.model.TtsResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NuanceModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun decodesLiveHealthResponse() {
        val raw = """
            {"status":"ok","service":"nuance-api","aiProvider":"claude","applyAiProvider":"claude","ttsProvider":"elevenlabs","timestamp":"2026-12-26T02:53:00.910Z"}
        """.trimIndent()
        val parsed = json.decodeFromString<HealthResponse>(raw)
        assertEquals("ok", parsed.status)
        assertEquals("claude", parsed.aiProvider)
        assertEquals("elevenlabs", parsed.ttsProvider)
    }

    @Test
    fun decodesViConceptLookupResponse() {
        val raw = """
            {
              "id": "0faa655f-bb71-4980-95be-da6959296d4d",
              "query": "sự tiện lợi trong tiếng anh là gì",
              "mode": "vi_concept",
              "candidates": [
                {
                  "term": "hassle-free",
                  "ipa": "/ˈhæsl friː/",
                  "partOfSpeech": "adj",
                  "register": "Thân mật / Gọn nhẹ",
                  "nuanceVi": "Nhấn mạnh không phiền phức.",
                  "exampleEn": "Booking flights on this app is hassle-free.",
                  "exampleVi": "Đặt vé trên app này rất gọn nhẹ.",
                  "clozePrompt": "Booking flights on this app is ______.",
                  "cueVi": "Khen trải nghiệm dịch vụ không rườm rà",
                  "suggestedTags": ["Service", "Casual"]
                }
              ],
              "comparisonNoteVi": "Hassle-free nhấn mạnh không phiền phức.",
              "createdAt": "2026-12-26T03:09:19.027Z"
            }
        """.trimIndent()
        val parsed = json.decodeFromString<LookupResponse>(raw)
        assertEquals(LookupMode.VI_CONCEPT, parsed.mode)
        assertEquals(1, parsed.candidates.size)
        assertEquals("hassle-free", parsed.candidates.first().term)
    }

    @Test
    fun decodesViSituationLookupResponse() {
        val raw = """
            {
              "id": "sit-1",
              "query": "từ chối lịch sự cuộc họp vì trùng lịch",
              "mode": "vi_situation",
              "candidates": [
                {
                  "term": "double-booked",
                  "ipa": "/ˌdʌb.əlˈbʊkt/",
                  "partOfSpeech": "adj",
                  "register": "Công việc / Tự nhiên",
                  "nuanceVi": "Bị xếp hai lịch trùng nhau cùng khung giờ.",
                  "exampleEn": "Sorry, I'm double-booked at 3 PM.",
                  "exampleVi": "Xin lỗi, lúc 3 giờ tôi bị trùng lịch rồi.",
                  "clozePrompt": "Sorry, I'm ______ at 3 PM.",
                  "cueVi": "Báo bị xếp 2 lịch trùng nhau",
                  "suggestedTags": ["Work"]
                }
              ],
              "situationSentences": [
                {
                  "tone": "work",
                  "sentenceEn": "I'm afraid I'm double-booked at that slot — could we push it to tomorrow?",
                  "sentenceVi": "E là khung giờ đó tôi bị trùng lịch rồi — mình dời sang mai được không?",
                  "highlightedPhrases": ["double-booked", "push it to tomorrow"]
                }
              ],
              "comparisonNoteVi": "Dùng double-booked nghe tự nhiên hơn I have another meeting.",
              "createdAt": "2026-12-26T03:10:00.000Z"
            }
        """.trimIndent()
        val parsed = json.decodeFromString<LookupResponse>(raw)
        assertEquals(LookupMode.VI_SITUATION, parsed.mode)
        assertEquals(1, parsed.situationSentences?.size)
        assertEquals(2, parsed.situationSentences?.first()?.highlightedPhrases?.size)
    }

    @Test
    fun decodesApplyEvaluateTtsAndSyncResponses() {
        val applyRaw = """
            {"score":9,"verdict":"Đúng ý, tự nhiên","diffBefore":"cách dùng hiện tại","diffAfter":"cách dùng hiện tại","explanationVi":"Dùng rất tự nhiên.","polishedEn":"Booking flights on this app is totally hassle-free.","recommendedRating":4}
        """.trimIndent()
        val apply = json.decodeFromString<ApplyEvaluateResponse>(applyRaw)
        assertEquals(9.0, apply.score, 0.001)
        assertEquals(4, apply.recommendedRating)

        val ttsRaw = """
            {"audioKey":"tts/us/abc.mp3","audioUrl":"/v1/audio/tts%2Fus%2Fabc.mp3","cached":true,"contentType":"audio/mpeg"}
        """.trimIndent()
        val tts = json.decodeFromString<TtsResponse>(ttsRaw)
        assertTrue(tts.cached)

        val syncRaw = """
            {"serverTime":"2026-12-26T03:07:37.520Z","cards":[],"fsrsStates":[],"reviewLogs":[]}
        """.trimIndent()
        val sync = json.decodeFromString<SyncResponse>(syncRaw)
        assertEquals("2026-12-26T03:07:37.520Z", sync.serverTime)
    }

    @Test
    fun decodesLearnSessionResponseAndLegacyFsrsDefaults() {
        val learnRaw = """
            {
              "sessionId": "sess-123",
              "accent": "us",
              "items": [
                {
                  "cardId": "c1",
                  "exerciseType": "listen_choice",
                  "sentenceEn": "Could we push back the call?",
                  "blankedSentenceEn": "Could we ______ the call?",
                  "sentenceVi": "Mình dời cuộc gọi được không?",
                  "expectedAnswer": "push back",
                  "acceptedAnswers": ["push back"],
                  "contextPromptVi": "Đề nghị dời lịch họp",
                  "grammarHintVi": "Nguyên mẫu sau could",
                  "explanationVi": "Dùng tự nhiên trong công việc.",
                  "options": [
                    {"id":"a","labelVi":"Dời lịch","nuanceNoteVi":"Đúng nghĩa"},
                    {"id":"b","labelVi":"Hủy bỏ","nuanceNoteVi":"Quá mạnh"},
                    {"id":"c","labelVi":"Đẩy sớm","nuanceNoteVi":"Ngược nghĩa"},
                    {"id":"d","labelVi":"Rời phòng","nuanceNoteVi":"Sai nghĩa"}
                  ],
                  "correctOptionId": "a",
                  "audioText": "Could we push back the call?",
                  "audioKey": "tts/us/k.mp3",
                  "audioUrl": "/v1/audio/tts%2Fus%2Fk.mp3"
                }
              ],
              "createdAt": "2026-12-27T00:00:00Z"
            }
        """.trimIndent()
        val parsed = json.decodeFromString<LearnSessionResponse>(learnRaw)
        assertEquals(LearnExerciseType.LISTEN_CHOICE, parsed.items.first().exerciseType)
        assertEquals(4, parsed.items.first().options?.size)

        val legacyFsrs = """
            {"cardId":"c1","dueAt":"2026-12-27T00:00:00Z","stability":1.2,"difficulty":4.5,"elapsedDays":0,"scheduledDays":1,"reps":1,"lapses":0,"state":2,"updatedAt":"2026-12-27T00:00:00Z"}
        """.trimIndent()
        val state = json.decodeFromString<FsrsStateRecord>(legacyFsrs)
        assertEquals("passive", state.masteryStage)
        assertEquals(0, state.stageStreak)
    }

    @Test
    fun cardTypeDefaultsToVocabAndFrameExtractResponseDecodes() {
        val legacyCard = """
            {"id":"c1","term":"push back","ipa":"/pʊʃ bæk/","partOfSpeech":"phrasal verb","register":"Work","nuanceVi":"Dời lịch","exampleEn":"Push it back.","exampleVi":"Dời lại.","clozePrompt":"______ it back.","cueVi":"Dời lịch","tags":["Work"],"createdAt":"2026-12-27T00:00:00Z","updatedAt":"2026-12-27T00:00:00Z"}
        """.trimIndent()
        val decodedCard = json.decodeFromString<com.nuance.app.data.model.CardRecord>(legacyCard)
        assertEquals(com.nuance.app.data.model.CardType.VOCAB, decodedCard.cardType)

        val frameRaw = """
            {"frames":[{"frame":"A ranked first at X%, followed by B (Y%) and C (Z%).","functionVi":"Xếp hạng nối tiếp 3 đối tượng","category":"Task 1 · So sánh","register":"Học thuật / Writing","registerLevel":5,"nuanceVi":"Dùng dấu phẩy trước followed by.","exampleEn":"Norway ranked first at 82%, followed by Sweden (54%) and Germany (30%).","exampleVi":"Na Uy đứng đầu với 82%.","clozePrompt":"Norway ranked first at 82%, ______ Sweden (54%) and Germany (30%).","suggestedTags":["Writing","Task1"]}]}
        """.trimIndent()
        val extracted = json.decodeFromString<com.nuance.app.data.model.FrameExtractResponse>(frameRaw)
        assertEquals(1, extracted.frames.size)
        assertEquals(5, extracted.frames.first().registerLevel)
        assertEquals(listOf("Writing", "Task1"), extracted.frames.first().suggestedTags)
    }
}
