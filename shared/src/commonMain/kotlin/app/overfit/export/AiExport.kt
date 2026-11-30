package app.overfit.export

import app.overfit.coach.AthleteProfile
import app.overfit.coach.WeightRules
import app.overfit.data.WorkoutRecord
import app.overfit.domain.ExerciseOrigin
import app.overfit.domain.Language
import app.overfit.domain.Numbers
import app.overfit.domain.PlannedSet
import app.overfit.domain.Profile
import app.overfit.domain.Template
import app.overfit.domain.TemplateExercise
import app.overfit.domain.TrackingType
import app.overfit.domain.WeightEntry
import app.overfit.domain.WeightUnit
import app.overfit.domain.aiProfileFacts
import app.overfit.i18n.AiExportStrings
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** What "Für KI kopieren" covers: one training or the last days up to today. */
enum class ExportPeriod(val days: Int?) {
    TRAINING(null),
    WEEK(7),
    FOUR_WEEKS(28),
    THREE_MONTHS(91),
}

/** The question at the end of the prompt. [CUSTOM] = the user's own text. */
enum class ExportTask { REVIEW, PROGRESS, PLAN, CUSTOM }

/** Everything the prompt is made of; [trainings] and [plans] are already chosen (see [AiExport.trainings], [AiExport.plans]). */
data class AiExportInput(
    val profile: Profile,
    val weights: List<WeightEntry>,
    val athlete: AthleteProfile,
    val language: Language,
    val today: LocalDate,
    val period: ExportPeriod,
    val trainings: List<WorkoutRecord>,
    val plans: List<Template>,
    /** The role text (empty = no role section). */
    val role: String,
    /** The question (empty = no task section). */
    val task: String,
    val timeZone: TimeZone = TimeZone.currentSystemDefault(),
)

/**
 * "Für KI kopieren" (Fabian 30.11.: "nicht zusammenfassen, sondern als komplett langen Text als Prompt"): one prompt
 * with role, about me, plans, every training of the period with every set, and the task. Nothing is shortened or
 * summarised; the text is exactly what the preview shows and the clipboard gets.
 */
object AiExport {

    /** The finished trainings of [period] up to [today] (oldest first); [TRAINING] = the one with [trainingId]. */
    fun trainings(
        all: List<WorkoutRecord>,
        period: ExportPeriod,
        trainingId: String?,
        today: LocalDate,
        zone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<WorkoutRecord> {
        val finished = all.filter { it.endedAt != null }
        if (period == ExportPeriod.TRAINING) return finished.filter { it.workout.id == trainingId }
        val from = from(period, today) ?: return emptyList()
        return finished
            .filter { localDate(it.workout.startedAt, zone) in from..today }
            .sortedBy { it.workout.startedAt }
    }

    /** First day of [period] (inclusive), null for a single training. */
    fun from(period: ExportPeriod, today: LocalDate): LocalDate? = period.days?.let { today.minus(DatePeriod(days = it - 1)) }

    /** For one training only its own saved workout, otherwise all saved workouts. */
    fun plans(all: List<Template>, period: ExportPeriod, trainings: List<WorkoutRecord>): List<Template> =
        if (period == ExportPeriod.TRAINING) {
            val ids = trainings.mapNotNull { it.workout.templateId }.toSet()
            all.filter { it.id in ids }
        } else {
            all
        }

    fun build(input: AiExportInput, s: AiExportStrings): String {
        val out = StringBuilder()
        fun section(title: String, body: String) {
            if (out.isNotEmpty()) out.append('\n')
            out.append("# ").append(title).append('\n').append(body.trimEnd()).append('\n')
        }
        val unit = input.profile.unit
        val language = input.language

        input.role.trim().takeIf { it.isNotEmpty() }?.let { section(s.headRole, it) }
        section(s.headAbout, about(input, s))

        val single = input.period == ExportPeriod.TRAINING
        val plans = StringBuilder()
        if (input.plans.isEmpty()) plans.append(s.noPlans).append('\n')
        input.plans.forEachIndexed { i, plan ->
            if (i > 0) plans.append('\n')
            plans.append(planBlock(plan, unit, language, s))
        }
        if (!(single && input.plans.isEmpty())) section(if (single) s.headPlan else s.headPlans, plans.toString())

        if (!single) weightsBlock(input, s)?.let { section(s.headWeights, it) }

        val log = StringBuilder()
        log.append(s.unitsLine(unit.symbol)).append('\n')
        if (input.trainings.isEmpty()) log.append('\n').append(s.noTrainings).append('\n')
        input.trainings.forEach { r -> log.append('\n').append(trainingBlock(r, input, s)) }
        val heading = if (single) {
            s.headTraining
        } else {
            val from = from(input.period, input.today) ?: input.today
            s.headTrainings(date(from, language), date(input.today, language), input.trainings.size)
        }
        section(heading, log.toString())

        input.task.trim().takeIf { it.isNotEmpty() }?.let { section(s.headTask, it) }
        return out.toString()
    }

    private fun about(input: AiExportInput, s: AiExportStrings): String {
        val lines = mutableListOf<String>()
        aiProfileFacts(input.profile, input.weights, input.today, input.language)?.let(lines::add)
        val a = input.athlete
        buildList {
            a.goal?.let { add("${s.goalLabel}: ${s.goal(it)}") }
            a.experience?.let { add("${s.experienceLabel}: ${s.experience(it)}") }
            a.daysPerWeek?.let { add(s.daysPerWeek(it)) }
            a.heightCm?.let { add(s.height(it)) }
        }.takeIf { it.isNotEmpty() }?.let { lines += it.joinToString(" · ") }
        a.equipment.trim().takeIf { it.isNotEmpty() }?.let { lines += "${s.equipment}: $it" }
        a.limitations.trim().takeIf { it.isNotEmpty() }?.let { lines += "${s.limitations}: $it" }
        lines += s.today(date(input.today, input.language))
        return lines.joinToString("\n")
    }

    private fun weightsBlock(input: AiExportInput, s: AiExportStrings): String? {
        val from = from(input.period, input.today) ?: return null
        val entries = input.weights
            .mapNotNull { e -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { it to e.kg } }
            .filter { (d, _) -> d in from..input.today }
            .sortedBy { it.first }
        if (entries.isEmpty()) return null
        val unit = input.profile.unit
        return entries.joinToString("\n") { (d, kg) -> "${date(d, input.language)}: ${weight(kg, unit, input.language)}" }
    }

    private fun planBlock(plan: Template, unit: WeightUnit, language: Language, s: AiExportStrings): String {
        val sb = StringBuilder("## ").append(plan.name.trim()).append('\n')
        plan.note?.trim()?.takeIf { it.isNotEmpty() }?.let { sb.append(s.note).append(": ").append(it).append('\n') }
        for (e in plan.exercises) {
            sb.append("- ").append(planExercise(e, unit, language, s)).append('\n')
            e.alternatives.forEach { alt -> sb.append("  ").append(s.alternatives).append(": ").append(planExercise(alt, unit, language, s)).append('\n') }
        }
        return sb.toString()
    }

    private fun planExercise(e: TemplateExercise, unit: WeightUnit, language: Language, s: AiExportStrings): String {
        val parts = mutableListOf(WeightRules.name(e.exercise.name, e.exercise.equipment) + ": " +
            e.sets.joinToString(", ") { set(it, e.exercise.trackingType, unit, language, s) })
        e.restSec?.let { parts += s.rest(Numbers.formatDuration(it)) }
        e.note?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += "${s.note}: $it" }
        return parts.joinToString(" · ")
    }

