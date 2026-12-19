package com.example.mediremind.alarm

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class VoiceSelection(val voice: String, val offline: Boolean)

/** Google Vietnamese voices shared by both the early reminder and the dose alarm. */
class VietnameseSpeech(private val context: Context) : AutoCloseable {
    private var tts: TextToSpeech? = null

    suspend fun initialize(): VoiceSelection = withTimeout(10_000) {
        suspendCancellableCoroutine { continuation ->
            val googleInstalled = runCatching { context.packageManager.getApplicationInfo(GOOGLE_ENGINE, 0) }.isSuccess
            if (!googleInstalled) {
                continuation.resumeWithException(IllegalStateException("Hãy cài công cụ giọng nói của Google và tải giọng nữ tiếng Việt."))
                return@suspendCancellableCoroutine
            }
            val listener = TextToSpeech.OnInitListener { status ->
                // Some engines report initialization before the constructor assignment completes.
                Handler(Looper.getMainLooper()).post {
                    if (!continuation.isActive) return@post
                    try {
                        val speech = requireNotNull(tts)
                        check(status == TextToSpeech.SUCCESS) { "Không khởi động được giọng đọc. Mở cài đặt giọng nói để kiểm tra." }
                        val selected = speech.voices.orEmpty()
                            .filter { it.locale.language == "vi" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                            .filter { isGoogleFemaleVoice(it.name) }
                            .sortedWith(compareBy<Voice> { it.isNetworkConnectionRequired }
                                .thenByDescending { it.quality }.thenBy { it.name })
                            .firstOrNull { speech.setVoice(it) == TextToSpeech.SUCCESS }
                        check(selected != null) { "Hãy tải giọng nữ tiếng Việt của Google rồi nghe thử lại." }
                        speech.setAudioAttributes(audioAttributes())
                        speech.setSpeechRate(0.85f)
                        speech.setPitch(1.0f)
                        continuation.resume(VoiceSelection(selected.name, !selected.isNetworkConnectionRequired))
                    } catch (failure: Exception) { continuation.resumeWithException(failure) }
                }
            }
            tts = TextToSpeech(context.applicationContext, listener, GOOGLE_ENGINE)
            continuation.invokeOnCancellation { close() }
        }
    }

    suspend fun speak(text: String) = withTimeout(35_000) {
        require(text.length <= TextToSpeech.getMaxSpeechInputLength()) { "Lời nhắc quá dài; hãy xem đủ nội dung trong app." }
        val speech = requireNotNull(tts)
        suspendCancellableCoroutine<Unit> { continuation ->
            val utteranceId = UUID.randomUUID().toString()
            speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    if (id == utteranceId && continuation.isActive) continuation.resume(Unit)
                }
                @Deprecated("Required by TextToSpeech")
                override fun onError(id: String?) {
                    if (id == utteranceId && continuation.isActive)
                        continuation.resumeWithException(IllegalStateException("Không đọc được lời nhắc. Kiểm tra giọng tiếng Việt và nghe thử lại."))
                }
                override fun onError(id: String?, errorCode: Int) { onError(id) }
            })
            continuation.invokeOnCancellation { speech.stop() }
            val parameters = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
            if (speech.speak(text, TextToSpeech.QUEUE_FLUSH, parameters, utteranceId) == TextToSpeech.ERROR && continuation.isActive)
                continuation.resumeWithException(IllegalStateException("Giọng đọc chưa sẵn sàng. Kiểm tra cài đặt giọng nói."))
        }
    }

    override fun close() { tts?.stop(); tts?.shutdown(); tts = null }

    companion object {
        const val GOOGLE_ENGINE = "com.google.android.tts"
        // The Android Voice API exposes no gender field. Use the known Google voice IDs.
        private val femaleVoiceIds = setOf("vi-vn-x-vie", "vi-vn-x-vic", "vi-vn-x-qft")

        internal fun isGoogleFemaleVoice(name: String): Boolean =
            name.lowercase(Locale.ROOT).removeSuffix("-local").removeSuffix("-network") in femaleVoiceIds

        fun audioAttributes(): AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    }
}
