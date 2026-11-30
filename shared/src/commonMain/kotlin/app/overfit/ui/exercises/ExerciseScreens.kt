package app.overfit.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import app.overfit.ui.coach.DeltaText
import app.overfit.ui.coach.signPrefix
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import app.overfit.data.WorkoutRepository
import app.overfit.domain.Language
import app.overfit.domain.Numbers
import app.overfit.domain.SetValues
import app.overfit.domain.WeightUnit
import app.overfit.domain.WorkoutStats
import app.overfit.ui.components.Hairline
import app.overfit.ui.theme.Theme
import app.overfit.workout.WorkoutFormat
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.overfit.data.CustomExerciseInput
import app.overfit.data.ExerciseRepository
import app.overfit.domain.Equipment
import app.overfit.domain.Exercise
import app.overfit.domain.Muscle
import app.overfit.domain.TrackingType
import app.overfit.i18n.LocalStrings
import app.overfit.ui.components.BackHeader
import app.overfit.ui.components.Icon
import app.overfit.ui.components.HeaderDeleteButton
import app.overfit.ui.components.HeaderIconButton
import app.overfit.ui.components.BigInput
import app.overfit.ui.components.Chip
import app.overfit.ui.components.ExerciseHero
import app.overfit.ui.components.Hint
import app.overfit.ui.components.ListRow
import app.overfit.ui.components.Panel
import app.overfit.ui.components.PanelItem
import app.overfit.ui.components.PrimaryButton
import app.overfit.ui.components.RowInput
import app.overfit.ui.components.Screen
import app.overfit.ui.components.SectionTitle
import app.overfit.ui.components.Text
import app.overfit.ui.components.Title
import app.overfit.ui.components.Tone
import app.overfit.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import app.overfit.ai.ExerciseAutofill
import app.overfit.ai.ExerciseSuggestion
import app.overfit.coach.CoachErrorKind
import app.overfit.coach.CoachException
import app.overfit.domain.ExerciseSearch
import app.overfit.i18n.LocalExerciseFormStrings
import app.overfit.ui.components.MultilineInput
import app.overfit.ui.components.AnimatedItems
import app.overfit.ui.components.Appear
import app.overfit.ui.components.Reveal
import app.overfit.ui.components.RevealNotNull
import app.overfit.ui.components.Stat
import app.overfit.ui.components.StatGrid
import app.overfit.ui.components.Swap
import app.overfit.ui.components.rememberHaptics
import app.overfit.ui.theme.Motion
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Loads one exercise and applies changes (settings, custom edits, delete); for the form also AI autofill and "Did you mean …?". */
class ExerciseViewModel(
    private val id: String?,
    private val repository: ExerciseRepository,
    private val autofill: ExerciseAutofill? = null,
) : ViewModel() {
    /** null while loading (or for a new custom exercise). */
    private val _exercise = MutableStateFlow<Exercise?>(null)
    val exercise: StateFlow<Exercise?> = _exercise.asStateFlow()
    private val _loaded = MutableStateFlow(id == null)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    /** A new custom exercise (no id yet). */
    val isNew: Boolean get() = id == null

    init {
        if (id != null) viewModelScope.launch {
            _exercise.value = repository.get(id)
            _loaded.value = true
        }
    }

    /** Active catalogue as search index ("Did you mean …?"); loaded on first use. */
    private val _index = MutableStateFlow<List<ExerciseSearch.Indexed>>(emptyList())
    private var indexLoaded = false

    fun loadIndex() {
        if (indexLoaded) return
        indexLoaded = true
        viewModelScope.launch { _index.value = ExerciseSearch.index(repository.getActive()) }
    }

    /** Up to three existing exercises that look like [name] (empty for short names and when editing). */
    fun similar(name: String): List<Exercise> {
        val q = name.trim()
        if (id != null || q.length < 3) return emptyList()
        val index = _index.value
        if (index.isEmpty()) return emptyList()
        return ExerciseSearch.search(index, ExerciseSearch.Filter(query = q)).take(3)
    }
    val indexVersion: StateFlow<List<ExerciseSearch.Indexed>> = _index.asStateFlow()

    val aiAvailable: Boolean get() = autofill?.available == true
    /** False while the in-app AI is hidden: no coach icon in the form. */
    val autofillOffered: Boolean get() = autofill != null

    sealed interface AutofillState {
        data object Idle : AutofillState
        data object Loading : AutofillState
        data object Done : AutofillState
        data class Failed(val kind: CoachErrorKind) : AutofillState
    }

    private val _autofillState = MutableStateFlow<AutofillState>(AutofillState.Idle)
    val autofillState: StateFlow<AutofillState> = _autofillState.asStateFlow()

    /** Latest AI answer, taken over by the form once ([consumeSuggestion]). */
    private val _suggestion = MutableStateFlow<ExerciseSuggestion?>(null)
    val suggestion: StateFlow<ExerciseSuggestion?> = _suggestion.asStateFlow()

    fun autofill(name: String, language: Language) {
        val ai = autofill ?: return
        if (name.isBlank() || _autofillState.value == AutofillState.Loading) return
        _autofillState.value = AutofillState.Loading
        viewModelScope.launch {
            _autofillState.value = try {
                _suggestion.value = ai.fill(name, language)
                AutofillState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: CoachException) {
                AutofillState.Failed(e.kind)
            } catch (_: Exception) {
                AutofillState.Failed(CoachErrorKind.SERVER)
            }
        }
    }

    fun consumeSuggestion() { _suggestion.value = null }

    fun saveSettings(trackingType: TrackingType, restSec: Int?, done: () -> Unit) {
        val current = _exercise.value ?: return
        viewModelScope.launch { repository.updateSettings(current.id, trackingType, restSec); done() }
    }

    fun saveCustom(input: CustomExerciseInput, done: (String) -> Unit) {
        viewModelScope.launch {
            val savedId = if (id == null) repository.createCustom(input) else id.also { repository.updateCustom(it, input) }
            done(savedId)
        }
    }

    fun delete(done: (ExerciseRepository.DeleteResult) -> Unit) {
        val current = _exercise.value ?: return
        viewModelScope.launch { done(repository.deleteCustom(current.id)) }
    }
}

