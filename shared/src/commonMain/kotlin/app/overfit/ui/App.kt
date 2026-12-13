package app.overfit.ui

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Stable
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.Flow
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import app.overfit.ui.components.RevealNotNull
import app.overfit.ui.theme.LocalReducedMotion
import app.overfit.ui.theme.Motion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.overfit.ai.Providers
import app.overfit.data.backup.BackupContributor
import app.overfit.data.backup.BackupService
import app.overfit.data.AppData
import app.overfit.data.AppStore
import app.overfit.data.KeyValueStore
import app.overfit.chat.ChatFeature
import app.overfit.data.InMemoryKeyValueStore
import app.overfit.fuel.FuelAccess
import app.overfit.fuel.FuelSession
import app.overfit.i18n.LocalFuelStrings
import app.overfit.i18n.fuelStringsFor
import app.overfit.platform.Haptics
import app.overfit.platform.NoHaptics
import app.overfit.ui.fuel.FuelScreen
import app.overfit.ui.fuel.RedeemCodeScreen
import app.overfit.ui.fuel.LedgerScreen
import app.overfit.ui.fuel.RecoveryScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.overfit.ui.chat.AiCoachScreen
import app.overfit.ui.chat.ChatInboxScreen
import app.overfit.ui.chat.ChatNotesScreen
import app.overfit.ui.chat.ChatProvider
import app.overfit.ui.chat.ChatProviderScreen
import app.overfit.ui.chat.ChatViewModel
import app.overfit.i18n.LocalChatStrings
import app.overfit.i18n.chatStringsFor
import app.overfit.i18n.LocalExerciseFormStrings
import app.overfit.i18n.exerciseFormStringsFor
import app.overfit.ai.ExerciseAutofill
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import app.overfit.i18n.LocalStrings
import app.overfit.i18n.Strings
import app.overfit.i18n.stringsFor
import app.overfit.ui.ai.ConnectAiScreen
import app.overfit.ui.components.ConfirmArea
import app.overfit.ui.components.Hairline
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import app.overfit.ui.components.Icon
import app.overfit.ui.components.LineIcon
import app.overfit.ui.components.Text
import app.overfit.ui.components.Tone
import app.overfit.ui.exercises.CatalogViewModel
import app.overfit.ui.exercises.CustomExerciseScreen
import app.overfit.ui.exercises.ExerciseDetailScreen
import app.overfit.ui.exercises.ExercisePickerScreen
import app.overfit.ui.exercises.ExerciseViewModel
import app.overfit.ui.exercises.ExercisesScreen
import app.overfit.ui.templates.EditorSeed
import app.overfit.ui.templates.EditorSeedHolder
import app.overfit.ui.templates.TemplateEditorScreen
import app.overfit.ui.workout.NewWorkoutScreen
import app.overfit.ui.main.lastDoneText
import app.overfit.ui.workout.MiniWorkoutBar
import app.overfit.domain.Workout
import app.overfit.ui.workout.WorkoutScreen
import app.overfit.ui.templates.TemplateEditorViewModel
import app.overfit.ui.history.FinishScreen
import app.overfit.ui.history.WorkoutDetailScreen
import app.overfit.ui.history.WorkoutEditScreen
import app.overfit.ui.photos.DayScreen
import app.overfit.ui.photos.dayPhotoTakenAt
import app.overfit.platform.prepareJpeg
import app.overfit.share.ShareMapper
import app.overfit.ui.components.Chip
import app.overfit.ui.photos.PhotosScreen
import app.overfit.ui.photos.PhotoViewerScreen
import app.overfit.ui.photos.PhotoCompareScreen
import app.overfit.ui.settings.BackupImportScreen
import app.overfit.platform.rememberFilePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.overfit.ui.main.StartScreen
import app.overfit.ui.onboarding.AgeStep
import app.overfit.ui.onboarding.NameStep
import app.overfit.ui.onboarding.ONBOARDING_STEPS
import app.overfit.ui.onboarding.OnboardingHeader
import app.overfit.ui.onboarding.WeightStep
import app.overfit.ui.settings.AboutScreen
import app.overfit.share.ImportInbox
import app.overfit.share.NoopPlatformShare
import app.overfit.share.PlatformShare
import app.overfit.ui.share.ImportScreen
import app.overfit.ui.share.ImportViewModel
import app.overfit.ui.share.ShareDependencies
import app.overfit.ui.share.ShareScreen
import app.overfit.ui.share.ShareViewModel
import app.overfit.ai.ProviderId
import app.overfit.coach.CoachPhotoLoader
import app.overfit.coach.CoachService
import app.overfit.coach.CoachTransport
import app.overfit.i18n.LocalCoachStrings
import app.overfit.i18n.coachStringsFor
import app.overfit.ui.coach.CoachDemoScreen
import app.overfit.ui.coach.CoachBackup
import app.overfit.ui.coach.CoachFinishSection
import app.overfit.i18n.coachChatStringsFor
import app.overfit.ui.coach.CoachHomeScreen
import app.overfit.ui.coach.CoachStoryScreen
import app.overfit.ui.coach.StoryTarget
import app.overfit.ui.coach.chat.ChatOpenRequest
import app.overfit.ui.coach.chat.CoachChatRequests
import app.overfit.ui.coach.chat.CoachChatTabScreen
import app.overfit.ui.coach.chat.CoachHistoryScreen
import app.overfit.ui.coach.chat.createCoachChatEnv
import app.overfit.ui.coach.CoachMemoryScreen
import app.overfit.ui.coach.CoachNav
import app.overfit.ui.coach.CoachReviewScreen
import app.overfit.ui.coach.CoachAccessScreen
import app.overfit.ui.coach.CoachInstructionsScreen
import app.overfit.ui.coach.CoachProfileScreen
import app.overfit.ui.coach.CoachPromptsScreen
import app.overfit.ui.coach.createCoach
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.overfit.ui.settings.SettingsScreen
import app.overfit.ui.theme.OverfitTheme
import app.overfit.ui.theme.Space
import app.overfit.ui.theme.Theme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable
import app.overfit.platform.NoRestAlerts
import app.overfit.platform.RestAlerts
import app.overfit.workout.WorkoutController
import app.overfit.workout.WorkoutPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlin.reflect.KClass
import kotlin.time.Clock

