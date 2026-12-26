package com.example.data

import com.example.audio.ParlorMusicTrack
import com.example.model.PlayMode
import com.example.model.RivalId
import kotlinx.browser.window
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BrowserSettingsStore : ParlorSettingsStore {
    private object Keys {
        const val DARK_PARLOR = "parlour_games_dark_parlor_mode"
        const val TABLE_FINISH = "parlour_games_table_finish_id"
        const val SELECTED_RIVAL = "parlour_games_selected_rival_id"
        const val PLAY_MODE = "parlour_games_play_mode"
        const val HAPTICS = "parlour_games_haptics_enabled"
        const val SFX_ENABLED = "parlour_games_sfx_enabled"
        const val MUSIC_ENABLED = "parlour_games_music_enabled"
        const val MUSIC_TRACK = "parlour_games_music_track"
        const val MUSIC_VOLUME = "parlour_games_music_volume"
        const val SHOW_COORDINATES = "parlour_games_show_coordinates"
        const val SHOW_BANTER = "parlour_games_show_banter"
        const val CHECKERS_FORCED_JUMPS = "parlour_games_checkers_forced_jumps"
    }

    private val _settings = MutableStateFlow(loadInitial())
    override val settingsFlow: Flow<ParlorSettings> = _settings.asStateFlow()

    private fun readString(key: String): String? =
        runCatching { window.localStorage.getItem(key) }.getOrNull()

    private fun writeString(key: String, value: String) {
        runCatching { window.localStorage.setItem(key, value) }
    }

    private fun loadInitial(): ParlorSettings {
        val rival = RivalId.fromId(readString(Keys.SELECTED_RIVAL) ?: RivalId.DUCHESS.id)
        return ParlorSettings(
            darkParlorMode = readString(Keys.DARK_PARLOR)?.toBooleanStrictOrNull() ?: true,
            tableFinishId = readString(Keys.TABLE_FINISH) ?: "emerald",
            selectedRivalId = rival,
            difficulty = rival.defaultDifficulty,
            playMode = runCatching {
                PlayMode.valueOf(readString(Keys.PLAY_MODE) ?: PlayMode.VS_RIVAL.name)
            }.getOrDefault(PlayMode.VS_RIVAL),
            hapticsEnabled = readString(Keys.HAPTICS)?.toBooleanStrictOrNull() ?: true,
            sfxEnabled = readString(Keys.SFX_ENABLED)?.toBooleanStrictOrNull() ?: true,
            musicEnabled = readString(Keys.MUSIC_ENABLED)?.toBooleanStrictOrNull() ?: true,
            musicTrack = ParlorMusicTrack.fromId(readString(Keys.MUSIC_TRACK) ?: ParlorMusicTrack.SHUFFLE.id),
            musicVolume = readString(Keys.MUSIC_VOLUME)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.45f,
            showCoordinates = readString(Keys.SHOW_COORDINATES)?.toBooleanStrictOrNull() ?: true,
            showBanter = readString(Keys.SHOW_BANTER)?.toBooleanStrictOrNull() ?: true,
            checkersForcedJumps = readString(Keys.CHECKERS_FORCED_JUMPS)?.toBooleanStrictOrNull() ?: true
        )
    }

    override suspend fun setDarkParlorMode(enabled: Boolean) {
        writeString(Keys.DARK_PARLOR, enabled.toString())
        _settings.update { it.copy(darkParlorMode = enabled) }
    }

    override suspend fun setTableFinish(finishId: String) {
        writeString(Keys.TABLE_FINISH, finishId)
        _settings.update { it.copy(tableFinishId = finishId) }
    }

    override suspend fun setSelectedRival(rival: RivalId) {
        writeString(Keys.SELECTED_RIVAL, rival.id)
        _settings.update { it.copy(selectedRivalId = rival, difficulty = rival.defaultDifficulty) }
    }

    override suspend fun setPlayMode(mode: PlayMode) {
        writeString(Keys.PLAY_MODE, mode.name)
        _settings.update { it.copy(playMode = mode) }
    }

    override suspend fun setCheckersForcedJumps(enabled: Boolean) {
        writeString(Keys.CHECKERS_FORCED_JUMPS, enabled.toString())
        _settings.update { it.copy(checkersForcedJumps = enabled) }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        writeString(Keys.HAPTICS, enabled.toString())
        _settings.update { it.copy(hapticsEnabled = enabled) }
    }

    override suspend fun setSfxEnabled(enabled: Boolean) {
        writeString(Keys.SFX_ENABLED, enabled.toString())
        _settings.update { it.copy(sfxEnabled = enabled) }
    }

    override suspend fun setMusicEnabled(enabled: Boolean) {
        writeString(Keys.MUSIC_ENABLED, enabled.toString())
        _settings.update { it.copy(musicEnabled = enabled) }
    }

    override suspend fun setMusicTrack(track: ParlorMusicTrack) {
        writeString(Keys.MUSIC_TRACK, track.id)
        _settings.update { it.copy(musicTrack = track) }
    }

    override suspend fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        writeString(Keys.MUSIC_VOLUME, clamped.toString())
        _settings.update { it.copy(musicVolume = clamped) }
    }

    override suspend fun setShowCoordinates(enabled: Boolean) {
        writeString(Keys.SHOW_COORDINATES, enabled.toString())
        _settings.update { it.copy(showCoordinates = enabled) }
    }

    override suspend fun setShowBanter(enabled: Boolean) {
        writeString(Keys.SHOW_BANTER, enabled.toString())
        _settings.update { it.copy(showBanter = enabled) }
    }
}