/**
 * Details of an exercise (no instructions: image, name, muscles). Tracking type and rest time are
 * editable for catalogue exercises too; custom exercises can be edited and deleted.
 */
@Composable
fun ExerciseDetailScreen(
    viewModel: ExerciseViewModel,
    onBack: () -> Unit,
    onEditCustom: (String) -> Unit,
    workouts: WorkoutRepository,
    unit: WeightUnit,
    language: Language,
    /** Opened from a running workout: no editing (tracking, rest time, edit/delete), so nothing under the workout changes. */
    readOnly: Boolean = false,
    /** Coach icon: opens the coach over this screen with this exercise attached (null = no icon). */
    onCoach: ((exerciseId: String, name: String) -> Unit)? = null,
) {
    val t = LocalStrings.current
    val haptics = rememberHaptics()
    val exercise by viewModel.exercise.collectAsStateWithLifecycle()
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    LaunchedEffect(loaded, exercise) { if (loaded && exercise == null) onBack() }
    // The screen (background, back button) is there at once; the body fades in when the exercise is read.
    val loadedExercise = exercise

    var tracking by remember(loadedExercise?.id, loadedExercise?.trackingType) { mutableStateOf(loadedExercise?.trackingType ?: TrackingType.WEIGHT_REPS) }
    var rest by remember(loadedExercise?.id, loadedExercise?.defaultRestSec) { mutableStateOf(loadedExercise?.defaultRestSec?.toString().orEmpty()) }
    // "Save" only floats in when tracking or rest differ from what is stored.
    val changed = loadedExercise != null && !loadedExercise.isCustom &&
        (tracking != loadedExercise.trackingType || rest.toIntOrNull() != loadedExercise.defaultRestSec)

    Screen(
        scroll = true,
        header = {
            val e = loadedExercise
            BackHeader(t.back, onBack, coach = if (e != null && onCoach != null && !readOnly) ({ onCoach(e.id, e.name) }) else null) {
                if (e != null && e.isCustom && !readOnly) {
                    HeaderIconButton(Icon.Edit, t.edit, { onEditCustom(e.id) })
                    HeaderDeleteButton(t.delete, onConfirm = { viewModel.delete { haptics.confirm(); onBack() } })
                }
            }
        },
        // Kept (empty) while nothing changed, so the layout does not switch when the button floats in.
        footer = if (readOnly) null else ({
            Appear(changed) {
                PrimaryButton(t.save, { viewModel.saveSettings(tracking, rest.toIntOrNull()) { haptics.confirm(); onBack() } })
            }
        }),
    ) {
        Swap(loadedExercise, Modifier.fillMaxWidth(), contentKey = { it?.id }) { e ->
            if (e != null) Column(Modifier.fillMaxWidth()) {
                ExerciseDetailBody(e, tracking, { tracking = it }, rest, { rest = it }, readOnly, workouts, unit, language)
            }
        }
    }
}