/** Everything the UI needs from the platform shell (Android activity / iOS view controller). */
class AppDependencies(
    val store: AppStore,
    val providers: Providers,
    val data: AppData,
    val versionName: String,
    val share: PlatformShare = NoopPlatformShare(),
    val inbox: ImportInbox = ImportInbox(),
    val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
    val haptics: Haptics = NoHaptics,
    val restAlerts: RestAlerts = NoRestAlerts,
    val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    /** Main-thread scope that lives as long as the app (workout state, rest timer). */
    workoutScope: CoroutineScope = MainScope(),
    /** credit backend (URL from the build, developer override); defaults to "not configured". */
    val fuel: FuelAccess = FuelAccess(InMemoryKeyValueStore(), "") { error("No backend") },
    /** Small key-value storage for the chat sync state (not secret). */
    val kv: KeyValueStore = InMemoryKeyValueStore(),
    /** Body photos for the coach; null = the workout photos, downscaled (tests replace it). */
    coachPhotos: CoachPhotoLoader? = null,
    /** Replaces the real providers (tests). */
    coachTransport: ((ProviderId) -> CoachTransport)? = null,
    /** How this build was installed; decides with `/v1/config` whether "Top up on the web" is shown. */
    val distribution: app.overfit.fuel.Distribution = app.overfit.fuel.Distribution.Sideload,
    /** The Coach story moves on by itself after a few seconds (tests switch it off). */
    val coachStoryAutoAdvance: Boolean = true,
    /**
     * The in-app AI: Coach tab, coach icon in headers, coach card after a training, credit, own key, AI chat
     * connections. Hidden since 30.11. (Fabian: "keine KI-API-Anbindung, sondern nur kopieren"): the code stays and
     * comes back with true (tests of those features switch it on). Off, "Für KI kopieren" takes its places.
     */
    val aiFeatures: Boolean = false,
) {
    val fuelSession = FuelSession(fuel)
    /** The AI coach: requests, queue, reviews, memory. Runs in the app scope. */
    val coach: CoachService = createCoach(store, providers, data, today, clock, coachPhotos, coachTransport)
    /** "Fill in with AI" for custom exercises: same access, provider and model as the coach. */
    val exerciseAutofill = ExerciseAutofill(coach.ai)
    /** KI-Chat-Verbindung (Claude, ChatGPT, Gemini): sync, inbox, notes. The coach memory goes along as memory/coach. */
    val chat: ChatFeature = ChatFeature(fuel, data, store, kv, data.scope, clock, memory = { coach.memoryText }, active = aiFeatures)
    /** Coach chat in the Coach tab (own key or Fuel, demo without access). */
    val coachChat: app.overfit.coach.CoachChatService = app.overfit.ui.coach.createCoachChat(store, data, coach, chat, today, clock, running = { workout.state.value.workout })
    /** Next chat the Coach tab opens (CoachChatRoute, automatic review after a training). */
    val coachChatRequests = CoachChatRequests()
    /** The coach opened over a screen (coach icon in a header), see [app.overfit.ui.coach.chat.CoachOverlayRequest]. */
    val coachOverlay = app.overfit.ui.coach.chat.CoachOverlay()

    /** Data of the Coach tab chat; built once (its model/cost flows live in the app scope). */
    val coachChatEnv: app.overfit.ui.coach.chat.CoachChatEnv by lazy { createCoachChatEnv(this) }

    /**
     * "Get this training reviewed" (finish flow, a training's review page): the Coach tab opens a new chat with the
     * training attached and "Review my training" in the input. Nothing is sent: the user taps send (Fabian, 8.11.).
     */
    fun openTrainingReview(sessionId: String) {
        data.scope.launch {
            val record = data.workouts.record(sessionId)
            val s = coachChatStringsFor(store.state.value.language)
            val training = app.overfit.coach.ChatAttachment.Training(sessionId, record?.workout?.name.orEmpty(), record?.workout?.startedAt)
            coachChatRequests.open(ChatOpenRequest(draft = s.reviewMyTraining, attachments = listOf(training)))
        }
    }

    // --- Coach icon in screen headers: the coach opens over the screen with its context (Fabian 8.11.) ---------------

    private fun coachStrings() = coachChatStringsFor(store.state.value.language)

    /** A finished training (calendar): the training as chip; a proposal applies to its saved workout, if it has one. */
    fun openCoachForTraining(sessionId: String) {
        data.scope.launch {
            val record = data.workouts.record(sessionId) ?: return@launch
            val template = record.workout.templateId?.let { data.templates.get(it) }
            coachOverlay.open(
                app.overfit.ui.coach.chat.CoachOverlayRequest(
                    listOf(app.overfit.coach.ChatAttachment.Training(sessionId, record.workout.name, record.workout.startedAt)),
                    template?.let { app.overfit.ui.coach.chat.ApplyTarget.Template(it.id, it.name) },
                ),
            )
        }
    }

    /** A saved workout: the workout as chip; a proposal opens in its editor. */
    fun openCoachForTemplate(templateId: Long) {
        data.scope.launch {
            val template = data.templates.get(templateId) ?: return@launch
            coachOverlay.open(
                app.overfit.ui.coach.chat.CoachOverlayRequest(
                    listOf(app.overfit.coach.ChatAttachment.Plan(template.id, template.name)),
                    app.overfit.ui.coach.chat.ApplyTarget.Template(template.id, template.name),
                ),
            )
        }
    }

    /** The running workout: as chip with done and open sets; a proposal changes it directly (with undo). */
    fun openCoachForRunning() {
        val w = workout.state.value.workout ?: return
        coachOverlay.open(
            app.overfit.ui.coach.chat.CoachOverlayRequest(
                listOf(app.overfit.coach.ChatAttachment.Running(w.id, coachStrings().runningLabel(w.name))),
                app.overfit.ui.coach.chat.ApplyTarget.Running(w.id, w.name),
            ),
        )
    }

    /**
     * Price of one "fill in" of a new exercise (cheap tier with credit): "≈ 0,1 ct"; own key: "eigener Schlüssel"; no
     * access: null. With the own key nothing is asked from the backend.
     */
    suspend fun autofillPrice(): String? {
        val s = store.state.value
        val strings = coachStrings()
        return when {
            s.providerId == ProviderId.FUEL && providers.fuel.available -> {
                val config = providers.fuel.config()
                val tier = config?.tiers?.get(app.overfit.ai.TIER_LITE)?.takeIf { it.available }
                if (config == null || tier == null) strings.priceUnknown
                else "≈ " + app.overfit.fuel.formatCents(
                    app.overfit.fuel.CostEstimate.micro(tier, config.markupBp, app.overfit.fuel.FuelTask.AUTOFILL, config.usageProfiles), s.language,
                )
            }
            s.hasApiKey -> strings.priceOwnKey
            coach.access() is app.overfit.coach.CoachAccess.Ready -> strings.priceUnknown
            else -> null
        }
    }

    /** A calendar day: the day (trainings, body weight) as chip. */
    fun openCoachForDay(date: LocalDate) {
        val label = coachStrings().dayLabel(app.overfit.i18n.stringsFor(store.state.value.language).date(date))
        coachOverlay.open(app.overfit.ui.coach.chat.CoachOverlayRequest(listOf(app.overfit.coach.ChatAttachment.Day(date.toString(), label))))
    }

    /** An exercise: its best values and progress as chip. */
    fun openCoachForExercise(exerciseId: String, name: String) {
        coachOverlay.open(app.overfit.ui.coach.chat.CoachOverlayRequest(listOf(app.overfit.coach.ChatAttachment.Exercise(exerciseId, name))))
    }

    init {
        // Every change of the coach memory (coach review, edit, delete) is synced to the connected chats.
        data.scope.launch {
            runCatching { coach.memory.collect { coach.memoryText = it?.text; chat.sync.markMemory() } }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        }
    }

    /**
     * Other features add their data to the backup here (coach memory, AI chat settings), see
     * [BackupContributor]. Register before the UI starts.
     */
    val backupContributors = mutableListOf<BackupContributor>()

    /**
     * Counter raised when a notification (rest timer, running workout) is tapped: the UI then always shows
     * the maximized workout, also from the minimized view. After a process restart the workout comes back maximized anyway.
     */
    val openWorkoutRequests = MutableStateFlow(0)
    fun requestOpenWorkout() { openWorkoutRequests.value += 1 }

    /** Backup file picked in the settings, waiting for the import preview ([BackupImportRoute]). */
    val pendingBackup = MutableStateFlow<ByteArray?>(null)

    /**
     * Phase 4 (coach): content at the end of the finish flow, below note/feeling/photos and
     * above "Save" – e.g. "Send to coach" / "Later". Empty until the coach is wired in.
     */
    var finishCoachSection: @Composable (workoutId: String, onReview: () -> Unit) -> Unit = { _, _ -> }

    /**
     * Called (on the main thread) when the finish flow is saved: note, feeling and photos are
     * stored. Phase 4 queues the coach review here, the AI chat sync can push the workout.
     */
    val workoutSavedListeners = mutableListOf<(workoutId: String) -> Unit>()

    init {
        // Coach: one card at the end of the finish flow; it only opens the chat (no automatic review any more).
        finishCoachSection = if (aiFeatures) {
            { id, onReview -> CoachFinishSection(coachChatEnv, id, onReview) }
        } else {
            { _, onReview -> app.overfit.ui.export.AiExportFinishSection(store.state.value.language, onReview) }
        }
        backupContributors += data.aiExportPrefs.backup()
        backupContributors += CoachBackup(coach, data.coachChatPrefs)
        backupContributors += app.overfit.ui.coach.CoachChatBackup(coachChat)
        coachChat.recover()
        // Old offline queue: never sent by itself any more, it waits for "Try again".
        coach.parkQueue()
    }
    val backup = BackupService(data, store, versionName, clock) { backupContributors.toList() }
    /** The running workout; created once per process, loads the stored workout right away. */
    val workout: WorkoutController = WorkoutController(
        store = data.workouts,
        alerts = restAlerts,
        haptics = haptics,
        prefs = {
            val s = store.state.value
            WorkoutPrefs(s.settings.defaultRestSec, s.settings.vibration, s.profile.unit, s.language, s.settings.restTicks)
        },
        scope = workoutScope,
        clock = clock,
        // A workout that ends passes its structure on to its saved workout (or becomes one).
        plans = { data.templates.adopt(it) },
    )
}

// Type-safe routes.
@Serializable data object NameRoute
@Serializable data object AgeRoute
@Serializable data object WeightRoute
@Serializable data object AiRoute
@Serializable data object StartRoute
@Serializable data object StartWorkoutRoute
@Serializable data object WorkoutRoute
@Serializable data object ExercisesRoute
@Serializable data object PhotosRoute
@Serializable data object SettingsRoute
@Serializable data object ConnectRoute
@Serializable data object AiCoachRoute
/** "Für KI kopieren": [trainingId] empty = the last weeks; [period] = an [app.overfit.export.ExportPeriod] name or empty. */
@Serializable data class AiExportRoute(val trainingId: String = "", val period: String = "")
/** "Rolle und Über mich" of the copied prompt. */
@Serializable data object AiPromptTextsRoute
@Serializable data class ChatProviderRoute(val provider: String)
@Serializable data object ChatInboxRoute
@Serializable data object ChatNotesRoute
@Serializable data object CoachMemoryRoute
@Serializable data object CoachRoute
/** Full-screen story from the Coach title: what the AI can evaluate and the ways to use it. */
@Serializable data object CoachStoryRoute
/** Coach chat; [chatId] empty = new chat, [draft] prefills the input ("Use in chat"). */
@Serializable data class CoachChatRoute(val chatId: String = "", val draft: String = "")
/** Earlier coach chats (from the Coach tab header). */
@Serializable data object CoachHistoryRoute
/** An earlier coach chat in its own screen (tap in "Earlier chats"). */
@Serializable data class CoachOpenChatRoute(val chatId: String)
@Serializable data object CoachReviewsRoute
/** Settings → Coach → AI access / default model (model picker as a page). */
@Serializable data object CoachAccessRoute
@Serializable data object CoachProfileRoute
@Serializable data object CoachInstructionsRoute
@Serializable data object CoachPromptsRoute
@Serializable data class CoachReviewRoute(val reviewId: String)
@Serializable data class CoachDemoRoute(val sessionId: String)
@Serializable data object AboutRoute
@Serializable data object FuelRoute
@Serializable data object LedgerRoute
/** Every AI request ("Abrechnung"): time, purpose, model, tokens, cost, status. */
@Serializable data object RequestLogRoute
@Serializable data object RedeemCodeRoute
@Serializable data object RecoveryRoute
@Serializable data object ImportRoute
@Serializable data class ShareRoute(val templateId: Long)
@Serializable data class ExerciseDetailRoute(val id: String, val readOnly: Boolean = false)
/** Finish flow right after "Finish": summary, feeling, note, photos, coach slot. */
@Serializable data class FinishRoute(val workoutId: String)
/** A calendar day (ISO date, e.g. 2026-11-03): its photos and trainings. */
@Serializable data class DayRoute(val date: String, val focusWeight: Boolean = false)
/** One finished training (from its calendar day or a photo). */
@Serializable data class WorkoutDetailRoute(val workoutId: String)
/** Edit a finished training afterwards. */
@Serializable data class WorkoutEditRoute(val workoutId: String)
/** Share a finished workout (`kind: "workout"`); [withActual] = logged values instead of targets. */
@Serializable data class WorkoutShareRoute(val workoutId: String, val withActual: Boolean = true)
@Serializable data class PhotoViewerRoute(val photoId: String)
@Serializable data class PhotoCompareRoute(val firstId: String, val secondId: String)
/** Preview and confirm a backup import; the file waits in [AppDependencies.pendingBackup]. */
@Serializable data object BackupImportRoute
/**
 * Custom exercise; [id] empty = new one (prefilled with [name], e.g. the search text). [pick]: opened from the
 * exercise picker, the saved exercise goes straight back into the picker's caller (template or running workout).
 */
