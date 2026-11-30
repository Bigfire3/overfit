package app.overfit.i18n

import app.overfit.coach.TrainingExperience
import app.overfit.coach.TrainingGoal
import app.overfit.domain.Language
import app.overfit.export.ExportPeriod
import app.overfit.export.ExportTask

/**
 * "Für KI kopieren" (30.11.): the whole training data as one prompt for ChatGPT, Claude or Gemini, copied instead of
 * sent. The prompt texts ([defaultRole], [task], headings) are in the app language, so a German prompt asks for a German
 * answer.
 */
data class AiExportStrings(
    val language: Language,
    // --- Screen ---
    val title: String,
    val intro: String,
    val periodTitle: String,
    val period: (ExportPeriod) -> String,
    val taskTitle: String,
    val taskLabel: (ExportTask) -> String,
    val customPlaceholder: String,
    val customMissing: String,
    val previewTitle: String,
    /** "6.240 Zeichen · 11 Trainings" under the preview. */
    val stats: (chars: Int, trainings: Int) -> String,
    val copy: String,
    val copied: String,
    val share: String,
    val pasteHint: String,
    val editTexts: String,
    // --- Settings ---
    val sectionTitle: String,
    val settingsExport: String,
    val settingsTexts: String,
    val settingsHint: String,
    val textsTitle: String,
    val roleTitle: String,
    val roleHint: String,
    val aboutTitle: String,
    val aboutHint: String,
    val resetRole: String,
    // --- Finish flow ---
    val finishCard: String,
    val finishHint: String,
    // --- Prompt ---
    val defaultRole: String,
    val task: (ExportTask) -> String,
    val headRole: String,
    val headAbout: String,
    val headPlans: String,
    val headPlan: String,
    val headWeights: String,
    /** Heading of the training log: range and count, "vollständig" so the model knows nothing is left out. */
    val headTrainings: (from: String, to: String, count: Int) -> String,
    val headTraining: String,
    val headTask: String,
    val noTrainings: String,
    val noPlans: String,
    val unitsLine: (unit: String) -> String,
    val today: (String) -> String,
    val weekday: (Int) -> String,
    val minutes: (Int) -> String,
    val feeling: (Int) -> String,
    val sauna: String,
    val note: String,
    val skipped: String,
    val added: String,
    val replaced: String,
    val reps: (Int) -> String,
    val notDone: (Int) -> String,
    val bodyweight: String,
    val alternatives: String,
    val rest: (String) -> String,
    val goal: (TrainingGoal) -> String,
    val experience: (TrainingExperience) -> String,
    val goalLabel: String,
    val experienceLabel: String,
    val daysPerWeek: (Int) -> String,
    val height: (Int) -> String,
    val equipment: String,
    val limitations: String,
)

private val GermanWeekdays = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
private val EnglishWeekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

