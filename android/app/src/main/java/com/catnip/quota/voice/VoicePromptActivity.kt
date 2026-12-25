package com.catnip.quota.voice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.catnip.quota.CatnipQuotaApp
import com.catnip.quota.overlay.FloatingCatnipService
import com.catnip.quota.widget.CatnipWidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Invisible translucent helper Activity triggered directly from either:
 * - The Microphone button on the 3x3 Home Screen Widget (works even when Float is OFF!)
 * - The Microphone button on the Floating Catnip Cat logo
 * Uses Android's zero-permission native Thai voice dialog, updates all Home Screen Widgets,
 * announces on Float (if running), and speaks back in Thai via TextToSpeech!
 */
class VoicePromptActivity : ComponentActivity() {

    private var standaloneTts: TextToSpeech? = null

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val transcript = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        } else {
            null
        }

        if (!transcript.isNullOrBlank()) {
            val repo = (application as CatnipQuotaApp).repository
            lifecycleScope.launch {
                val reply = repo.askAdvisor(transcript)
                CatnipWidgetUpdater.updateAllWidgets(this@VoicePromptActivity, repo.state.value)

                if (repo.state.value.isOverlayRunning) {
                    FloatingCatnipService.announceVoiceReply(this@VoicePromptActivity, reply)
                    finish()
                } else {
                    // Standalone Widget mode (Float is OFF): show Toast & speak via TTS!
                    Toast.makeText(
                        this@VoicePromptActivity,
                        "🐱 ${reply.take(180)}",
                        Toast.LENGTH_LONG
                    ).show()
                    if (repo.state.value.voiceReadbackEnabled) {
                        speakAndFinish(reply)
                    } else {
                        finish()
                    }
                }
            }
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "th-TH")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "คุยกับแมวเมาแคทนิปได้เลย! 🐱🎤")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            val fallback = "ไม่พบตัวรับเสียงในเครื่อง ลองเปิดแอปแล้วพิมพ์ถามได้นะเหมียว!"
            val repo = (application as CatnipQuotaApp).repository
            if (repo.state.value.isOverlayRunning) {
                FloatingCatnipService.announceVoiceReply(this, fallback)
            } else {
                Toast.makeText(this, fallback, Toast.LENGTH_LONG).show()
            }
            finish()
        }
    }

    private fun speakAndFinish(reply: String) {
        val clean = reply
            .replace(Regex("[\\p{So}\\p{Cn}]"), " ")
            .replace("•", ",")
            .replace("\n", ". ")
            .take(400)
        standaloneTts = TextToSpeech(applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = standaloneTts?.setLanguage(Locale("th", "TH"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    standaloneTts?.setLanguage(Locale.US)
                }
                standaloneTts?.setPitch(1.08f)
                standaloneTts?.setSpeechRate(1.04f)
                standaloneTts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "widget_voice_reply")
                lifecycleScope.launch {
                    delay(6500L)
                    finish()
                }
            } else {
                finish()
            }
        }
    }

    override fun onDestroy() {
        standaloneTts?.stop()
        standaloneTts?.shutdown()
        standaloneTts = null
        super.onDestroy()
    }
}
