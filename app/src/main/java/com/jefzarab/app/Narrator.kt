package com.jefzarab.app

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

class Narrator(ctx: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(ctx, this)
    private var ready = false
    var arOk by mutableStateOf(false)
    var idOk by mutableStateOf(false)
    var checked by mutableStateOf(false)

    private val arabic = Locale("ar")
    private val indo = Locale("id", "ID")

    override fun onInit(status: Int) {
        val t = tts ?: return
        if (status == TextToSpeech.SUCCESS) {
            ready = true
            arOk = t.isLanguageAvailable(arabic) >= TextToSpeech.LANG_AVAILABLE
            idOk = t.isLanguageAvailable(indo) >= TextToSpeech.LANG_AVAILABLE
        }
        checked = true
    }

    /** Mengembalikan true bila suara benar-benar diputar sampai selesai. */
    suspend fun say(text: String, isArabic: Boolean): Boolean {
        val t = tts ?: return false
        if (!ready || (isArabic && !arOk) || (!isArabic && !idOk)) return false
        t.language = if (isArabic) arabic else indo
        t.setSpeechRate(if (isArabic) 0.8f else 0.95f)
        val id = UUID.randomUUID().toString()
        return suspendCancellableCoroutine { c ->
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == id && c.isActive) c.resume(true)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == id && c.isActive) c.resume(false)
                }
            })
            c.invokeOnCancellation { t.stop() }
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        }
    }

    fun stop() { tts?.stop() }

    fun shutdown() {
        tts?.stop(); tts?.shutdown(); tts = null
    }
}
