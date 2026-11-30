package app.overfit.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.overfit.ai.Providers
import app.overfit.data.AppData
import app.overfit.data.AppStore
import app.overfit.data.DeviceDefaults
import app.overfit.data.InMemoryKeyValueStore
import app.overfit.data.InMemorySecretStore
import app.overfit.data.db.OverfitDatabase
import app.overfit.data.db.SessionStatus
import app.overfit.domain.Language
import app.overfit.domain.PlannedSet
import app.overfit.domain.Template
import app.overfit.domain.TemplateExercise
import app.overfit.domain.WeightUnit
import app.overfit.platform.RecordingHaptics
import app.overfit.platform.RecordingRestAlerts
import app.overfit.share.NoopPlatformShare
import app.overfit.ui.workout.FINISH_BUTTON_TAG
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * In-app AI hidden (30.11., default): no Coach tab, no AI step in the onboarding; after a training "Für KI kopieren"
 * opens the whole prompt for exactly this training and "Prompt kopieren" puts it on the clipboard. The profile has
 * "Für KI kopieren" and "Rolle und Über mich". Screenshots with `SCREENSHOT_DIR` (docs/screenshots/fuer-ki-kopieren).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiExportFlowTest {
    @get:Rule(order = 0)
    val teardown = AppTeardown({ data }, { database })

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val kv = InMemoryKeyValueStore()
    private val store = AppStore(kv, InMemorySecretStore(), DeviceDefaults(Language.DE, WeightUnit.KG))
    private val database = Room.inMemoryDatabaseBuilder<OverfitDatabase>(ApplicationProvider.getApplicationContext()).build()
    private val data = AppData(database, kv, readCatalog = { File("../shared/src/commonMain/composeResources/files/catalog/exercises.json").readBytes() })
    private val share = NoopPlatformShare()

    private fun deps() = AppDependencies(
        store, Providers(HttpClient(MockEngine { respond("{}") })), data, versionName = "0.1.test",
        share = share, today = { realToday() }, haptics = RecordingHaptics(), restAlerts = RecordingRestAlerts(),
    )

    @Test
    fun finishTrainingThenCopyItsPrompt() {
        store.setName("Fabi")
        store.completeOnboarding()
        val benchName = runBlocking {
            data.seedCatalog()
            val bench = requireNotNull(data.exercises.get("wg:bench-press"))
            data.templates.save(Template(0, "Push", null, listOf(TemplateExercise(bench, restSec = 0, note = null, sets = listOf(PlannedSet(80.0, 5))))))
            // As the prompt names it: with the equipment, e.g. "Bankdrücken (Langhantel)".
            app.overfit.coach.WeightRules.name(bench.name, bench.equipment)
        }
        val deps = deps()
        compose.setContent { OverfitApp(deps) }
        compose.waitForTrainingTab()
        // No Coach tab without the in-app AI: three tabs.
        assertTrue(compose.onAllNodes(hasTestTag("tab:COACH")).fetchSemanticsNodes().isEmpty())
        assertEquals(1, compose.onAllNodes(hasTestTag("tab:PHOTOS")).fetchSemanticsNodes().size)

        waitFor("Push", substring = true)
        compose.onNodeWithText("Push", substring = true).performClick()
        compose.waitForPlanLoaded()
        assertTrue("no coach icon on the plan", compose.onAllNodes(hasTestTag("coach:open")).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Starten").performClick()
        waitFor("0/1 erledigt", substring = true)
        compose.onNodeWithText("Nächsten Satz loggen").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(FINISH_BUTTON_TAG) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        Thread.sleep(700) // the button that replaced "log next set" ignores taps for a moment
        compose.mainClock.advanceTimeBy(700)
        val id = deps.workout.state.value.workout!!.id
        compose.onNodeWithTag(FINISH_BUTTON_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(FINISH_BUTTON_TAG).performClick()
        compose.waitUntilState { runBlocking { data.workouts.status(id) } == SessionStatus.FINISHED }
        compose.waitForFinishLoaded()

        // The card in place of the coach review: saves and opens the prompt for this training.
        compose.onNodeWithTag("finish:ai-copy").performScrollTo()
        // Scroll to the very end, so the card sits above the floating "Speichern" (as when the user scrolls down).
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        shot("abschluss")
        // Last item of the screen: tap it by its action (after performScrollTo it may still be under "Speichern").
        compose.onNodeWithTag("finish:ai-copy").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("ai:preview")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("ai:period:TRAINING").assertExists()
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("ai:period:TRAINING") and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        waitFor("$benchName: 80 kg × 5", substring = true)
        shot("prompt-training")

        compose.onNodeWithTag("ai:copy-button").performClick()
        waitFor("Kopiert")
        val copied = requireNotNull(share.clipboard)
        assertTrue(copied, copied.startsWith("# Rolle\nDu bist mein persönlicher Fitness-Coach."))
        assertTrue(copied, copied.contains("$benchName: 80 kg × 5"))
        assertTrue(copied, copied.contains("# Aufgabe\nWerte mein letztes Training aus"))

        // Four weeks: the same training under "Alle Trainings …", the task switches with its chip.
        compose.onNodeWithTag("ai:period:FOUR_WEEKS").performClick()
        compose.onNodeWithTag("ai:task:PLAN").performClick()
        waitFor("(1 Training, vollständig)", substring = true)
        waitFor("Passe meinen Plan", substring = true)
        shot("prompt-4-wochen")
    }

    @Test
    fun onboardingWithoutAiStepAndProfileEntries() {
        val deps = deps()
        compose.setContent { OverfitApp(deps) }
        waitFor("Dein Name")
        compose.onNodeWithText("Dein Name").performTextInput("Kim")
        compose.onNodeWithText("Weiter").performClick()
        waitFor("30")
        compose.onNodeWithText("30").performTextInput("30")
        compose.onNodeWithText("Weiter").performClick()
        waitFor("75")
        compose.onNodeWithText("75").performTextInput("80")
        compose.onNodeWithText("Weiter").performClick()
        // Weight was the last step: straight to the workouts, no "Später einrichten".
        compose.waitForTrainingTab()
        assertTrue(store.state.value.onboardingDone)
        assertTrue(compose.onAllNodes(hasText("Später einrichten")).fetchSemanticsNodes().isEmpty())

        compose.onNodeWithTag("tab:PROFILE").performClick()
        waitFor("Rolle und Über mich")
        compose.onNodeWithText("Rolle und Über mich").performScrollTo()
        assertTrue("no coach settings", compose.onAllNodes(hasText("Guthaben", substring = true)).fetchSemanticsNodes().isEmpty())
        shot("profil")
        compose.onNodeWithText("Rolle und Über mich").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("ai:role")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("ai:role"))).performTextReplacement("Du bist ein strenger Coach.")
        compose.waitUntilState { data.aiExportPrefs.state.value.role == "Du bist ein strenger Coach." }
        compose.onNodeWithTag("ai:role-reset").performClick()
        compose.waitUntilState { data.aiExportPrefs.state.value.role == null }
        assertNull(data.aiExportPrefs.state.value.role)
    }

    private fun shot(name: String) {
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        val out = File(dir, "fuer-ki-kopieren").apply { mkdirs() }
        compose.waitForIdle()
        File(out, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun waitFor(text: String, substring: Boolean = false) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
    }
}