@Serializable data class CustomExerciseRoute(val id: String = "", val name: String = "", val pick: Boolean = false)
/** A saved workout with "Start", edit and share. */
@Serializable data class WorkoutPlanRoute(val templateId: Long)
/** Template editor; [templateId] 0 = new template. */
@Serializable data class TemplateEditorRoute(val templateId: Long = 0, val seeded: Boolean = false)
/** Exercise picker; [single] = replace mode. The result goes through [PickedExercises]. */
@Serializable data class ExercisePickerRoute(val single: Boolean = false)

/** Hands the picker's result back to the editor below it on the back stack. */
class PickedExercises {
    val result = MutableStateFlow<List<String>?>(null)
    /** Exercise created (or chosen under "Did you mean …?") in the form opened from the picker. */
    val created = MutableStateFlow<String?>(null)
}

enum class Tab(val route: Any, val icon: Icon, val label: (Strings) -> String) {
    START(StartRoute, Icon.Workouts, { it.navStart }),
    COACH(CoachRoute, Icon.Coach, { it.navCoach }),
    PHOTOS(PhotosRoute, Icon.Calendar, { it.navPhotos }),
    PROFILE(SettingsRoute, Icon.Profile, { it.navProfile });

    val routeClass: KClass<*> get() = route::class

    companion object {
        /** The tabs in the bar: without the in-app AI there is no Coach tab. */
        fun visible(ai: Boolean): List<Tab> = if (ai) entries else entries - COACH
    }
}

