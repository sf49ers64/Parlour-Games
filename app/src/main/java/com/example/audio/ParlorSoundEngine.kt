package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.example.R
import kotlinx.coroutines.*
import kotlin.math.*

enum class ParlorSfx {
    WOOD_PLACE,
    DISC_FLIP,
    DISC_DROP,
    STONE_SOW,
    DICE_ROLL,
    CAPTURE,
    CROWN_OR_BONUS,
    HINT_CHIME,
    UNDO_TAP,
    VICTORY_FANFARE,
    DEFEAT_CADENCE,
    DRAW_CADENCE
}

enum class ParlorMusicScene {
    MENU,
    GAMEPLAY
}

enum class ParlorMusicTrack(
    val id: String,
    val displayName: String,
    val subtitle: String,
    @RawRes val rawResId: Int? = null
) {
    SHUFFLE(
        id = "shuffle",
        displayName = "Random Shuffle",
        subtitle = "Randomly cycles through all 6 in-game songs",
        rawResId = null
    ),
    EVENING_WALTZ(
        id = "evening_waltz",
        displayName = "Evening Waltz",
        subtitle = "Warm chamber 3/4 waltz",
        rawResId = R.raw.music_game_01_evening_waltz
    ),
    FIRESIDE_RAGTIME(
        id = "fireside_ragtime",
        displayName = "Fireside Ragtime",
        subtitle = "Breezy vintage parlour stride",
        rawResId = R.raw.music_game_02_fireside_ragtime
    ),
    VELVET_NOCTURNE(
        id = "velvet_nocturne",
        displayName = "Velvet Nocturne",
        subtitle = "Late-night jazz lounge",
        rawResId = R.raw.music_game_03_velvet_nocturne
    ),
    EMERALD_BOSSA(
        id = "emerald_bossa",
        displayName = "Emerald Bossa",
        subtitle = "Warm lounge bossa nova",
        rawResId = R.raw.music_game_04_emerald_bossa
    ),
    CANDLELIGHT_MINUET(
        id = "candlelight_minuet",
        displayName = "Candlelight Minuet",
        subtitle = "Gentle classical parlour minuet",
        rawResId = R.raw.music_game_05_candlelight_minuet
    ),
    BRASS_LAMP_SWING(
        id = "brass_lamp_swing",
        displayName = "Brass Lamp Swing",
        subtitle = "Upbeat club swing",
        rawResId = R.raw.music_game_06_brass_lamp_swing
    );

    companion object {
        val gameTracks: List<ParlorMusicTrack> = entries.filter { it.rawResId != null }

        fun fromId(id: String): ParlorMusicTrack =
            entries.find { it.id == id } ?: SHUFFLE
    }
}

/**
 * Audio engine for Parlor - Board Games.
 * Plays bundled stereo OGG Vorbis soundtrack assets via MediaPlayer (Grand Parlor Overture in
 * menus and randomized 6-track playback during gameplay) alongside crisp procedural tabletop SFX.
 */
class ParlorSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val sampleRate = 22050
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
    private var shuffleBag: MutableList<ParlorMusicTrack> = mutableListOf()
    private var lastShuffledTrack: ParlorMusicTrack? = null

    private val sfxCache = HashMap<ParlorSfx, ShortArray>()

    /**
     * One-shot SFX block a thread until the sound finishes, so they run on a small dedicated
     * slice of the IO pool. This keeps them off Dispatchers.Default (where the AI searches run)
     * and caps how many AudioTracks can be alive at once.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val sfxDispatcher = Dispatchers.IO.limitedParallelism(4)

    init {
        // Pre-warm tabletop SFX off the main thread for instant tactile response
        engineScope.launch {
            ParlorSfx.entries.forEach { sfx ->
                synchronized(sfxCache) {
                    if (!sfxCache.containsKey(sfx)) {
                        sfxCache[sfx] = synthesizeSfx(sfx)
                    }
                }
            }
        }
    }

    fun updateSettings(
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

    fun setMusicScene(scene: ParlorMusicScene, forceNewRandom: Boolean = false) {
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

    fun onForegroundChanged(inForeground: Boolean) {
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

    fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        engineScope.launch(sfxDispatcher) {
            val pcm = synchronized(sfxCache) {
                sfxCache.getOrPut(sfx) { synthesizeSfx(sfx) }
            }
            playOneShotPcm(pcm, volume = 0.82f)
        }
    }

    fun release() {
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

    private fun nextShuffledGameTrack(): ParlorMusicTrack {
        synchronized(lock) {
            if (shuffleBag.isEmpty()) {
                shuffleBag = ParlorMusicTrack.gameTracks.shuffled().toMutableList()
                // Avoid playing the exact same track twice in a row across bag refills
                if (shuffleBag.size > 1 && shuffleBag.first() == lastShuffledTrack) {
                    val first = shuffleBag.removeAt(0)
                    shuffleBag.add(first)
                }
            }
            val next = shuffleBag.removeAt(0)
            lastShuffledTrack = next
            return next
        }
    }

    private fun startMusicForCurrentScene(forceNewRandom: Boolean) {
        if (!musicEnabled || !appInForeground) return

        val (targetResId, shouldLoop) = when (currentScene) {
            ParlorMusicScene.MENU -> R.raw.music_menu_grand_overture to true
            ParlorMusicScene.GAMEPLAY -> {
                val selected = preferredTrack
                if (selected == ParlorMusicTrack.SHUFFLE) {
                    val chosen = if (!forceNewRandom && lastShuffledTrack != null) {
                        lastShuffledTrack!!
                    } else {
                        nextShuffledGameTrack()
                    }
                    (chosen.rawResId ?: R.raw.music_game_01_evening_waltz) to false
                } else {
                    (selected.rawResId ?: R.raw.music_game_01_evening_waltz) to true
                }
            }
        }

        // Skip restarting if the exact same looping track is already playing cleanly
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
                        // Automatically advance to another random gameplay track when current song ends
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

    // --- PROCEDURAL TABLETOP SOUND EFFECTS ---

    private fun synthesizeSfx(sfx: ParlorSfx): ShortArray = when (sfx) {
        ParlorSfx.WOOD_PLACE -> renderBuffer(0.095f) { buf ->
            addWoodKnock(buf, startSec = 0f, baseFreq = 250f, amp = 0.72f, decay = 38f)
            addWoodKnock(buf, startSec = 0.004f, baseFreq = 610f, amp = 0.34f, decay = 68f)
        }
        ParlorSfx.DISC_FLIP -> renderBuffer(0.14f) { buf ->
            addWoodKnock(buf, startSec = 0f, baseFreq = 390f, amp = 0.45f, decay = 55f)
            addFeltNote(buf, startSec = 0.025f, freq = 523.25f, duration = 0.09f, amp = 0.28f)
            addFeltNote(buf, startSec = 0.055f, freq = 659.25f, duration = 0.08f, amp = 0.24f)
        }
        ParlorSfx.DISC_DROP -> renderBuffer(0.24f) { buf ->
            addWoodKnock(buf, startSec = 0f, baseFreq = 210f, amp = 0.75f, decay = 36f)
            addWoodKnock(buf, startSec = 0.075f, baseFreq = 265f, amp = 0.46f, decay = 48f)
            addWoodKnock(buf, startSec = 0.135f, baseFreq = 320f, amp = 0.22f, decay = 62f)
        }
        ParlorSfx.STONE_SOW -> renderBuffer(0.22f) { buf ->
            addGlassClink(buf, startSec = 0f, freq = 1480f, amp = 0.38f)
            addGlassClink(buf, startSec = 0.055f, freq = 1660f, amp = 0.32f)
            addGlassClink(buf, startSec = 0.11f, freq = 1880f, amp = 0.28f)
        }
        ParlorSfx.DICE_ROLL -> renderBuffer(0.36f) { buf ->
            addWoodKnock(buf, startSec = 0.00f, baseFreq = 420f, amp = 0.48f, decay = 55f)
            addWoodKnock(buf, startSec = 0.038f, baseFreq = 560f, amp = 0.42f, decay = 62f)
            addWoodKnock(buf, startSec = 0.082f, baseFreq = 350f, amp = 0.52f, decay = 48f)
            addWoodKnock(buf, startSec = 0.130f, baseFreq = 490f, amp = 0.40f, decay = 56f)
            addWoodKnock(buf, startSec = 0.185f, baseFreq = 390f, amp = 0.32f, decay = 60f)
            addWoodKnock(buf, startSec = 0.245f, baseFreq = 460f, amp = 0.22f, decay = 70f)
        }
        ParlorSfx.CAPTURE -> renderBuffer(0.18f) { buf ->
            addWoodKnock(buf, startSec = 0f, baseFreq = 190f, amp = 0.75f, decay = 34f)
            addWoodKnock(buf, startSec = 0.045f, baseFreq = 330f, amp = 0.55f, decay = 42f)
            addFeltNote(buf, startSec = 0.05f, freq = 440f, duration = 0.11f, amp = 0.22f)
        }
        ParlorSfx.CROWN_OR_BONUS -> renderBuffer(0.46f) { buf ->
            addFeltNote(buf, 0.00f, 523.25f, 0.22f, 0.34f)
            addFeltNote(buf, 0.08f, 659.25f, 0.24f, 0.36f)
            addFeltNote(buf, 0.16f, 783.99f, 0.28f, 0.38f)
            addFeltNote(buf, 0.24f, 1046.50f, 0.22f, 0.34f)
        }
        ParlorSfx.HINT_CHIME -> renderBuffer(0.32f) { buf ->
            addGlassClink(buf, 0.00f, 987.77f, 0.28f)
            addFeltNote(buf, 0.06f, 1318.51f, 0.24f, 0.26f)
        }
        ParlorSfx.UNDO_TAP -> renderBuffer(0.14f) { buf ->
            addWoodKnock(buf, 0.00f, 340f, 0.42f, 50f)
            addWoodKnock(buf, 0.05f, 220f, 0.36f, 45f)
        }
        ParlorSfx.VICTORY_FANFARE -> renderBuffer(1.05f) { buf ->
            addFeltNote(buf, 0.00f, 349.23f, 0.24f, 0.34f)
            addFeltNote(buf, 0.12f, 440.00f, 0.24f, 0.36f)
            addFeltNote(buf, 0.24f, 523.25f, 0.28f, 0.38f)
            addFeltNote(buf, 0.36f, 698.46f, 0.64f, 0.42f)
            addFeltNote(buf, 0.36f, 523.25f, 0.64f, 0.26f)
            addFeltNote(buf, 0.36f, 440.00f, 0.64f, 0.22f)
            addFeltNote(buf, 0.36f, 174.61f, 0.64f, 0.26f)
        }
        ParlorSfx.DEFEAT_CADENCE -> renderBuffer(0.85f) { buf ->
            addFeltNote(buf, 0.00f, 440.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.18f, 392.00f, 0.26f, 0.28f)
            addFeltNote(buf, 0.36f, 349.23f, 0.46f, 0.32f)
            addFeltNote(buf, 0.36f, 293.66f, 0.46f, 0.24f)
            addFeltNote(buf, 0.36f, 220.00f, 0.46f, 0.22f)
        }
        ParlorSfx.DRAW_CADENCE -> renderBuffer(0.55f) { buf ->
            addFeltNote(buf, 0.00f, 392.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.16f, 440.00f, 0.36f, 0.30f)
            addFeltNote(buf, 0.16f, 329.63f, 0.36f, 0.22f)
        }
    }

    // --- DSP BUILDING BLOCKS ---

    private fun renderBuffer(durationSec: Float, block: (FloatArray) -> Unit): ShortArray {
        val buf = FloatArray((durationSec * sampleRate).toInt().coerceAtLeast(1))
        block(buf)
        return floatToPcm16(buf)
    }

    private fun addWoodKnock(buf: FloatArray, startSec: Float, baseFreq: Float, amp: Float, decay: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.11f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay) * minOf(1f, t * 900f)
            val freq = baseFreq * (1f + 0.35f * exp(-t * 95f))
            val body = sin(2.0 * PI * freq * t) + 0.38 * sin(2.0 * PI * freq * 2.42 * t)
            buf[idx] += (body * env * amp).toFloat()
        }
    }

    private fun addGlassClink(buf: FloatArray, startSec: Float, freq: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.10f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 42f) * minOf(1f, t * 1400f)
            val tone = sin(2.0 * PI * freq * t) + 0.45 * sin(2.0 * PI * freq * 2.71 * t)
            buf[idx] += (tone * env * amp).toFloat()
        }
    }

    private fun addFeltNote(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = ((duration + 0.08f) * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val attack = minOf(1f, t / 0.014f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val decay = exp(-t * 2.8f)
            val env = attack * release * decay
            val wave = sin(2.0 * PI * freq * t) +
                0.24 * sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 4.5) +
                0.08 * sin(2.0 * PI * freq * 3.0 * t) * exp(-t * 8.0)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun floatToPcm16(buf: FloatArray): ShortArray {
        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val shaped = tanh(buf[i].toDouble()).toFloat()
            out[i] = (shaped * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