@Composable
private fun ColumnScope.ExerciseDetailBody(
    e: Exercise,
    tracking: TrackingType,
    onTracking: (TrackingType) -> Unit,
    rest: String,
    onRest: (String) -> Unit,
    readOnly: Boolean,
    workouts: WorkoutRepository,
    unit: WeightUnit,
    language: Language,
) {
    val t = LocalStrings.current
    run {
        ExerciseHero(e)
        Spacer(Modifier.height(Space.l))
        Title(e.name)
        Spacer(Modifier.height(Space.s))
        if (e.primaryMuscles.isNotEmpty()) Text(e.primaryMuscles.joinToString { t.muscle(it) }, tone = Tone.Muted)
        if (e.secondaryMuscles.isNotEmpty()) {
            Text(t.alsoTrains(e.secondaryMuscles.joinToString { t.muscle(it) }), tone = Tone.Faint)
        }
        e.equipment?.let { Text(t.equipmentName(it), tone = Tone.Faint) }
        e.note?.let {
            Spacer(Modifier.height(Space.m))
            Text(it)
        }

        if (!readOnly) {
            SectionTitle(t.tracking)
            Panel {
                if (e.isCustom) {
                    PanelItem { Text(t.trackingName(e.trackingType)) }
                    e.defaultRestSec?.let { ListRow(t.restTime, it.toString()) }
                } else {
                    PanelItem { TrackingChooser(tracking, onTracking) }
                    ListRow(t.restTime) {
                        RowInput(rest, { onRest(it.filter(Char::isDigit).take(4)) }, onCommit = {}, keyboardType = KeyboardType.Number)
                    }
                }
            }
        }

        ExerciseProgress(e, workouts, unit, language)
    }
}

/** "Progress": best values and the last workouts with this exercise; slides in once the history is read. */
@Composable
private fun ExerciseProgress(e: Exercise, workouts: WorkoutRepository, unit: WeightUnit, language: Language) {
    val rows by remember(e.id) { workouts.exerciseSets(e.id) }.collectAsStateWithLifecycle(initialValue = null)
    RevealNotNull(rows, Modifier.fillMaxWidth()) { list ->
        Column(Modifier.fillMaxWidth()) { ExerciseProgressBody(e, list, unit, language) }
    }
}

@Composable
private fun ColumnScope.ExerciseProgressBody(
    e: Exercise,
    list: List<app.overfit.data.db.ExerciseSetRow>,
    unit: WeightUnit,
    language: Language,
) {
    val t = LocalStrings.current
    val h = t.history
    SectionTitle(h.progress)
    if (list.isEmpty()) {
        Text(h.progressEmpty, tone = Tone.Muted)
        return
    }
    val type = e.trackingType
    fun kg(v: Double) = "${Numbers.formatWeight(v, unit, language)} ${unit.symbol}"
    val bests = WorkoutStats.bests(list.map { SetValues(it.weightKg, it.reps, it.durationSec) }, type)
    Text(h.bests, style = Theme.type.caption, tone = Tone.Muted)
    Spacer(Modifier.height(Space.s))
    // Two tiles per row instead of one full-width row per number: half the height, the numbers come first.
    StatGrid(
        listOfNotNull(
            bests.maxWeightKg?.let { Stat(h.maxWeight, kg(it)) },
            bests.bestE1rmKg?.let { Stat(h.bestE1rm, kg(it)) },
            bests.maxReps?.let { Stat(h.maxReps, "$it ${t.repsUnit}") },
            bests.maxDurationSec?.let { Stat(h.longestTime, Numbers.formatDuration(it)) },
        ),
    )

    Spacer(Modifier.height(Space.l))
    Text(h.recentWorkouts, style = Theme.type.caption, tone = Tone.Muted)
    val allSessions = list.groupBy { it.sessionId }.values.take(11)
    fun metric(sets: List<app.overfit.data.db.ExerciseSetRow>): Double? {
        val b = WorkoutStats.bests(sets.map { SetValues(it.weightKg, it.reps, it.durationSec) }, type)
        return when (type) {
            TrackingType.WEIGHT_REPS -> b.bestE1rmKg
            TrackingType.REPS -> b.maxReps?.toDouble()
            TrackingType.TIME, TrackingType.WEIGHT_TIME -> b.maxDurationSec?.toDouble()
        }
    }
    Spacer(Modifier.height(Space.s))
    Panel { allSessions.take(10).forEachIndexed { index, sets ->
        val delta = metric(sets)?.let { cur -> allSessions.getOrNull(index + 1)?.let(::metric)?.let { cur - it } }
        val ordered = sets.sortedBy { it.position }
        val values = ordered.map { SetValues(it.weightKg, it.reps, it.durationSec) }
        val e1rm = if (type == TrackingType.WEIGHT_REPS) WorkoutStats.bests(values, type).bestE1rmKg else null
        val date = t.date(Instant.fromEpochMilliseconds(ordered.first().startedAt).toLocalDateTime(TimeZone.currentSystemDefault()).date)
        val text = values.map { WorkoutFormat.values(it, type, unit, language, t) }.filter { it.isNotEmpty() }.joinToString(" · ")
        PanelItem {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(date, Modifier.weight(1f), tone = Tone.Muted)
                    if (e1rm != null) Text(h.e1rmShort(kg(e1rm)), style = Theme.type.caption, tone = Tone.Muted)
                    if (delta != null) {
                        val text = signPrefix(delta) + when (type) {
                            TrackingType.WEIGHT_REPS -> "${Numbers.formatWeight(kotlin.math.abs(delta), unit, language)} ${unit.symbol}"
                            TrackingType.REPS -> "${kotlin.math.abs(delta).toInt()} ${t.repsUnit}"
                            else -> "${kotlin.math.abs(delta).toInt()} s"
                        }
                        Spacer(Modifier.width(Space.s))
                        DeltaText(text, delta)
                    }
                }
                Text(text)
            }
        }
    } }
}