@Composable
fun OverfitApp(deps: AppDependencies) {
    val state by deps.store.state.collectAsStateWithLifecycle()
    val templates by deps.data.templates.templates.collectAsStateWithLifecycle(initialValue = null)
    val picked = remember { PickedExercises() }
    val editorSeeds = remember { EditorSeedHolder() }

    /** "Apply" on a coach proposal: same path as an imported workout (the import screen picks it up from the inbox). */
    val workoutState by deps.workout.state.collectAsStateWithLifecycle()
    val share = remember(deps) { ShareDependencies(deps.share, deps.data.importer, deps.data.templates, deps.inbox, deps.data.scope) {
        val s = deps.store.state.value
        app.overfit.domain.aiProfileHeader(s.profile, s.weights, deps.today(), s.language)
    } }
    val incoming by deps.inbox.pending.collectAsStateWithLifecycle()
    // The image loader is not set here: a process-wide singleton set during composition breaks as soon as
    // anything drew an image before (tests, previews). Android provides it via the Application, iOS sets it
    // before the first screen (see [overfitImageLoader]).
    // App scope: the first saved workout changes the screen, a composition scope would cancel the seeding half-way.
    LaunchedEffect(Unit) { deps.data.seedCatalog(); deps.data.scope.launch { deps.data.seedSamplesOnce() } }
    // Body weight: take over the profile list once, then mirror the table into the profile (AI context reads it there).
    LaunchedEffect(deps) { app.overfit.data.syncProfileWeights(deps.data, deps.store, deps.kv) }
    // KI-Chat: back in the foreground → send what is left and fetch the inbox; to the background → send a running workout now.
    // Coach requests are never sent by themselves (no queue processing here): every AI request needs a tap.
    LifecycleResumeEffect(deps) {
        // Without the in-app AI the chat connections stay idle: nothing leaves the phone.
        if (deps.aiFeatures) deps.chat.onForeground()
        onPauseOrDispose { if (deps.aiFeatures) deps.chat.onBackground() }
    }
    val chatInbox by deps.chat.inbox.state.collectAsStateWithLifecycle()
    OverfitTheme {
        CompositionLocalProvider(
            LocalStrings provides stringsFor(state.language),
            LocalFuelStrings provides fuelStringsFor(state.language),
            LocalChatStrings provides chatStringsFor(state.language),
            LocalCoachStrings provides coachStringsFor(state.language),
            LocalExerciseFormStrings provides exerciseFormStringsFor(state.language),
            app.overfit.ui.components.LocalAiFeatures provides deps.aiFeatures,
        ) {
            val nav = rememberNavController()
            val coachNav = remember(nav) {
                CoachNav(
                    back = { nav.popBackStack() },
                    connect = { nav.navigate(ConnectRoute) },
                    fuel = { nav.navigate(FuelRoute) },
                    openReview = { nav.navigate(CoachReviewRoute(it)) },
                    demo = { nav.navigate(CoachDemoRoute(it)) },
                    memory = { nav.navigate(CoachMemoryRoute) },
                    settings = { nav.navigate(CoachInstructionsRoute) },
                    openTemplate = { nav.navigate(WorkoutPlanRoute(it)) },
                )
            }
            val start = remember { if (state.onboardingDone) StartRoute else NameRoute }
            // Pick up a running workout after the app was killed: once, as soon as it is loaded.
            var resumeChecked by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(workoutState.loaded) {
                if (resumeChecked || !workoutState.loaded) return@LaunchedEffect
                resumeChecked = true
                if (workoutState.workout != null && state.onboardingDone) nav.navigate(WorkoutRoute)
            }
            // Tap on the rest/workout notification → maximized workout (from anywhere, also when minimized).
            val openRequests by deps.openWorkoutRequests.collectAsStateWithLifecycle()
            var handledOpenRequests by remember { mutableStateOf(openRequests) }
            LaunchedEffect(openRequests) {
                if (openRequests == handledOpenRequests) return@LaunchedEffect
                handledOpenRequests = openRequests
                if (workoutState.workout != null && state.onboardingDone) nav.openWorkout()
            }
            // Links, files and scans from outside open the import screen (not during onboarding).
            LaunchedEffect(incoming, state.onboardingDone) {
                val link = incoming
                // Back from the web purchase page (overfit://guthaben): credit screen, which reloads the balance.
                if (link != null && state.onboardingDone && app.overfit.fuel.isCreditReturnLink(link)) {
                    deps.inbox.consume()
                    // Without the in-app AI there is no credit screen: the link is dropped, not opened as an import.
                    if (deps.aiFeatures) nav.navigate(FuelRoute) { launchSingleTop = true }
                    return@LaunchedEffect
                }
                if (incoming != null && state.onboardingDone &&
                    nav.currentDestination?.hasRoute(ImportRoute::class) != true
                ) {
                    nav.navigate(ImportRoute) { launchSingleTop = true }
                }
            }
            ConfirmArea(Modifier.fillMaxSize()) {
            // While the coach lies over the screen, TalkBack/VoiceOver only reach the coach (UI audit 12.11.).
            val coachOpen = deps.coachOverlay.request.collectAsStateWithLifecycle().value != null
            // The four main screens carry the bars themselves (mini workout bar, tab bar): the bars travel with their
            // screen when another one is pushed over it, instead of vanishing in one frame.
            val tabSwitch = remember { TabSwitch() }
            val tabScope = rememberCoroutineScope()
            val currentEntry by nav.currentBackStackEntryAsState()
            // A tab screen on its way out (under the rising workout, under a pushed screen) keeps what it showed: the mini
            // bar, "running now" and the play buttons change when the user comes back, not underneath the new screen.
            val currentTab = { nav.currentDestination?.let { d -> Tab.entries.firstOrNull { d.hasRoute(it.routeClass) } } }
            val tabScreen: @Composable (Tab, NavBackStackEntry, @Composable (running: Workout?) -> Unit) -> Unit = { tab, entry, content ->
                val isCurrent = currentEntry?.id == entry.id
                val running = heldUnlessCurrent(isCurrent, workoutState.workout)
                TabScreen(tab, isCurrent, tabSwitch, running, deps.clock, onOpenWorkout = { nav.openWorkout() }, onSelect = { t, slot ->
                    tabSwitch.select(t, slot, tabScope, currentTab) { nav.selectTab(it) }
                }) { content(running) }
            }
            val reducedMotion = LocalReducedMotion.current
            AppScaffold(nav, hiddenFromAccessibility = coachOpen, barsHeight = { tabSwitch.barsHeight }) {
                NavHost(
                    nav,
                    startDestination = start,
                    modifier = Modifier.fillMaxSize(),
                    // One motion for the whole app (ScreenMotion, DECISIONS "Bewegung"): deeper = in from the side, the
                    // workout = up from the bottom, tabs swap at once; the back gesture moves the screen with the finger.
                    enterTransition = { ScreenMotion.enter(this, reducedMotion) },
                    exitTransition = { ScreenMotion.exit(this, reducedMotion) },
                    popEnterTransition = { ScreenMotion.popEnter(this, reducedMotion) },
                    popExitTransition = { ScreenMotion.popExit(this, reducedMotion) },
                    predictivePopEnterTransition = { edge -> ScreenMotion.predictivePopEnter(this, edge, reducedMotion) },
                    predictivePopExitTransition = { edge -> ScreenMotion.predictivePopExit(this, edge, reducedMotion) },
                    sizeTransform = null,
                ) {
                    composable<NameRoute> {
                        NameStep(state.profile.name, onNext = { deps.store.setName(it); nav.navigate(AgeRoute) })
                    }
                    composable<AgeRoute> {
                        AgeStep(state.profile.birthYear, deps.today(), onBack = nav::popBackStack) {
                            deps.store.setBirthYear(it)
                            nav.navigate(WeightRoute)
                        }
                    }
                    composable<WeightRoute> {
                        WeightStep(
                            weights = state.weights,
                            unit = state.profile.unit,
                            language = state.language,
                            onUnitChange = deps.store::setUnit,
                            onBack = nav::popBackStack,
                        ) {
                            deps.store.logWeight(it, deps.today())
                            val kg = it
                            deps.data.scope.launch { deps.data.bodyWeights.set(deps.today(), kg) }
                            if (deps.aiFeatures) {
                                nav.navigate(AiRoute)
                            } else {
                                // No AI step without the in-app AI: the weight is the last step.
                                deps.store.completeOnboarding()
                                nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } }
                            }
                        }
                    }
                    composable<AiRoute> {
                        val finish = {
                            deps.store.completeOnboarding()
                            nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } }
                        }
                        ConnectAiScreen(
                            providers = deps.providers,
                            initialProvider = state.providerId,
                            header = { OnboardingHeader(ONBOARDING_STEPS, onBack = nav::popBackStack) },
                            onConnected = { id, key -> deps.store.connectAi(id, key); finish() },
                            onSkip = finish,
                            onUseFuel = { deps.store.useFuel(); finish(); nav.navigate(FuelRoute) },
                        )
                    }

                    composable<StartRoute> { entry ->
                        tabScreen(Tab.START, entry) { running ->
                            val startScope = rememberCoroutineScope()
                            // null until loaded: the cards then leave their "last done" line empty instead of showing
                            // "never trained" for a frame. Cached across entries, so it is there in the first frame.
                            val lastDone by deps.data.templates.lastDone.collectCached(tabSwitch, "lastDone")
                            StartScreen(
                                templates = templates,
                                lastDone = lastDone,
                                today = deps.today(),
                                running = running,
                                onOpenRunning = { nav.openWorkout() },
                                onEndRunning = {
                                    // Ends the running workout (saved, finish flow): the workout screen takes it from there. Runs in the app scope.
                                    deps.data.scope.launch { deps.workout.finish() }
                                    nav.openWorkout()
                                },
                                onNew = { nav.navigate(StartWorkoutRoute) },
                                onExercises = { nav.navigate(ExercisesRoute) },
                                onOpenWorkout = { nav.navigate(WorkoutPlanRoute(it)) },
                                onStartWorkout = { id ->
                                    // Start right from the list (one tap). Main thread: the controller and navigation live there.
                                    startScope.launch {
                                        val template = deps.data.templates.get(id) ?: return@launch
                                        if (deps.workout.startFromTemplate(template)) nav.navigate(WorkoutRoute)
                                    }
                                },
                                share = share,
                                chatInboxCount = if (deps.aiFeatures) chatInbox.items.size else 0,
                                chatInboxFull = deps.aiFeatures && chatInbox.full,
                                onChatInbox = { nav.navigate(ChatInboxRoute) },
                            )
                        }
                    }
                    composable<StartWorkoutRoute> {
                        NewWorkoutScreen(
                            workoutRunning = workoutState.workout != null,
                            share = share,
                            onBack = nav::popBackStack,
                            onCreate = { nav.navigate(TemplateEditorRoute()) { popUpTo(StartRoute) } },
                            onStartEmpty = {
                                deps.workout.startEmpty()
                                nav.navigate(WorkoutRoute) { popUpTo(StartRoute) }
                            },
                            onImport = { nav.navigate(ImportRoute) { popUpTo(StartRoute) } },
                            onEndRunning = { deps.data.scope.launch { deps.workout.finish() }; nav.openWorkout() },
                        )
                    }
                    composable<WorkoutPlanRoute> { entry ->
                        // A saved workout: shown and edited in one screen (autosave), "Start" at the bottom.
                        val id = entry.toRoute<WorkoutPlanRoute>().templateId
                        val scope = rememberCoroutineScope()
                        val lastDone by deps.data.templates.lastDone.collectAsStateWithLifecycle(initialValue = null)
                        val editor = viewModel(key = "plan-$id") {
                            TemplateEditorViewModel(id, deps.data.templates, deps.data.exercises, state.profile.unit, state.language)
                        }
                        val result by picked.result.collectAsStateWithLifecycle()
                        LaunchedEffect(result) {
                            result?.let { editor.onExercisesPicked(it); picked.result.value = null }
                        }
                        TemplateEditorScreen(
                            viewModel = editor,
                            unit = state.profile.unit,
                            language = state.language,
                            lastDone = lastDone?.let { lastDoneText(LocalStrings.current, it[id], deps.today()) }.orEmpty(),
                            workoutRunning = workoutState.workout != null,
                            onClose = nav::popBackStack,
                            // A replace whose picker was left with back must not turn the next add into a replace.
                            onAddExercises = { editor.pendingReplaceKey = null; editor.pendingAlternativeKey = null; nav.navigate(ExercisePickerRoute(single = false)) },
                            onReplaceExercise = { nav.navigate(ExercisePickerRoute(single = true)) },
                            onExerciseDetails = { nav.navigate(ExerciseDetailRoute(it)) },
                            onStart = { template ->
                                scope.launch {
                                    if (deps.workout.startFromTemplate(template)) nav.navigate(WorkoutRoute) { popUpTo(StartRoute) }
                                }
                            },
                            onEndRunning = { deps.data.scope.launch { deps.workout.finish() }; nav.openWorkout() },
                            onShare = { nav.navigate(ShareRoute(id)) },
                            loadLast = { deps.data.workouts.lastPerformance(it, id) },
                            onCoach = if (deps.aiFeatures) ({ deps.openCoachForTemplate(id) }) else null,
                        )
                    }
                    composable<WorkoutRoute> {
                        var pendingReplaceId by rememberSaveable { mutableStateOf<String?>(null) }
                        val result by picked.result.collectAsStateWithLifecycle()
                        LaunchedEffect(result) {
                            val ids = result ?: return@LaunchedEffect
                            picked.result.value = null
                            val replaceId = pendingReplaceId
                            pendingReplaceId = null
                            if (ids.isEmpty()) return@LaunchedEffect
                            // Taken from the relay and handed to the controller without a suspension point in between,
                            // so the pick is neither lost nor applied twice if this screen leaves the composition.
                            deps.workout.addPicked(replaceId) { deps.data.exercises.getAll(ids) }
                        }
                        WorkoutScreen(
                            controller = deps.workout,
                            unit = state.profile.unit,
                            language = state.language,
                            clock = deps.clock,
                            onAddExercises = { pendingReplaceId = null; nav.navigate(ExercisePickerRoute(single = false)) },
                            onReplaceExercise = { pendingReplaceId = it; nav.navigate(ExercisePickerRoute(single = true)) },
                            onExerciseDetails = { nav.navigate(ExerciseDetailRoute(it, readOnly = true)) },
                            onClosed = { nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } } },
                            onMinimize = { if (!nav.popBackStack()) nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } } },
                            onFinished = { id -> nav.navigate(FinishRoute(id)) { popUpTo(StartRoute) } },
                            onCoach = if (deps.aiFeatures) deps::openCoachForRunning else null,
                        )
                    }
                    composable<FinishRoute> { entry ->
                        FinishScreen(
                            workoutId = entry.toRoute<FinishRoute>().workoutId,
                            workouts = deps.data.workouts,
                            awaitFinished = deps.workout::awaitFinished,
                            unit = state.profile.unit,
                            language = state.language,
                            appScope = deps.data.scope,
                            coachSection = deps.finishCoachSection,
                            onSaved = { id -> deps.workoutSavedListeners.toList().forEach { it(id) } },
                            onClose = { nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } } },
                            onReview = { id ->
                                if (deps.aiFeatures) {
                                    deps.openTrainingReview(id)
                                    nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } }
                                    nav.selectTab(Tab.COACH)
                                } else {
                                    // Saved: "Für KI kopieren" with this training; back leads to the workouts.
                                    nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } }
                                    nav.navigate(AiExportRoute(trainingId = id))
                                }
                            },
                            rename = { w, name ->
                                deps.data.workouts.rename(w.id, name)
                                w.templateId?.let { deps.data.templates.rename(it, name) }
                            },
                        )
                    }
                    composable<DayRoute> { entry ->
                        val route = entry.toRoute<DayRoute>()
                        val date = LocalDate.parse(route.date)
                        val photos by deps.data.workouts.photos.collectAsStateWithLifecycle(initialValue = null)
                        val history by deps.data.workouts.history.collectAsStateWithLifecycle(initialValue = null)
                        val weights by deps.data.bodyWeights.entries.collectAsStateWithLifecycle(initialValue = null)
                        // The day's trainings in full (exercises, sets) for the opened cards; reloads after an edit.
                        val dayWorkouts by produceState(emptyMap<String, app.overfit.domain.Workout>(), history, date) {
                            val ids = history.orEmpty().filter { app.overfit.ui.history.localDateTime(it.startedAt).date == date }.map { it.id }
                            value = ids.mapNotNull { id -> deps.data.workouts.getFinished(id)?.workout?.let { id to it } }.toMap()
                        }
                        DayScreen(
                            workouts = dayWorkouts,
                            weights = weights,
                            focusWeight = route.focusWeight,
                            // App scope: leaving the day right after typing must not drop the value.
                            onSetWeight = { kg -> deps.data.scope.launch { deps.data.bodyWeights.set(date, kg) } },
                            onDeleteWeight = { deps.data.scope.launch { deps.data.bodyWeights.delete(date) } },
                            date = date,
                            photos = photos,
                            history = history,
                            unit = state.profile.unit,
                            language = state.language,
                            onBack = nav::popBackStack,
                            onOpenPhoto = { nav.navigate(PhotoViewerRoute(it)) },
                            onOpenWorkout = { nav.navigate(WorkoutDetailRoute(it)) },
                            onAddPhoto = { bytes ->
                                // App scope: leaving the day must not drop a photo that is still being prepared.
                                deps.data.scope.launch {
                                    val jpeg = withContext(Dispatchers.Default) { prepareJpeg(bytes) } ?: return@launch
                                    deps.data.workouts.addPhoto(date, jpeg, dayPhotoTakenAt(date, deps.today(), deps.clock()))
                                }
                            },
                            onRemovePhoto = { id -> deps.data.scope.launch { deps.data.workouts.deletePhoto(id) } },
                            onCoach = if (deps.aiFeatures) ({ deps.openCoachForDay(date) }) else null,
                        )
                    }
                    composable<WorkoutDetailRoute> { entry ->
                        val id = entry.toRoute<WorkoutDetailRoute>().workoutId
                        val chatNotes by deps.chat.notes.notes.collectAsStateWithLifecycle()
                        WorkoutDetailScreen(
                            workoutId = id,
                            chatNotes = chatNotes.filter { it.workoutId == id },
                            workouts = deps.data.workouts,
                            templates = deps.data.templates,
                            unit = state.profile.unit,
                            language = state.language,
                            appScope = deps.data.scope,
                            onBack = nav::popBackStack,
                            onOpenPhoto = { nav.navigate(PhotoViewerRoute(it)) },
                            onTemplateCreated = { nav.navigate(WorkoutPlanRoute(it)) },
                            onShare = { nav.navigate(WorkoutShareRoute(id, withActual = true)) },
                            onCoach = if (deps.aiFeatures) ({ deps.openCoachForTraining(id) }) else null,
                            onAiCopy = if (deps.aiFeatures) null else ({ nav.navigate(AiExportRoute(trainingId = id)) }),
                            onEdit = { nav.navigate(WorkoutEditRoute(id)) },
                            onExerciseDetails = { nav.navigate(ExerciseDetailRoute(it, readOnly = true)) },
                        )
                    }
                    composable<WorkoutEditRoute> { entry ->
                        WorkoutEditScreen(
                            workoutId = entry.toRoute<WorkoutEditRoute>().workoutId,
                            workouts = deps.data.workouts,
                            unit = state.profile.unit,
                            language = state.language,
                            appScope = deps.data.scope,
                            onClose = nav::popBackStack,
                            onExerciseDetails = { nav.navigate(ExerciseDetailRoute(it, readOnly = true)) },
                        )
                    }
                    composable<WorkoutShareRoute> { entry ->
                        val route = entry.toRoute<WorkoutShareRoute>()
                        var withActual by rememberSaveable { mutableStateOf(route.withActual) }
                        ShareScreen(
                            viewModel = viewModel(key = "workout-share-${route.workoutId}-$withActual") {
                                ShareViewModel({ deps.data.workouts.getFinished(route.workoutId)?.workout?.let { ShareMapper.fromWorkout(it, withActual) } }, share.shortCodes)
                            },
                            platform = deps.share,
                            onBack = nav::popBackStack,
                            description = LocalStrings.current.history.shareWorkoutHint,
                            extra = {
                                val h = LocalStrings.current.history
                                Chip(h.withActual, withActual, { withActual = !withActual })
                                Spacer(Modifier.height(Space.s))
                                Text(h.withActualHint(withActual), style = Theme.type.caption, tone = Tone.Muted)
                            },
                            unit = state.profile.unit,
                            language = state.language,
                        )
                    }
                    composable<ExercisesRoute> {
                        val catalog = viewModel { CatalogViewModel(deps.data.exercises) }
                        ExercisesScreen(
                            catalog = catalog,
                            language = state.language,
                            onOpenExercise = { nav.navigate(ExerciseDetailRoute(it.id)) },
                            onNewCustomExercise = { nav.navigate(CustomExerciseRoute(name = catalog.filter.value.query.trim())) },
                            onBack = nav::popBackStack,
                        )
                    }
                    composable<ExerciseDetailRoute> { entry ->
                        val route = entry.toRoute<ExerciseDetailRoute>()
                        val id = route.id
                        ExerciseDetailScreen(
                            readOnly = route.readOnly,
                            viewModel = viewModel { ExerciseViewModel(id, deps.data.exercises) },
                            workouts = deps.data.workouts,
                            unit = state.profile.unit,
                            language = state.language,
                            onBack = nav::popBackStack,
                            onEditCustom = { nav.navigate(CustomExerciseRoute(id = it)) },
                            onCoach = if (deps.aiFeatures) deps::openCoachForExercise else null,
                        )
                    }
                    composable<CustomExerciseRoute> { entry ->
                        val route = entry.toRoute<CustomExerciseRoute>()
                        CustomExerciseScreen(
                            viewModel = viewModel { ExerciseViewModel(route.id.ifEmpty { null }, deps.data.exercises, deps.exerciseAutofill.takeIf { deps.aiFeatures }) },
                            initialName = route.name,
                            language = state.language,
                            onBack = nav::popBackStack,
                            onSaved = { id ->
                                if (route.pick) picked.created.value = id
                                nav.popBackStack()
                            },
                            onPickExisting = { existing ->
                                if (route.pick) {
                                    picked.created.value = existing.id
                                    nav.popBackStack()
                                } else {
                                    nav.navigate(ExerciseDetailRoute(existing.id)) { popUpTo<CustomExerciseRoute> { inclusive = true } }
                                }
                            },
                            autofillPrice = { deps.autofillPrice() },
                        )
                    }
                    composable<TemplateEditorRoute> { entry ->
                        val route = entry.toRoute<TemplateEditorRoute>()
                        val editor = viewModel {
                            TemplateEditorViewModel(
                                route.templateId, deps.data.templates, deps.data.exercises, state.profile.unit, state.language,
                                seed = if (route.seeded) editorSeeds.take() else null,
                            )
                        }
                        val result by picked.result.collectAsStateWithLifecycle()
                        LaunchedEffect(result) {
                            result?.let { editor.onExercisesPicked(it); picked.result.value = null }
                        }
                        TemplateEditorScreen(
                            viewModel = editor,
                            unit = state.profile.unit,
                            language = state.language,
                            onClose = nav::popBackStack,
                            // A new workout opens right after "Save", ready to start (one tap less than via the list).
                            onSaved = { id -> nav.navigate(WorkoutPlanRoute(id)) { popUpTo<TemplateEditorRoute> { inclusive = true } } },
                            loadLast = { deps.data.workouts.lastPerformance(it, null) },
                            // A replace whose picker was left with back must not turn the next add into a replace.
                            onAddExercises = { editor.pendingReplaceKey = null; editor.pendingAlternativeKey = null; nav.navigate(ExercisePickerRoute(single = false)) },
                            onReplaceExercise = { nav.navigate(ExercisePickerRoute(single = true)) },
                            onExerciseDetails = { nav.navigate(ExerciseDetailRoute(it)) },
                        )
                    }
                    composable<ExercisePickerRoute> { entry ->
                        val single = entry.toRoute<ExercisePickerRoute>().single
                        val pickedCreated by picked.created.collectAsStateWithLifecycle()
                        ExercisePickerScreen(
                            catalog = viewModel { CatalogViewModel(deps.data.exercises) },
                            language = state.language,
                            single = single,
                            onBack = nav::popBackStack,
                            onPicked = { ids -> picked.result.value = ids; nav.popBackStack() },
                            onCreate = { query -> nav.navigate(CustomExerciseRoute(name = query, pick = true)) },
                            onDetails = { nav.navigate(ExerciseDetailRoute(it)) },
                            created = pickedCreated,
                            onCreatedConsumed = { picked.created.value = null },
                        )
                    }
                    composable<PhotosRoute> { entry ->
                        tabScreen(Tab.PHOTOS, entry) { _ ->
                            // Cached across entries: the calendar opens with its days in the first frame instead of
                            // fading in from empty on every tab switch.
                            val photos by deps.data.workouts.photos.collectCached(tabSwitch, "photos")
                            val history by deps.data.workouts.history.collectCached(tabSwitch, "history")
                            val viewPref = remember { app.overfit.ui.photos.DiaryViewPref(deps.kv) }
                            val weights by deps.data.bodyWeights.entries.collectCached(tabSwitch, "weights")
                            var showMuscles by rememberSaveable { mutableStateOf(false) }
                            PhotosScreen(
                                weights = weights,
                                onWeightToday = { nav.navigate(DayRoute(deps.today().toString(), focusWeight = true)) },
                                photos = photos,
                                history = history,
                                language = state.language,
                                today = deps.today(),
                                onDay = { nav.navigate(DayRoute(it.toString())) },
                                onCompare = { a, b -> nav.navigate(PhotoCompareRoute(a, b)) },
                                unit = state.profile.unit,
                                listView = viewPref.list,
                                onListViewChange = { viewPref.list = it },
                                onMuscles = { showMuscles = true },
                                onAiCopy = if (deps.aiFeatures) null else ({ nav.navigate(AiExportRoute()) }),
                            )
                            if (showMuscles) {
                                val muscleSets by deps.data.workouts.muscleSets.collectAsStateWithLifecycle(initialValue = null)
                                val periodPref = remember { app.overfit.ui.muscles.MusclePeriodPref(deps.kv) }
                                var period by remember { mutableStateOf(periodPref.period) }
                                app.overfit.ui.muscles.MuscleMapSheet(
                                    rows = muscleSets,
                                    period = period,
                                    today = deps.today(),
                                    weekStart = app.overfit.domain.DiaryCalendar.weekStart(state.language),
                                    onPeriod = { period = it; periodPref.period = it },
                                    onDismiss = { showMuscles = false },
                                )
                            }
                        }
                    }
                    composable<PhotoViewerRoute> { entry ->
                        val id = entry.toRoute<PhotoViewerRoute>().photoId
                        val photos by deps.data.workouts.photos.collectAsStateWithLifecycle(initialValue = null)
                        val history by deps.data.workouts.history.collectAsStateWithLifecycle(initialValue = null)
                        PhotoViewerScreen(
                            photos = photos,
                            history = history,
                            photoId = id,
                            language = state.language,
                            unit = state.profile.unit,
                            platform = deps.share,
                            loadSummary = { deps.data.workouts.summary(it) },
                            loadJpeg = { deps.data.workouts.photoJpeg(it) },
                            onBack = nav::popBackStack,
                            onWorkout = { nav.navigate(WorkoutDetailRoute(it)) },
                            onDelete = { photoId ->
                                deps.data.scope.launch {
                                    deps.data.workouts.deletePhoto(photoId)
                                    withContext(Dispatchers.Main) { nav.popBackStack() }
                                }
                            },
                        )
                    }
                    composable<PhotoCompareRoute> { entry ->
                        val route = entry.toRoute<PhotoCompareRoute>()
                        val photos by deps.data.workouts.photos.collectAsStateWithLifecycle(initialValue = null)
                        PhotoCompareScreen(photos, route.firstId, route.secondId, onBack = nav::popBackStack)
                    }
                    composable<BackupImportRoute> {
                        BackupImportScreen(
                            backup = deps.backup,
                            pending = deps.pendingBackup,
                            workoutRunning = workoutState.workout != null,
                            appScope = deps.data.scope,
                            onBack = nav::popBackStack,
                            onRestored = { nav.navigate(StartRoute) { popUpTo(0) { inclusive = true } } },
                        )
                    }
                    composable<SettingsRoute> { entry ->
                        tabScreen(Tab.PROFILE, entry) { _ ->
                            var exportingBackup by remember { mutableStateOf(false) }
                            var backupExportFailed by remember { mutableStateOf(false) }
                            val pickBackup = rememberFilePicker { bytes ->
                                deps.pendingBackup.value = bytes
                                nav.navigate(BackupImportRoute)
                            }
                            SettingsScreen(
                                state = state,
                                store = deps.store,
                                providers = deps.providers,
                                today = deps.today(),
                                onAbout = { nav.navigate(AboutRoute) },
                                fuelSession = deps.fuelSession,
                                coach = deps.coach,
                                coachPrefs = deps.data.coachChatPrefs,
                                chatFeature = deps.chat,
                                coachNav = app.overfit.ui.settings.CoachSettingsNav(
                                    access = { nav.navigate(CoachAccessRoute) },
                                    fuel = { nav.navigate(FuelRoute) },
                                    profile = { nav.navigate(CoachProfileRoute) },
                                    instructions = { nav.navigate(CoachInstructionsRoute) },
                                    memory = { nav.navigate(CoachMemoryRoute) },
                                    reviews = { nav.navigate(CoachReviewsRoute) },
                                    requestLog = { nav.navigate(RequestLogRoute) },
                                    prompts = { nav.navigate(CoachPromptsRoute) },
                                    chatProvider = { nav.navigate(ChatProviderRoute(it.name)) },
                                    chatNotes = { nav.navigate(ChatNotesRoute) },
                                    story = { nav.navigate(CoachStoryRoute) },
                                ),
                                restAlerts = deps.restAlerts,
                                aiFeatures = deps.aiFeatures,
                                onAiExport = { nav.navigate(AiExportRoute()) },
                                onAiTexts = { nav.navigate(AiPromptTextsRoute) },
                                share = share,
                                exportingBackup = exportingBackup,
                                backupExportFailed = backupExportFailed,
                                onExportBackup = {
                                    exportingBackup = true
                                    backupExportFailed = false
                                    deps.data.scope.launch {
                                        val bytes = try { deps.backup.export() } catch (e: Exception) { null }
                                        withContext(Dispatchers.Main) {
                                            exportingBackup = false
                                            backupExportFailed = bytes == null
                                            if (bytes != null) deps.share.shareBytes(BackupService.fileName(deps.today().toString()), bytes, BackupService.MIME_TYPE)
                                        }
                                    }
                                },
                                onImportBackup = pickBackup,
                                onReset = {
                                    deps.store.resetAll()
                                    deps.providers.fuel.resetAll()
                                    deps.data.scope.launch { deps.workout.discard(keepStructure = false); deps.data.resetAll() }
                                    nav.navigate(NameRoute) { popUpTo(0) { inclusive = true } }
                                },
                            )
                        }
                    }
                    composable<ConnectRoute> {
                        ConnectAiScreen(
                            providers = deps.providers,
                            initialProvider = state.providerId,
                            header = { app.overfit.ui.components.BackHeader(LocalStrings.current.back, nav::popBackStack) },
                            onConnected = { id, key -> deps.store.connectAi(id, key); nav.popBackStack() },
                            onUseFuel = { deps.store.useFuel(); nav.popBackStack(); nav.navigate(FuelRoute) },
                        )
                    }
                    composable<AiCoachRoute> {
                        AiCoachScreen(
                            state = state,
                            providers = deps.providers,
                            chat = deps.chat,
                            onBack = nav::popBackStack,
                            onOwnKey = { nav.navigate(ConnectRoute) },
                            onFuel = { nav.navigate(FuelRoute) },
                            onProvider = { nav.navigate(ChatProviderRoute(it.name)) },
                            onCoachSettings = { nav.navigate(CoachInstructionsRoute) },
                            onDisconnect = deps.store::disconnectAi,
                        )
                    }
                    composable<ChatProviderRoute> { entry ->
                        ChatProviderScreen(
                            provider = ChatProvider.of(entry.toRoute<ChatProviderRoute>().provider),
                            chat = deps.chat,
                            viewModel = viewModel { ChatViewModel(deps.chat, deps.data.scope, deps.clock) },
                            platform = deps.share,
                            today = deps.today(),
                            clock = deps.clock,
                            onBack = nav::popBackStack,
                        )
                    }
                    composable<ChatInboxRoute> {
                        ChatInboxScreen(
                            chat = deps.chat,
                            unit = state.profile.unit,
                            language = state.language,
                            onBack = nav::popBackStack,
                            onEdit = { seed -> editorSeeds.put(seed); nav.navigate(TemplateEditorRoute(seeded = true)) },
                        )
                    }
                    composable<AiExportRoute> { entry ->
                        val route = entry.toRoute<AiExportRoute>()
                        val coachPrefs by deps.data.coachChatPrefs.state.collectAsStateWithLifecycle()
                        app.overfit.ui.export.AiExportScreen(
                            trainingId = route.trainingId.ifEmpty { null },
                            language = state.language,
                            today = deps.today(),
                            person = remember(state.profile, state.weights, coachPrefs.profile) {
                                app.overfit.ui.export.AiExportPerson(state.profile, state.weights, coachPrefs.profile)
                            },
                            prefs = deps.data.aiExportPrefs,
                            load = {
                                withContext(Dispatchers.Default) {
                                    app.overfit.ui.export.AiExportData(deps.data.workouts.allRecords(), deps.data.templates.all())
                                }
                            },
                            onCopy = deps.share::copyText,
                            onShare = deps.share::shareText,
                            onEditTexts = { nav.navigate(AiPromptTextsRoute) },
                            onBack = nav::popBackStack,
                            initialPeriod = app.overfit.export.ExportPeriod.entries.firstOrNull { it.name == route.period },
                        )
                    }
                    composable<AiPromptTextsRoute> {
                        app.overfit.ui.export.AiPromptTextsScreen(
                            language = state.language,
                            prefs = deps.data.aiExportPrefs,
                            coachPrefs = deps.data.coachChatPrefs,
                            latestWeight = app.overfit.domain.latestWeight(state.weights)?.let {
                                app.overfit.domain.Numbers.formatWeight(it.kg, state.profile.unit, state.language) + " " + state.profile.unit.symbol
                            },
                            onBack = nav::popBackStack,
                        )
                    }
                    composable<ChatNotesRoute> { ChatNotesScreen(deps.chat, onBack = nav::popBackStack) }
                    composable<ImportRoute> {
                        ImportScreen(
                            viewModel = viewModel { ImportViewModel(deps.data.importer, share.shortCodes) },
                            share = share,
                            onBack = nav::popBackStack,
                            // Same page as "New workout", pre-filled; saved only with "Save".
                            onImported = { preview ->
                                editorSeeds.put(EditorSeed(preview))
                                nav.popBackStack()
                                nav.navigate(TemplateEditorRoute(seeded = true))
                            },
                        )
                    }
                    composable<ShareRoute> { entry ->
                        val id = entry.toRoute<ShareRoute>().templateId
                        ShareScreen(
                            viewModel = viewModel { ShareViewModel(id, deps.data.templates, share.shortCodes) },
                            platform = deps.share,
                            onBack = nav::popBackStack,
                            unit = state.profile.unit,
                            language = state.language,
                        )
                    }
                    composable<CoachMemoryRoute> { CoachMemoryScreen(deps.coach, onBack = nav::popBackStack) }
                    composable<CoachStoryRoute> {
                        CoachStoryScreen(
                            onClose = nav::popBackStack,
                            autoAdvance = deps.coachStoryAutoAdvance,
                            onTarget = { target ->
                                nav.popBackStack()
                                nav.navigate(
                                    when (target) {
                                        StoryTarget.OwnKey -> ConnectRoute
                                        StoryTarget.Credit -> FuelRoute
                                        StoryTarget.ChatConnections -> AiCoachRoute
                                    },
                                )
                            },
                        )
                    }
                    composable<CoachRoute> { entry ->
                        tabScreen(Tab.COACH, entry) { _ ->
                            // First visit: the story opens once by itself; afterwards only via the title.
                            LaunchedEffect(Unit) {
                                if (!deps.store.coachStorySeen()) {
                                    deps.store.markCoachStorySeen()
                                    nav.navigate(CoachStoryRoute)
                                }
                            }
                            CoachChatHost(deps, state, nav, openedChatId = null)
                        }
                    }
                    composable<CoachOpenChatRoute> { entry ->
                        // An earlier chat, opened from the list: the same chat screen with a back arrow.
                        CoachChatHost(deps, state, nav, openedChatId = entry.toRoute<CoachOpenChatRoute>().chatId)
                    }
                    composable<CoachHistoryRoute> {
                        CoachHistoryScreen(
                            chat = deps.coachChat,
                            onOpen = { id -> nav.navigate(CoachOpenChatRoute(id)) },
                            onBack = nav::popBackStack,
                        )
                    }
                    composable<CoachReviewsRoute> { CoachHomeScreen(deps.coach, coachNav) }
                    composable<CoachChatRoute> { entry ->
                        // No screen of its own any more: hands the chat to the Coach tab and switches there.
                        val route = entry.toRoute<CoachChatRoute>()
                        LaunchedEffect(route) {
                            deps.coachChatRequests.open(ChatOpenRequest(chatId = route.chatId, draft = route.draft))
                            nav.popBackStack()
                            nav.selectTab(Tab.COACH)
                        }
                    }
                    composable<CoachAccessRoute> {
                        CoachAccessScreen(state, deps.store, deps.providers, deps.coach, onBack = nav::popBackStack)
                    }
                    composable<CoachProfileRoute> { CoachProfileScreen(state, deps.data.coachChatPrefs, onBack = nav::popBackStack) }
                    composable<CoachInstructionsRoute> { CoachInstructionsScreen(deps.coach, deps.data.coachChatPrefs, onBack = nav::popBackStack) }
                    composable<CoachPromptsRoute> {
                        CoachPromptsScreen(
                            prompts = { coachPrompts(deps, share) },
                            copy = deps.share::copyText,
                            onUseInChat = { nav.navigate(CoachChatRoute("", it)) },
                            onBack = nav::popBackStack,
                        )
                    }
                    composable<CoachReviewRoute> { entry ->
                        CoachReviewScreen(deps.coach, entry.toRoute<CoachReviewRoute>().reviewId, state.profile.unit, state.language, coachNav)
                    }
                    composable<CoachDemoRoute> { entry ->
                        CoachDemoScreen(deps.coach, entry.toRoute<CoachDemoRoute>().sessionId, state.profile.unit, state.language, coachNav)
                    }
                    composable<AboutRoute> { AboutScreen(deps.versionName, onBack = nav::popBackStack, fuel = deps.fuel) }
                    composable<FuelRoute> {
                        FuelScreen(
                            session = deps.fuelSession,
                            onBack = nav::popBackStack,
                            onLedger = { nav.navigate(LedgerRoute) },
                            onRecovery = { nav.navigate(RecoveryRoute) },
                            fuelActive = state.providerId == ProviderId.FUEL,
                            onRedeemCode = { nav.navigate(RedeemCodeRoute) },
                            distribution = deps.distribution,
                            onRequestLog = { nav.navigate(RequestLogRoute) },
                        )
                    }
                    composable<RequestLogRoute> {
                        app.overfit.ui.fuel.RequestLogScreen(
                            dao = deps.data.database.aiRequestDao(),
                            session = deps.fuelSession,
                            fuelActive = state.providerId == ProviderId.FUEL,
                            clock = deps.clock,
                            onBack = nav::popBackStack,
                        )
                    }
                    composable<RedeemCodeRoute> { RedeemCodeScreen(deps.fuelSession, onBack = nav::popBackStack) }
                    composable<LedgerRoute> { LedgerScreen(deps.fuelSession, onBack = nav::popBackStack) }
                    composable<RecoveryRoute> { RecoveryScreen(deps.fuelSession, onBack = nav::popBackStack, onRestored = {}) }
                }
            }
            // The coach opened from a screen lies over everything (also over the running workout and the tab bar).
            CoachOverlayHost(deps, state, nav, editorSeeds)
            }
        }
    }
}

