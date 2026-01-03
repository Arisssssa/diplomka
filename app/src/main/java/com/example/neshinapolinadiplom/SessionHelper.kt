package com.example.neshinapolinadiplom

import android.content.Context
import android.content.Context.MODE_PRIVATE

object SessionHelper {

    private const val PREFS_NAME = "user_session"

    fun saveLogin(context: Context, userId: Int, roleId: Int, login: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        with(prefs.edit()) {
            putBoolean("is_logged_in", true)
            putInt("user_id", userId)
            putInt("role_id", roleId)
            putString("login", login)
            putLong("login_timestamp", System.currentTimeMillis())
            apply()
        }
    }

    fun clearSession(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    fun isLoggedIn(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getBoolean("is_logged_in", false) &&
                prefs.getInt("user_id", -1) != -1
    }

    fun getUserId(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getInt("user_id", -1)
    }

    fun getUserLogin(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        return prefs.getString("login", "") ?: ""
    }
}