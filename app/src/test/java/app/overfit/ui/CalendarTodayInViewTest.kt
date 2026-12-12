package app.overfit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeDown
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.dp
import app.overfit.domain.Language
import app.overfit.domain.WeightEntry
import app.overfit.i18n.LocalStrings
import app.overfit.i18n.stringsFor
import app.overfit.ui.photos.DIARY_GRID_TAG
import app.overfit.ui.photos.PhotosScreen
import app.overfit.ui.photos.TODAY_BUTTON_TAG
import app.overfit.ui.photos.TODAY_MARKER_TAG
import app.overfit.ui.theme.OverfitTheme
import app.overfit.ui.theme.Theme
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The weeks of a month run newest first (12.12.), so on the 1st today's week is the last row of the month block, under
 * the weight card and the stats line. On a small phone the calendar must still open with that week in view, and
 * "Heute" must lead back to it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
class CalendarTodayInViewTest {
    @get:Rule
    val compose = createComposeRule()

    private fun open(today: LocalDate, language: Language) {
        compose.setContent {
            OverfitTheme {
                CompositionLocalProvider(LocalStrings provides stringsFor(language)) {
                    Box(Modifier.fillMaxSize().background(Theme.colors.background)) {
                        PhotosScreen(
                            emptyList(), emptyList(), language, today, {}, { _, _ -> },
                            weights = listOf(WeightEntry("2026-10-20", 82.0)),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertTodayFullyInView() {
        val grid = compose.onNodeWithTag(DIARY_GRID_TAG).getBoundsInRoot()
        val marker = compose.onNodeWithTag(TODAY_MARKER_TAG, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("today ${marker.top}..${marker.bottom} in grid ${grid.top}..${grid.bottom}", marker.top >= grid.top && marker.bottom <= grid.bottom)
    }

    @Test fun firstOfA6WeekMonth_opensWithTodayInView_andTodayButtonLeadsBack() {
        // 1 Nov 2026 is a Sunday: with Monday first, November has six rows and the 1st is in the last one.
        open(LocalDate(2026, 11, 1), Language.DE)
        assertTodayFullyInView()
        compose.onNodeWithTag(TODAY_MARKER_TAG, useUnmergedTree = true).assertIsDisplayed()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag(TODAY_BUTTON_TAG)).fetchSemanticsNodes().isEmpty())

        // Far away (into older months): "Heute" appears and leads back to the week with today.
        repeat(4) { compose.onNodeWithTag(DIARY_GRID_TAG).performTouchInput { swipeUp() } }
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag(TODAY_BUTTON_TAG)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(TODAY_BUTTON_TAG).performClick()
        compose.waitForIdle()
        assertTodayFullyInView()
    }

    /** Data arrives a moment later (first opening, nothing cached): the weekday row slides in, today's week still ends in view. */
    @Test fun lateData_todayStillFullyInView_noTodayButton() {
        val loaded = mutableStateOf(false)
        compose.setContent {
            OverfitTheme {
                CompositionLocalProvider(LocalStrings provides stringsFor(Language.DE)) {
                    Box(Modifier.fillMaxSize().background(Theme.colors.background)) {
                        PhotosScreen(
                            if (loaded.value) emptyList() else null, if (loaded.value) emptyList() else null, Language.DE,
                            LocalDate(2026, 11, 1), {}, { _, _ -> }, weights = listOf(WeightEntry("2026-10-20", 82.0)),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        loaded.value = true
        compose.waitForIdle()
        assertTodayFullyInView()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag(TODAY_BUTTON_TAG)).fetchSemanticsNodes().isEmpty())
    }

    /** Back from a day or another tab (state restored): the grid stays where the user left it, no new correction. */
    @Test fun restoredState_keepsTheUsersScrollPosition() {
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restore.setContent {
            OverfitTheme {
                CompositionLocalProvider(LocalStrings provides stringsFor(Language.DE)) {
                    Box(Modifier.fillMaxSize().background(Theme.colors.background)) {
                        PhotosScreen(emptyList(), emptyList(), Language.DE, LocalDate(2026, 11, 1), {}, { _, _ -> }, weights = listOf(WeightEntry("2026-10-20", 82.0)))
                    }
                }
            }
        }
        compose.waitForIdle()
        // Up a little: the week with today slides partly under the edge.
        compose.onNodeWithTag(DIARY_GRID_TAG).performTouchInput { swipeDown(startY = centerY, endY = centerY + 150f) }
        compose.waitForIdle()
        val before = compose.onNodeWithTag(TODAY_MARKER_TAG, useUnmergedTree = true).getBoundsInRoot().top
        restore.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        val after = compose.onNodeWithTag(TODAY_MARKER_TAG, useUnmergedTree = true).getBoundsInRoot().top
        assertTrue("before $before, after $after", kotlin.math.abs((after - before).value) < 1f)
    }

    @Test fun firstOfMonth_sundayFirst_opensWithTodayInView() {
        // 1 Aug 2026 is a Saturday: with Sunday first (English), the 1st is the last cell of the last row.
        open(LocalDate(2026, 8, 1), Language.EN)
        assertTodayFullyInView()
    }

    @Test fun endOfMonth_staysOnTheHead() {
        // The 30th is in the top row: nothing to scroll, the weight card stays in view.
        open(LocalDate(2026, 11, 30), Language.DE)
        assertTodayFullyInView()
        compose.onNodeWithTag(DIARY_GRID_TAG).assertIsDisplayed()
    }
}
