@file:OptIn(ExperimentalWasmJsInterop::class)

package com.example.audio

import kotlinx.coroutines.*
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

private fun jsCreateAudioContext(): JsAny? =
    js("typeof AudioContext !== 'undefined' ? new AudioContext() : (typeof webkitAudioContext !== 'undefined' ? new webkitAudioContext() : null)")

private fun jsResumeAudioContext(ctx: JsAny): Unit =
    js("(() => { if (ctx && ctx.state === 'suspended') { try { ctx.resume().catch(function(){}); } catch (e) {} } })()")

private fun jsCreateFloat32Array(length: Int): JsAny =
    js("new Float32Array(length)")

private fun jsSetFloat32(arr: JsAny, index: Int, value: Float): Unit =
    js("arr[index] = value")

private fun jsCreateBufferFromFloat32(ctx: JsAny, samples: JsAny, sampleRate: Int): JsAny = js(
    """
    (() => {
        const buf = ctx.createBuffer(1, samples.length, sampleRate);
        buf.copyToChannel(samples, 0);
        return buf;
    })()
    """
)

private fun jsPlayAudioBuffer(ctx: JsAny, buffer: JsAny, volume: Float): Unit = js(
    """
    (() => {
        if (!ctx || !buffer) return;
        if (ctx.state === 'suspended') {
            try { ctx.resume().catch(function(){}); } catch (e) {}
        }
        const src = ctx.createBufferSource();
        src.buffer = buffer;
        const gain = ctx.createGain();
        gain.gain.value = Math.max(0, Math.min(1, volume));
        src.connect(gain);
        gain.connect(ctx.destination);
        src.start(0);
    })()
    """
)

private fun jsCreateAudio(src: String, loop: Boolean, volume: Float, onEnded: () -> Unit): JsAny = js(
    """
    (() => {
        const a = new Audio(src);
        a.loop = loop;
        a.preload = 'auto';
        a.volume = Math.max(0, Math.min(1, volume));
        a.onended = () => { onEnded(); };
        return a;
    })()
    """
)

private fun jsPlayAudio(audio: JsAny, onBlocked: () -> Unit): Unit = js(
    """
    (() => {
        try {
            const p = audio.play();
            if (p && typeof p.catch === 'function') {
                p.catch(() => { onBlocked(); });
            }
        } catch (e) {
            onBlocked();
        }
    })()
    """
)

private fun jsPauseAudio(audio: JsAny): Unit =
    js("(() => { try { audio.pause(); } catch (e) {} })()")

private fun jsStopAudio(audio: JsAny): Unit =
    js("(() => { try { audio.onended = null; audio.pause(); audio.removeAttribute('src'); audio.load(); } catch (e) {} })()")

private fun jsSetAudioVolume(audio: JsAny, volume: Float): Unit =
    js("(() => { try { audio.volume = Math.max(0, Math.min(1, volume)); } catch (e) {} })()")

private fun jsIsAudioPlaying(audio: JsAny): Boolean =
    js("Boolean(audio && !audio.paused && !audio.ended)")

/**
 * Browser Web Audio / HTML5 Audio implementation of [ParlorAudioEngine]:
 * - Uses the shared [ParlorSfxSynthesizer] PCM buffers over Web Audio API for crisp tabletop SFX.
 * - Streams universally compatible MP3 music tracks with the same [GameplayShuffleBag] and
 *   pinned-track selection as Android.
 * - Gracefully unlocks audio on the first user pointer/keyboard gesture to comply with browser
 *   autoplay policies.
 */
class WebParlorSoundEngine : ParlorAudioEngine {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var sfxEnabled: Boolean = true
    private var musicEnabled: Boolean = true
    private var musicVolume: Float = 0.45f
    private var preferredTrack: ParlorMusicTrack = ParlorMusicTrack.SHUFFLE
    private var currentScene: ParlorMusicScene = ParlorMusicScene.MENU
    private var appInForeground: Boolean = true
    private var autoplayBlocked: Boolean = false