val AiExportGerman = AiExportStrings(
    language = Language.DE,
    title = "Für KI kopieren",
    intro = "Deine Trainings als fertiger Prompt für ChatGPT, Claude oder Gemini. Nichts wird gesendet: Du kopierst den Text und fügst ihn selbst ein.",
    periodTitle = "Zeitraum",
    period = {
        when (it) {
            ExportPeriod.TRAINING -> "Dieses Training"
            ExportPeriod.WEEK -> "1 Woche"
            ExportPeriod.FOUR_WEEKS -> "4 Wochen"
            ExportPeriod.THREE_MONTHS -> "3 Monate"
        }
    },
    taskTitle = "Aufgabe",
    taskLabel = {
        when (it) {
            ExportTask.REVIEW -> "Training auswerten"
            ExportTask.PROGRESS -> "Fortschritt"
            ExportTask.PLAN -> "Plan anpassen"
            ExportTask.CUSTOM -> "Eigene Frage"
        }
    },
    customPlaceholder = "Deine Frage an die KI",
    customMissing = "Schreib deine Frage, dann kannst du kopieren.",
    previewTitle = "Das wird kopiert",
    stats = { chars, trainings ->
        val n = formatThousands(chars, '.')
        "$n Zeichen · " + if (trainings == 1) "1 Training" else "$trainings Trainings"
    },
    copy = "Prompt kopieren",
    copied = "Kopiert",
    share = "Teilen",
    pasteHint = "Danach in ChatGPT, Claude oder Gemini einfügen und senden.",
    editTexts = "Rolle und Über mich anpassen",
    sectionTitle = "KI",
    settingsExport = "Für KI kopieren",
    settingsTexts = "Rolle und Über mich",
    settingsHint = "Overfit hat keine eigene KI. Du kopierst deine Trainings als Prompt in die KI, die du schon nutzt.",
    textsTitle = "Rolle und Über mich",
    roleTitle = "Rolle",
    roleHint = "Steht ganz oben im Prompt und sagt der KI, wer sie sein soll.",
    aboutTitle = "Über mich",
    aboutHint = "Name, Alter und Körpergewicht kommen aus deinem Profil und dem Kalender. Hier ergänzt du, was ein Trainer noch wissen will.",
    resetRole = "Standardtext",
    finishCard = "Für KI kopieren",
    finishHint = "Speichert das Training und öffnet es als Prompt für ChatGPT, Claude oder Gemini.",
    defaultRole = "Du bist mein persönlicher Fitness-Coach. Du kennst dich mit Krafttraining, progressiver Überlastung, " +
        "Trainingsvolumen und Regeneration aus. Antworte auf Deutsch, direkt und konkret, ohne allgemeine Floskeln. " +
        "Stütze dich auf meine Daten unten. Wenn dir Angaben fehlen, frag nach.",
    task = {
        when (it) {
            ExportTask.REVIEW -> "Werte mein letztes Training aus: Was lief gut, was nicht? Vergleiche mit den Trainings davor " +
                "und mit meinem Plan. Sag mir konkret, was ich beim nächsten Mal anders machen soll (Gewichte, Sätze, Wiederholungen)."
            ExportTask.PROGRESS -> "Analysiere meine Trainings oben:\n" +
                "1. Wo komme ich voran, wo stagniere oder verschlechtere ich mich?\n" +
                "2. Passen Volumen und Häufigkeit pro Muskelgruppe zu meinem Ziel?\n" +
                "3. Was soll ich in den nächsten Wochen konkret ändern?"
            ExportTask.PLAN -> "Passe meinen Plan an meine Trainings oben an. Gib mir den angepassten Plan im selben Format zurück " +
                "(Übungen, Sätze, Wiederholungen, Gewichte) und begründe jede Änderung in einem Satz."
            ExportTask.CUSTOM -> ""
        }
    },
    headRole = "Rolle",
    headAbout = "Über mich",
    headPlans = "Meine Workouts (Pläne)",
    headPlan = "Mein Workout (Plan)",
    headWeights = "Körpergewicht",
    headTrainings = { from, to, count ->
        val n = if (count == 1) "1 Training" else "$count Trainings"
        "Alle Trainings $from – $to ($n, vollständig)"
    },
    headTraining = "Training",
    headTask = "Aufgabe",
    noTrainings = "Keine Trainings in diesem Zeitraum.",
    noPlans = "Keine gespeicherten Workouts.",
    unitsLine = { "Gewichte in $it, Zeiten in Minuten:Sekunden. Aufgeführt sind die abgehakten Sätze mit ihren echten Werten." },
    today = { "Heute: $it" },
    weekday = { GermanWeekdays[it] },
    minutes = { "$it min" },
    feeling = { "Gefühl $it/5" },
    sauna = "danach Sauna",
    note = "Notiz",
    skipped = "ausgelassen",
    added = "zusätzlich",
    replaced = "Ersatzübung",
    reps = { "$it Wdh." },
    notDone = { if (it == 1) "1 Satz nicht gemacht" else "$it Sätze nicht gemacht" },
    bodyweight = "Körpergewicht",
    alternatives = "oder",
    rest = { "Pause $it" },
    goal = {
        when (it) {
            TrainingGoal.MUSCLE -> "Muskelaufbau"
            TrainingGoal.STRENGTH -> "Kraft"
            TrainingGoal.FAT_LOSS -> "Fett verlieren"
            TrainingGoal.FITNESS -> "Allgemeine Fitness"
        }
    },
    experience = {
        when (it) {
            TrainingExperience.BEGINNER -> "Anfänger"
            TrainingExperience.INTERMEDIATE -> "Fortgeschritten"
            TrainingExperience.ADVANCED -> "Erfahren"
        }
    },
    goalLabel = "Ziel",
    experienceLabel = "Erfahrung",
    daysPerWeek = { "Trainingstage pro Woche: $it" },
    height = { "Größe: $it cm" },
    equipment = "Ausstattung",
    limitations = "Einschränkungen",
)

