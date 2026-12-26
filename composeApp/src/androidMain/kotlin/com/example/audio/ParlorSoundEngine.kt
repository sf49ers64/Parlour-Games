package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.example.shared.R
import kotlinx.coroutines.*

/**
 * Android implementation of [ParlorAudioEngine].
 * Plays bundled stereo OGG Vorbis soundtrack assets via MediaPlayer (Grand Parlour Overture in
 * menus and randomized/pinned 6-track playback during gameplay) alongside procedural tabletop SFX.
 */
class ParlorSoundEngine(context: Context) : ParlorAudioEngine {
    private val appContext = context.applicationContext
    private val sampleRate = ParlorSfxSynthesizer.SAMPLE_RATE
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var sfxEnabled: Boolean = true
    @Volatile
    private var musicEnabled: Boolean = true
    @Volatile
    private var musicVolume: Float = 0.45f
    @Volatile
    private var preferredTrack: ParlorMusicTrack = ParlorMusicTrack.SHUFFLE
    @Volatile
    private var currentScene: ParlorMusicScene = ParlorMusicScene.MENU
    @Volatile
    private var appInForeground: Boolean = true

    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var activeResId: Int? = null
    private var playbackToken: Long = 0L
    private val shuffleBag = GameplayShuffleBag()

    private val sfxCache = HashMap<ParlorSfx, ShortArray>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val sfxDispatcher = Dispatchers.IO.limitedParallelism(4)

    init {
        engineScope.launch {
            ParlorSfx.entries.forEach { sfx ->
                synchronized(sfxCache) {
                    if (!sfxCache.containsKey(sfx)) {
                        sfxCache[sfx] = ParlorSfxSynthesizer.synthesizePcm16(sfx)
                    }
                }
            }
        }
    }

    @RawRes
    private fun ParlorMusicTrack.androidRawResId(): Int? = when (this) {
        ParlorMusicTrack.SHUFFLE -> null
        ParlorMusicTrack.EVENING_WALTZ -> R.raw.music_game_01_evening_waltz
        ParlorMusicTrack.FIRESIDE_RAGTIME -> R.raw.music_game_02_fireside_ragtime
        ParlorMusicTrack.VELVET_NOCTURNE -> R.raw.music_game_03_velvet_nocturne
        ParlorMusicTrack.EMERALD_BOSSA -> R.raw.music_game_04_emerald_bossa
        ParlorMusicTrack.CANDLELIGHT_MINUET -> R.raw.music_game_05_candlelight_minuet
        ParlorMusicTrack.BRASS_LAMP_SWING -> R.raw.music_game_06_brass_lamp_swing
    }

    override fun updateSettings(
        sfxEnabled: Boolean,
        musicEnabled: Boolean,
        track: ParlorMusicTrack,
        volume: Float
    ) {
        val trackChanged = this.preferredTrack != track
        val musicToggled = this.musicEnabled != musicEnabled
        this.sfxEnabled = sfxEnabled
        this.musicEnabled = musicEnabled
        this.preferredTrack = track
        this.musicVolume = volume.coerceIn(0f, 1f)

        synchronized(lock) {
            try {
                mediaPlayer?.setVolume(this.musicVolume, this.musicVolume)
            } catch (_: Throwable) {
            }
        }

        if (!musicEnabled || !appInForeground) {
            stopAndReleaseMusic()
        } else if (musicToggled || (trackChanged && currentScene == ParlorMusicScene.GAMEPLAY) || !isMusicActive()) {
            startMusicForCurrentScene(forceNewRandom = trackChanged && track == ParlorMusicTrack.SHUFFLE)
        }
    }

    override fun setMusicScene(scene: ParlorMusicScene, forceNewRandom: Boolean) {
        val sceneChanged = this.currentScene != scene
        this.currentScene = scene
        if (!musicEnabled || !appInForeground) {
            stopAndReleaseMusic()
            return
        }
        if (sceneChanged || (scene == ParlorMusicScene.GAMEPLAY && forceNewRandom) || !isMusicActive()) {
            startMusicForCurrentScene(forceNewRandom = forceNewRandom || sceneChanged)
        }
    }

