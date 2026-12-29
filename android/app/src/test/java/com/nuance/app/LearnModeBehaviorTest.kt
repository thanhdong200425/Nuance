package com.nuance.app

import android.content.Context
import android.os.Looper
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nuance.app.data.audio.AudioPlayerManager
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.local.NuanceDatabase
import com.nuance.app.data.local.ReviewLogEntity
import com.nuance.app.data.local.SecureTokenStore
import com.nuance.app.data.local.SettingsStore
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.CardType
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.remote.NuanceApiClient
import com.nuance.app.data.repository.NuanceRepository
import com.nuance.app.ui.LearnPhase
import com.nuance.app.ui.NuanceViewModel
import com.nuance.app.ui.ReviewTabMode
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = android.app.Application::class)
class LearnModeBehaviorTest {

    private lateinit var context: Context
    private lateinit var db: NuanceDatabase
    private lateinit var settingsStore: SettingsStore
    private lateinit var tokenStore: SecureTokenStore
    private lateinit var fakeResponseJson: String
    private lateinit var collectorScope: CoroutineScope
    private val learnSessionRequests = AtomicInteger(0)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder<NuanceDatabase>(context)
            .setDriver(AndroidSQLiteDriver())
            .build()
        settingsStore = SettingsStore(context)
        tokenStore = SecureTokenStore(context)
        collectorScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        learnSessionRequests.set(0)
        fakeResponseJson = """{"sessionId":"s-1","accent":"us","items":[],"createdAt":"2026-12-27T00:00:00Z"}"""
    }

    @After
    fun tearDown() {
        collectorScope.cancel()
        db.close()
    }

    private fun buildViewModel(initialTab: Int = 0): NuanceViewModel {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            if (request.url.encodedPath == "/v1/learn/session") {
                learnSessionRequests.incrementAndGet()
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(fakeResponseJson.toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("""{"error":"not_found"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }
        val okHttp = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val apiClient = NuanceApiClient(client = okHttp)
        val audioPlayer = AudioPlayerManager(context, apiClient)
        val repository = NuanceRepository(
            context = context,
            dao = db.nuanceDao(),
            apiClient = apiClient,
            settingsStore = settingsStore,
            tokenStore = tokenStore,
            audioPlayer = audioPlayer,
            onSyncEnqueued = {},
        )
        return NuanceViewModel(repository, initialTab = initialTab).also { vm ->
            collectorScope.launch { vm.dueCount.collect {} }
            collectorScope.launch { vm.reviewState.collect {} }
        }
    }

    private fun seedCard(
        id: String,
        term: String,
        stage: String = "passive",
        streak: Int = 0,
        cardType: CardType = CardType.VOCAB,
    ) {
        val now = Instant.now()
        runBlocking {
            db.nuanceDao().upsertCard(
                CardEntity(
                    id = id,
                    term = term,
                    cardType = cardType.apiValue,
                    ipa = if (cardType == CardType.FRAME) "" else "/test/",
                    partOfSpeech = if (cardType == CardType.FRAME) "Writing" else "phrasal verb",
                    register = "Công việc / Tự nhiên",
                    registerLevel = 4,
                    nuanceVi = "Dời lịch sang sau.",
                    exampleEn = "We had to $term the call.",
                    exampleVi = "Chúng tôi phải dời cuộc gọi.",
                    clozePrompt = "We had to ______ the call.",
                    cueVi = "Dời lịch họp",
                    createdAt = now.minus(Duration.ofDays(2)).toString(),
                    updatedAt = now.toString(),
                ),
            )
            db.nuanceDao().upsertFsrsState(
                FsrsStateEntity(
                    cardId = id,
                    dueAt = now.minus(Duration.ofHours(2)).toString(),
                    reps = 1,
                    state = 2,
                    lastReviewAt = now.minus(Duration.ofDays(1)).toString(),
                    updatedAt = now.toString(),
                    masteryStage = stage,
                    stageStreak = streak,
                ),
            )
        }
    }

    @Test
    fun doubleTapOnListenAndTypingCommitsOnlyOneOutcomeAndOneRetry() {
        runBlocking {
            settingsStore.updateApiBaseUrl("https://example.invalid")
            settingsStore.updatePreferredAccent(Accent.US)
            settingsStore.updateDailyCap(15)
            tokenStore.saveToken("test-token")
        }
        seedCard(id = "c1", term = "push back", stage = "passive", streak = 0)
        seedCard(id = "c2", term = "wrap up", stage = "prompted", streak = 0)

        fakeResponseJson = """
            {
              "sessionId": "sess-double-tap",
              "accent": "us",
              "items": [
                {
                  "cardId": "c1",
                  "exerciseType": "listen_choice",
                  "sentenceEn": "Could we push back the demo?",
                  "blankedSentenceEn": "Could we ______ the demo?",
                  "sentenceVi": "Mình dời demo nhé?",
                  "expectedAnswer": "push back",
                  "acceptedAnswers": ["push back"],
                  "contextPromptVi": "Đề nghị dời lịch demo",
                  "grammarHintVi": "",
                  "explanationVi": "Tự nhiên trong công việc.",
                  "options": [
                    {"id": "a", "labelVi": "Dời lịch", "nuanceNoteVi": "Đúng"},
                    {"id": "b", "labelVi": "Hủy bỏ", "nuanceNoteVi": "Sai"},
                    {"id": "c", "labelVi": "Đẩy nhanh", "nuanceNoteVi": "Sai"},
                    {"id": "d", "labelVi": "Giữ nguyên", "nuanceNoteVi": "Sai"}
                  ],
                  "correctOptionId": "a",
                  "audioText": "Could we push back the demo?",
                  "audioUrl": null
                },
                {
                  "cardId": "c2",
                  "exerciseType": "typing_cloze",
                  "sentenceEn": "Let's wrap up this meeting early.",
                  "blankedSentenceEn": "Let's ______ this meeting early.",
                  "sentenceVi": "Mình kết thúc cuộc họp sớm nhé.",
                  "expectedAnswer": "wrap up",
                  "acceptedAnswers": ["wrap up"],
                  "contextPromptVi": "Kết thúc cuộc họp sớm",
                  "grammarHintVi": "",
                  "explanationVi": "Rất tự nhiên.",
                  "options": null,
                  "correctOptionId": null,
                  "audioText": null,
                  "audioUrl": null
                }
              ],
              "createdAt": "2026-12-27T00:00:00Z"
            }
        """.trimIndent()

        val vm = buildViewModel(initialTab = 0)
        waitForCondition(label = "derivedRepo ready") { vm.dueCount.value == 2 }
        vm.startLearnSession(forceReload = true)
        waitForCondition(label = "learn session active") {
            vm.reviewState.value.learn.phase == LearnPhase.ACTIVE
        }

        // Rapid double-tap on listen_choice before any DB coroutine completes.
        vm.selectListenOption("a")
        vm.selectListenOption("a")
        waitForCondition(label = "c1 outcome committed") {
            vm.reviewState.value.learn.outcome != null
        }

        runBlocking {
            val state = db.nuanceDao().getFsrsState("c1")!!
            val logs = db.nuanceDao().getUnsyncedReviewLogs().filter { it.cardId == "c1" }
            assertEquals("passive", state.masteryStage)
            assertEquals(1, state.stageStreak)
            assertEquals(1, logs.size)
        }

        // Advance to typing_cloze card and rapidly trigger submit + giveUp back-to-back.
        vm.advanceLearnCard()
        vm.updateLearnTypedAnswer("wrong guess")
        vm.submitLearnTypedAnswer()
        vm.giveUpLearnTypedAnswer()
        waitForCondition(label = "c2 outcome committed") {
            vm.reviewState.value.learn.outcome != null
        }

        runBlocking {
            val logs = db.nuanceDao().getUnsyncedReviewLogs().filter { it.cardId == "c2" }
            assertEquals(1, logs.size)
        }
        assertEquals(3, vm.reviewState.value.learn.queue.size)
        assertTrue(vm.reviewState.value.learn.queue.last().isRetry)
    }

    @Test
    fun muteAndUnmuteToggleRestoresOnlyUnansweredListeningExercises() {
        runBlocking {
            settingsStore.updateApiBaseUrl("https://example.invalid")
            settingsStore.updatePreferredAccent(Accent.US)
            settingsStore.updateDailyCap(15)
            tokenStore.saveToken("test-token")
        }
        seedCard(id = "m1", term = "push back", stage = "passive", streak = 0)
        seedCard(id = "m2", term = "wrap up", stage = "prompted", streak = 0)

        fakeResponseJson = """
            {
              "sessionId": "sess-mute-unmute",
              "accent": "us",
              "items": [
                {
                  "cardId": "m1",
                  "exerciseType": "listen_choice",
                  "sentenceEn": "Could we push back the sync?",
                  "blankedSentenceEn": "Could we ______ the sync?",
                  "sentenceVi": "Dời họp đồng bộ nhé?",
                  "expectedAnswer": "push back",
                  "acceptedAnswers": ["push back"],
                  "contextPromptVi": "Đề nghị dời họp",
                  "grammarHintVi": "",
                  "explanationVi": "Tự nhiên.",
                  "options": [
                    {"id": "a", "labelVi": "Dời lịch", "nuanceNoteVi": "Đúng"},
                    {"id": "b", "labelVi": "Hủy bỏ", "nuanceNoteVi": "Sai"},
                    {"id": "c", "labelVi": "Đẩy nhanh", "nuanceNoteVi": "Sai"},
                    {"id": "d", "labelVi": "Giữ nguyên", "nuanceNoteVi": "Sai"}
                  ],
                  "correctOptionId": "a",
                  "audioText": "Could we push back the sync?",
                  "audioUrl": null
                },
                {
                  "cardId": "m2",
                  "exerciseType": "listen_type",
                  "sentenceEn": "Let's wrap up now.",
                  "blankedSentenceEn": "Let's ______ now.",
                  "sentenceVi": "Mình kết thúc bây giờ nhé.",
                  "expectedAnswer": "wrap up",
                  "acceptedAnswers": ["wrap up"],
                  "contextPromptVi": "Kết thúc buổi họp",
                  "grammarHintVi": "",
                  "explanationVi": "Tự nhiên.",
                  "options": null,
                  "correctOptionId": null,
                  "audioText": "Let's wrap up now.",
                  "audioUrl": null
                }
              ],
              "createdAt": "2026-12-27T00:00:00Z"
            }
        """.trimIndent()

        val vm = buildViewModel(initialTab = 0)
        waitForCondition(label = "derivedRepo ready") { vm.dueCount.value == 2 }
        vm.startLearnSession(forceReload = true)
        waitForCondition(label = "learn session active") {
            vm.reviewState.value.learn.phase == LearnPhase.ACTIVE
        }

        // Mute swaps both listening cards to text variants.
        vm.muteAudioForLearnSession()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        with(vm.reviewState.value.learn) {
            assertTrue(audioMutedForSession)
            assertEquals(LearnExerciseType.GUIDED_CLOZE, queue[0].effectiveType)
            assertEquals(LearnExerciseType.TYPING_CLOZE, queue[1].effectiveType)
        }

        // Unmute before answering restores both current and upcoming listening cards.
        vm.unmuteAudioForLearnSession()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        with(vm.reviewState.value.learn) {
            assertFalse(audioMutedForSession)
            assertEquals(LearnExerciseType.LISTEN_CHOICE, queue[0].effectiveType)
            assertEquals(LearnExerciseType.LISTEN_TYPE, queue[1].effectiveType)
        }

        // Mute again, answer card 0 as GUIDED_CLOZE, then unmute -> card 0 stays GUIDED_CLOZE, card 1 restores.
        vm.muteAudioForLearnSession()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.updateLearnTypedAnswer("push back")
        vm.submitLearnTypedAnswer()
        waitForCondition(label = "m1 outcome committed") {
            vm.reviewState.value.learn.outcome != null
        }

        vm.unmuteAudioForLearnSession()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        with(vm.reviewState.value.learn) {
            assertFalse(audioMutedForSession)
            assertEquals(LearnExerciseType.GUIDED_CLOZE, queue[0].effectiveType)
            assertEquals(LearnExerciseType.LISTEN_TYPE, queue[1].effectiveType)
        }
    }

    @Test
    fun switchingToWritingStartsEvenWhenVocabHitsDailyCapAndReselectIsNoOp() {
        val now = Instant.now()
        runBlocking {
            settingsStore.updateApiBaseUrl("https://example.invalid")
            settingsStore.updatePreferredAccent(Accent.US)
            settingsStore.updateDailyCap(5)
            tokenStore.saveToken("test-token")
            for (i in 1..5) {
                seedCard(id = "v$i", term = "vocab-$i", cardType = CardType.VOCAB)
                db.nuanceDao().insertReviewLog(
                    ReviewLogEntity(
                        id = "log-v$i",
                        cardId = "v$i",
                        mode = "cloze",
                        exerciseType = "typing_cloze",
                        rating = 3,
                        reviewedAt = now.toString(),
                        synced = true,
                    ),
                )
            }
            seedCard(id = "f1", term = "S1, S2 account for X%.", cardType = CardType.FRAME)
        }

        fakeResponseJson = """
            {
              "sessionId": "sess-writing-after-cap",
              "accent": "us",
              "items": [
                {
                  "cardId": "f1",
                  "exerciseType": "frame_cloze",
                  "sentenceEn": "Cars and buses account for 40% of trips.",
                  "blankedSentenceEn": "Cars and buses ______ 40% of trips.",
                  "sentenceVi": "Ô tô và xe buýt chiếm 40% số chuyến.",
                  "expectedAnswer": "account for",
                  "acceptedAnswers": ["account for"],
                  "contextPromptVi": "Mô tả tỷ lệ phương tiện",
                  "grammarHintVi": "Chủ ngữ số nhiều",
                  "explanationVi": "Dùng chuẩn trong Task 1.",
                  "options": null,
                  "correctOptionId": null,
                  "audioText": null,
                  "audioUrl": null
                }
              ],
              "createdAt": "2026-12-28T00:00:00Z"
            }
        """.trimIndent()

        val vm = buildViewModel(initialTab = 1)
        waitForCondition(label = "writing due count ready") {
            vm.reviewState.value.writingDueCount == 1 && vm.dueCount.value == 1
        }
        assertEquals(0, vm.reviewState.value.vocabDueCount)
        assertEquals(0, learnSessionRequests.get())

        vm.setReviewMode(ReviewTabMode.WRITING)
        waitForCondition(label = "writing learn session active") {
            vm.reviewState.value.learn.phase == LearnPhase.ACTIVE
        }
        assertEquals(1, learnSessionRequests.get())
        assertEquals(LearnExerciseType.FRAME_CLOZE, vm.reviewState.value.learn.currentEntry?.effectiveType)

        // Tapping the already-active Writing track should be a no-op.
        vm.setReviewMode(ReviewTabMode.WRITING)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LearnPhase.ACTIVE, vm.reviewState.value.learn.phase)
        assertEquals(1, learnSessionRequests.get())
    }

    private fun waitForCondition(
        timeoutMillis: Long = 5_000L,
        label: String,
        condition: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(20)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        if (condition()) return
        throw AssertionError("Timed out after ${timeoutMillis}ms waiting for: $label")
    }
}
