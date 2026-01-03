package com.example.neshinapolinadiplom

import android.content.Context
import android.content.Context.MODE_PRIVATE
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.DriverManager

object SessionManager {

    private const val PREFS_NAME = "user_session"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_ROLE_ID = "role_id"
    private const val KEY_LOGIN = "login"
    private const val KEY_EMAIL = "email"
    private const val KEY_FULL_NAME = "full_name"

    private var _prefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        if (_prefs == null) {
            _prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        }
        return _prefs!!
    }

    fun saveSession(
        context: Context,
        userId: Int,
        roleId: Int,
        login: String,
        email: String = "",
        fullName: String = ""
    ) {
        val editor = getPrefs(context).edit()
        editor.putBoolean(KEY_IS_LOGGED_IN, true)
        editor.putInt(KEY_USER_ID, userId)
        editor.putInt(KEY_ROLE_ID, roleId)
        editor.putString(KEY_LOGIN, login)
        editor.putString(KEY_EMAIL, email)
        editor.putString(KEY_FULL_NAME, fullName)
        editor.apply()
    }

    fun clearSession(context: Context) {
        // Очищаем преференсы в основном потоке
        getPrefs(context).edit().clear().apply()
        _prefs = null // Сбрасываем ссылку
    }

    fun isLoggedIn(context: Context): Boolean {
        val prefs = getPrefs(context)
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false) &&
                prefs.getInt(KEY_USER_ID, -1) != -1
    }

    fun getUserId(context: Context): Int {
        return getPrefs(context).getInt(KEY_USER_ID, -1)
    }

    fun getUserLogin(context: Context): String {
        return getPrefs(context).getString(KEY_LOGIN, "") ?: ""
    }

    fun getRoleId(context: Context): Int {
        return getPrefs(context).getInt(KEY_ROLE_ID, -1)
    }

    suspend fun validateSession(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            val userId = getUserId(context)
            if (userId == -1) return@withContext false

            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement("SELECT id FROM users WHERE id = ?")
                stmt.setInt(1, userId)
                val rs = stmt.executeQuery()
                val isValid = rs.next()
                conn.close()
                isValid
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
}