package app.overfit.ui.export

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.overfit.coach.AthleteProfile
import app.overfit.coach.CoachChatPrefsStore
import app.overfit.data.WorkoutRecord
import app.overfit.domain.Language
import app.overfit.domain.Template
import app.overfit.export.AiExport
import app.overfit.export.AiExportInput
import app.overfit.export.AiExportPrefs
import app.overfit.export.ExportPeriod
import app.overfit.export.ExportTask
import app.overfit.i18n.AiExportStrings
import app.overfit.i18n.LocalStrings
import app.overfit.i18n.aiExportStringsFor
import app.overfit.ui.components.BackHeader
import app.overfit.ui.components.Chip
import app.overfit.ui.components.FloatingCard
import app.overfit.ui.components.Hint
import app.overfit.ui.components.Icon
import app.overfit.ui.components.HeaderIconButton
import app.overfit.ui.components.LineIcon
import app.overfit.ui.components.MenuItem
import app.overfit.ui.components.MultilineInput
import app.overfit.ui.components.PrimaryButton
import app.overfit.ui.components.Reveal
import app.overfit.ui.components.Screen
import app.overfit.ui.components.SectionTitle
import app.overfit.ui.components.SmallButton
import app.overfit.ui.components.Swap
import app.overfit.ui.components.Text
import app.overfit.ui.components.Title
import app.overfit.ui.components.Tone
import app.overfit.ui.components.rememberHaptics
import app.overfit.ui.theme.Space
import app.overfit.ui.theme.Theme
import kotlinx.coroutines.delay

/** Trainings and saved workouts, loaded once when the screen opens. */
class AiExportData(val records: List<WorkoutRecord>, val templates: List<Template>)

/** Everything about the user that goes into "Über mich" and the role (read when the screen opens). */
class AiExportPerson(
    val profile: app.overfit.domain.Profile,
    val weights: List<app.overfit.domain.WeightEntry>,
    val athlete: AthleteProfile,
)

/**
 * "Für KI kopieren" (30.11.): period and task as chips, below them the complete prompt exactly as it is copied, and one
 * "Copy prompt" button. Opened from a training ([trainingId], period "This training") or for the last weeks.
 * Nothing is sent anywhere: the user pastes the text into ChatGPT, Claude or Gemini.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiExportScreen(
    trainingId: String?,
    language: Language,
    today: kotlinx.datetime.LocalDate,
    person: AiExportPerson,
    prefs: AiExportPrefs,
    load: suspend () -> AiExportData,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onEditTexts: () -> Unit,
    onBack: () -> Unit,
    initialPeriod: ExportPeriod? = null,
) {
    val s = aiExportStringsFor(language)
    val settings by prefs.state.collectAsState()
    val data by produceState<AiExportData?>(null) { value = load() }
    val periods = ExportPeriod.entries.filter { it != ExportPeriod.TRAINING || trainingId != null }
    var period by rememberSaveable {
        mutableStateOf(initialPeriod?.takeIf { it in periods } ?: if (trainingId != null) ExportPeriod.TRAINING else ExportPeriod.FOUR_WEEKS)
    }
    var task by rememberSaveable { mutableStateOf(if (trainingId != null) ExportTask.REVIEW else ExportTask.PROGRESS) }
    var custom by remember { mutableStateOf(settings.customTask) }
    val role = settings.role ?: s.defaultRole
    val taskText = if (task == ExportTask.CUSTOM) custom else s.task(task)

    // An own question that is still empty: nothing to copy yet (a prompt without its question is useless).
    val missingQuestion = task == ExportTask.CUSTOM && custom.isBlank()
    val built = remember(data, period, taskText, role, person, language, today) {
        data?.let { d -> build(d, trainingId, period, taskText, role, person, language, today, s) }
    }
    val ready = built != null && !missingQuestion
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(3000); copied = false } }
    val haptics = rememberHaptics()

    Screen(
        scroll = true,
        header = {
            BackHeader(
                LocalStrings.current.back, onBack,
                menu = listOf(MenuItem(s.editTexts, onClick = onEditTexts)),
            ) {
                HeaderIconButton(Icon.Share, s.share, { if (ready) built?.let { onShare(it.text) } })
            }
        },
        footer = {
            PrimaryButton(
                if (copied) s.copied else s.copy,
                onClick = {
                    val text = built?.text?.takeIf { ready } ?: return@PrimaryButton
                    onCopy(text)
                    haptics.confirm()
                    copied = true
                },
                enabled = ready,
                icon = if (copied) Icon.Check else null,
                modifier = Modifier.fillMaxWidth().testTag("ai:copy-button"),
            )
        },
    ) {
        Title(s.title)
        Spacer(Modifier.height(Space.s))
        Text(s.intro, tone = Tone.Muted)

        SectionTitle(s.periodTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            periods.forEach { p -> Chip(s.period(p), p == period, onClick = { period = p }, Modifier.testTag("ai:period:${p.name}")) }
        }

        SectionTitle(s.taskTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            ExportTask.entries.forEach { t -> Chip(s.taskLabel(t), t == task, onClick = { task = t }, Modifier.testTag("ai:task:${t.name}")) }
        }
        Reveal(task == ExportTask.CUSTOM) {
            Column {
                Spacer(Modifier.height(Space.s))
                MultilineInput(
                    custom,
                    { custom = it.take(app.overfit.export.AiExportSettings.TEXT_MAX); prefs.setCustomTask(custom) },
                    s.customPlaceholder,
                    Modifier.testTag("ai:custom"),
                )
                Reveal(missingQuestion) { Hint(s.customMissing) }
            }
        }

        SectionTitle(s.previewTitle)
        Swap(built == null, Modifier.fillMaxWidth()) { loading ->
            if (loading) {
                Spacer(Modifier.fillMaxWidth().heightIn(min = 160.dp).background(Theme.colors.surface, app.overfit.ui.components.PanelShape))
            } else {
                // One text per section: three months are tens of thousands of characters, and one giant text node
                // lays out slowly (and can exceed the maximum drawing height).
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Theme.colors.surface, app.overfit.ui.components.PanelShape)
                        .padding(Space.m)
                        .testTag("ai:preview"),
                    verticalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    previewBlocks(built?.text.orEmpty()).forEach { Text(it, style = Theme.type.caption) }
                }
            }
        }
        Hint(built?.let { s.stats(it.text.length, it.trainings) } ?: " ")
        Hint(s.pasteHint)
    }
}

private class Built(val text: String, val trainings: Int)

/** The prompt split at its blank lines (sections and trainings); together they show exactly the copied text. */
private fun previewBlocks(text: String): List<String> = text.trimEnd().split("\n\n")

