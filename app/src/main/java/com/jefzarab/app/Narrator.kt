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

fun isAr(c: Char) =
    c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' || c in '\uFB50'..'\uFDFF' || c in '\uFE70'..'\uFEFF'

fun hasArabic(s: String) = s.any { isAr(it) }

/**
 * Memecah teks campuran menjadi potongan Arab / bukan-Arab.
 * keepAll = true: semua karakter dipertahankan (untuk tampilan).
 * keepAll = false: potongan tanpa huruf dibuang (untuk suara).
 */
fun splitRuns(text: String, keepAll: Boolean = false): List<Pair<String, Boolean>> {
    val out = mutableListOf<Pair<String, Boolean>>()
    val sb = StringBuilder()
    var cur: Boolean? = null
    for (ch in text) {
        if (isAr(ch)) {
            if (cur == false) { out.add(sb.toString() to false); sb.clear() }
            cur = true
        } else if (ch.isLetterOrDigit()) {
            if (cur == true) { out.add(sb.toString() to true); sb.clear() }
            cur = false
        }
        sb.append(ch)
    }
    if (sb.isNotEmpty()) out.add(sb.toString() to (cur ?: false))
    return if (keepAll) out
    else out.filter { p -> p.first.any { it.isLetterOrDigit() || isAr(it) } }
}

class Narrator(ctx: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(ctx, this)
    private var ready = false
    var arOk by mutableStateOf(false)
    var idOk by mutableStateOf(false)
    var checked by mutableStateOf(false)

    private val arabic = Locale("ar")
    private val indo = Locale("id", "ID")

    override fun onInit(status: Int) {
        val t = tts
        if (t != null && status == TextToSpeech.SUCCESS) {
            ready = true
            arOk = t.isLanguageAvailable(arabic) >= TextToSpeech.LANG_AVAILABLE
            idOk = t.isLanguageAvailable(indo) >= TextToSpeech.LANG_AVAILABLE
        }
        checked = true
    }

    /** true bila suara benar-benar diputar sampai selesai. */
    suspend fun say(text: String, isArabic: Boolean, rate: Float = 1f): Boolean {
        val t = tts ?: return false
        if (!ready || (isArabic && !arOk) || (!isArabic && !idOk)) return false
        t.setLanguage(if (isArabic) arabic else indo)
        t.setSpeechRate((if (isArabic) 0.85f else 1f) * rate)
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

    /** Membaca teks campuran: bagian Arab pakai suara Arab, sisanya suara Indonesia. */
    suspend fun speakMixed(text: String, rate: Float = 1f): Boolean {
        var any = false
        for ((part, ar) in splitRuns(text)) {
            if (say(part, ar, rate)) any = true
        }
        return any
    }

    fun stop() { tts?.stop() }

    fun shutdown() {
        tts?.stop(); tts?.shutdown(); tts = null
    }
}
