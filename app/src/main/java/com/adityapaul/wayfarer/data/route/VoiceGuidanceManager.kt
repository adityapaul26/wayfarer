package com.adityapaul.wayfarer.data.route

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.adityapaul.wayfarer.data.settings.SpeedUnit
import java.util.Locale
import java.util.UUID

interface VoiceSpeaker {
    fun speak(text: String, flush: Boolean = true)
    fun stop()
    fun shutdown()
}

class AndroidVoiceGuidanceManager(
    context: Context
) : VoiceSpeaker {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val navAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(navAudioAttributes)
        .setAcceptsDelayedFocusGain(false)
        .build()

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingUtterance: String? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                engine.setAudioAttributes(navAudioAttributes)
                val defaultLocale = Locale.getDefault()
                val langResult = engine.setLanguage(defaultLocale)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                engine.setSpeechRate(1.0f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        abandonAudioFocus()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        abandonAudioFocus()
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        abandonAudioFocus()
                    }

                    override fun onStop(utteranceId: String?, interrupted: Boolean) {
                        abandonAudioFocus()
                    }
                })
                isReady = true
                pendingUtterance?.let { queued ->
                    pendingUtterance = null
                    speakInternal(queued, flush = true)
                }
            }
        }
    }

    override fun speak(text: String, flush: Boolean) {
        if (text.isBlank()) return
        if (!isReady) {
            pendingUtterance = text
            return
        }
        speakInternal(text, flush)
    }

    private fun speakInternal(text: String, flush: Boolean) {
        val engine = tts ?: return
        audioManager?.requestAudioFocus(focusRequest)
        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UUID.randomUUID().toString())
        }
        engine.speak(text, queueMode, params, UUID.randomUUID().toString())
    }

    override fun stop() {
        pendingUtterance = null
        tts?.stop()
        abandonAudioFocus()
    }

    override fun shutdown() {
        pendingUtterance = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
        abandonAudioFocus()
    }

    private fun abandonAudioFocus() {
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }
}

enum class CueStage {
    PREVIEW,
    APPROACHING,
    IMMEDIATE
}

/**
 * Pure Kotlin state machine that determines when a navigation voice prompt should be emitted,
 * preventing duplicate announcements across frequent GPS updates.
 */
class TurnVoiceCueTracker {

    private val announcedByStep = mutableMapOf<Int, MutableSet<CueStage>>()
    private var announcedArrival = false
    private var lastOffRouteTimestampMs = 0L

    fun reset() {
        announcedByStep.clear()
        announcedArrival = false
        lastOffRouteTimestampMs = 0L
    }

    fun evaluateCue(
        upcomingStep: RouteStep?,
        distanceToManeuverMeters: Double,
        transportMode: TransportMode,
        speedUnit: SpeedUnit,
        hasArrived: Boolean
    ): String? {
        if (hasArrived) {
            if (!announcedArrival && upcomingStep != null) {
                announcedArrival = true
                return ManeuverFormatter.formatSpokenAnnouncement(
                    step = upcomingStep,
                    distanceMeters = 0.0,
                    speedUnit = speedUnit,
                    isImmediate = true
                )
            }
            return null
        }

        val step = upcomingStep ?: return null
        if (step.maneuverType == ManeuverType.DEPART) return null

        val thresholds = when (transportMode) {
            TransportMode.DRIVING -> Triple(800.0, 250.0, 45.0)
            TransportMode.CYCLING -> Triple(400.0, 140.0, 30.0)
            TransportMode.WALKING -> Triple(250.0, 80.0, 20.0)
        }
        val (previewMax, approachMax, immediateMax) = thresholds
        val announced = announcedByStep.getOrPut(step.index) { mutableSetOf() }

        return when {
            distanceToManeuverMeters <= immediateMax -> {
                if (announced.add(CueStage.IMMEDIATE)) {
                    announced.add(CueStage.APPROACHING)
                    announced.add(CueStage.PREVIEW)
                    ManeuverFormatter.formatSpokenAnnouncement(
                        step = step,
                        distanceMeters = distanceToManeuverMeters,
                        speedUnit = speedUnit,
                        isImmediate = true
                    )
                } else null
            }

            distanceToManeuverMeters <= approachMax -> {
                if (announced.add(CueStage.APPROACHING)) {
                    announced.add(CueStage.PREVIEW)
                    ManeuverFormatter.formatSpokenAnnouncement(
                        step = step,
                        distanceMeters = distanceToManeuverMeters,
                        speedUnit = speedUnit,
                        isImmediate = false
                    )
                } else null
            }

            distanceToManeuverMeters <= previewMax && distanceToManeuverMeters > approachMax + 150.0 -> {
                if (announced.add(CueStage.PREVIEW)) {
                    ManeuverFormatter.formatSpokenAnnouncement(
                        step = step,
                        distanceMeters = distanceToManeuverMeters,
                        speedUnit = speedUnit,
                        isImmediate = false
                    )
                } else null
            }

            else -> null
        }
    }

    fun shouldAnnounceOffRoute(nowMs: Long = System.currentTimeMillis()): Boolean {
        return if (nowMs - lastOffRouteTimestampMs >= 12_000L) {
            lastOffRouteTimestampMs = nowMs
            true
        } else {
            false
        }
    }
}