/**
 * Create ([id] = null) or edit a custom exercise. Only the name is needed; "Fill in with AI" suggests tracking type,
 * muscles, equipment, rest and a short note, all editable before saving. For new exercises similar catalogue entries
 * are offered first ("Did you mean …?", [onPickExisting]) so no duplicates are created.
 */
@Composable
fun CustomExerciseScreen(
    viewModel: ExerciseViewModel,
    initialName: String,
    language: Language,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onPickExisting: ((Exercise) -> Unit)? = null,
    /**
     * Estimated price of one "fill in" ("≈ 0,1 ct", "eigener Schlüssel"); asked only when the user opens the coach
     * sheet. Null = no price (no access).
     */
    autofillPrice: suspend () -> String? = { null },
) {
    val t = LocalStrings.current
    val f = LocalExerciseFormStrings.current
    var coachSheet by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val existing by viewModel.exercise.collectAsStateWithLifecycle()
    // The screen (background, ✕) is there at once; when editing, the form fades in once the exercise is read.
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()

    val e = existing
    var name by rememberSaveable(e?.id) { mutableStateOf(e?.name ?: initialName) }
    var tracking by rememberSaveable(e?.id) { mutableStateOf(e?.trackingType ?: TrackingType.WEIGHT_REPS) }
    var primary by rememberSaveable(e?.id) { mutableStateOf(MuscleKeys.of(e?.primaryMuscles.orEmpty())) }
    var secondary by rememberSaveable(e?.id) { mutableStateOf(MuscleKeys.of(e?.secondaryMuscles.orEmpty())) }
    var equipment by rememberSaveable(e?.id) { mutableStateOf(e?.equipment) }
    var rest by rememberSaveable(e?.id) { mutableStateOf(e?.defaultRestSec?.toString().orEmpty()) }
    var note by rememberSaveable(e?.id) { mutableStateOf(e?.note.orEmpty()) }

    val autofillState by viewModel.autofillState.collectAsStateWithLifecycle()
    val suggestion by viewModel.suggestion.collectAsStateWithLifecycle()
    LaunchedEffect(suggestion) {
        val s = suggestion ?: return@LaunchedEffect
        tracking = s.trackingType
        primary = MuscleKeys.of(s.primary)
        secondary = MuscleKeys.of(s.secondary)
        equipment = s.equipment
        s.restSec?.let { rest = it.toString() }
        s.note?.let { note = it }
        viewModel.consumeSuggestion()
    }
    // Felt once when the coach's answer arrives (not again after a recomposition with the same state).
    var lastAutofill by remember { mutableStateOf(autofillState) }
    LaunchedEffect(autofillState) {
        if (lastAutofill == ExerciseViewModel.AutofillState.Loading) when (autofillState) {
            ExerciseViewModel.AutofillState.Done -> haptics.confirm()
            is ExerciseViewModel.AutofillState.Failed -> haptics.reject()
            else -> Unit
        }
        lastAutofill = autofillState
    }
    val index by viewModel.indexVersion.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (e == null) viewModel.loadIndex() }
    // Debounced, so "Did you mean …?" does not breathe with every letter typed.
    var similar by remember { mutableStateOf(emptyList<Exercise>()) }
    LaunchedEffect(name, index) {
        val next = viewModel.similar(name)
        if (next.map { it.id } == similar.map { it.id }) return@LaunchedEffect
        if (similar.isNotEmpty()) delay(SIMILAR_DEBOUNCE_MS)
        similar = next
    }
    // New exercise with an empty name: the name is the only required field, so it gets the keyboard right away.
    val nameFocus = remember { FocusRequester() }
    LaunchedEffect(loaded) {
        if (loaded && viewModel.isNew && name.isEmpty()) {
            try { nameFocus.requestFocus() } catch (_: IllegalStateException) { }
        }
    }

    Screen(
        scroll = true,
        // The one way into the AI here too: the coach icon (no "Fill in with AI" row any more, Fabian 8.11.).
        // The form rises from the bottom as a layer of its own (ScreenMotion): it closes with ✕.
        header = { BackHeader(t.back, onBack, coach = if (viewModel.autofillOffered) ({ coachSheet = true }) else null, icon = Icon.Close) },
        footer = {
            PrimaryButton(t.save, {
                val input = CustomExerciseInput(
                    name = name,
                    trackingType = tracking,
                    restSec = rest.toIntOrNull(),
                    primary = MuscleKeys.parse(primary),
                    equipment = equipment,
                    secondary = MuscleKeys.parse(secondary),
                    note = note,
                )
                viewModel.saveCustom(input) { haptics.confirm(); onSaved(it) }
            }, enabled = name.isNotBlank())
        },
    ) {
        Swap(loaded, Modifier.fillMaxWidth()) { ready ->
            if (ready) Column(Modifier.fillMaxWidth()) {
                Text(if (e == null) t.newCustomExercise else t.editCustomExercise, tone = Tone.Muted)
                Spacer(Modifier.height(Space.s))
                BigInput(name, { name = it.take(60) }, t.exerciseNamePlaceholder, Modifier.fillMaxWidth().focusRequester(nameFocus))

                Spacer(Modifier.height(Space.m))
                // What the coach did (filling, done, failed); nothing until the user asked for it. One text fades into the next.
                Swap(autofillState, Modifier.fillMaxWidth()) { st ->
                    when (st) {
                        ExerciseViewModel.AutofillState.Loading -> Hint(f.aiFilling)
                        ExerciseViewModel.AutofillState.Done -> Hint(f.aiFilled)
                        is ExerciseViewModel.AutofillState.Failed -> Hint(f.aiError(st.kind))
                        else -> Unit
                    }
                }

                RevealNotNull(similar.takeIf { it.isNotEmpty() && onPickExisting != null }, Modifier.fillMaxWidth()) { list ->
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle(f.didYouMean)
                        Text(f.didYouMeanHint, style = Theme.type.caption, tone = Tone.Muted)
                        AnimatedItems(list, key = { it.id }) { _, candidate ->
                            ExerciseRow(candidate, language, selected = null) { onPickExisting?.invoke(candidate) }
                        }
                    }
                }

                SectionTitle(t.tracking)
                Panel { PanelItem { TrackingChooser(tracking) { tracking = it } } }

                SectionTitle(f.primaryMuscles)
                Panel {
                    PanelItem {
                        MultiChoiceChips(Muscle.entries, MuscleKeys.parse(primary), { t.muscle(it) }) { m ->
                            val list = MuscleKeys.parse(primary)
                            primary = MuscleKeys.of(if (m in list) list - m else list + m)
                            if (m !in list) secondary = MuscleKeys.of(MuscleKeys.parse(secondary) - m)
                        }
                    }
                }

                SectionTitle(f.secondaryMuscles)
                Panel {
                    PanelItem {
                        // Every muscle keeps its place; a primary one is dimmed (no reflow when a primary muscle is chosen).
                        // Tapping it anyway moves it from primary to secondary.
                        val primaryList = MuscleKeys.parse(primary)
                        MultiChoiceChips(Muscle.entries, MuscleKeys.parse(secondary), { t.muscle(it) }, dimmed = { it in primaryList }) { m ->
                            val list = MuscleKeys.parse(secondary)
                            if (m in primaryList) primary = MuscleKeys.of(primaryList - m)
                            secondary = MuscleKeys.of(if (m in list) list - m else list + m)
                        }
                    }
                }

                SectionTitle(t.equipment)
                Panel { PanelItem { ChoiceChips(Equipment.entries, equipment, { t.equipmentName(it) }) { equipment = it } } }

                Spacer(Modifier.height(Space.m))
                Panel {
                    ListRow(t.restTime) {
                        RowInput(rest, { rest = it.filter(Char::isDigit).take(4) }, onCommit = {}, keyboardType = KeyboardType.Number)
                    }
                }

                SectionTitle(f.note)
                MultilineInput(note, { note = it.take(500) }, f.notePlaceholder, minHeight = 64.dp)
            }
        }
    }
    CoachFillSheet(
        visible = coachSheet,
        name = name,
        available = viewModel.aiAvailable,
        loading = autofillState == ExerciseViewModel.AutofillState.Loading,
        price = autofillPrice,
        onFill = { coachSheet = false; viewModel.autofill(name, language) },
        onDismiss = { coachSheet = false },
    )
}

