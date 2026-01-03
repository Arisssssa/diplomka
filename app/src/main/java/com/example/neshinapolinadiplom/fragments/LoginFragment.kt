package com.example.neshinapolinadiplom.fragments
//АВТОРИЗАЦИЯ


import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.compose.material3.Button
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.DashboardActivity
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.hashPassword
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class LoginFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_login, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnLogin = view.findViewById<Button>(R.id.buttonLogin)
        val etLogin = view.findViewById<TextInputEditText>(R.id.editTextLogin)
        val etPassword = view.findViewById<TextInputEditText>(R.id.editTextPassword)

        btnLogin.setOnClickListener {
            val login = etLogin.text.toString().trim()
            val password = etPassword.text.toString()

            if (login.isEmpty() || password.isEmpty()) {
                // Показать ошибку
                return@setOnClickListener
            }

            // Запуск в фоне!
            lifecycleScope.launch(Dispatchers.IO) {
                var success = false
                var userRole = -1

                try {
                    val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                    val stmt = conn.prepareStatement(
                        "SELECT id, password_hash, role_id FROM users WHERE login = ? OR email = ?"
                    )
                    stmt.setString(1, login)
                    stmt.setString(2, login)
                    val rs = stmt.executeQuery()

                    if (rs.next()) {
                        val storedHash = rs.getString("password_hash")
                        val inputHash = hashPassword(password) // ваша функция хэширования

                        if (inputHash == storedHash) {
                            success = true
                            userRole = rs.getInt("role_id")
                            // Сохраняем в SharedPreferences
                            val prefs = requireActivity().getSharedPreferences("user_session", Context.MODE_PRIVATE)
                            prefs.edit()
                                .putBoolean("is_logged_in", true)
                                .putInt("user_id", rs.getInt("id"))
                                .putInt("role_id", userRole)
                                .putString("login", login)
                                .apply()
                        }
                    }
                    conn.close()
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                withContext(Dispatchers.Main) {
                    if (success) {
                        // Переход в главное меню
                        val intent = Intent(requireContext(), DashboardActivity::class.java)
                        startActivity(intent)
                        requireActivity().finish()
                    } else {
                        Toast.makeText(requireContext(), "Неверный логин или пароль", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}