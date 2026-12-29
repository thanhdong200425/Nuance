package com.nuance.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LearnExerciseItem
import com.nuance.app.data.model.LearnExerciseOption
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupMode
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.data.model.SituationSentence
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.ui.LearnPhase
import com.nuance.app.ui.LearnQueueEntry
import com.nuance.app.ui.LearnSessionUiState
import com.nuance.app.ui.LookupUiState
import com.nuance.app.ui.PromotedWordSummary
import com.nuance.app.ui.ReviewTabMode
import com.nuance.app.ui.ReviewUiState
import com.nuance.app.ui.SettingsUiState
import com.nuance.app.ui.VaultUiState
import com.nuance.app.ui.components.NuanceTabScaffold
import com.nuance.app.ui.screens.LookupScreen
import com.nuance.app.ui.screens.ReviewScreen
import com.nuance.app.ui.screens.SettingsScreen
import com.nuance.app.ui.screens.VaultScreen
import com.nuance.app.ui.theme.NuanceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi", application = android.app.Application::class)
class NuanceScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = Instant.now()

    private val conceptResponse = LookupResponse(
        id = "0faa655f-bb71-4980-95be-da6959296d4d",
        query = "sự tiện lợi trong tiếng anh là gì",
        mode = LookupMode.VI_CONCEPT,
        candidates = listOf(
            LookupCandidate(
                term = "convenience",
                ipa = "/kənˈviːniəns/",
                partOfSpeech = "noun",
                register = "Tự nhiên / Trung tính",
                nuanceVi = "Từ phổ biến nhất chỉ sự tiện lợi nói chung — dễ tiếp cận, tiết kiệm công sức hoặc thời gian.",
                exampleEn = "The main advantage of online banking is convenience.",
                exampleVi = "Ưu điểm lớn nhất của ngân hàng trực tuyến là sự tiện lợi.",
                clozePrompt = "The main advantage of online banking is ______.",
                cueVi = "Từ tổng quát chỉ sự tiện lợi của dịch vụ hay địa điểm",
                suggestedTags = listOf("Everyday", "Concept"),
            ),
            LookupCandidate(
                term = "hassle-free",
                ipa = "/ˈhæsl friː/",
                partOfSpeech = "adj",
                register = "Thân mật / Gọn nhẹ",
                nuanceVi = "Nhấn mạnh không có phiền phức hay thủ tục rườm rà. Rất hợp khi khen trải nghiệm ứng dụng hoặc dịch vụ.",
                exampleEn = "The app makes booking a flight completely hassle-free.",
                exampleVi = "Ứng dụng giúp việc đặt vé máy bay hoàn toàn gọn nhẹ, không rắc rối.",
                clozePrompt = "The app makes booking a flight completely ______.",
                cueVi = "Khen trải nghiệm dịch vụ không rườm rà",
                suggestedTags = listOf("Service", "Casual"),
            ),
            LookupCandidate(
                term = "handy",
                ipa = "/ˈhændi/",
                partOfSpeech = "adj",
                register = "Thân mật / Đồ vật",
                nuanceVi = "Tiện dụng, nhỏ gọn, hữu ích đúng lúc cần — thường gắn với công cụ hay mẹo vặt.",
                exampleEn = "This little gadget is really handy when you travel.",
                exampleVi = "Món đồ nhỏ này rất tiện dụng khi đi du lịch.",
                clozePrompt = "This little gadget is really ______ when you travel.",
                cueVi = "Mô tả vật dụng tiện lợi mang theo",
                suggestedTags = listOf("Casual", "Everyday"),
            ),
        ),
        comparisonNoteVi = "'Convenience' tổng quát nhất. 'Hassle-free' nhấn mạnh không phiền phức cho dịch vụ. 'Handy' hợp với đồ vật nhỏ gọn hữu ích đúng lúc.",
        createdAt = "2026-12-26T03:09:19.027Z",
    )

    private val situationResponse = LookupResponse(
        id = "sit-001",
        query = "từ chối lịch sự cuộc họp vì trùng lịch",
        mode = LookupMode.VI_SITUATION,
        situationSentences = listOf(
            SituationSentence(
                tone = "work",
                sentenceEn = "I'm afraid I'm double-booked at that slot — could we push it to tomorrow morning?",
                sentenceVi = "E là khung giờ đó tôi bị trùng lịch rồi — mình dời sang sáng mai được không?",
                highlightedPhrases = listOf("double-booked", "push it to tomorrow"),
            ),
            SituationSentence(
                tone = "casual",
                sentenceEn = "Ah, I've got a clash at 3 PM. Mind if we catch up later this week?",
                sentenceVi = "À 3 giờ tôi kẹt lịch mất rồi. Cuối tuần mình trao đổi được không?",
                highlightedPhrases = listOf("got a clash", "catch up"),
            ),
            SituationSentence(
                tone = "concise",
                sentenceEn = "Sorry, I can't make it then — let's circle back Thursday.",
                sentenceVi = "Xin lỗi lúc đó tôi không tham gia được — thứ Năm mình bàn tiếp nhé.",
                highlightedPhrases = listOf("can't make it", "circle back"),
            ),
        ),
        candidates = listOf(
            LookupCandidate(
                term = "double-booked",
                ipa = "/ˌdʌb.əlˈbʊkt/",
                partOfSpeech = "adj",
                register = "Công việc / Tự nhiên",
                nuanceVi = "Bị xếp hai lịch hẹn trùng nhau cùng một khung giờ.",
                exampleEn = "Sorry, I'm double-booked between 2 and 3 PM.",
                exampleVi = "Xin lỗi, từ 2 đến 3 giờ tôi bị trùng lịch rồi.",
                clozePrompt = "Sorry, I'm ______ between 2 and 3 PM.",
                cueVi = "Báo bị xếp 2 cuộc họp trùng khung giờ",
                suggestedTags = listOf("Work", "Meeting"),
            ),
        ),
        comparisonNoteVi = "Dùng 'double-booked' hoặc 'got a clash' tự nhiên và lịch sự hơn nhiều so với 'I have another meeting'.",
        createdAt = "2026-12-26T03:15:00.000Z",
    )

    private val sampleCards = listOf(
        CardWithFsrs(
            card = CardEntity(
                id = "c1",
                term = "hassle-free",
                ipa = "/ˈhæsl friː/",
                partOfSpeech = "adj",
                register = "Thân mật / Gọn nhẹ",
                nuanceVi = "Nhấn mạnh việc không có phiền phức hay thủ tục rườm rà trong trải nghiệm dịch vụ.",
                exampleEn = "The app makes booking a flight completely hassle-free.",
                exampleVi = "Ứng dụng giúp việc đặt vé máy bay hoàn toàn gọn nhẹ.",
                clozePrompt = "The app makes booking a flight completely ______.",
                cueVi = "Khen một ứng dụng đặt vé rất gọn nhẹ, không rườm rà",
                tagsJson = """["Service","Casual"]""",
                createdAt = now.minus(Duration.ofDays(3)).toString(),
                updatedAt = now.toString(),
            ),
            fsrsState = FsrsStateEntity(
                cardId = "c1",
                dueAt = now.minus(Duration.ofHours(2)).toString(),
                stability = 3.2,
                difficulty = 4.5,
                elapsedDays = 3,
                scheduledDays = 3,
                reps = 2,
                lapses = 0,
                state = 2,
                lastReviewAt = now.minus(Duration.ofDays(3)).toString(),
                updatedAt = now.toString(),
            ),
        ),
        CardWithFsrs(
            card = CardEntity(
                id = "c2",
                term = "double-booked",
                ipa = "/ˌdʌb.əlˈbʊkt/",
                partOfSpeech = "adj",
                register = "Công việc / Tự nhiên",
                nuanceVi = "Bị xếp hai lịch hẹn trùng nhau trong cùng một khung giờ.",
                exampleEn = "I'm afraid I'm double-booked at 3 PM.",
                exampleVi = "E là lúc 3 giờ tôi bị trùng lịch rồi.",
                clozePrompt = "I'm afraid I'm ______ at 3 PM.",
                cueVi = "Từ chối khéo cuộc họp vì trùng khung giờ",
                tagsJson = """["Work","Idiom"]""",
                createdAt = now.minus(Duration.ofDays(2)).toString(),
                updatedAt = now.toString(),
            ),
            fsrsState = FsrsStateEntity(
                cardId = "c2",
                dueAt = now.minus(Duration.ofMinutes(30)).toString(),
                stability = 1.4,
                difficulty = 5.1,
                elapsedDays = 1,
                scheduledDays = 1,
                reps = 1,
                lapses = 0,
                state = 2,
                lastReviewAt = now.minus(Duration.ofDays(1)).toString(),
                updatedAt = now.toString(),
            ),
        ),
        CardWithFsrs(
            card = CardEntity(
                id = "c3",
                term = "ease of use",
                ipa = "/iːz əv juːs/",
                partOfSpeech = "noun",
                register = "Trung tính / Kỹ thuật",
                nuanceVi = "Đánh giá mức độ dễ sử dụng của một sản phẩm, phần mềm hay thiết bị.",
                exampleEn = "The biggest selling point of this software is its ease of use.",
                exampleVi = "Điểm mạnh nhất của phần mềm này là rất dễ dùng.",
                clozePrompt = "The biggest selling point of this software is its ______.",
                cueVi = "Nói về độ thân thiện, dễ thao tác của sản phẩm công nghệ",
                tagsJson = """["Tech","Work"]""",
                createdAt = now.minus(Duration.ofDays(5)).toString(),
                updatedAt = now.toString(),
            ),
            fsrsState = FsrsStateEntity(
                cardId = "c3",
                dueAt = now.plus(Duration.ofDays(4)).toString(),
                stability = 6.8,
                difficulty = 3.9,
                elapsedDays = 5,
                scheduledDays = 9,
                reps = 3,
                lapses = 0,
                state = 2,
                lastReviewAt = now.minus(Duration.ofDays(5)).toString(),
                updatedAt = now.toString(),
            ),
        ),
        CardWithFsrs(
            card = CardEntity(
                id = "c4",
                term = "low-hanging fruit",
                ipa = "/ˌloʊ ˈhæŋ.ɪŋ fruːt/",
                partOfSpeech = "idiom",
                register = "Công việc / Sắc sảo",
                nuanceVi = "Những việc hoặc mục tiêu dễ đạt nhất, làm trước để có kết quả nhanh.",
                exampleEn = "Let's tackle the low-hanging fruit before the big redesign.",
                exampleVi = "Hãy xử lý những đầu việc dễ trước khi đại tu toàn bộ.",
                clozePrompt = "Let's tackle the ______ before the big redesign.",
                cueVi = "Thành ngữ chỉ việc dễ làm nhất nên ưu tiên trước",
                tagsJson = """["Work","Idiom","Tech"]""",
                createdAt = now.minus(Duration.ofDays(1)).toString(),
                updatedAt = now.toString(),
            ),
            fsrsState = FsrsStateEntity(
                cardId = "c4",
                dueAt = now.minus(Duration.ofMinutes(5)).toString(),
                stability = 0.0,
                difficulty = 0.0,
                elapsedDays = 0,
                scheduledDays = 0,
                reps = 0,
                lapses = 0,
                state = 0,
                lastReviewAt = null,
                updatedAt = now.toString(),
            ),
        ),
    )

    @Test
    fun capture01LookupConceptLight() = capture(
        file = "01_lookup_concept_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 0, dueCount = 3) {
            LookupScreen(
                state = LookupUiState(
                    query = conceptResponse.query,
                    result = conceptResponse,
                    savedTerms = setOf("hassle-free"),
                    preferredAccent = Accent.US,
                ),
                audioState = AudioPlaybackState(),
                onQueryChange = {},
                onSubmitQuery = {},
                onClear = {},
                onToggleAccent = {},
                onOpenHistory = {},
                onSaveCandidate = { _, _ -> },
                onPlayAudio = { _, _ -> },
            )
        }
    }

    @Test
    fun capture02LookupSituationLight() = capture(
        file = "02_lookup_situation_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 0, dueCount = 3) {
            LookupScreen(
                state = LookupUiState(
                    query = situationResponse.query,
                    result = situationResponse,
                    savedTerms = emptySet(),
                    preferredAccent = Accent.US,
                ),
                audioState = AudioPlaybackState(),
                onQueryChange = {},
                onSubmitQuery = {},
                onClear = {},
                onToggleAccent = {},
                onOpenHistory = {},
                onSaveCandidate = { _, _ -> },
                onPlayAudio = { _, _ -> },
            )
        }
    }

    @Test
    fun capture03ReviewClozeLight() = capture(
        file = "03_review_cloze_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 1, dueCount = 3) {
            PreviewReviewScreen(
                state = ReviewUiState(
                    mode = ReviewTabMode.FLASHCARD,
                    currentCard = sampleCards.first(),
                    dueCount = 3,
                    reviewedToday = 4,
                    dailyCap = 15,
                    isAnswerRevealed = true,
                    intervalPreviews = mapOf(
                        1 to "10 phút",
                        2 to "2 ngày",
                        3 to "6 ngày",
                        4 to "14 ngày",
                    ),
                ),
            )
        }
    }

    @Test
    fun capture04ReviewApplyLight() = capture(
        file = "04_review_apply_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 1, dueCount = 3) {
            PreviewReviewScreen(
                state = ReviewUiState(
                    mode = ReviewTabMode.APPLY,
                    currentCard = sampleCards.first(),
                    dueCount = 3,
                    reviewedToday = 4,
                    dailyCap = 15,
                    applySentence = "Booking flights on this app is very hassle-free and no annoying steps.",
                    applyFeedback = ApplyEvaluateResponse(
                        score = 8.5,
                        verdict = "Hiểu đúng ý, câu hơi dài",
                        diffBefore = "very hassle-free and no annoying steps",
                        diffAfter = "totally hassle-free",
                        explanationVi = "‘Hassle-free’ đã mang nghĩa ‘không có bước rườm rà’, nên thêm ‘and no annoying steps’ hơi bị lặp ý. Dùng ‘totally hassle-free’ ngắn gọn và tự nhiên hơn.",
                        polishedEn = "Booking flights on this app is totally hassle-free.",
                        recommendedRating = 3,
                    ),
                    intervalPreviews = mapOf(
                        1 to "10 phút",
                        2 to "2 ngày",
                        3 to "6 ngày",
                        4 to "14 ngày",
                    ),
                ),
            )
        }
    }

    @Test
    fun capture11ReviewLearnListenLight() = capture(
        file = "11_review_learn_listen_light.png",
        darkTheme = false,
    ) {
        val sampleItem = LearnExerciseItem(
            cardId = "c1",
            exerciseType = LearnExerciseType.LISTEN_CHOICE,
            sentenceEn = "Switching to automatic billing made our monthly close hassle-free.",
            blankedSentenceEn = "Switching to automatic billing made our monthly close ______.",
            sentenceVi = "Chuyển sang thanh toán tự động giúp chốt sổ hàng tháng gọn nhẹ hẳn.",
            expectedAnswer = "hassle-free",
            acceptedAnswers = listOf("hassle-free"),
            contextPromptVi = "Khen quy trình chốt sổ không còn thủ tục rườm rà",
            grammarHintVi = "Tính từ ghép có dấu gạch nối",
            explanationVi = "Dùng khi nhấn mạnh không phát sinh phiền phức hay thao tác rườm rà.",
            options = listOf(
                LearnExerciseOption("a", "Gọn nhẹ, không rườm rà", "Đúng sắc thái dịch vụ/quy trình"),
                LearnExerciseOption("b", "Miễn phí hoàn toàn", "Nhầm sang 'free of charge'"),
                LearnExerciseOption("c", "Tốn nhiều công sức", "Ngược nghĩa"),
                LearnExerciseOption("d", "Trang trọng kiểu hợp đồng", "Lệch register"),
            ),
            correctOptionId = "a",
            audioText = "Switching to automatic billing made our monthly close hassle-free.",
        )
        PreviewPhoneShell(selectedTab = 1, dueCount = 5) {
            PreviewReviewScreen(
                state = ReviewUiState(
                    mode = ReviewTabMode.LEARN,
                    dueCount = 5,
                    reviewedToday = 2,
                    dailyCap = 15,
                    learn = LearnSessionUiState(
                        phase = LearnPhase.ACTIVE,
                        accent = Accent.US,
                        queue = listOf(
                            LearnQueueEntry(
                                card = sampleCards.first(),
                                item = sampleItem,
                                effectiveType = LearnExerciseType.LISTEN_CHOICE,
                            ),
                        ),
                        currentIndex = 0,
                        totalInitialCards = 5,
                    ),
                ),
            )
        }
    }

    @Test
    fun capture12ReviewLearnTypingGrammarRetryLight() = capture(
        file = "12_review_learn_typing_grammar_retry_light.png",
        darkTheme = false,
    ) {
        val sampleItem = LearnExerciseItem(
            cardId = "c2",
            exerciseType = LearnExerciseType.TYPING_CLOZE,
            sentenceEn = "We pushed back the product launch until next Tuesday.",
            blankedSentenceEn = "We ______ the product launch until next Tuesday.",
            sentenceVi = "Chúng tôi đã dời lịch ra mắt sản phẩm sang thứ Ba tới.",
            expectedAnswer = "pushed back",
            acceptedAnswers = listOf("pushed back"),
            contextPromptVi = "Thông báo với nhóm về việc đã dời lịch ra mắt sang tuần sau",
            grammarHintVi = "Chia quá khứ đơn vì sự việc đã quyết định",
            explanationVi = "‘Push back’ rất tự nhiên trong email/cuộc họp nội bộ.",
        )
        PreviewPhoneShell(selectedTab = 1, dueCount = 5) {
            PreviewReviewScreen(
                state = ReviewUiState(
                    mode = ReviewTabMode.LEARN,
                    dueCount = 5,
                    reviewedToday = 3,
                    dailyCap = 15,
                    learn = LearnSessionUiState(
                        phase = LearnPhase.ACTIVE,
                        accent = Accent.US,
                        queue = listOf(
                            LearnQueueEntry(
                                card = sampleCards[1].copy(
                                    fsrsState = sampleCards[1].fsrsState?.copy(
                                        masteryStage = "prompted",
                                        stageStreak = 0,
                                    ),
                                ),
                                item = sampleItem,
                                effectiveType = LearnExerciseType.TYPING_CLOZE,
                            ),
                        ),
                        currentIndex = 0,
                        totalInitialCards = 5,
                        typedAnswer = "push back",
                        grammarRetryUsed = true,
                        grammarRetryPrompt = "Bạn gõ đúng từ gốc rồi! Nhưng cần chia đúng ngữ pháp: Chia quá khứ đơn vì sự việc đã quyết định",
                    ),
                ),
            )
        }
    }

    @Test
    fun capture13ReviewLearnSummaryLight() = capture(
        file = "13_review_learn_summary_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 1, dueCount = 4) {
            PreviewReviewScreen(
                state = ReviewUiState(
                    mode = ReviewTabMode.LEARN,
                    dueCount = 4,
                    reviewedToday = 5,
                    dailyCap = 15,
                    learn = LearnSessionUiState(
                        phase = LearnPhase.SUMMARY,
                        totalInitialCards = 5,
                        firstTryCorrectCount = 4,
                        promotedWords = listOf(
                            PromotedWordSummary("c1", "hassle-free", MasteryStage.PROMPTED),
                            PromotedWordSummary("c2", "double-booked", MasteryStage.ACTIVE),
                        ),
                        hasMoreDueAfterBatch = true,
                    ),
                ),
            )
        }
    }

    @Test
    fun capture14ReviewWritingTrackDark() = capture(
        file = "14_review_writing_track_dark.png",
        darkTheme = true,
    ) {
        val frameCard = CardWithFsrs(
            card = CardEntity(
                id = "f1",
                term = "S1, S2, and S3 account for X% of total ...",
                cardType = "frame",
                ipa = "",
                partOfSpeech = "Writing",
                register = "Học thuật / Writing",
                registerLevel = 5,
                nuanceVi = "Dùng khi liệt kê nhiều hạng mục có tỷ lệ bằng nhau trong biểu đồ Task 1.",
                exampleEn = "Trains, buses, and trams account for 22% of total commuter trips.",
                exampleVi = "Tàu hỏa, xe buýt và xe điện chiếm 22% tổng số chuyến đi làm.",
                clozePrompt = "Trains, buses, and trams ______ 22% of total commuter trips.",
                cueVi = "Nêu ba nhóm có cùng tỷ lệ trong Task 1",
                tagsJson = """["Writing","Task1"]""",
                createdAt = now.minus(Duration.ofDays(1)).toString(),
                updatedAt = now.toString(),
            ),
            fsrsState = FsrsStateEntity(
                cardId = "f1",
                dueAt = now.minus(Duration.ofHours(1)).toString(),
                stability = 1.2,
                difficulty = 6.4,
                reps = 1,
                state = 1,
                lastReviewAt = now.minus(Duration.ofHours(5)).toString(),
                updatedAt = now.toString(),
                masteryStage = "passive",
                stageStreak = 0,
            ),
        )
        val frameItem = LearnExerciseItem(
            cardId = "f1",
            exerciseType = LearnExerciseType.FRAME_CLOZE,
            sentenceEn = "Trains, buses, and trams account for 22% of total commuter trips.",
            blankedSentenceEn = "Trains, buses, and trams ______ 22% of total commuter trips.",
            sentenceVi = "Tàu hỏa, xe buýt và xe điện chiếm 22% tổng số chuyến đi làm.",
            expectedAnswer = "account for",
            acceptedAnswers = listOf("account for"),
            contextPromptVi = "Bạn đang mô tả biểu đồ về phương tiện đi làm của người dân thành phố trong bài Task 1. Ba phương tiện công cộng có tỷ lệ bằng nhau, cần nêu gọn và trung lập.",
            grammarHintVi = "Chủ ngữ số nhiều, chia hiện tại đơn",
            explanationVi = "'account for' là cụm động từ chuẩn xác và tự nhiên nhất để nêu tỷ trọng.",
        )
        PreviewPhoneShell(selectedTab = 1, dueCount = 5) {
            PreviewReviewScreen(
                state = ReviewUiState(
                    mode = ReviewTabMode.WRITING,
                    dueCount = 3,
                    vocabDueCount = 2,
                    writingDueCount = 3,
                    writingTotalCount = 5,
                    reviewedToday = 5,
                    dailyCap = 15,
                    learn = LearnSessionUiState(
                        phase = LearnPhase.ACTIVE,
                        accent = Accent.US,
                        queue = listOf(
                            LearnQueueEntry(
                                card = frameCard,
                                item = frameItem,
                                effectiveType = LearnExerciseType.FRAME_CLOZE,
                            ),
                        ),
                        currentIndex = 0,
                        totalInitialCards = 4,
                    ),
                ),
            )
        }
    }

    @Composable
    private fun PreviewReviewScreen(state: ReviewUiState) {
        ReviewScreen(
            state = state,
            audioState = AudioPlaybackState(),
            preferredAccent = Accent.US,
            onModeChange = {},
            onStartLearnSession = {},
            onSelectListenOption = {},
            onLearnTypedAnswerChange = {},
            onRequestLearnHint = {},
            onSubmitLearnTypedAnswer = {},
            onGiveUpLearnTypedAnswer = {},
            onLearnApplySentenceChange = {},
            onEvaluateLearnApply = {},
            onMuteAudioForSession = {},
            onToggleLearnOverride = {},
            onOverrideLearnRating = {},
            onAdvanceLearnCard = {},
            onPlayLearnAudio = { _, _ -> },
            onRevealAnswer = {},
            onApplySentenceChange = {},
            onEvaluateApply = {},
            onSubmitRating = {},
            onPlayAudio = { _, _, _ -> },
            onGoToLookup = {},
        )
    }

    @Test
    fun capture05VaultLight() = capture(
        file = "05_vault_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 2, dueCount = 3) {
            VaultScreen(
                state = VaultUiState(
                    searchQuery = "",
                    selectedTag = null,
                    availableTags = listOf("Casual", "Idiom", "Service", "Tech", "Work"),
                    cards = sampleCards,
                    totalCount = sampleCards.size,
                    dueCount = 3,
                ),
                audioState = AudioPlaybackState(),
                preferredAccent = Accent.US,
                onSearchChange = {},
                onSelectTag = {},
                onOpenCard = {},
                onPlayAudio = { _, _, _ -> },
                onPracticeApply = {},
                onDeleteCard = { _, _ -> },
            )
        }
    }

    @Test
    fun capture06SettingsLight() = capture(
        file = "06_settings_light.png",
        darkTheme = false,
    ) {
        PreviewPhoneShell(selectedTab = 3, dueCount = 3) {
            SettingsScreen(
                state = SettingsUiState(
                    settings = AppSettings(
                        apiBaseUrl = "https://nuance-api.thanhdong200425.workers.dev",
                        preferredAccent = Accent.US,
                        dailyCap = 15,
                        reminderEnabled = true,
                        reminderHour = 7,
                        reminderMinute = 0,
                        themeMode = ThemeMode.LIGHT,
                        lastSyncAt = "2026-12-26T03:09:19Z",
                    ),
                    hasToken = true,
                    healthResult = HealthResponse(
                        status = "ok",
                        service = "nuance-api",
                        aiProvider = "claude",
                        applyAiProvider = "claude",
                        ttsProvider = "elevenlabs",
                        timestamp = "2026-12-26T03:09:19Z",
                    ),
                ),
                onSaveApiUrl = {},
                onSaveToken = {},
                onCheckConnection = {},
                onSyncNow = {},
                onDailyCapChange = {},
                onReminderChange = { _, _, _ -> },
                onRequestNotificationPermission = {},
                onAccentChange = {},
                onThemeChange = {},
            )
        }
    }

    @Test
    fun capture07ProcessTextSheetLight() = capture(
        file = "07_process_text_sheet_light.png",
        darkTheme = false,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF2B2825).copy(alpha = 0.55f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Subtle simulated background article text card
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 24.dp, vertical = 64.dp),
            ) {
                Text(
                    text = "TechCrunch · Product Notes",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.65f),
                )
                Text(
                    text = "Our onboarding redesign focused on making first-time setup completely hassle-free for mobile teams.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, bottom = 10.dp)
                            .fillMaxWidth(0.11f)
                            .height(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(999.dp),
                            ),
                    )
                    ProcessTextSheetContent(
                        selectedText = "hassle-free",
                        isLoading = false,
                        result = conceptResponse.copy(
                            query = "hassle-free",
                            mode = LookupMode.EN_EXPLAIN,
                            candidates = listOf(conceptResponse.candidates[1]),
                            comparisonNoteVi = "Dùng khi khen quy trình gọn nhẹ, khác với 'convenient' (thuận tiện về vị trí/thời gian).",
                        ),
                        error = null,
                        savedTerms = emptySet(),
                        audioState = AudioPlaybackState(),
                        onSaveCandidate = {},
                        onPlayAudio = { _, _ -> },
                        onOpenApp = {},
                        onDismiss = {},
                    )
                }
            }
        }
    }

    @Test
    fun capture08LookupDark() = capture(
        file = "08_lookup_dark.png",
        darkTheme = true,
    ) {
        PreviewPhoneShell(selectedTab = 0, dueCount = 3) {
            LookupScreen(
                state = LookupUiState(
                    query = conceptResponse.query,
                    result = conceptResponse,
                    savedTerms = setOf("hassle-free"),
                    preferredAccent = Accent.UK,
                ),
                audioState = AudioPlaybackState(),
                onQueryChange = {},
                onSubmitQuery = {},
                onClear = {},
                onToggleAccent = {},
                onOpenHistory = {},
                onSaveCandidate = { _, _ -> },
                onPlayAudio = { _, _ -> },
            )
        }
    }

    @Test
    fun capture09SplashAndBrandLight() = capture(
        file = "09_splash_brand_light.png",
        darkTheme = false,
    ) {
        BrandShowcase(darkTheme = false)
    }

    @Test
    fun capture10SplashAndBrandDark() = capture(
        file = "10_splash_brand_dark.png",
        darkTheme = true,
    ) {
        BrandShowcase(darkTheme = true)
    }

    @Composable
    private fun BrandShowcase(darkTheme: Boolean) {
        val bgColor = if (darkTheme) Color(0xFF181715) else Color(0xFFFAF8F4)
        val surfaceColor = if (darkTheme) Color(0xFF22201D) else Color(0xFFFFFFFF)
        val outlineColor = if (darkTheme) Color(0xFF35312C) else Color(0xFFE5DDD0)
        val inkColor = if (darkTheme) Color(0xFFF5F2EB) else Color(0xFF1C1917)
        val mutedColor = if (darkTheme) Color(0xFFA8A095) else Color(0xFF6B645C)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (darkTheme) "Splash Screen · Dark (#181715)" else "Splash Screen · Light (#FAF8F4)",
                style = MaterialTheme.typography.labelLarge,
                color = mutedColor,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                DrawablePreview(
                    resId = R.drawable.ic_splash_icon,
                    darkTheme = darkTheme,
                    modifier = Modifier.height(220.dp),
                )
            }
            DrawablePreview(
                resId = R.drawable.ic_splash_branding,
                darkTheme = darkTheme,
                modifier = Modifier
                    .height(64.dp)
                    .padding(bottom = 16.dp),
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = surfaceColor,
                border = androidx.compose.foundation.BorderStroke(1.dp, outlineColor),
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandAssetTile(R.mipmap.ic_launcher, "Square", darkTheme, inkColor, mutedColor)
                    BrandAssetTile(R.mipmap.ic_launcher_round, "Round", darkTheme, inkColor, mutedColor)
                    BrandAssetTile(
                        resId = R.drawable.ic_launcher_monochrome,
                        label = "Mono",
                        darkTheme = darkTheme,
                        inkColor = inkColor,
                        mutedColor = mutedColor,
                        tint = if (darkTheme) android.graphics.Color.parseColor("#F5F2EB") else android.graphics.Color.parseColor("#1C1917"),
                    )
                    BrandAssetTile(
                        resId = R.drawable.ic_nuance_notif,
                        label = "24dp Notif",
                        darkTheme = darkTheme,
                        inkColor = inkColor,
                        mutedColor = mutedColor,
                        iconHeightDp = 28,
                        tint = if (darkTheme) android.graphics.Color.parseColor("#F5F2EB") else android.graphics.Color.parseColor("#1C1917"),
                    )
                }
            }
        }
    }

    @Composable
    private fun BrandAssetTile(
        resId: Int,
        label: String,
        darkTheme: Boolean,
        inkColor: Color,
        mutedColor: Color,
        iconHeightDp: Int = 56,
        tint: Int? = null,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.height(60.dp),
                contentAlignment = Alignment.Center,
            ) {
                DrawablePreview(
                    resId = resId,
                    darkTheme = darkTheme,
                    tint = tint,
                    modifier = Modifier.height(iconHeightDp.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }

    @Composable
    private fun DrawablePreview(
        resId: Int,
        darkTheme: Boolean,
        modifier: Modifier = Modifier,
        tint: Int? = null,
    ) {
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = modifier,
            factory = { ctx ->
                val cfg = android.content.res.Configuration(ctx.resources.configuration).apply {
                    uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                        if (darkTheme) {
                            android.content.res.Configuration.UI_MODE_NIGHT_YES
                        } else {
                            android.content.res.Configuration.UI_MODE_NIGHT_NO
                        }
                }
                val themedCtx = ctx.createConfigurationContext(cfg)
                android.widget.ImageView(themedCtx).apply {
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = true
                    val drawable = androidx.core.content.ContextCompat.getDrawable(themedCtx, resId)?.mutate()
                    if (tint != null && drawable != null) {
                        drawable.setTint(tint)
                    }
                    setImageDrawable(drawable)
                }
            },
        )
    }

    private fun capture(
        file: String,
        darkTheme: Boolean,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent {
            NuanceTheme(darkTheme = darkTheme) {
                content()
            }
        }
        composeRule.onRoot().captureRoboImage(
            filePath = "build/outputs/roborazzi/$file",
        )
    }

    @Composable
    private fun PreviewPhoneShell(
        selectedTab: Int,
        dueCount: Int,
        content: @Composable () -> Unit,
    ) {
        NuanceTabScaffold(
            selectedTab = selectedTab,
            dueCount = dueCount,
            onSelectTab = {},
            content = content,
        )
    }
}