/**
 * The coach for a new exercise: what it fills in, the estimated price, and one explicit "Fill in · ≈ x ct". Nothing is
 * sent before that tap. Without AI access it says how to get one.
 */
@Composable
private fun CoachFillSheet(
    visible: Boolean,
    name: String,
    available: Boolean,
    loading: Boolean,
    price: suspend () -> String?,
    onFill: () -> Unit,
    onDismiss: () -> Unit,
) {
    val f = LocalExerciseFormStrings.current
    val t = LocalStrings.current
    var priceText by remember { mutableStateOf<String?>(null) }
    // The button waits for the price: nothing is sent before the user could see what it costs.
    var priceLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible && available) {
            priceLoaded = false
            priceText = try { price() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
            priceLoaded = true
        }
    }
    app.overfit.ui.components.BottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        closeLabel = t.back,
        footer = if (available) ({
            PrimaryButton(
                priceText?.let(f.aiFillConfirm) ?: f.aiFill,
                onFill,
                enabled = name.isNotBlank() && !loading && priceLoaded,
                modifier = Modifier.fillMaxWidth().testTag("exercise:coach-fill"),
            )
        }) else null,
    ) {
        Title(f.aiFill)
        Spacer(Modifier.height(Space.s))
        Text(if (available) f.aiFillHint else f.aiNoAccess, tone = Tone.Muted)
        Reveal(available && name.isBlank()) {
            Column {
                Spacer(Modifier.height(Space.s))
                Text(f.aiNeedName, style = Theme.type.caption, tone = Tone.Muted)
            }
        }
    }
}

