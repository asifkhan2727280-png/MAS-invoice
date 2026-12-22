package com.example.util

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDarkTheme(): Boolean = prefs.getBoolean(KEY_DARK_THEME, false)

    fun setDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun isRememberMe(): Boolean = prefs.getBoolean(KEY_REMEMBER_ME, true)

    fun setRememberMe(remember: Boolean) {
        prefs.edit().putBoolean(KEY_REMEMBER_ME, remember).apply()
    }

    fun getRememberedEmail(): String = prefs.getString(KEY_REMEMBERED_EMAIL, "") ?: ""

    fun setRememberedEmail(email: String) {
        prefs.edit().putString(KEY_REMEMBERED_EMAIL, email.trim()).apply()
    }

    private companion object {
        const val PREFS_NAME = "mas_engineering_prefs"
        const val KEY_DARK_THEME = "dark_theme_enabled"
        const val KEY_REMEMBER_ME = "login_remember_me"
        const val KEY_REMEMBERED_EMAIL = "login_remembered_email"
    }
}
