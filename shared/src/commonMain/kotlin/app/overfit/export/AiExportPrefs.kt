package app.overfit.export

import app.overfit.data.KeyValueStore
import app.overfit.data.backup.BackupContributor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * The user's own texts for "Für KI kopieren": [role] (null = the default text in the app language, so switching the
 * language switches it too) and the last own question ([customTask]). "Über mich" lives in the coach profile
 * ([app.overfit.coach.AthleteProfile]), which stays the one place for goal, experience and limitations.
 */
@Serializable
data class AiExportSettings(
    val role: String? = null,
    val customTask: String = "",
) {
    companion object {
        const val TEXT_MAX = 4_000
    }
}

class AiExportPrefs(private val kv: KeyValueStore) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AiExportSettings> = _state.asStateFlow()

    private fun load(): AiExportSettings =
        kv.get(KEY)?.let { runCatching { json.decodeFromString(AiExportSettings.serializer(), it) }.getOrNull() } ?: AiExportSettings()

    private fun edit(block: (AiExportSettings) -> AiExportSettings) {
        _state.update(block)
        kv.put(KEY, json.encodeToString(AiExportSettings.serializer(), _state.value))
    }

    /** [text] equal to [default] (or blank) stores null: the default follows the language and later improvements. */
    fun setRole(text: String, default: String) = edit {
        val t = text.trim().take(AiExportSettings.TEXT_MAX)
        it.copy(role = t.takeIf { v -> v.isNotEmpty() && v != default.trim() })
    }

    fun resetRole() = edit { it.copy(role = null) }
    fun setCustomTask(text: String) = edit { it.copy(customTask = text.take(AiExportSettings.TEXT_MAX)) }
    fun replace(settings: AiExportSettings) = edit { settings }
    fun reset() { kv.remove(KEY); _state.value = AiExportSettings() }

    /** Role and own question go along in the backup. */
    fun backup(): BackupContributor = object : BackupContributor {
        override val key = "aiExport"
        override suspend fun export(): JsonElement = json.encodeToJsonElement(AiExportSettings.serializer(), state.value)
        override suspend fun import(value: JsonElement?) {
            replace(value?.let { runCatching { json.decodeFromJsonElement(AiExportSettings.serializer(), it) }.getOrNull() } ?: AiExportSettings())
        }
    }

    companion object {
        const val KEY = "ai_export"
    }
}