/** Pause before a changed "Did you mean …?" list replaces the shown one (typing debounce, not an animation). */
private const val SIMILAR_DEBOUNCE_MS = 250L

/** Muscle lists as comma-separated keys, so they survive in rememberSaveable on every platform. */
internal object MuscleKeys {
    fun of(list: List<Muscle>): String = list.distinct().joinToString(",") { it.key }
    fun parse(keys: String): List<Muscle> = keys.split(',').mapNotNull { Muscle.fromKey(it) }
}

/** Multiple choice: tapping toggles. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> MultiChoiceChips(
    options: List<T>,
    selected: List<T>,
    label: (T) -> String,
    dimmed: (T) -> Boolean = { false },
    onToggle: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        options.forEach { option ->
            val alpha by animateFloatAsState(if (dimmed(option)) DIMMED_ALPHA else 1f, Motion.snappy(), label = "chipDim")
            // Read while drawing: dimming never recomposes the chips.
            Chip(label(option), option in selected, { onToggle(option) }, Modifier.graphicsLayer { this.alpha = alpha })
        }
    }
}

private const val DIMMED_ALPHA = 0.4f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackingChooser(selected: TrackingType, onChange: (TrackingType) -> Unit) {
    val t = LocalStrings.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        TrackingType.entries.forEach { type -> Chip(t.trackingName(type), type == selected, { onChange(type) }) }
    }
}

/** Single choice with "none" by tapping the selected chip again. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceChips(options: List<T>, selected: T?, label: (T) -> String, onChange: (T?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        options.forEach { option -> Chip(label(option), option == selected, { onChange(if (option == selected) null else option) }) }
    }
}