/** Switches to [tab] like a tap on the tab bar. */
internal fun NavHostController.selectTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** The prompts of the Coach tab in the app language, with the profile line where it belongs. */
internal suspend fun coachPrompts(deps: AppDependencies, share: ShareDependencies): List<app.overfit.coach.PromptEntry> {
    val language = deps.store.state.value.language
    val c = app.overfit.i18n.chatStringsFor(language)
    val today = deps.today()
    val sources = app.overfit.coach.PromptSources(
        contextWithTask = deps.chat.contextText(c, today),
        contextOnly = deps.chat.contextOnly(c, today),
        gem = deps.chat.gemText(c, today),
        createWorkout = app.overfit.ui.share.aiTemplateText(stringsFor(language).share, share.aiProfile()),
    )
    return app.overfit.coach.CoachPromptLibrary.all(coachStringsFor(language).hub, sources)
}

/** Brings the (maximized) workout to the front: back to it if it is on the stack, otherwise open it on top. */
internal fun NavHostController.openWorkout() {
    if (currentDestination?.hasRoute(WorkoutRoute::class) == true) return
    if (!popBackStack(WorkoutRoute, inclusive = false)) navigate(WorkoutRoute) { launchSingleTop = true }
}

/** Holds the navigation host and swallows taps for a moment while one screen replaces another. */
@Composable
private fun AppScaffold(
    nav: NavHostController,
    /** True while a layer (the coach) lies over everything: the screen below is left out of the accessibility tree. */
    hiddenFromAccessibility: Boolean = false,
    /** Height of the bars of the tab screens ([TabSwitch.barsHeight]); read in layout only. */
    barsHeight: () -> Dp = { 0.dp },
    content: @Composable () -> Unit,
) {
    // While a screen change runs, taps are swallowed: a double tap no longer opens a screen twice or pops two screens.
    val visible by nav.visibleEntries.collectAsStateWithLifecycle()
    // Tab switches have no transition (ScreenMotion), so they never block: only a change between other screens does.
    val screens = visible.filter { it.destination !is androidx.navigation.NavGraph }
    val transitioning = screens.size > 1 && !screens.all { e -> Tab.entries.any { e.destination.hasRoute(it.routeClass) } }
    // ...but only for the first moment, not for the whole tail of the spring: by then the new screen is in place and
    // should react. The limit also saves us from a back gesture that is started and then cancelled (edge swipe, app
    // switch with gesture navigation): navigation prepares the previous screen for the back animation and never marks
    // it finished, so without the limit every tap was swallowed until Back was pressed (owner: "nach App-Wechsel
    // stuck, erst Zurück, dann geht es wieder").
    val screenKey = screens.map { it.id }
    var blockExpired by remember(screenKey) { mutableStateOf(false) }
    // The bars of a tab screen (mini bar, tab bar) stay usable during the change when that tab screen is the new
    // current one and lies on top: going forward into a tab (finish saved, workout discarded, onboarding done). Not on
    // the way back to a tab (back, minimize): the leaving screen lies above it until it has slid away, and a tap on the
    // bars would land on its bottom button ("Starten", "Nächsten Satz loggen"). That stays blocked for at most 300 ms.
    val current by nav.currentBackStackEntryAsState()
    val seen = remember { mutableSetOf<String>() }
    val currentId = current?.id
    val returning = remember(currentId) { currentId != null && currentId in seen }
    SideEffect { currentId?.let(seen::add) }
    val barsFree = !returning && current?.destination?.let { d -> Tab.entries.any { d.hasRoute(it.routeClass) } } == true
    LaunchedEffect(screenKey, transitioning) {
        if (transitioning) { delay(ScreenMotion.MAX_BLOCK_MS); blockExpired = true }
    }
    Box(
        Modifier.fillMaxSize().background(Theme.colors.background)
            .then(if (hiddenFromAccessibility) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        content()
        if (transitioning && !blockExpired) Box(
            Modifier.matchParentSize()
                // Leaves the bars at the bottom out when they are free (see above); the height is read in layout.
                .layout { measurable, constraints ->
                    val free = if (barsFree) barsHeight().roundToPx().coerceIn(0, constraints.maxHeight) else 0
                    val height = constraints.maxHeight - free
                    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
                }
                .testTag("nav-transition")
                .pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
                },
        )
    }
}

