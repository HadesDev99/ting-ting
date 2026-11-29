package com.tuan.tingting.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.tuan.tingting.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.ceil

class SpeechQueueManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val playbackQueue = Channel<SpeechRequest>(Channel.UNLIMITED)
    private val deferredQueue = Channel<SpeechRequest>(Channel.UNLIMITED)
    private val utteranceWaiters = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val ttsGeneration = AtomicLong(0L)
    private val pendingTts = AtomicReference<TextToSpeech?>(null)
    private val ttsLock = Any()

    private val _ttsStatus = MutableStateFlow(TtsStatus.INITIALIZING)
    val ttsStatus: StateFlow<TtsStatus> = _ttsStatus.asStateFlow()

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReadyDeferred = CompletableDeferred<Boolean>()

    init {
        initTts()
        scope.launch {
            for (request in playbackQueue) {
                processRequest(request)
            }
        }
        scope.launch {
            for (request in deferredQueue) {
                if (waitUntilCallEndsOrExpired(request.createdAtMillis)) {
                    playbackQueue.trySend(request)
                }
            }
        }
    }

    fun reinitializeTts() {
        synchronized(ttsLock) {
            val staleTts = tts
            tts = null
            val stalePending = pendingTts.getAndSet(null)
            utteranceWaiters.values.forEach { it.complete(Unit) }
            utteranceWaiters.clear()
            ttsReadyDeferred.complete(false)
            _ttsStatus.value = TtsStatus.INITIALIZING
            initTts()
            try {
                staleTts?.shutdown()
            } catch (_: Exception) {
            }
            if (stalePending != null && stalePending !== staleTts) {
                try {
                    stalePending.shutdown()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun enqueue(request: SpeechRequest) {
        if (request.deferDuringCall && isInPhoneCall()) {
            deferredQueue.trySend(request)
        } else {
            playbackQueue.trySend(request)
        }
    }

    fun previewChime(chimeSound: ChimeSound, customChimePath: String?) {
        enqueue(
            SpeechRequest(
                text = "",
                playChime = true,
                speechRate = 1.0f,
                autoBoostVolume = false,
                targetVolumePercent = 75,
                deferDuringCall = false,
                initialDelayMs = 0L,
                chimeSound = chimeSound,
                customChimePath = customChimePath
            )
        )
    }

    private fun initTts() {
        val gen = ttsGeneration.incrementAndGet()
        val deferred = CompletableDeferred<Boolean>()
        ttsReadyDeferred = deferred
        val createdRef = AtomicReference<TextToSpeech?>(null)

        val created = TextToSpeech(appContext) { status ->
            if (gen != ttsGeneration.get()) {
                val stale = createdRef.get()
                if (stale != null) {
                    pendingTts.compareAndSet(stale, null)
                    try {
                        stale.shutdown()
                    } catch (_: Exception) {
                    }
                }
                deferred.complete(false)
                return@TextToSpeech
            }

            if (status != TextToSpeech.SUCCESS) {
                val failed = createdRef.get()
                if (failed != null) {
                    pendingTts.compareAndSet(failed, null)
                    try {
                        failed.shutdown()
                    } catch (_: Exception) {
                    }
                }
                if (gen == ttsGeneration.get()) {
                    _ttsStatus.value = TtsStatus.UNAVAILABLE
                }
                deferred.complete(false)
                return@TextToSpeech
            }

            val instance = createdRef.get()
            if (instance != null) {
                configureTtsEngine(instance, deferred, gen)
            } else {
                scope.launch {
                    var attempts = 0
                    while (createdRef.get() == null && attempts < 20) {
                        if (gen != ttsGeneration.get()) {
                            deferred.complete(false)
                            return@launch
                        }
                        delay(25L)
                        attempts++
                    }
                    val resolved = createdRef.get()
                    if (gen != ttsGeneration.get()) {
                        if (resolved != null) {
                            pendingTts.compareAndSet(resolved, null)
                            try {
                                resolved.shutdown()
                            } catch (_: Exception) {
                            }
                        }
                        deferred.complete(false)
                        return@launch
                    }
                    if (resolved != null) {
                        configureTtsEngine(resolved, deferred, gen)
                    } else {
                        if (gen == ttsGeneration.get()) {
                            _ttsStatus.value = TtsStatus.UNAVAILABLE
                        }
                        deferred.complete(false)
                    }
                }
            }
        }
        synchronized(ttsLock) {
            createdRef.set(created)
            if (gen != ttsGeneration.get()) {
                try {
                    created.shutdown()
                } catch (_: Exception) {
                }
                deferred.complete(false)
            } else if (!deferred.isCompleted) {
                pendingTts.set(created)
            }
        }
    }

    private fun configureTtsEngine(
        instance: TextToSpeech,
        deferred: CompletableDeferred<Boolean>,
        gen: Long
    ) {
        if (gen != ttsGeneration.get()) {
            pendingTts.compareAndSet(instance, null)
            try {
                instance.shutdown()
            } catch (_: Exception) {
            }
            deferred.complete(false)
            return
        }

        val viLocale = Locale.forLanguageTag("vi-VN")
        val viAvailability = instance.isLanguageAvailable(viLocale)
        val resolvedStatus = if (viAvailability >= TextToSpeech.LANG_AVAILABLE) {
            instance.language = viLocale
            TtsStatus.READY_VIETNAMESE
        } else {
            val defaultResult = instance.setLanguage(Locale.getDefault())
            if (defaultResult >= TextToSpeech.LANG_AVAILABLE) {
                TtsStatus.FALLBACK_LOCALE
            } else {
                TtsStatus.UNAVAILABLE
            }
        }

        instance.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )

        instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                utteranceId?.let { utteranceWaiters.remove(it)?.complete(Unit) }
            }
        })

        synchronized(ttsLock) {
            pendingTts.compareAndSet(instance, null)
            if (gen != ttsGeneration.get()) {
                try {
                    instance.shutdown()
                } catch (_: Exception) {
                }
                deferred.complete(false)
                return
            }
            _ttsStatus.value = resolvedStatus
            tts = instance
            deferred.complete(true)
        }
    }

    private suspend fun processRequest(request: SpeechRequest) {
        if (request.deferDuringCall && isInPhoneCall()) {
            deferredQueue.trySend(request)
            return
        }

        val wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "TingTing:SpeechWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
        val focusRequest = buildAudioFocusRequest()
        var previousVolume: Int? = null
        var focusGranted = false

        try {
            try {
                wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS)
            } catch (_: Exception) {
            }

            if (request.initialDelayMs > 0L) {
                delay(request.initialDelayMs)
            }

            val focusResult = audioManager.requestAudioFocus(focusRequest)
            focusGranted = focusResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

            if (request.autoBoostVolume) {
                previousVolume = boostMediaVolumeIfNeeded(request.targetVolumePercent)
            }

            if (request.playChime) {
                playChimeSuspending(request.chimeSound, request.customChimePath)
                if (request.text.isNotBlank()) {
                    delay(120L)
                }
            }

            if (request.text.isNotBlank()) {
                speakTextSuspending(request.text, request.speechRate)
                delay(120L)
            }
        } catch (_: Exception) {
            // Never crash the queue consumer on audio/TTS errors
        } finally {
            if (previousVolume != null) {
                try {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previousVolume, 0)
                } catch (_: Exception) {
                }
            }
            if (focusGranted) {
                try {
                    audioManager.abandonAudioFocusRequest(focusRequest)
                } catch (_: Exception) {
                }
            }
            try {
                if (wakeLock.isHeld) wakeLock.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun isInPhoneCall(): Boolean {
        return when (audioManager.mode) {
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_IN_COMMUNICATION,
            AudioManager.MODE_RINGTONE -> true
            else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                audioManager.mode == AudioManager.MODE_CALL_SCREENING
        }
    }

    private suspend fun waitUntilCallEndsOrExpired(createdAtMillis: Long): Boolean {
        if (!isInPhoneCall()) return true

        val deadline = createdAtMillis + CALL_DEFER_TTL_MS
        if (System.currentTimeMillis() >= deadline) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val modeSignalRef = AtomicReference(CompletableDeferred<Unit>())
            val listener = AudioManager.OnModeChangedListener { mode ->
                val stillInCall = mode == AudioManager.MODE_IN_CALL ||
                    mode == AudioManager.MODE_IN_COMMUNICATION ||
                    mode == AudioManager.MODE_RINGTONE ||
                    mode == AudioManager.MODE_CALL_SCREENING
                if (!stillInCall) {
                    modeSignalRef.get().complete(Unit)
                }
            }
            val inlineExecutor = Executor { command -> command.run() }
            try {
                audioManager.addOnModeChangedListener(inlineExecutor, listener)
                while (true) {
                    val signal = CompletableDeferred<Unit>()
                    modeSignalRef.set(signal)
                    if (!isInPhoneCall()) break
                    val remaining = deadline - System.currentTimeMillis()
                    if (remaining <= 0L) return false
                    withTimeoutOrNull(minOf(CALL_POLL_INTERVAL_MS, remaining)) {
                        signal.await()
                    }
                }
            } finally {
                try {
                    audioManager.removeOnModeChangedListener(listener)
                } catch (_: Exception) {
                }
            }
        } else {
            while (isInPhoneCall()) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0L) return false
                delay(minOf(CALL_POLL_INTERVAL_MS, remaining))
            }
        }

        // Allow audio routing to settle back to speaker/Bluetooth after call ends
        delay(600L)
        return true
    }

    private fun buildAudioFocusRequest(): AudioFocusRequest {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        return AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .build()
    }

    private fun boostMediaVolumeIfNeeded(targetPercent: Int): Int? {
        return try {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val targetVol = ceil(maxVol * (targetPercent.coerceIn(30, 100) / 100.0)).toInt()
                .coerceIn(1, maxVol)
            if (currentVol < targetVol) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                currentVol
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun playChimeSuspending(
        chimeSound: ChimeSound,
        customChimePath: String?
    ) {
        val player = MediaPlayer()
        var completedNaturally = false
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val customFile = customChimePath?.takeIf { it.isNotBlank() }?.let(::File)
            var preparedCustom = false
            if (chimeSound == ChimeSound.CUSTOM && customFile != null && customFile.exists()) {
                try {
                    player.setAudioAttributes(attrs)
                    player.setDataSource(customFile.absolutePath)
                    player.prepare()
                    player.setVolume(0.8f, 0.8f)
                    preparedCustom = true
                } catch (_: Exception) {
                    try {
                        player.reset()
                    } catch (_: Exception) {
                    }
                }
            }
            if (!preparedCustom) {
                val resId = when (chimeSound) {
                    ChimeSound.TING_TING -> R.raw.ting_ting
                    ChimeSound.CASH_REGISTER -> R.raw.chime_keng
                    ChimeSound.SOFT_CHIME -> R.raw.chime_soft
                    ChimeSound.PING_SINGLE -> R.raw.chime_ping
                    ChimeSound.CUSTOM -> R.raw.ting_ting
                }
                val afd = appContext.resources.openRawResourceFd(resId) ?: return
                afd.use {
                    player.setAudioAttributes(attrs)
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    player.prepare()
                    player.setVolume(0.8f, 0.8f)
                }
            }

            withTimeoutOrNull(2500L) {
                suspendCancellableCoroutine<Unit> { cont ->
                    player.setOnCompletionListener {
                        completedNaturally = true
                        if (cont.isActive) cont.resume(Unit)
                    }
                    player.setOnErrorListener { _, _, _ ->
                        completedNaturally = true
                        if (cont.isActive) cont.resume(Unit)
                        true
                    }
                    player.start()
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                if (!completedNaturally && player.isPlaying) player.stop()
            } catch (_: Exception) {
            }
            try {
                player.release()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun speakTextSuspending(text: String, speechRate: Float) {
        var ready = withTimeoutOrNull(4000L) { ttsReadyDeferred.await() } ?: false
        var activeEngine = tts
        if (!ready || activeEngine == null || _ttsStatus.value == TtsStatus.UNAVAILABLE) {
            reinitializeTts()
            ready = withTimeoutOrNull(4000L) { ttsReadyDeferred.await() } ?: false
            activeEngine = tts
        }
        if (!ready || activeEngine == null || _ttsStatus.value == TtsStatus.UNAVAILABLE) return

        if (!speakOnce(activeEngine, text, speechRate)) {
            reinitializeTts()
            val retryReady = withTimeoutOrNull(4000L) { ttsReadyDeferred.await() } ?: false
            val retryEngine = tts
            if (!retryReady || retryEngine == null || _ttsStatus.value == TtsStatus.UNAVAILABLE) return
            speakOnce(retryEngine, text, speechRate)
        }
    }

    private suspend fun speakOnce(
        engine: TextToSpeech,
        text: String,
        speechRate: Float
    ): Boolean {
        val utteranceId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Unit>()
        utteranceWaiters[utteranceId] = deferred

        return try {
            engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.5f))
            val params = Bundle().apply {
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            }
            val result = engine.speak(text, TextToSpeech.QUEUE_ADD, params, utteranceId)
            if (result == TextToSpeech.ERROR) {
                utteranceWaiters.remove(utteranceId)
                false
            } else {
                val completed = withTimeoutOrNull(15_000L) {
                    deferred.await()
                }
                if (completed == null) {
                    try {
                        engine.stop()
                    } catch (_: Exception) {
                    }
                }
                true
            }
        } finally {
            utteranceWaiters.remove(utteranceId)
        }
    }

    private companion object {
        const val CALL_DEFER_TTL_MS = 5 * 60 * 1000L
        const val CALL_POLL_INTERVAL_MS = 1_000L
        const val WAKE_LOCK_TIMEOUT_MS = 25_000L
    }
}