val AiExportEnglish = AiExportStrings(
    language = Language.EN,
    title = "Copy for AI",
    intro = "Your trainings as a ready prompt for ChatGPT, Claude or Gemini. Nothing is sent: you copy the text and paste it yourself.",
    periodTitle = "Period",
    period = {
        when (it) {
            ExportPeriod.TRAINING -> "This training"
            ExportPeriod.WEEK -> "1 week"
            ExportPeriod.FOUR_WEEKS -> "4 weeks"
            ExportPeriod.THREE_MONTHS -> "3 months"
        }
    },
    taskTitle = "Task",
    taskLabel = {
        when (it) {
            ExportTask.REVIEW -> "Review training"
            ExportTask.PROGRESS -> "Progress"
            ExportTask.PLAN -> "Adjust plan"
            ExportTask.CUSTOM -> "Own question"
        }
    },
    customPlaceholder = "Your question for the AI",
    customMissing = "Write your question, then you can copy.",
    previewTitle = "This gets copied",
    stats = { chars, trainings ->
        val n = formatThousands(chars, ',')
        "$n characters · " + if (trainings == 1) "1 training" else "$trainings trainings"
    },
    copy = "Copy prompt",
    copied = "Copied",
    share = "Share",
    pasteHint = "Then paste it into ChatGPT, Claude or Gemini and send it.",
    editTexts = "Edit role and about me",
    sectionTitle = "AI",
    settingsExport = "Copy for AI",
    settingsTexts = "Role and about me",
    settingsHint = "Overfit has no AI of its own. You copy your trainings as a prompt into the AI you already use.",
    textsTitle = "Role and about me",
    roleTitle = "Role",
    roleHint = "Goes at the very top of the prompt and tells the AI who it should be.",
    aboutTitle = "About me",
    aboutHint = "Name, age and body weight come from your profile and the calendar. Add here what a trainer would also want to know.",
    resetRole = "Default text",
    finishCard = "Copy for AI",
    finishHint = "Saves the training and opens it as a prompt for ChatGPT, Claude or Gemini.",
    defaultRole = "You are my personal fitness coach. You know strength training, progressive overload, training volume " +
        "and recovery. Answer in English, directly and specifically, without generic phrases. Base your answer on my data " +
        "below. If something is missing, ask.",
    task = {
        when (it) {
            ExportTask.REVIEW -> "Review my last training: what went well, what didn't? Compare it with the trainings before " +
                "and with my plan. Tell me specifically what to do differently next time (weights, sets, reps)."
            ExportTask.PROGRESS -> "Analyse my trainings above:\n" +
                "1. Where am I progressing, where do I stall or get worse?\n" +
                "2. Do volume and frequency per muscle group fit my goal?\n" +
                "3. What should I change in the coming weeks, specifically?"
            ExportTask.PLAN -> "Adjust my plan to my trainings above. Give me the adjusted plan back in the same format " +
                "(exercises, sets, reps, weights) and explain every change in one sentence."
            ExportTask.CUSTOM -> ""
        }
    },
    headRole = "Role",
    headAbout = "About me",
    headPlans = "My workouts (plans)",
    headPlan = "My workout (plan)",
    headWeights = "Body weight",
    headTrainings = { from, to, count ->
        val n = if (count == 1) "1 training" else "$count trainings"
        "All trainings $from – $to ($n, complete)"
    },
    headTraining = "Training",
    headTask = "Task",
    noTrainings = "No trainings in this period.",
    noPlans = "No saved workouts.",
    unitsLine = { "Weights in $it, times in minutes:seconds. Listed are the checked-off sets with their actual values." },
    today = { "Today: $it" },
    weekday = { EnglishWeekdays[it] },
    minutes = { "$it min" },
    feeling = { "Feeling $it/5" },
    sauna = "sauna afterwards",
    note = "Note",
    skipped = "skipped",
    added = "added",
    replaced = "replacement",
    reps = { "$it reps" },
    notDone = { if (it == 1) "1 set not done" else "$it sets not done" },
    bodyweight = "bodyweight",
    alternatives = "or",
    rest = { "rest $it" },
    goal = {
        when (it) {
            TrainingGoal.MUSCLE -> "Muscle gain"
            TrainingGoal.STRENGTH -> "Strength"
            TrainingGoal.FAT_LOSS -> "Fat loss"
            TrainingGoal.FITNESS -> "General fitness"
        }
    },
    experience = {
        when (it) {
            TrainingExperience.BEGINNER -> "Beginner"
            TrainingExperience.INTERMEDIATE -> "Intermediate"
            TrainingExperience.ADVANCED -> "Advanced"
        }
    },
    goalLabel = "Goal",
    experienceLabel = "Experience",
    daysPerWeek = { "Training days per week: $it" },
    height = { "Height: $it cm" },
    equipment = "Equipment",
    limitations = "Limitations",
)

fun aiExportStringsFor(language: Language): AiExportStrings = when (language) {
    Language.DE -> AiExportGerman
    Language.EN -> AiExportEnglish
}

/** 6240 → "6.240" (German) / "6,240" (English). */
internal fun formatThousands(n: Int, separator: Char): String =
    n.toString().reversed().chunked(3).joinToString(separator.toString()).reversed()
