package com.terence.travlet.scan

import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Translates scanned item names into English, on the phone (Google ML Kit).
 *
 * The first time a language is used, its model (about 30 MB) is downloaded,
 * so that needs internet once. After that translation works offline.
 */
object LabelTranslator {

    private val identifier by lazy { LanguageIdentification.getClient() }
    private val translators = mutableMapOf<String, Translator>()

    /**
     * The English name for [text], or null when it is already English, has no words,
     * or can't be translated. [localCurrency] helps tell Chinese, Japanese and Korean
     * apart, since short names written in Chinese characters look alike.
     */
    suspend fun toEnglish(text: String, localCurrency: String): String? {
        // Skip what looks like misread noise: too short, or mostly symbols and digits.
        val letters = text.count { it.isLetter() }
        if (letters < 2 || letters < text.count { !it.isWhitespace() } / 2) return null
        val source = sourceLanguage(text, localCurrency) ?: return null
        if (source == TranslateLanguage.ENGLISH) return null

        val translator = synchronized(translators) {
            translators.getOrPut(source) {
                Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(source)
                        .setTargetLanguage(TranslateLanguage.ENGLISH)
                        .build()
                )
            }
        }
        translator.downloadModelIfNeeded().awaitResult()
        val english = translator.translate(text).awaitResult().trim()
        return english.takeIf { it.isNotBlank() && !it.equals(text.trim(), ignoreCase = true) }
    }

    private suspend fun sourceLanguage(text: String, localCurrency: String): String? {
        // The writing itself settles it for Japanese kana and Korean hangul.
        if (text.any { it in '぀'..'ヿ' }) return TranslateLanguage.JAPANESE
        if (text.any { it in '가'..'힯' || it in 'ᄀ'..'ᇿ' }) return TranslateLanguage.KOREAN
        // Chinese characters alone: use the country the trip is in.
        if (text.any { it in '一'..'鿿' }) {
            return when (localCurrency) {
                "JPY" -> TranslateLanguage.JAPANESE
                "KRW" -> TranslateLanguage.KOREAN
                else -> TranslateLanguage.CHINESE
            }
        }
        // Any other script: let ML Kit identify the language.
        val tag = identifier.identifyLanguage(text).awaitResult()
        if (tag == "und") return null
        return TranslateLanguage.fromLanguageTag(tag)
    }

    /** Waits for a Google Play Services task to finish, inside a coroutine. */
    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }
}
