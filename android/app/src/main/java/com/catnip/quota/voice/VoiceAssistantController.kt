package com.catnip.quota.voice

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceUiState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val statusMessage: String? = null,
    val isSpeaking: Boolean = false
)

/**
 * Handles Thai/English voice input using Android's zero-permission system speech dialog
 * (RecognizerIntent.ACTION_RECOGNIZE_SPEECH) plus TextToSpeech readback.
 * Removing direct RECORD_AUDIO permission avoids Play Protect's overlay + background mic flags.
 */
class VoiceAssistantController(private val context: Context) {

    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val thai = Locale("th", "TH")
                val res = tts?.setLanguage(thai)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
                tts?.setPitch(1.08f)
                tts?.setSpeechRate(1.04f)
                ttsReady = true
            }
        }
    }

    fun buildSpeechIntent(): Intent {
        stopSpeaking()
        _voiceState.value = VoiceUiState(
            isListening = true,
            statusMessage = "เหมียวกำลังฟังอยู่... พูดภาษาไทยหรืออังกฤษได้เลย 🎤"
        )
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "th-TH")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "ถามแมวเมาแคทนิป เช่น ทำคลิป 10 วิได้อีกกี่คลิป?")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }

    fun onSpeechResult(transcript: String?) {
        val text = transcript.orEmpty().trim()
        _voiceState.value = VoiceUiState(
            isListening = false,
            partialTranscript = text,
            statusMessage = if (text.isEmpty()) "ไม่ได้ยินเสียง ลองกดไมค์พูดใหม่อีกทีนะเหมียว" else null
        )
    }

    fun onSpeechUnavailable() {
        _voiceState.value = VoiceUiState(
            isListening = false,
            statusMessage = "ไม่พบตัวรับเสียงในเครื่อง ลองพิมพ์ถามในช่องแชตแทนนะเหมียว"
        )
    }

    fun speak(text: String) {
        if (!ttsReady) return
        val clean = text
            .replace(Regex("[\\p{So}\\p{Cn}]"), " ")
            .replace("•", ",")
            .replace("\n", ". ")
            .take(450)
        _voiceState.value = _voiceState.value.copy(isSpeaking = true)
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "catnip_reply")
    }

    fun stopSpeaking() {
        tts?.stop()
        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
