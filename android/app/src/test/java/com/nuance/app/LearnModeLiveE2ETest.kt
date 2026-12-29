package com.nuance.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import org.robolectric.Shadows
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.github.takahirom.roborazzi.captureRoboImage
import com.nuance.app.data.audio.AudioPlayerManager
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.local.NuanceDatabase
import com.nuance.app.data.local.SecureTokenStore
import com.nuance.app.data.local.SettingsStore
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.data.remote.NuanceApiClient
import com.nuance.app.data.repository.NuanceRepository
import com.nuance.app.ui.LearnPhase
import com.nuance.app.ui.NuanceViewModel
import com.nuance.app.ui.ReviewTabMode
import com.nuance.app.ui.components.NuanceTabScaffold
import com.nuance.app.ui.screens.ReviewScreen
import com.nuance.app.ui.screens.VaultScreen
import com.nuance.app.ui.theme.NuanceTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.Instant

private class NoOpWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = Result.success()
}

private class NoOpWorkerFactory : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker = NoOpWorker(appContext, workerParameters)
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi", application = android.app.Application::class)
class LearnModeLiveE2ETest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Override WorkManager with a no-op factory so ReminderScheduler.enqueueSync()
        // NEVER pushes synthetic E2E cards to the user's live Cloudflare D1 database.
        val config = Configuration.Builder()
            .setWorkerFactory(NoOpWorkerFactory())
            .build()
        runCatching { WorkManager.initialize(context, config) }
    }

    @Test
    fun roomMigrationV1ToV2PreservesCardsAndDefaultsToPassive() {
        val dbFile = File(context.cacheDir, "nuance_migration_test_${System.nanoTime()}.db")
        if (dbFile.exists()) dbFile.delete()

        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cards` (
                `id` TEXT NOT NULL,
                `term` TEXT NOT NULL,
                `ipa` TEXT NOT NULL,
                `part_of_speech` TEXT NOT NULL,
                `register` TEXT NOT NULL,
                `nuance_vi` TEXT NOT NULL,
                `example_en` TEXT NOT NULL,
                `example_vi` TEXT NOT NULL,
                `cloze_prompt` TEXT NOT NULL,
                `cue_vi` TEXT NOT NULL,
                `tags_json` TEXT NOT NULL,
                `audio_us_key` TEXT,
                `audio_uk_key` TEXT,
                `source_query` TEXT,
                `created_at` TEXT NOT NULL,
                `updated_at` TEXT NOT NULL,
                `deleted_at` TEXT,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_updated_at` ON `cards` (`updated_at`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `fsrs_states` (
                `card_id` TEXT NOT NULL,
                `due_at` TEXT NOT NULL,
                `stability` REAL NOT NULL,
                `difficulty` REAL NOT NULL,
                `elapsed_days` INTEGER NOT NULL,
                `scheduled_days` INTEGER NOT NULL,
                `reps` INTEGER NOT NULL,
                `lapses` INTEGER NOT NULL,
                `state` INTEGER NOT NULL,
                `last_review_at` TEXT,
                `updated_at` TEXT NOT NULL,
                PRIMARY KEY(`card_id`),
                FOREIGN KEY(`card_id`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_fsrs_states_due_at` ON `fsrs_states` (`due_at`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_fsrs_states_updated_at` ON `fsrs_states` (`updated_at`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `review_logs` (
                `id` TEXT NOT NULL,
                `card_id` TEXT NOT NULL,
                `mode` TEXT NOT NULL,
                `rating` INTEGER NOT NULL,
                `user_sentence` TEXT,
                `ai_feedback_json` TEXT,
                `reviewed_at` TEXT NOT NULL,
                `synced` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`card_id`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_review_logs_card_id` ON `review_logs` (`card_id`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_review_logs_reviewed_at` ON `review_logs` (`reviewed_at`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `lookup_history` (
                `id` TEXT NOT NULL,
                `query` TEXT NOT NULL,
                `mode` TEXT NOT NULL,
                `response_json` TEXT NOT NULL,
                `created_at` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_lookup_history_created_at` ON `lookup_history` (`created_at`)")

        val ts = "2026-12-20T08:00:00Z"
        rawDb.execSQL(
            """
            INSERT INTO `cards` VALUES (
                'mig-1', 'hassle-free', '/ˈhæsl friː/', 'adj', 'Thân mật / Gọn nhẹ',
                'Không rườm rà, tiện gọn.', 'Booking is hassle-free.', 'Đặt chỗ rất gọn.',
                'Booking is ______.', 'Khen dịch vụ gọn nhẹ', '["Casual"]',
                NULL, NULL, 'tiện lợi', '$ts', '$ts', NULL
            )
            """.trimIndent(),
        )
        rawDb.execSQL(
            """
            INSERT INTO `fsrs_states` VALUES (
                'mig-1', '$ts', 4.5, 4.2, 2, 5, 4, 0, 2, '$ts', '$ts'
            )
            """.trimIndent(),
        )
        rawDb.version = 1
        rawDb.close()

        val migratedDb = Room.databaseBuilder<NuanceDatabase>(
            context = context,
            name = dbFile.absolutePath,
        )
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(NuanceDatabase.MIGRATION_1_2, NuanceDatabase.MIGRATION_2_3)
            .build()

        runBlocking {
            val dao = migratedDb.nuanceDao()
            val card = dao.getCardById("mig-1")
            assertNotNull(card)
            assertEquals("hassle-free", card!!.term)
            assertEquals("vocab", card.cardType)
            assertNull(card.registerLevel)

            val fsrs = dao.getFsrsState("mig-1")
            assertNotNull(fsrs)
            assertEquals(4, fsrs!!.reps)
            assertEquals(2, fsrs.state)
            assertEquals("passive", fsrs.masteryStage)
            assertEquals(0, fsrs.stageStreak)
        }
        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun fullLearnModeLiveE2EJourney() {
        val runLive = System.getenv("NUANCE_RUN_LIVE_E2E") == "true"
        val token = System.getenv("NUANCE_API_TOKEN")
        Assume.assumeTrue(
            "NUANCE_RUN_LIVE_E2E=true and NUANCE_API_TOKEN are required for live E2E test",
            runLive && !token.isNullOrBlank(),
        )

        val db = Room.inMemoryDatabaseBuilder<NuanceDatabase>(context)
            .setDriver(AndroidSQLiteDriver())
            .build()
        val dao = db.nuanceDao()
        val settingsStore = SettingsStore(context)
        val tokenStore = SecureTokenStore(context)
        val apiClient = NuanceApiClient()
        val audioPlayer = AudioPlayerManager(context, apiClient)
        val repository = NuanceRepository(
            context = context,
            dao = dao,
            apiClient = apiClient,
            settingsStore = settingsStore,
            tokenStore = tokenStore,
            audioPlayer = audioPlayer,
            onSyncEnqueued = {},
        )

        val now = Instant.now()
        runBlocking {
            settingsStore.updateApiBaseUrl("https://nuance-api.thanhdong200425.workers.dev")
            settingsStore.updatePreferredAccent(Accent.US)
            settingsStore.updateDailyCap(15)
            tokenStore.saveToken(token!!)

            val seedCards = listOf(
                CardEntity(
                    id = "e2e-1",
                    term = "hassle-free",
                    ipa = "/ˈhæsl friː/",
                    partOfSpeech = "adj",
                    register = "Thân mật / Gọn nhẹ",
                    registerLevel = 2,
                    nuanceVi = "Nhấn mạnh trải nghiệm dịch vụ không có phiền phức hay thủ tục rườm rà.",
                    exampleEn = "The app makes booking a flight completely hassle-free.",
                    exampleVi = "Ứng dụng giúp đặt vé máy bay hoàn toàn gọn nhẹ.",
                    clozePrompt = "The app makes booking a flight completely ______.",
                    cueVi = "Khen dịch vụ không rườm rà",
                    tagsJson = """["Service","Casual"]""",
                    createdAt = now.minus(Duration.ofDays(5)).toString(),
                    updatedAt = now.toString(),
                ) to FsrsStateEntity(
                    cardId = "e2e-1",
                    dueAt = now.minus(Duration.ofHours(4)).toString(),
                    reps = 1,
                    state = 2,
                    lastReviewAt = now.minus(Duration.ofDays(1)).toString(),
                    updatedAt = now.toString(),
                    masteryStage = "passive",
                    stageStreak = 0,
                ),
                CardEntity(
                    id = "e2e-2",
                    term = "come in handy",
                    ipa = "/kʌm ɪn ˈhæn.di/",
                    partOfSpeech = "idiom",
                    register = "Tự nhiên / Đời sống",
                    registerLevel = 3,
                    nuanceVi = "Hữu ích đúng lúc cần dùng đến một vật hay kỹ năng nào đó.",
                    exampleEn = "Bring a power bank — it will come in handy on the train.",
                    exampleVi = "Mang theo sạc dự phòng nhé — đi tàu sẽ rất hữu ích đấy.",
                    clozePrompt = "Bring a power bank — it will ______ on the train.",
                    cueVi = "Hữu ích đúng lúc cần",
                    tagsJson = """["Everyday","Idiom"]""",
                    createdAt = now.minus(Duration.ofDays(4)).toString(),
                    updatedAt = now.toString(),
                ) to FsrsStateEntity(
                    cardId = "e2e-2",
                    dueAt = now.minus(Duration.ofHours(3)).toString(),
                    reps = 2,
                    state = 2,
                    lastReviewAt = now.minus(Duration.ofDays(1)).toString(),
                    updatedAt = now.toString(),
                    masteryStage = "passive",
                    stageStreak = 1,
                ),
                CardEntity(
                    id = "e2e-3",
                    term = "push back",
                    ipa = "/pʊʃ bæk/",
                    partOfSpeech = "phrasal verb",
                    register = "Công việc / Tự nhiên",
                    registerLevel = 4,
                    nuanceVi = "Dời lịch hoặc trì hoãn một buổi họp, hạn chót sang thời điểm sau.",
                    exampleEn = "We had to push back the launch by two weeks.",
                    exampleVi = "Chúng tôi phải dời ngày ra mắt lại hai tuần.",
                    clozePrompt = "We had to ______ the launch by two weeks.",
                    cueVi = "Dời lịch họp sang sau",
                    tagsJson = """["Work","Meeting"]""",
                    createdAt = now.minus(Duration.ofDays(3)).toString(),
                    updatedAt = now.toString(),
                ) to FsrsStateEntity(
                    cardId = "e2e-3",
                    dueAt = now.minus(Duration.ofHours(2)).toString(),
                    reps = 3,
                    state = 2,
                    lastReviewAt = now.minus(Duration.ofDays(2)).toString(),
                    updatedAt = now.toString(),
                    masteryStage = "prompted",
                    stageStreak = 0,
                ),
                CardEntity(
                    id = "e2e-4",
                    term = "double-booked",
                    ipa = "/ˌdʌb.əlˈbʊkt/",
                    partOfSpeech = "adj",
                    register = "Công việc / Tự nhiên",
                    registerLevel = 4,
                    nuanceVi = "Bị xếp hai lịch hẹn trùng nhau trong cùng một khung giờ.",
                    exampleEn = "Sorry, I'm double-booked at 3 PM.",
                    exampleVi = "Xin lỗi, lúc 3 giờ tôi bị trùng lịch rồi.",
                    clozePrompt = "Sorry, I'm ______ at 3 PM.",
                    cueVi = "Báo trùng lịch họp lịch sự",
                    tagsJson = """["Work","Meeting"]""",
                    createdAt = now.minus(Duration.ofDays(2)).toString(),
                    updatedAt = now.toString(),
                ) to FsrsStateEntity(
                    cardId = "e2e-4",
                    dueAt = now.minus(Duration.ofHours(1)).toString(),
                    reps = 4,
                    state = 2,
                    lastReviewAt = now.minus(Duration.ofDays(3)).toString(),
                    updatedAt = now.toString(),
                    masteryStage = "prompted",
                    stageStreak = 1,
                ),
            )
            seedCards.forEach { (card, state) ->
                dao.upsertCard(card)
                dao.upsertFsrsState(state)
            }
        }

        // Verify seed persisted and token is set before launching UI
        runBlocking {
            val savedLen = tokenStore.getToken().length
            val seedCount = dao.getActiveCardsWithFsrs().size
            println("E2E_SEED cards=$seedCount tokenLen=$savedLen")
            assertTrue("Expected token to be saved", savedLen > 0)
            assertEquals(4, seedCount)
        }

        val viewModel = NuanceViewModel(repository, initialTab = 1)
        val outDir = File("build/outputs/roborazzi/e2e").apply { mkdirs() }
        val scrollToBottomTrigger = mutableIntStateOf(0)

        composeRule.setContent {
            val selectedTab by viewModel.selectedTab.collectAsState()
            val reviewState by viewModel.reviewState.collectAsState()
            val vaultState by viewModel.vaultState.collectAsState()
            val audioState by viewModel.audioState.collectAsState()
            val preferredAccent by viewModel.preferredAccent.collectAsState()
            val reviewListState = rememberLazyListState()
            val vaultListState = rememberLazyListState()
            val trigger by scrollToBottomTrigger
            LaunchedEffect(trigger) {
                if (trigger > 0) {
                    val last = reviewListState.layoutInfo.totalItemsCount - 1
                    if (last >= 0) {
                        reviewListState.scrollToItem(last)
                    }
                }
            }
            LaunchedEffect(Unit) {
                viewModel.selectTab(1)
            }
            NuanceTheme(darkTheme = false) {
                NuanceTabScaffold(
                    selectedTab = selectedTab,
                    dueCount = reviewState.dueCount,
                    onSelectTab = viewModel::selectTab,
                ) {
                    when (selectedTab) {
                        2 -> VaultScreen(
                            state = vaultState,
                            audioState = audioState,
                            preferredAccent = preferredAccent,
                            onSearchChange = viewModel::updateVaultQuery,
                            onSelectTag = viewModel::selectVaultTag,
                            onOpenCard = viewModel::openVaultCard,
                            onPlayAudio = { text, accent, cardId -> viewModel.playAudio(text, accent, cardId) },
                            onPracticeApply = viewModel::practiceCardInApply,
                            onDeleteCard = viewModel::deleteCard,
                            listState = vaultListState,
                        )

                        else -> ReviewScreen(
                            state = reviewState,
                            audioState = audioState,
                            preferredAccent = preferredAccent,
                            onModeChange = viewModel::setReviewMode,
                            onStartLearnSession = viewModel::startLearnSession,
                            onSelectListenOption = viewModel::selectListenOption,
                            onLearnTypedAnswerChange = viewModel::updateLearnTypedAnswer,
                            onRequestLearnHint = viewModel::requestLearnHint,
                            onSubmitLearnTypedAnswer = viewModel::submitLearnTypedAnswer,
                            onGiveUpLearnTypedAnswer = viewModel::giveUpLearnTypedAnswer,
                            onLearnApplySentenceChange = viewModel::updateLearnApplySentence,
                            onEvaluateLearnApply = viewModel::evaluateLearnApply,
                            onMuteAudioForSession = viewModel::muteAudioForLearnSession,
                            onUnmuteAudioForSession = viewModel::unmuteAudioForLearnSession,
                            onToggleLearnOverride = viewModel::toggleLearnOverrideExpanded,
                            onOverrideLearnRating = viewModel::overrideLearnRating,
                            onAdvanceLearnCard = viewModel::advanceLearnCard,
                            onPlayLearnAudio = viewModel::playLearnAudio,
                            onRevealAnswer = viewModel::revealAnswer,
                            onApplySentenceChange = viewModel::updateApplySentence,
                            onEvaluateApply = viewModel::evaluateApply,
                            onSubmitRating = viewModel::submitReview,
                            onPlayAudio = { text, accent, cardId -> viewModel.playAudio(text, accent, cardId) },
                            onGoToLookup = { viewModel.selectTab(0) },
                            listState = reviewListState,
                        )
                    }
                }
            }
        }

        // Wait for real live POST /v1/learn/session response
        waitForCondition(timeoutMillis = 45_000, label = "learn session load") {
            val learn = viewModel.reviewState.value.learn
            learn.phase == LearnPhase.ACTIVE || learn.phase == LearnPhase.OFFLINE_FALLBACK
        }
        val afterLoad = viewModel.reviewState.value.learn
        println("E2E_AFTER_LOAD phase=${afterLoad.phase} queue=${afterLoad.queue.size} err=${afterLoad.errorMessage}")
        assertEquals(
            "Expected live Learn session ACTIVE, got ${afterLoad.phase}: ${afterLoad.errorMessage}",
            LearnPhase.ACTIVE,
            afterLoad.phase,
        )
        assertEquals(4, afterLoad.queue.size)

        // Screenshot 1: Real Claude-generated listen_choice card + verify R2 audioUrl
        val card1 = afterLoad.currentEntry!!
        assertEquals("e2e-1", card1.card.card.id)
        assertEquals(LearnExerciseType.LISTEN_CHOICE, card1.effectiveType)
        assertNotNull("Expected pre-warmed R2 audioUrl", card1.item.audioUrl)
        assertEquals(4, card1.item.options?.size)
        println("E2E_CARD1 sentence='${card1.item.sentenceEn}' audioUrl=${card1.item.audioUrl}")
        // Briefly wait for initial auto-play download to finish so the speaker icon renders cleanly
        runCatching {
            waitForCondition(timeoutMillis = 4_000, label = "card1 initial audio idle") {
                viewModel.audioState.value.loadingKey == null
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_01_live_listen_choice.png")

        // Verify audio download really succeeds from live R2
        val audioBytes = runBlocking {
            apiClient.downloadAudio(
                baseUrl = "https://nuance-api.thanhdong200425.workers.dev",
                token = token!!,
                audioUrl = card1.item.audioUrl!!,
            )
        }
        assertTrue("Expected non-empty MP3 bytes from live R2", audioBytes.size > 1000)
        println("E2E_AUDIO_OK bytes=${audioBytes.size}")

        // Card 1: select correct option -> verify manual FSRS override is hidden -> Screenshot 2
        val correctOpt = card1.item.options!!.first { it.id == card1.item.correctOptionId }
        composeRule.onNodeWithText(correctOpt.labelVi).performScrollTo().performClick()
        waitForCondition(timeoutMillis = 10_000, label = "card1 outcome") {
            viewModel.reviewState.value.learn.outcome != null
        }
        settleAndScrollBottom(scrollToBottomTrigger)
        assertTrue(
            "Manual FSRS override button should be hidden",
            composeRule.onAllNodesWithText("Sửa mức").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "Manual FSRS rating row should be hidden",
            composeRule.onAllNodesWithText("CHỌN NHỊP ÔN FSRS").fetchSemanticsNodes().isEmpty(),
        )
        composeRule.onNodeWithText("Tự chấm:").assertExists()
        assertEquals(1, viewModel.selectedTab.value)
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_02_live_answered_override.png")

        // Advance to Card 2
        composeRule.onNodeWithText("Tiếp tục").performClick()
        settleFrames()
        assertEquals(1, viewModel.selectedTab.value)

        // Card 2: come in handy (passive, streak 1) -> tap "Đang không bật loa" -> Screenshot 3
        val card2 = viewModel.reviewState.value.learn.currentEntry!!
        assertEquals("e2e-2", card2.card.card.id)
        assertEquals(LearnExerciseType.LISTEN_CHOICE, card2.effectiveType)
        composeRule.onNodeWithText("Đang không bật loa").performScrollTo().performClick()
        settleFrames()
        val card2Muted = viewModel.reviewState.value.learn.currentEntry!!
        assertEquals(LearnExerciseType.GUIDED_CLOZE, card2Muted.effectiveType)
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_03_live_mute_guided_cloze.png")

        // Type exact expectedAnswer -> verify promotion Thụ động -> Gợi nhớ -> Screenshot 4
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput(card2Muted.item.expectedAnswer)
        composeRule.onNodeWithText("Kiểm tra").performScrollTo().performClick()
        waitForCondition(timeoutMillis = 10_000, label = "card2 outcome") {
            viewModel.reviewState.value.learn.outcome != null
        }
        settleAndScrollBottom(scrollToBottomTrigger)
        val card2Outcome = viewModel.reviewState.value.learn.outcome!!
        assertTrue("Expected card2 to promote to PROMPTED", card2Outcome.transition?.promoted == true)
        assertEquals(MasteryStage.PROMPTED, card2Outcome.transition?.newStage)
        composeRule.onNodeWithText("Thăng bậc lên Gợi nhớ!").assertExists()
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_04_live_promoted_prompted.png")

        // Advance to Card 3
        composeRule.onNodeWithText("Tiếp tục").performClick()
        settleFrames()
        assertEquals(1, viewModel.selectedTab.value)

        // Card 3: push back (prompted, streak 0) -> tap "Bỏ qua" -> demote + re-queue -> Screenshot 5
        val card3 = viewModel.reviewState.value.learn.currentEntry!!
        assertEquals("e2e-3", card3.card.card.id)
        assertEquals(LearnExerciseType.TYPING_CLOZE, card3.effectiveType)
        composeRule.onNodeWithText("Bỏ qua").performScrollTo().performClick()
        waitForCondition(timeoutMillis = 10_000, label = "card3 outcome") {
            viewModel.reviewState.value.learn.outcome != null
        }
        settleAndScrollBottom(scrollToBottomTrigger)
        val card3Outcome = viewModel.reviewState.value.learn.outcome!!
        assertTrue("Expected card3 to demote to PASSIVE", card3Outcome.transition?.demoted == true)
        assertEquals(MasteryStage.PASSIVE, card3Outcome.transition?.newStage)
        assertEquals(5, viewModel.reviewState.value.learn.queue.size)
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_05_live_typing_wrong_requeue.png")

        // Advance to Card 4
        composeRule.onNodeWithText("Tiếp tục").performClick()
        settleFrames()
        assertEquals(1, viewModel.selectedTab.value)

        // Card 4: double-booked (prompted, streak 1) -> contextual_apply -> live /v1/apply/evaluate -> Screenshot 6
        val card4 = viewModel.reviewState.value.learn.currentEntry!!
        assertEquals("e2e-4", card4.card.card.id)
        assertEquals(LearnExerciseType.CONTEXTUAL_APPLY, card4.effectiveType)
        println("E2E_CARD4 prompt='${card4.item.contextPromptVi}'")
        composeRule.onNode(hasSetTextAction())
            .performScrollTo()
            .performTextInput("I'm really sorry, I'm double-booked for that slot — would you mind if we moved it to tomorrow morning?")
        composeRule.onNodeWithText("Chấm câu với AI").performScrollTo().performClick()
        waitForCondition(timeoutMillis = 45_000, label = "card4 live apply evaluation") {
            val l = viewModel.reviewState.value.learn
            l.outcome != null || l.applyError != null
        }
        settleAndScrollBottom(scrollToBottomTrigger)
        val card4Outcome = viewModel.reviewState.value.learn.outcome
        assertNotNull(
            "Expected live Apply feedback, error=${viewModel.reviewState.value.learn.applyError}",
            card4Outcome?.applyFeedback,
        )
        println(
            "E2E_APPLY score=${card4Outcome!!.applyFeedback!!.score} " +
                "rating=${card4Outcome.rating} " +
                "newStage=${card4Outcome.transition?.newStage}",
        )
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_06_live_contextual_apply_promoted.png")

        // Advance to re-queued retry Card 5 (push back -> GUIDED_CLOZE) -> Screenshot 7
        composeRule.onNodeWithText("Tiếp tục").performClick()
        settleFrames()
        assertEquals(1, viewModel.selectedTab.value)
        val retryCard = viewModel.reviewState.value.learn.currentEntry!!
        assertTrue("Expected retry flag on re-queued card", retryCard.isRetry)
        assertEquals("e2e-3", retryCard.card.card.id)
        assertEquals("passive", retryCard.card.fsrsState?.masteryStage)
        assertEquals(0, retryCard.card.fsrsState?.stageStreak)
        assertEquals(LearnExerciseType.GUIDED_CLOZE, retryCard.effectiveType)
        composeRule.onNodeWithText("Làm lại").assertExists()
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_07_live_retry_card.png")

        // Solve the retry card -> advance to Summary -> Screenshot 8
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput(retryCard.item.expectedAnswer)
        composeRule.onNodeWithText("Kiểm tra").performScrollTo().performClick()
        waitForCondition(timeoutMillis = 10_000, label = "retry card outcome") {
            viewModel.reviewState.value.learn.outcome != null
        }
        settleAndScrollBottom(scrollToBottomTrigger)
        assertTrue(viewModel.reviewState.value.learn.outcome!!.isRetry)
        assertTrue(viewModel.reviewState.value.learn.outcome!!.isCorrect)
        composeRule.onNodeWithText("Tiếp tục").performClick()
        settleFrames()
        assertEquals(1, viewModel.selectedTab.value)
        assertEquals(LearnPhase.SUMMARY, viewModel.reviewState.value.learn.phase)
        composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_08_live_summary.png")

        // Verify persisted Room 3 states directly
        val persistedMap = runBlocking {
            listOf("e2e-1", "e2e-2", "e2e-3", "e2e-4").associateWith { dao.getFsrsState(it)!! }
        }
        assertEquals("passive", persistedMap["e2e-1"]!!.masteryStage)
        assertEquals(1, persistedMap["e2e-1"]!!.stageStreak)
        assertEquals("prompted", persistedMap["e2e-2"]!!.masteryStage)
        assertEquals(0, persistedMap["e2e-2"]!!.stageStreak)
        assertEquals("passive", persistedMap["e2e-3"]!!.masteryStage)
        assertEquals(0, persistedMap["e2e-3"]!!.stageStreak)
        println(
            "E2E_PERSISTED e2e-1=${persistedMap["e2e-1"]!!.masteryStage}:${persistedMap["e2e-1"]!!.stageStreak} " +
                "e2e-2=${persistedMap["e2e-2"]!!.masteryStage}:${persistedMap["e2e-2"]!!.stageStreak} " +
                "e2e-3=${persistedMap["e2e-3"]!!.masteryStage}:${persistedMap["e2e-3"]!!.stageStreak} " +
                "e2e-4=${persistedMap["e2e-4"]!!.masteryStage}:${persistedMap["e2e-4"]!!.stageStreak}",
        )

        // Switch to Vault tab and open the promoted card sheet -> Screenshot 9
        val promotedTermToOpen = if (persistedMap["e2e-4"]!!.masteryStage == "active") {
            "double-booked"
        } else {
            "come in handy"
        }
        viewModel.selectTab(2)
        waitForCondition(timeoutMillis = 5_000, label = "vault tab visible") {
            viewModel.selectedTab.value == 2 &&
                composeRule.onAllNodesWithText(promotedTermToOpen).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(promotedTermToOpen).performScrollTo().performClick()
        settleFrames()
        // Capture ModalBottomSheet window if exposed as dialog, else root
        val dialogNodes = composeRule.onAllNodes(isDialog()).fetchSemanticsNodes()
        if (dialogNodes.isNotEmpty()) {
            composeRule.onNode(isDialog()).captureRoboImage("${outDir.path}/e2e_09_live_vault_persisted.png")
        } else {
            composeRule.onRoot().captureRoboImage("${outDir.path}/e2e_09_live_vault_persisted.png")
        }

        // Confirm reviewMode stays intact
        assertEquals(ReviewTabMode.LEARN, viewModel.reviewState.value.mode)
        db.close()
    }

    private fun settleFrames(advanceMillis: Long = 500L) {
        composeRule.mainClock.advanceTimeBy(advanceMillis)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
    }

    private fun settleAndScrollBottom(trigger: MutableIntState) {
        // Wait for expand animations and ReviewScreen's auto-scroll LaunchedEffect to run
        settleFrames(800L)
        composeRule.runOnIdle {
            trigger.intValue += 1
        }
        settleFrames(200L)
    }

    private fun waitForCondition(
        timeoutMillis: Long,
        label: String,
        condition: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            if (condition()) return
            Thread.sleep(50)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        if (condition()) return
        throw AssertionError("Timed out after ${timeoutMillis}ms waiting for: $label")
    }
}
