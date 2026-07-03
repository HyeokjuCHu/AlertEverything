package com.ieum.modualert

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val timestampMillis: Long,
    val sourceText: String,
    val resultJson: String,
)

/** Small on-device history of captured alerts, for the MainActivity list. */
object HistoryStore {
    private const val FILE = "modualert_prefs"
    private const val KEY_HISTORY = "history"
    private const val MAX_ENTRIES = 30

    fun add(context: Context, sourceText: String, resultJson: String) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString(KEY_HISTORY, "[]"))

        val entry = JSONObject()
            .put("timestampMillis", System.currentTimeMillis())
            .put("sourceText", sourceText)
            .put("resultJson", resultJson)

        val updated = JSONArray()
        updated.put(entry)
        for (i in 0 until minOf(array.length(), MAX_ENTRIES - 1)) {
            updated.put(array.get(i))
        }

        prefs.edit().putString(KEY_HISTORY, updated.toString()).apply()
    }

    fun getAll(context: Context): List<HistoryEntry> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
        return (0 until array.length()).map {
            val obj = array.getJSONObject(it)
            HistoryEntry(
                timestampMillis = obj.optLong("timestampMillis"),
                sourceText = obj.optString("sourceText"),
                resultJson = obj.optString("resultJson"),
            )
        }
    }
}