/**
 * Which tab was on screen last. A tab screen that appears compares itself with it: another tab means the user switched
 * tabs (the content settles in softly and the marker in the bar slides over from there); the same tab means it returns
 * from a screen above it and simply is there.
 */
@Stable
internal class TabSwitch {
    var last: Tab? = null
    /**
     * Height of the bars (mini bar + tab bar) as last measured. The next tab screen starts from it, so its first frame
     * is laid out with the right room at the bottom (it is recreated on every entry); [AppScaffold] keeps it free of
     * the tap blocker.
     */
    var barsHeight by mutableStateOf(0.dp)
    /** Last value of each flow a tab screen shows ([collectCached]), so the tab opens with it instead of loading again. */
    val cache = mutableMapOf<String, Any?>()
    /**
     * Position of the marker in the tab bar (slot index). Shared by the bars of all tab screens, so the marker of the
     * bar that was tapped starts at once and the bar of the new screen takes over mid-way instead of starting again.
     */
    val marker = Animatable(-1f)
    /** The tab that was tapped and is about to open; the bar shows it as current already. */
    var pending by mutableStateOf<Tab?>(null)
    private var job: Job? = null

    /**
     * A tap on [tab] (at [slot] in the bar): the bar answers in the very next frame (marker, colours), the screen
     * follows once the marker is nearly there. Composing a tab screen can take a moment; before, nothing moved until it
     * was done, so the bar felt stuck (owner 3.12.: "brauchen immer einen Moment, eh sie umschalten"). Navigating only
     * then keeps that moment from stopping the marker half-way. [currentTab] is the tab on screen now (null: another
     * screen, e.g. the workout opened from the mini bar meanwhile; then the tap is dropped).
     */
    fun select(tab: Tab, slot: Float, scope: CoroutineScope, currentTab: () -> Tab?, navigate: (Tab) -> Unit) {
        if (tab == (pending ?: currentTab())) return
        job?.cancel()
        pending = tab
        job = scope.launch {
            withFrameNanos { } // the frame that shows the bar with the new tab
            // At most 8 frames (~130 ms): the marker of a spring is close long before it settles.
            var frames = 0
            while (frames < 8 && kotlin.math.abs(marker.value - slot) > 0.15f) { withFrameNanos { }; frames++ }
            val now = currentTab()
            if (now == null || now == tab) { pending = null; return@launch }
            navigate(tab)
            // Cleared by the bar of the new screen once it is the current one (see [settle]): cleared here, the old
            // bar would show its own tab again for the frame until navigation has caught up. Safety net if it never does.
            repeat(6) { withFrameNanos { } }
            if (pending == tab) pending = null
        }
    }

