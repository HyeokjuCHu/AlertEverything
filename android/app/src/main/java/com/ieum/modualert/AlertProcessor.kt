package com.ieum.modualert

import android.content.Context
import android.util.Log
import org.json.JSONObject

/**
 * Shared pipeline for turning a captured notification's text (or a manual
 * test string) into a simplified alert: calls the backend, saves history,
 * and posts the resulting notification. Used by both AlertListenerService
 * (real captured notifications) and MainActivity's test button.
 */
object AlertProcessor {
    private const val TAG = "AlertProcessor"

    val DISASTER_KEYWORDS = listOf(
        "재난", "재난문자", "안전안내", "대피", "호우", "폭염", "산불", "지진", "실종경보", "특보",
    )
    val WELFARE_KEYWORDS = listOf(
        "지원", "공고", "신청", "대상자", "지자체", "주민센터", "복지",
    )

    fun looksRelevant(text: String): Boolean {
        return DISASTER_KEYWORDS.any { text.contains(it) } ||
            WELFARE_KEYWORDS.any { text.contains(it) }
    }

    suspend fun process(context: Context, sourceText: String): Result<AnalyzeResult> {
        return try {
            val baseUrl = Prefs.getServerUrl(context)
            val rawJson = ApiClient.analyzeText(baseUrl, sourceText)
            val result = AnalyzeResult.fromJson(JSONObject(rawJson))
            HistoryStore.add(context, sourceText, resultJson = rawJson)
            NotificationHelper.postSimplifiedAlert(context, sourceText, rawJson, result)
            if (Prefs.isAutoReadAloudEnabled(context)) {
                VoiceReader.speak(context, spokenText(result))
            }
            Result.success(result)
        } catch (e: Exception) {
            Log.w(TAG, "분석 실패: ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Same content a person would want read aloud without looking at the screen: what it's about, then what to do. */
    fun spokenText(result: AnalyzeResult): String {
        return (listOf(result.summary) + result.actions).joinToString(". ")
    }
}
