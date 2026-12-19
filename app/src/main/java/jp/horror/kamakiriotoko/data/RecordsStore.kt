package jp.horror.kamakiriotoko.data

import android.content.Context
import jp.horror.kamakiriotoko.engine.CharacterId
import jp.horror.kamakiriotoko.engine.GameMode

data class CharacterRecord(
    val bestSurviveSeconds: Float,
    val clearCount: Int,
    val cleared: Boolean,
)

class RecordsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun soundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun record(character: CharacterId, mode: GameMode): CharacterRecord {
        val prefix = key(character, mode)
        return CharacterRecord(
            bestSurviveSeconds = prefs.getFloat("${prefix}_best", 0f),
            clearCount = prefs.getInt("${prefix}_clears", 0),
            cleared = prefs.getBoolean("${prefix}_cleared", false),
        )
    }

    fun submitRun(
        character: CharacterId,
        mode: GameMode,
        survivedSeconds: Float,
        cleared: Boolean,
    ) {
        val prefix = key(character, mode)
        val current = record(character, mode)
        val editor = prefs.edit()
        if (survivedSeconds > current.bestSurviveSeconds) {
            editor.putFloat("${prefix}_best", survivedSeconds)
        }
        if (cleared) {
            editor.putBoolean("${prefix}_cleared", true)
            editor.putInt("${prefix}_clears", current.clearCount + 1)
        }
        editor.apply()
    }

    private fun key(character: CharacterId, mode: GameMode) = "${mode.name}_${character.name}"

    companion object {
        private const val PREFS = "kamakiri_otoko_records"
        private const val KEY_SOUND = "sound_enabled"
    }
}