    /** The bar of [screenTab] is the current one: a tap that led here is done. */
    fun settle(screenTab: Tab) {
        if (pending == screenTab) pending = null
    }
}

/**
 * Collects a flow of a tab screen and remembers its last value in [switch]: on the next entry the screen starts with
 * that value in its first frame (and only animates what really changed since), instead of null → loaded with a
 * loading animation on every tab switch. Null until the first value ever.
 */
@Composable
internal fun <T> Flow<T>.collectCached(switch: TabSwitch, key: String): State<T?> {
    @Suppress("UNCHECKED_CAST")
    val state = collectAsStateWithLifecycle(initialValue = switch.cache[key] as T?)
    SideEffect { state.value?.let { switch.cache[key] = it } }
    return state
}

/** [value] while [current]; the value it had when it stopped being current otherwise (a screen on its way out). */
@Composable
internal fun <T> heldUnlessCurrent(current: Boolean, value: T): T {
    val held = remember { arrayOfNulls<Any?>(1).also { it[0] = value } }
    if (current) held[0] = value
    @Suppress("UNCHECKED_CAST")
    return held[0] as T
}

/**
 * One of the four main screens together with its bars: the mini bar of a running, minimized workout and the tab bar.
 * The bars are part of the screen, so they move with it when another screen is pushed over it or the workout rises
 * from the mini bar, and nothing above them jumps.
 */
