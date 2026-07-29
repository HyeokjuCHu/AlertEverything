package com.ieum.modualert

import android.content.Context

/**
 * Backend base URL: defaults to 10.0.2.2, which is the Android emulator's
 * alias for the host machine's localhost. On a real device, point this at
 * the backend's LAN IP (and add that IP to network_security_config.xml).
 */
object Prefs {
    private const val FILE = "modualert_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val DEFAULT_SERVER_URL = "http://10.0.2.2:8000"
    private const val KEY_AUTO_READ_ALOUD = "auto_read_aloud"

    fun getServerUrl(context: Context): String {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
    }

    fun setServerUrl(context: Context, url: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SERVER_URL, url.trim())
            .apply()
    }

    /** Whether captured alerts should be read aloud automatically (default on -- this is the point of the app for elderly users who won't tap into the app). */
    fun isAutoReadAloudEnabled(context: Context): Boolean {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_READ_ALOUD, true)
    }

    fun setAutoReadAloudEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_READ_ALOUD, enabled)
            .apply()
    }
}
