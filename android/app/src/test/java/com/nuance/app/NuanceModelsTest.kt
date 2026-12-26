package com.nuance.app

import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.HealthResponse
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
}