private fun build(
    d: AiExportData,
    trainingId: String?,
    period: ExportPeriod,
    task: String,
    role: String,
    person: AiExportPerson,
    language: Language,
    today: kotlinx.datetime.LocalDate,
    s: AiExportStrings,
): Built {
    val trainings = AiExport.trainings(d.records, period, trainingId, today)
    val input = AiExportInput(
        profile = person.profile,
        weights = person.weights,
        athlete = person.athlete,
        language = language,
        today = today,
        period = period,
        trainings = trainings,
        plans = AiExport.plans(d.templates, period, trainings),
        role = role,
        task = task,
    )
    return Built(AiExport.build(input, s), trainings.size)
}

/**
 * "Rolle und Über mich": the role at the top of every copied prompt (saved while typing; "Default text" brings the
 * Overfit text back) and the coach profile (goal, experience, days, height, equipment, limitations) with its own Save.
 */
@Composable
fun AiPromptTextsScreen(
    language: Language,
    prefs: AiExportPrefs,
    coachPrefs: CoachChatPrefsStore,
    latestWeight: String?,
    onBack: () -> Unit,
) {
    val s = aiExportStringsFor(language)
    val settings by prefs.state.collectAsState()
    val coach by coachPrefs.state.collectAsState()
    var role by remember { mutableStateOf(settings.role ?: s.defaultRole) }
    Screen(scroll = true, header = { BackHeader(LocalStrings.current.back, onBack) }) {
        Title(s.textsTitle)

        SectionTitle(s.roleTitle)
        MultilineInput(
            role,
            { role = it.take(app.overfit.export.AiExportSettings.TEXT_MAX); prefs.setRole(role, s.defaultRole) },
            s.defaultRole,
            Modifier.testTag("ai:role"),
            minHeight = 140.dp,
        )
        Hint(s.roleHint)
        Reveal(role.trim() != s.defaultRole.trim()) {
            Row(Modifier.padding(top = Space.s)) {
                SmallButton(s.resetRole, { role = s.defaultRole; prefs.resetRole() }, Modifier.testTag("ai:role-reset"))
            }
        }

        SectionTitle(s.aboutTitle)
        Text(s.aboutHint, tone = Tone.Muted)
        Spacer(Modifier.height(Space.s))
        app.overfit.ui.coach.CoachProfileForm(
            profile = coach.profile,
            latestWeight = latestWeight,
            onSave = coachPrefs::setProfile,
        )
    }
}

/**
 * The end of the finish flow while the in-app AI is hidden: one card that saves like "Save" and opens "Für KI kopieren"
 * with this training (in place of the coach review card).
 */
@Composable
fun AiExportFinishSection(language: Language, onOpen: () -> Unit) {
    val s = aiExportStringsFor(language)
    SectionTitle(s.sectionTitle)
    FloatingCard(Modifier.testTag("finish:ai-copy"), onClick = onOpen) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
            LineIcon(Icon.Sparkle)
            Spacer(Modifier.width(Space.m))
            Text(s.finishCard, Modifier.weight(1f))
        }
    }
    Hint(s.finishHint)
}
