package com.nuance.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.ui.ReviewTabMode
import com.nuance.app.ui.ReviewUiState
import com.nuance.app.ui.SettingsUiState
import com.nuance.app.ui.components.LiquidScrollableTagBar
import com.nuance.app.ui.components.LiquidSegmentedControl
import com.nuance.app.ui.components.NuanceFloatingNavBar
import com.nuance.app.ui.components.NuanceTabHost
import com.nuance.app.ui.screens.ReviewScreen
import com.nuance.app.ui.screens.SettingsScreen
import com.nuance.app.ui.theme.NuanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi", application = android.app.Application::class)
class NuanceMotionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCard = CardWithFsrs(
        card = CardEntity(
            id = "card-1",
            term = "hassle-free",
            ipa = "/ˈhæsl friː/",
            partOfSpeech = "adj",
            register = "Thân mật",
            nuanceVi = "Gọn nhẹ, không phiền phức.",
            exampleEn = "The setup is completely hassle-free.",
            exampleVi = "Việc cài đặt hoàn toàn gọn nhẹ.",
            clozePrompt = "The setup is completely ______.",
            cueVi = "Khen trải nghiệm không rườm rà",
            tagsJson = """["Service","Casual"]""",
            createdAt = Instant.now().toString(),
            updatedAt = Instant.now().toString(),
        ),
        fsrsState = null,
    )

    @Test
    fun navBarTapSwitchesTab() {
        var currentTab by mutableIntStateOf(0)
        val selectedEvents = mutableListOf<Int>()

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                NuanceFloatingNavBar(
                    selectedTab = currentTab,
                    dueCount = 3,
                    onSelectTab = {
                        selectedEvents += it
                        currentTab = it
                    },
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        composeRule.onNodeWithText("Kho từ").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(2), selectedEvents)
        assertEquals(2, currentTab)
    }

    @Test
    fun navBarRetapTriggersReselect() {
        val selectedEvents = mutableListOf<Int>()
        val reselectedEvents = mutableListOf<Int>()

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                NuanceFloatingNavBar(
                    selectedTab = 1,
                    dueCount = 3,
                    onSelectTab = { selectedEvents += it },
                    onReselectTab = { reselectedEvents += it },
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        composeRule.onNodeWithText("Ôn tập").performClick()
        composeRule.waitForIdle()

        assertTrue(selectedEvents.isEmpty())
        assertEquals(listOf(1), reselectedEvents)
    }

    @Test
    fun navBarDragScrubCommitsOnlyOnRelease() {
        var currentTab by mutableIntStateOf(0)
        val selectedEvents = mutableListOf<Int>()

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                NuanceFloatingNavBar(
                    selectedTab = currentTab,
                    dueCount = 2,
                    onSelectTab = {
                        selectedEvents += it
                        currentTab = it
                    },
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("navBar"),
                )
            }
        }

        composeRule.onNodeWithTag("navBar").performTouchInput {
            down(Offset(width * 0.125f, centerY))
            moveTo(Offset(width * 0.375f, centerY))
            moveTo(Offset(width * 0.625f, centerY))
        }
        composeRule.waitForIdle()
        assertTrue("Expected no tab switch while dragging", selectedEvents.isEmpty())

        composeRule.onNodeWithTag("navBar").performTouchInput {
            up()
        }
        composeRule.waitForIdle()
        assertEquals(listOf(2), selectedEvents)
        assertEquals(2, currentTab)
    }

    @Test
    fun liquidSegmentedControlTapAndDragScrub() {
        var selected by mutableStateOf("A")
        val events = mutableListOf<String>()

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                LiquidSegmentedControl(
                    items = listOf("A", "B", "C"),
                    selectedItem = selected,
                    onSelect = {
                        events += it
                        selected = it
                    },
                    labelOf = { it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .testTag("segmented"),
                )
            }
        }

        composeRule.onNodeWithText("B").performClick()
        composeRule.waitForIdle()
        assertEquals("B", selected)
        assertEquals(listOf("B"), events)

        composeRule.onNodeWithTag("segmented").performTouchInput {
            down(Offset(width * 0.16f, centerY))
            moveTo(Offset(width * 0.50f, centerY))
            moveTo(Offset(width * 0.84f, centerY))
        }
        composeRule.waitForIdle()
        assertEquals("Expected drag not to commit before release", listOf("B"), events)

        composeRule.onNodeWithTag("segmented").performTouchInput {
            up()
        }
        composeRule.waitForIdle()
        assertEquals("C", selected)
        assertEquals(listOf("B", "C"), events)
    }

    @Test
    fun liquidScrollableTagBarSelectsTag() {
        var selectedKey by mutableStateOf<String?>(null)

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                LiquidScrollableTagBar(
                    items = listOf(null to "Tất cả", "Work" to "#Work", "Casual" to "#Casual"),
                    selectedKey = selectedKey,
                    onSelect = { selectedKey = if (selectedKey == it) null else it },
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        composeRule.onNodeWithText("#Work").performClick()
        composeRule.waitForIdle()
        assertEquals("Work", selectedKey)

        composeRule.onNodeWithText("#Casual").performClick()
        composeRule.waitForIdle()
        assertEquals("Casual", selectedKey)

        composeRule.onNodeWithText("Tất cả").performClick()
        composeRule.waitForIdle()
        assertEquals(null, selectedKey)
    }

    @Test
    fun reviewScreenSwitchesModeAndRevealsAnswer() {
        var uiState by mutableStateOf(
            ReviewUiState(
                mode = ReviewTabMode.FLASHCARD,
                currentCard = sampleCard,
                dueCount = 1,
                reviewedToday = 0,
                dailyCap = 15,
                isAnswerRevealed = false,
                intervalPreviews = mapOf(1 to "10p", 2 to "2n", 3 to "6n", 4 to "14n"),
            ),
        )

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                ReviewScreen(
                    state = uiState,
                    audioState = AudioPlaybackState(),
                    preferredAccent = Accent.US,
                    onModeChange = { uiState = uiState.copy(mode = it, isAnswerRevealed = false) },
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
                    onRevealAnswer = { uiState = uiState.copy(isAnswerRevealed = true) },
                    onApplySentenceChange = {},
                    onEvaluateApply = {},
                    onSubmitRating = {},
                    onPlayAudio = { _, _, _ -> },
                    onGoToLookup = {},
                )
            }
        }

        composeRule.onNodeWithText("Hiện đáp án").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Quên").assertIsDisplayed()
        composeRule.onNodeWithText("Tốt").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Chuyển chế độ ôn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Apply · Tự đặt câu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Chấm câu với AI").assertIsDisplayed()
    }

    @Test
    fun settingsScreenSegmentedControlsInvokeCallbacks() {
        var accent by mutableStateOf(Accent.US)
        var theme by mutableStateOf(ThemeMode.LIGHT)

        composeRule.setContent {
            NuanceTheme(themeMode = theme) {
                SettingsScreen(
                    state = SettingsUiState(
                        settings = AppSettings(
                            preferredAccent = accent,
                            themeMode = theme,
                        ),
                    ),
                    onSaveApiUrl = {},
                    onSaveToken = {},
                    onCheckConnection = {},
                    onSyncNow = {},
                    onDailyCapChange = {},
                    onReminderChange = { _, _, _ -> },
                    onRequestNotificationPermission = {},
                    onAccentChange = { accent = it },
                    onThemeChange = { theme = it },
                )
            }
        }

        composeRule.onNodeWithText("UK · Eldrin").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(Accent.UK, accent)

        composeRule.onNodeWithText("Than ấm").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(ThemeMode.DARK, theme)
    }

    @Test
    fun tabHostPreservesStateHidesInactiveSemanticsAndSkipsInactiveRecomposition() {
        var selectedTab by mutableIntStateOf(0)
        val tabCompositionCounts = IntArray(4)

        composeRule.setContent {
            val tabContent: @Composable (Int) -> Unit = remember {
                { tab ->
                    SideEffect {
                        tabCompositionCounts[tab] += 1
                    }
                    var counter by remember { mutableIntStateOf(tab * 10) }
                    Column {
                        Text("Tab $tab counter=$counter")
                        Button(onClick = { counter += 1 }) {
                            Text("Inc $tab")
                        }
                    }
                }
            }
            NuanceTheme(darkTheme = false) {
                NuanceTabHost(
                    selectedTab = selectedTab,
                    tabCount = 4,
                    prewarmInactiveTabs = true,
                    content = tabContent,
                )
            }
        }

        // Initially only tab 0 is mounted; advance virtual clock so idle pre-warming mounts tabs 1..3.
        composeRule.waitForIdle()
        assertEquals(1, tabCompositionCounts[0])
        repeat(4) {
            composeRule.mainClock.advanceTimeBy(120L)
            composeRule.waitForIdle()
        }
        assertEquals(1, tabCompositionCounts[0])
        assertEquals(1, tabCompositionCounts[1])
        assertEquals(1, tabCompositionCounts[2])
        assertEquals(1, tabCompositionCounts[3])

        // Only tab 0 semantics are exposed.
        composeRule.onNodeWithText("Tab 0 counter=0").assertIsDisplayed()
        composeRule.onNodeWithText("Tab 1 counter=10").assertDoesNotExist()
        composeRule.onNodeWithText("Tab 2 counter=20").assertDoesNotExist()
        composeRule.onNodeWithText("Tab 3 counter=30").assertDoesNotExist()

        // Switch 0 -> 2 and mutate tab 2 state.
        composeRule.runOnIdle { selectedTab = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tab 2 counter=20").assertIsDisplayed()
        composeRule.onNodeWithText("Inc 2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tab 2 counter=21").assertIsDisplayed()

        val countsBeforeSwitch = tabCompositionCounts.copyOf()

        // Switch 2 -> 1 -> 2; tab 2 state must be preserved and untouched inactive tabs must not recompose.
        composeRule.runOnIdle { selectedTab = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tab 1 counter=10").assertIsDisplayed()
        composeRule.onNodeWithText("Tab 2 counter=21").assertDoesNotExist()
        assertEquals(countsBeforeSwitch[0], tabCompositionCounts[0])
        assertEquals(countsBeforeSwitch[3], tabCompositionCounts[3])

        composeRule.runOnIdle { selectedTab = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tab 2 counter=21").assertIsDisplayed()
        composeRule.onNodeWithText("Tab 1 counter=10").assertDoesNotExist()
        assertEquals(countsBeforeSwitch[0], tabCompositionCounts[0])
        assertEquals(countsBeforeSwitch[3], tabCompositionCounts[3])

        // Rapid switching 2 -> 0 -> 1 -> 2 -> 3 -> 0 settles cleanly on tab 0.
        composeRule.mainClock.autoAdvance = false
        try {
            listOf(0, 1, 2, 3, 0).forEach { tab ->
                composeRule.runOnUiThread { selectedTab = tab }
                composeRule.mainClock.advanceTimeBy(32L)
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tab 0 counter=0").assertIsDisplayed()
        composeRule.onNodeWithText("Tab 1 counter=10").assertDoesNotExist()
        composeRule.onNodeWithText("Tab 2 counter=21").assertDoesNotExist()
        composeRule.onNodeWithText("Tab 3 counter=30").assertDoesNotExist()
    }

    @Test
    fun navBarEdgeTapAndRapidSwitchCommitCleanly() {
        var currentTab by mutableIntStateOf(0)
        val selectedEvents = mutableListOf<Int>()

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                NuanceFloatingNavBar(
                    selectedTab = currentTab,
                    dueCount = 2,
                    onSelectTab = {
                        selectedEvents += it
                        currentTab = it
                    },
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("navBar"),
                )
            }
        }

        // Edge tap near top edge on tab 2.
        composeRule.onNodeWithTag("navBar").performTouchInput {
            click(Offset(width * 0.625f, 2f))
        }
        composeRule.waitForIdle()
        assertEquals(2, currentTab)

        // Edge tap near bottom edge on tab 0.
        composeRule.onNodeWithTag("navBar").performTouchInput {
            click(Offset(width * 0.125f, height - 2f))
        }
        composeRule.waitForIdle()
        assertEquals(0, currentTab)

        selectedEvents.clear()

        // Rapid mid-flight switches: 0 -> 3 then after 48ms -> 1.
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNodeWithTag("navBar").performTouchInput {
                click(Offset(width * 0.875f, centerY))
            }
            composeRule.mainClock.advanceTimeBy(48L)
            composeRule.onNodeWithTag("navBar").performTouchInput {
                click(Offset(width * 0.375f, centerY))
            }
            composeRule.mainClock.advanceTimeBy(48L)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        assertEquals(listOf(3, 1), selectedEvents)
        assertEquals(1, currentTab)
    }

    @Test
    fun navBarPillGlideDoesNotRecomposeHost() {
        var currentTab by mutableIntStateOf(0)
        var hostRecompositions = 0

        composeRule.setContent {
            NuanceTheme(darkTheme = false) {
                SideEffect { hostRecompositions += 1 }
                NuanceFloatingNavBar(
                    selectedTab = currentTab,
                    dueCount = 3,
                    onSelectTab = { currentTab = it },
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("navBar"),
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.runOnUiThread { currentTab = 2 }
            // Allow the switch commit itself to recompose once before measuring the pill glide frames.
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeByFrame()
            val afterCommitHostRecompositions = hostRecompositions

            repeat(20) {
                composeRule.mainClock.advanceTimeBy(16L)
            }

            assertEquals(
                "Expected zero host recompositions during pill glide animation",
                afterCommitHostRecompositions,
                hostRecompositions,
            )
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        assertEquals(2, currentTab)
    }
}
