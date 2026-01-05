package com.example.neshinapolinadiplom

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("user_session", Context.MODE_PRIVATE)

    fun saveSession(userId: Int, login: String, email: String, firstName: String?, lastName: String?, roleId: Int) {
        val editor = prefs.edit()
        editor.putInt("user_id", userId)
        editor.putString("login", login)
        editor.putString("email", email)
        editor.putString("first_name", firstName ?: "")
        editor.putString("last_name", lastName ?: "")
        editor.putInt("role_id", roleId)
        editor.putBoolean("is_logged_in", true)
        editor.apply()
    }

    // Метод для обновления только части данных
    fun updateUserData(firstName: String?, lastName: String?, email: String?, phone: String? = null) {
        val editor = prefs.edit()
        firstName?.let { editor.putString("first_name", it) }
        lastName?.let { editor.putString("last_name", it) }
        email?.let { editor.putString("email", it) }
        editor.apply()
    }

    fun getUserId(): Int = prefs.getInt("user_id", -1)
    fun getUserLogin(): String = prefs.getString("login", "") ?: ""
    fun getUserEmail(): String = prefs.getString("email", "") ?: ""
    fun getFirstName(): String = prefs.getString("first_name", "") ?: ""
    fun getLastName(): String = prefs.getString("last_name", "") ?: ""
    fun getRoleId(): Int = prefs.getInt("role_id", 4)
    fun isLoggedIn(): Boolean = prefs.getBoolean("is_logged_in", false)

    fun clearSession() {
        val editor = prefs.edit()
        editor.clear()
        editor.apply()
    }
}