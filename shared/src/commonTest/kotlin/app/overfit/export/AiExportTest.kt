package app.overfit.export

import app.overfit.coach.AthleteProfile
import app.overfit.coach.TrainingGoal
import app.overfit.data.WorkoutRecord
import app.overfit.domain.ExerciseOrigin
import app.overfit.domain.Language
import app.overfit.domain.Profile
import app.overfit.domain.SetValues
import app.overfit.domain.TrackingType
import app.overfit.domain.WeightEntry
import app.overfit.domain.Workout
import app.overfit.domain.WorkoutExercise
import app.overfit.domain.WorkoutSet
import app.overfit.i18n.AiExportEnglish
import app.overfit.i18n.AiExportGerman
import app.overfit.workout.entry
import app.overfit.workout.exercise
import app.overfit.workout.planned
import app.overfit.workout.templateOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiExportTest {
    private val zone = TimeZone.UTC
    private val today = LocalDate(2026, 11, 30)
    private val bench = exercise("bench", name = "Bankdrücken")
    private val dips = exercise("dips", TrackingType.REPS, name = "Dips")
    private val plank = exercise("plank", TrackingType.TIME, name = "Plank")

    private fun at(date: LocalDate, hour: Int = 18) = date.atStartOfDayIn(zone).toEpochMilliseconds() + hour * 3_600_000L

    private fun set(id: String, v: SetValues, done: Boolean = true) = WorkoutSet(id, target = v, actual = v, completed = done)

    private fun training(
        id: String,
        date: LocalDate,
        exercises: List<WorkoutExercise>,
        ended: Boolean = true,
        note: String? = null,
        feeling: Int? = 4,
        sauna: Boolean = false,
    ): WorkoutRecord {
        val start = at(date)
        return WorkoutRecord(
            Workout(id, "Push A", templateId = 7, startedAt = start, exercises = exercises, note = note),
            endedAt = if (ended) start + 58 * 60_000L else null,
            feeling = feeling,
            updatedAt = start,
            sauna = sauna,
        )
    }

    private fun benchDay(id: String, date: LocalDate, kg: Double) = training(
        id, date,
        listOf(
            WorkoutExercise(
                "we-$id", bench, restSec = 180, note = "", origin = ExerciseOrigin.PLANNED,
                sets = listOf(set("$id-1", SetValues(kg, 5)), set("$id-2", SetValues(kg, 5)), set("$id-3", SetValues(kg, 4))),
            ),
        ),
    )

    private val plan = templateOf(
        entry(bench, 180, planned(80.0, 5), planned(80.0, 5), planned(80.0, 5)),
        entry(dips, null, planned(0.0, 10), planned(0.0, 10)),
        name = "Push A",
    )

    private fun input(
        trainings: List<WorkoutRecord>,
        period: ExportPeriod = ExportPeriod.FOUR_WEEKS,
        language: Language = Language.DE,
        task: String = "Was soll ich ändern?",
        role: String = AiExportGerman.defaultRole,
    ) = AiExportInput(
        profile = Profile("Fabian", 1990),
        weights = listOf(WeightEntry("2026-11-03", 82.0), WeightEntry("2026-11-28", 81.4), WeightEntry("2026-09-01", 84.0)),
        athlete = AthleteProfile(goal = TrainingGoal.MUSCLE, daysPerWeek = 3, limitations = "Schulter links"),
        language = language,
        today = today,
        period = period,
        trainings = trainings,
        plans = listOf(plan),
        role = role,
        task = task,
        timeZone = zone,
    )

    @Test
    fun periodKeepsOnlyFinishedTrainingsInRangeOldestFirst() {
        val all = listOf(
            benchDay("new", LocalDate(2026, 11, 25), 82.5),
            benchDay("old", LocalDate(2026, 11, 3), 80.0),
            benchDay("tooOld", LocalDate(2026, 11, 2), 77.5), // 4 weeks back from 30.11. start on 3.11.
            benchDay("running", today, 85.0).copy(endedAt = null),
        )
        val ids = AiExport.trainings(all, ExportPeriod.FOUR_WEEKS, null, today, zone).map { it.workout.id }
        assertEquals(listOf("old", "new"), ids)
        assertEquals(listOf("new"), AiExport.trainings(all, ExportPeriod.TRAINING, "new", today, zone).map { it.workout.id })
        assertEquals(LocalDate(2026, 11, 24), AiExport.from(ExportPeriod.WEEK, today))
    }

    @Test
    fun promptHasRoleAboutPlanEverySetAndTask() {
        val trainings = listOf(benchDay("a", LocalDate(2026, 11, 4), 80.0), benchDay("b", LocalDate(2026, 11, 18), 82.5))
        val text = AiExport.build(input(trainings), AiExportGerman)

        // Order of the sections.
        val heads = listOf("# Rolle", "# Über mich", "# Meine Workouts (Pläne)", "# Körpergewicht", "# Alle Trainings", "# Aufgabe")
        val positions = heads.map { text.indexOf(it) }
        assertTrue(positions.all { it >= 0 }, text)
        assertEquals(positions.sorted(), positions, text)

        assertTrue(text.startsWith("# Rolle\n${AiExportGerman.defaultRole}\n"), text)
        assertTrue(text.contains("Name: Fabian"), text)
        assertTrue(text.contains("Ziel: Muskelaufbau · Trainingstage pro Woche: 3"), text)
        assertTrue(text.contains("Einschränkungen: Schulter links"), text)
        assertTrue(text.contains("Heute: 30.11.2026"), text)
        // Plan with every planned set, rest; 0 kg is bodyweight.
        assertTrue(text.contains("- Bankdrücken: 80 kg × 5, 80 kg × 5, 80 kg × 5 · Pause 3:00"), text)
        assertTrue(text.contains("- Dips: 10 Wdh., 10 Wdh."), text)
        // Weight entries of the period only.
        assertTrue(text.contains("03.11.2026: 82 kg") && text.contains("28.11.2026: 81,4 kg"), text)
        assertFalse(text.contains("84 kg"), text)
        // Every training, every set, not summarised.
        assertTrue(text.contains("# Alle Trainings 03.11.2026 – 30.11.2026 (2 Trainings, vollständig)"), text)
        assertTrue(text.contains("## Mi 04.11.2026 · Push A · 58 min · Gefühl 4/5"), text)
        assertTrue(text.contains("Bankdrücken: 80 kg × 5, 80 kg × 5, 80 kg × 4"), text)
        assertTrue(text.contains("Bankdrücken: 82,5 kg × 5, 82,5 kg × 5, 82,5 kg × 4"), text)
        assertTrue(text.trimEnd().endsWith("# Aufgabe\nWas soll ich ändern?"), text)
    }

    @Test
    fun trainingShowsSkippedAddedOpenSetsNotesAndTimes() {
        val t = training(
            "x", LocalDate(2026, 11, 18),
            listOf(
                WorkoutExercise("e1", bench, null, "Griff enger", ExerciseOrigin.PLANNED,
                    sets = listOf(set("1", SetValues(80.0, 5)), set("2", SetValues(80.0, 5), done = false))),
                WorkoutExercise("e2", dips, null, "", ExerciseOrigin.PLANNED, sets = listOf(set("3", SetValues(0.0, 10), done = false)), skipped = true),
                WorkoutExercise("e3", plank, null, "", ExerciseOrigin.ADDED, sets = listOf(set("4", SetValues(durationSec = 75)))),
            ),
            note = "Schulter zwickt", feeling = null, sauna = true,
        )
        val text = AiExport.build(input(listOf(t), ExportPeriod.TRAINING), AiExportGerman)
        assertTrue(text.contains("# Mein Workout (Plan)"), text)
        assertTrue(text.contains("# Training\n"), text)
        assertFalse(text.contains("# Körpergewicht"), text)
        assertTrue(text.contains("## Mi 18.11.2026 · Push A · 58 min · danach Sauna"), text)
        assertTrue(text.contains("Bankdrücken: 80 kg × 5 · 1 Satz nicht gemacht\n  Notiz: Griff enger"), text)
        assertTrue(text.contains("Dips (ausgelassen)\n"), text)
        assertTrue(text.contains("Plank (zusätzlich): 1:15"), text)
        assertTrue(text.contains("Notiz: Schulter zwickt"), text)
    }

    @Test
    fun emptyRoleAndTaskLeaveTheirSectionsOut() {
        val text = AiExport.build(input(emptyList(), role = " ", task = ""), AiExportGerman)
        assertFalse(text.contains("# Rolle"), text)
        assertFalse(text.contains("# Aufgabe"), text)
        assertTrue(text.startsWith("# Über mich"), text)
        assertTrue(text.contains("Keine Trainings in diesem Zeitraum."), text)
    }

    @Test
    fun englishUsesEnglishTextsDatesAndBodyweight() {
        val t = training(
            "e", LocalDate(2026, 11, 24),
            listOf(WorkoutExercise("e1", exercise("pull", name = "Pull-up"), null, "", ExerciseOrigin.PLANNED, sets = listOf(set("1", SetValues(0.0, 8))))),
        )
        val text = AiExport.build(input(listOf(t), ExportPeriod.WEEK, Language.EN, task = AiExportEnglish.task(ExportTask.PROGRESS), role = AiExportEnglish.defaultRole), AiExportEnglish)
        assertTrue(text.contains("# All trainings 2026-11-24 – 2026-11-30 (1 training, complete)"), text)
        assertTrue(text.contains("## Tue 2026-11-24 · Push A"), text)
        assertTrue(text.contains("Pull-up: bodyweight × 8"), text)
        assertTrue(text.contains("Weights in kg"), text)
        assertTrue(text.contains("Answer in English"), text)
    }

    @Test
    fun statsUseThousandsSeparators() {
        assertEquals("6.240 Zeichen · 11 Trainings", AiExportGerman.stats(6240, 11))
        assertEquals("980 characters · 1 training", AiExportEnglish.stats(980, 1))
        assertEquals("1,234,567 characters · 2 trainings", AiExportEnglish.stats(1_234_567, 2))
    }
}
