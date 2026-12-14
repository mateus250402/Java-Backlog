package com.gamesbacklog.app.data

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * On-device English -> Portuguese translation of IGDB summaries (ML Kit).
 * The model (~30 MB) is downloaded once on first use; afterwards it works offline.
 * Any failure returns null so the UI keeps the original text.
 */
object SummaryTranslator {
    private val translator by lazy {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.PORTUGUESE)
                .build(),
        )
    }
    private val cache = android.util.LruCache<String, String>(64)
    private val mutex = Mutex()
    @Volatile private var modelReady = false

    val isModelReady: Boolean get() = modelReady

    fun cached(text: String): String? = cache.get(text)

    suspend fun translate(text: String): String? = runCatching {
        cache.get(text)?.let { return it }
        mutex.withLock {
            if (!modelReady) {
                translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                modelReady = true
            }
        }
        // Translate paragraph by paragraph: keeps line breaks and avoids truncation on long texts.
        val lines = text.split("\n").map { line ->
            if (line.isBlank()) line else translator.translate(line).await()
        }
        lines.joinToString("\n").also { cache.put(text, it) }
    }.getOrNull()
}
