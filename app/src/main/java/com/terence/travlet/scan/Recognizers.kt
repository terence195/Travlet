package com.terence.travlet.scan

import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Picks the text-reading model that fits the trip.
 *
 * ML Kit has one on-device model per writing system, and a model only reads
 * its own script plus Latin letters and numbers. The trip's currency tells us
 * which country the user is in, so it picks the model:
 *
 *   JPY                -> Japanese
 *   KRW                -> Korean
 *   CNY, HKD, TWD, MOP -> Chinese (Simplified and Traditional), also SGD and MYR
 *   INR, NPR           -> Devanagari (Hindi, Nepali, Marathi)
 *   everything else    -> Latin (English, French, Spanish, German, Vietnamese, Malay...)
 *
 * Scripts with no ML Kit model (Thai, Arabic, Cyrillic, Greek...) fall back to
 * Latin: numbers and currency signs are still read, item names are not.
 */
object Recognizers {

    enum class Script { LATIN, CHINESE, JAPANESE, KOREAN, DEVANAGARI }

    fun scriptFor(currency: String): Script = when (currency) {
        "JPY" -> Script.JAPANESE
        "KRW" -> Script.KOREAN
        "CNY", "HKD", "TWD", "MOP", "SGD", "MYR" -> Script.CHINESE
        "INR", "NPR" -> Script.DEVANAGARI
        else -> Script.LATIN
    }

    fun forCurrency(currency: String): TextRecognizer = when (scriptFor(currency)) {
        Script.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        Script.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        Script.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        Script.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        Script.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
}
