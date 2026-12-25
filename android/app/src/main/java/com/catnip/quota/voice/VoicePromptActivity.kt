package com.catnip.quota.voice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.catnip.quota.CatnipQuotaApp
import com.catnip.quota.overlay.FloatingCatnipService
import kotlinx.coroutines.launch

/**
 * Invisible translucent helper Activity triggered directly from the Microphone button on the
 * floating Catnip Cat logo. Pops up Android's zero-permission native Thai voice dialog right
 * over the user's current app without expanding the floating panel or leaving the screen!
 */
class VoicePromptActivity : ComponentActivity() {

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
                FloatingCatnipService.announceVoiceReply(this@VoicePromptActivity, reply)
                finish()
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
            FloatingCatnipService.announceVoiceReply(
                this,
                "ไม่พบตัวรับเสียงในเครื่อง ลองแตะแมวแล้วพิมพ์ถามได้นะเหมียว!"
            )
            finish()
        }
    }
}
