package com.example.data

import com.example.audio.ParlorMusicTrack
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.RivalId
import kotlinx.coroutines.flow.Flow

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

interface ParlorSettingsStore {
    val settingsFlow: Flow<ParlorSettings>
    suspend fun setDarkParlorMode(enabled: Boolean)
    suspend fun setTableFinish(finishId: String)
    suspend fun setSelectedRival(rival: RivalId)
    suspend fun setPlayMode(mode: PlayMode)
    suspend fun setCheckersForcedJumps(enabled: Boolean)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setSfxEnabled(enabled: Boolean)
    suspend fun setMusicEnabled(enabled: Boolean)
    suspend fun setMusicTrack(track: ParlorMusicTrack)
    suspend fun setMusicVolume(volume: Float)
    suspend fun setShowCoordinates(enabled: Boolean)
    suspend fun setShowBanter(enabled: Boolean)
}