    private val shuffleBag = GameplayShuffleBag()
    private var activeSrc: String? = null
    private var audioElement: JsAny? = null
    private var playbackToken: Long = 0L

    private var audioContext: JsAny? = null
    private val sfxBufferCache = HashMap<ParlorSfx, JsAny>()

    fun unlockAudio() {
        ensureAudioContext()?.let { jsResumeAudioContext(it) }
        if (autoplayBlocked && musicEnabled && appInForeground) {
            autoplayBlocked = false
            val existing = audioElement
            if (existing != null) {
                jsSetAudioVolume(existing, musicVolume)
                jsPlayAudio(existing) { autoplayBlocked = true }
            } else {
                startMusicForCurrentScene(forceNewRandom = false)
            }
        }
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

        audioElement?.let { jsSetAudioVolume(it, this.musicVolume) }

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
            audioElement?.let { jsPauseAudio(it) }
        } else if (musicEnabled) {
            val player = audioElement
            if (player != null) {
                jsSetAudioVolume(player, musicVolume)
                jsPlayAudio(player) { autoplayBlocked = true }
            } else {
                startMusicForCurrentScene(forceNewRandom = false)
            }
        }
    }

    override fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        val ctx = ensureAudioContext() ?: return
        val buffer = sfxBufferCache.getOrPut(sfx) {
            val floats = ParlorSfxSynthesizer.synthesizeFloat(sfx)
            val jsArr = jsCreateFloat32Array(floats.size)
            for (i in floats.indices) {
                jsSetFloat32(jsArr, i, floats[i])
            }
            jsCreateBufferFromFloat32(ctx, jsArr, ParlorSfxSynthesizer.SAMPLE_RATE)
        }
        jsPlayAudioBuffer(ctx, buffer, volume = 0.82f)
    }

    override fun release() {
        stopAndReleaseMusic()
        engineScope.cancel()
    }

    private fun ensureAudioContext(): JsAny? {
        if (audioContext == null) {
            audioContext = jsCreateAudioContext()
        }
        return audioContext
    }

    private fun isMusicActive(): Boolean {
        val el = audioElement ?: return false
        return jsIsAudioPlaying(el)
    }

    private fun startMusicForCurrentScene(forceNewRandom: Boolean) {
        if (!musicEnabled || !appInForeground) return

        val (targetSrc, shouldLoop) = when (currentScene) {
            ParlorMusicScene.MENU -> ParlorMusicTrack.MENU_WEB_FILE to true
            ParlorMusicScene.GAMEPLAY -> {
                val selected = preferredTrack
                if (selected == ParlorMusicTrack.SHUFFLE) {
                    val chosen = if (!forceNewRandom && shuffleBag.lastTrack != null) {
                        shuffleBag.lastTrack!!
                    } else {
                        shuffleBag.next()
                    }
                    (chosen.webFileName ?: ParlorMusicTrack.EVENING_WALTZ.webFileName!!) to false
                } else {
                    (selected.webFileName ?: ParlorMusicTrack.EVENING_WALTZ.webFileName!!) to true
                }
            }
        }

        if (!forceNewRandom && activeSrc == targetSrc && shouldLoop && isMusicActive()) {
            audioElement?.let { jsSetAudioVolume(it, musicVolume) }
            return
        }

        stopAndReleaseMusic()
        val myToken = playbackToken
        val audio = jsCreateAudio(targetSrc, shouldLoop, musicVolume) {
            if (playbackToken == myToken && !shouldLoop && musicEnabled && appInForeground &&
                currentScene == ParlorMusicScene.GAMEPLAY &&
                preferredTrack == ParlorMusicTrack.SHUFFLE
            ) {
                startMusicForCurrentScene(forceNewRandom = true)
            }
        }
        audioElement = audio
        activeSrc = targetSrc
        autoplayBlocked = false
        jsPlayAudio(audio) { autoplayBlocked = true }
    }

    private fun stopAndReleaseMusic() {
        playbackToken += 1L
        audioElement?.let { jsStopAudio(it) }
        audioElement = null
        activeSrc = null
        autoplayBlocked = false
    }
}
