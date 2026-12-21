package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.ParlorMusicTrack
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.RivalId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.parlorDataStore: DataStore<Preferences> by preferencesDataStore(name = "parlor_settings")

data class ParlorSettings(
    val darkParlorMode: Boolean = true,
    val tableFinishId: String = "emerald",
    val selectedRivalId: RivalId = RivalId.DUCHESS,
    val difficulty: Difficulty = Difficulty.CLUB,
    val playMode: PlayMode = PlayMode.VS_RIVAL,
    val hapticsEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicTrack: ParlorMusicTrack = ParlorMusicTrack.SHUFFLE,
    val musicVolume: Float = 0.45f,
    val showCoordinates: Boolean = true,
    val showBanter: Boolean = true,
    /** Checkers: must you jump when a jump is available? (standard rules: yes) */
    val checkersForcedJumps: Boolean = true
)

class ParlorPreferencesRepository(private val context: Context) {
    private object Keys {
        val DARK_PARLOR = booleanPreferencesKey("dark_parlor_mode")
        val TABLE_FINISH = stringPreferencesKey("table_finish_id")
        val SELECTED_RIVAL = stringPreferencesKey("selected_rival_id")
        val DIFFICULTY = stringPreferencesKey("difficulty")
        val PLAY_MODE = stringPreferencesKey("play_mode")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_TRACK = stringPreferencesKey("music_track")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
        val SHOW_BANTER = booleanPreferencesKey("show_banter")
        val CHECKERS_FORCED_JUMPS = booleanPreferencesKey("checkers_forced_jumps")
    }

    val settingsFlow: Flow<ParlorSettings> = context.parlorDataStore.data.map { prefs ->
        val rival = RivalId.fromId(prefs[Keys.SELECTED_RIVAL] ?: RivalId.DUCHESS.id)
        ParlorSettings(
            darkParlorMode = prefs[Keys.DARK_PARLOR] ?: true,
            tableFinishId = prefs[Keys.TABLE_FINISH] ?: "emerald",
            selectedRivalId = rival,
            // Each rival plays at one fixed level: Redbeard Novice, Evelyn Club, Barnaby Master.
            difficulty = rival.defaultDifficulty,
            playMode = runCatching {
                PlayMode.valueOf(prefs[Keys.PLAY_MODE] ?: PlayMode.VS_RIVAL.name)
            }.getOrDefault(PlayMode.VS_RIVAL),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicTrack = ParlorMusicTrack.fromId(prefs[Keys.MUSIC_TRACK] ?: ParlorMusicTrack.SHUFFLE.id),
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.45f,
            showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
            showBanter = prefs[Keys.SHOW_BANTER] ?: true,
            checkersForcedJumps = prefs[Keys.CHECKERS_FORCED_JUMPS] ?: true
        )
    }

    suspend fun setDarkParlorMode(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.DARK_PARLOR] = enabled }
    }

    suspend fun setTableFinish(finishId: String) {
        context.parlorDataStore.edit { it[Keys.TABLE_FINISH] = finishId }
    }

    suspend fun setSelectedRival(rival: RivalId) {
        context.parlorDataStore.edit {
            it[Keys.SELECTED_RIVAL] = rival.id
            it[Keys.DIFFICULTY] = rival.defaultDifficulty.name
        }
    }

    suspend fun setPlayMode(mode: PlayMode) {
        context.parlorDataStore.edit { it[Keys.PLAY_MODE] = mode.name }
    }

    suspend fun setCheckersForcedJumps(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.CHECKERS_FORCED_JUMPS] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setMusicTrack(track: ParlorMusicTrack) {
        context.parlorDataStore.edit { it[Keys.MUSIC_TRACK] = track.id }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.parlorDataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setShowCoordinates(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SHOW_COORDINATES] = enabled }
    }

    suspend fun setShowBanter(enabled: Boolean) {
        context.parlorDataStore.edit { it[Keys.SHOW_BANTER] = enabled }
    }
}