    private fun trainingBlock(r: WorkoutRecord, input: AiExportInput, s: AiExportStrings): String {
        val w = r.workout
        val language = input.language
        val unit = input.profile.unit
        val day = localDate(w.startedAt, input.timeZone)
        val title = buildList {
            add("${s.weekday(day.dayOfWeek.ordinal)} ${date(day, language)}")
            add(w.name.trim())
            r.endedAt?.let { add(s.minutes(((it - w.startedAt) / 60_000).toInt().coerceAtLeast(0))) }
            r.feeling?.let { add(s.feeling(it)) }
            if (r.sauna) add(s.sauna)
        }.joinToString(" · ")
        val sb = StringBuilder("## ").append(title).append('\n')
        for (e in w.exercises) {
            val type = e.exercise.trackingType
            val done = e.sets.filter { it.completed }
            val open = e.sets.size - done.size
            val marks = buildList {
                if (e.skipped) add(s.skipped)
                when (e.origin) {
                    ExerciseOrigin.ADDED -> add(s.added)
                    ExerciseOrigin.REPLACED -> add(s.replaced)
                    ExerciseOrigin.PLANNED -> Unit
                }
            }
            sb.append(WeightRules.name(e.exercise.name, e.exercise.equipment))
            if (marks.isNotEmpty()) sb.append(" (").append(marks.joinToString(", ")).append(')')
            val parts = buildList {
                if (done.isNotEmpty()) add(done.joinToString(", ") { set(it.actual, type, unit, language, s) })
                if (open > 0 && !e.skipped) add(s.notDone(open))
            }
            if (parts.isNotEmpty()) sb.append(": ").append(parts.joinToString(" · "))
            sb.append('\n')
            e.note.trim().takeIf { it.isNotEmpty() }?.let { sb.append("  ").append(s.note).append(": ").append(it).append('\n') }
        }
        w.note?.trim()?.takeIf { it.isNotEmpty() }?.let { sb.append(s.note).append(": ").append(it).append('\n') }
        return sb.toString()
    }

    /** One set with its unit: "80 kg × 5", "Körpergewicht × 12", "12 Wdh.", "20 kg · 0:45", "1:30". */
    internal fun set(v: PlannedSet, type: TrackingType, unit: WeightUnit, language: Language, s: AiExportStrings): String {
        val w = v.weightKg?.takeIf { type.usesWeight }?.let { if (it == 0.0) s.bodyweight else weight(it, unit, language) }
        val time = v.durationSec?.let { Numbers.formatDuration(it) }
        return when {
            type.usesReps && w != null -> "$w × ${v.reps ?: "?"}"
            type.usesReps -> v.reps?.let(s.reps) ?: "?"
            type.usesTime && w != null -> "$w · ${time ?: "?"}"
            else -> time ?: "?"
        }
    }

    private fun weight(kg: Double, unit: WeightUnit, language: Language) = "${Numbers.formatWeight(kg, unit, language)} ${unit.symbol}"

    private fun localDate(ms: Long, zone: TimeZone): LocalDate = Instant.fromEpochMilliseconds(ms).toLocalDateTime(zone).date

    /** "04.11.2026" (German) / "2026-11-04" (English). */
    internal fun date(d: LocalDate, language: Language): String =
        if (language == Language.DE) {
            "${d.day.toString().padStart(2, '0')}.${(d.month.ordinal + 1).toString().padStart(2, '0')}.${d.year}"
        } else {
            d.toString()
        }
}