@Composable
private fun TabScreen(
    tab: Tab,
    /** This screen is the current back stack entry (not one on its way out). */
    isCurrent: Boolean,
    switch: TabSwitch,
    runningWorkout: Workout?,
    clock: () -> Long,
    onOpenWorkout: () -> Unit,
    onSelect: (Tab, slot: Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val from = remember { switch.last?.takeIf { it != tab } }
    // After a tab switch the content comes up from slightly dimmed and slightly small; otherwise it is there at once.
    val settled = remember { Animatable(if (from != null) 0f else 1f) }
    LaunchedEffect(Unit) { settled.animateTo(1f, Motion.snappy()) }
    // "Last tab" is only the one that really became the current screen: a tab composed underneath a back gesture that
    // is then cancelled (preview of the screen below) does not count.
    LifecycleResumeEffect(tab) {
        switch.last = tab
        onPauseOrDispose { }
    }
    val density = LocalDensity.current
    Column(Modifier.fillMaxSize().background(Theme.colors.background)) {
        Box(
            Modifier.weight(1f)
                // The bars keep clear of the system bar themselves and take their own room: the screen above them must
                // not add that again at its bottom, and an open keyboard only needs what the bars do not cover. Starts
                // from the last measured height, so the first frame is already right.
                .consumeWindowInsets(PaddingValues(bottom = switch.barsHeight))
                .graphicsLayer {
                    alpha = 0.5f + 0.5f * settled.value
                    val scale = 0.985f + 0.015f * settled.value
                    scaleX = scale; scaleY = scale
                },
        ) { content() }
        Column(Modifier.onSizeChanged { switch.barsHeight = with(density) { it.height.toDp() } }) {
            // A workout that ends while its bar is shown: the bar sinks away, the screen takes the room.
            RevealNotNull(runningWorkout) { MiniWorkoutBar(it, clock, onOpenWorkout) }
            TabBar(tab, isCurrent, switch, onSelect)
        }
    }
}

/**
 * The tab bar. A grey marker lies behind the current tab; after a switch it slides over from the tab the user came
 * from and the icons change colour as it passes, so the bar shows where you went. The marker is shared by the bars of
 * all tab screens ([TabSwitch.marker]); only the bar of the current screen ([isCurrent]) moves it.
 */
@Composable
private fun TabBar(screenTab: Tab, isCurrent: Boolean, switch: TabSwitch, onSelect: (Tab, slot: Float) -> Unit) {
    val strings = LocalStrings.current
    val c = Theme.colors
    // Without the in-app AI the Coach tab is left out: positions are slots in the shown bar, not enum ordinals.
    val tabs = Tab.visible(app.overfit.ui.components.LocalAiFeatures.current)
    fun slot(tab: Tab) = tabs.indexOf(tab).coerceAtLeast(0).toFloat()
    // A tapped tab is current at once, before its screen is there ([TabSwitch.select]).
    // A bar on its way out keeps the tab it showed last (the one that was tapped), not its own again.
    val current = heldUnlessCurrent(isCurrent, switch.pending ?: screenTab)
    if (isCurrent) SideEffect { switch.settle(screenTab) }
    // Not placed yet (first bar ever): drawn at the current tab right away, not outside the bar for a frame.
    val position = { switch.marker.value.let { if (it < 0f) slot(current) else it } }
    LaunchedEffect(current, isCurrent, tabs.size) {
        if (!isCurrent) return@LaunchedEffect // a bar on its way out leaves the shared marker alone
        val m = switch.marker
        // First bar ever (or the AI tabs changed): the marker simply is there; afterwards it slides.
        if (m.value < 0f || m.value > tabs.size - 1f) m.snapTo(slot(current))
        else m.animateTo(slot(current), Motion.snappy())
    }
    Column(Modifier.fillMaxWidth().background(c.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        Hairline()
        Row(
            Modifier.fillMaxWidth().drawBehind {
                val slot = size.width / tabs.size
                val width = minOf(slot - 16.dp.toPx(), 96.dp.toPx())
                val height = size.height - 12.dp.toPx()
                drawRoundRect(
                    c.surface,
                    topLeft = Offset(slot * position() + (slot - width) / 2, (size.height - height) / 2),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(height / 2),
                )
            },
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEach { tab ->
                val active = tab == current
                // White under the marker, grey away from it. Read while drawing: the bar does not recompose while the
                // marker slides, only the icons redraw.
                val tint = remember(tab, c) {
                    { lerp(c.muted, c.foreground, (1f - kotlin.math.abs(position() - slot(tab))).coerceIn(0f, 1f)) }
                }
                // Icons only, no label underneath (owner 13.12.); the name stays for screen readers.
                val label = tab.label(strings)
                Box(
                    Modifier
                        .weight(1f)
                        .semantics { selected = active; contentDescription = label }
                        .testTag("tab:${tab.name}")
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(tab, slot(tab)) }
                        // Padding inside the clickable: the whole 56 dp box is the target, not just the 24 dp icon.
                        .padding(vertical = Space.m),
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(tab.icon, color = tint)
                }
            }
        }
    }
}