    override fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (!inForeground) {
            synchronized(lock) {
                try {
                    if (mediaPlayer?.isPlaying == true) {
                        mediaPlayer?.pause()
                    }
                } catch (_: Throwable) {
                }
            }
        } else if (musicEnabled) {
            val resumed = synchronized(lock) {
                val player = mediaPlayer
                if (player != null) {
                    try {
                        player.setVolume(musicVolume, musicVolume)
                        player.start()
                        true
                    } catch (_: Throwable) {
                        false
                    }
                } else {
                    false
                }
            }
            if (!resumed) {
                startMusicForCurrentScene(forceNewRandom = false)
            }
        }
    }

    override fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        engineScope.launch(sfxDispatcher) {
            val pcm = synchronized(sfxCache) {
                sfxCache.getOrPut(sfx) { ParlorSfxSynthesizer.synthesizePcm16(sfx) }
            }
            playOneShotPcm(pcm, volume = 0.82f)
        }
    }

    override fun release() {
        stopAndReleaseMusic()
        engineScope.cancel()
    }

    private fun isMusicActive(): Boolean = synchronized(lock) {
        try {
            mediaPlayer?.isPlaying == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun startMusicForCurrentScene(forceNewRandom: Boolean) {
        if (!musicEnabled || !appInForeground) return

        val (targetResId, shouldLoop) = when (currentScene) {
            ParlorMusicScene.MENU -> R.raw.music_menu_grand_overture to true
            ParlorMusicScene.GAMEPLAY -> {
                val selected = preferredTrack
                if (selected == ParlorMusicTrack.SHUFFLE) {
                    val chosen = synchronized(lock) {
                        if (!forceNewRandom && shuffleBag.lastTrack != null) {
                            shuffleBag.lastTrack!!
                        } else {
                            shuffleBag.next()
                        }
                    }
                    (chosen.androidRawResId() ?: R.raw.music_game_01_evening_waltz) to false
                } else {
                    (selected.androidRawResId() ?: R.raw.music_game_01_evening_waltz) to true
                }
            }
        }

        synchronized(lock) {
            if (!forceNewRandom && activeResId == targetResId && shouldLoop) {
                try {
                    val p = mediaPlayer
                    if (p != null && p.isPlaying) {
                        p.setVolume(musicVolume, musicVolume)
                        return
                    }
                } catch (_: Throwable) {
                }
            }
        }

        playRawTrackAsync(targetResId, shouldLoop)
    }

    private fun playRawTrackAsync(@RawRes rawResId: Int, shouldLoop: Boolean) {
        val myToken = synchronized(lock) {
            releasePlayerLocked()
            playbackToken += 1L
            playbackToken
        }

        engineScope.launch(Dispatchers.IO) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val afd = appContext.resources.openRawResourceFd(rawResId)
                try {
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                } finally {
                    afd.close()
                }
                player.isLooping = shouldLoop
                player.setVolume(musicVolume, musicVolume)
                player.prepare()

                if (!shouldLoop) {
                    player.setOnCompletionListener {
                        val stillCurrent = synchronized(lock) { playbackToken == myToken }
                        if (stillCurrent && musicEnabled && appInForeground &&
                            currentScene == ParlorMusicScene.GAMEPLAY &&
                            preferredTrack == ParlorMusicTrack.SHUFFLE
                        ) {
                            startMusicForCurrentScene(forceNewRandom = true)
                        }
                    }
                }

                val attached = synchronized(lock) {
                    if (playbackToken == myToken && musicEnabled && appInForeground) {
                        mediaPlayer = player
                        activeResId = rawResId
                        true
                    } else {
                        false
                    }
                }

                if (attached) {
                    player.setVolume(musicVolume, musicVolume)
                    player.start()
                } else {
                    try {
                        player.release()
                    } catch (_: Throwable) {
                    }
                }
            } catch (_: Throwable) {
                try {
                    player.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun stopAndReleaseMusic() {
        synchronized(lock) {
            playbackToken += 1L
            releasePlayerLocked()
        }
    }

    private fun releasePlayerLocked() {
        mediaPlayer?.let { player ->
            try {
                player.setOnCompletionListener(null)
                if (player.isPlaying) {
                    player.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                player.release()
            } catch (_: Throwable) {
            }
        }
        mediaPlayer = null
        activeResId = null
    }

    private fun playOneShotPcm(pcm: ShortArray, volume: Float) {
        val byteSize = (pcm.size * 2).coerceAtLeast(
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        )
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Throwable) {
            return
        }

        try {
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume)
            track.play()
            val durationMs = ((pcm.size.toLong() * 1000L) / sampleRate) + 45L
            Thread.sleep(durationMs)
        } catch (_: Throwable) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }
}
