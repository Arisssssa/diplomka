package com.example.neshinapolinadiplom.fragments

import android.content.Context.MODE_PRIVATE
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.MainActivity
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.hashPassword
import com.example.neshinapolinadiplom.databinding.FragmentLoginBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Обработчик кнопки входа
        binding.buttonLogin.setOnClickListener {
            performLogin()
        }

        // Обработчик текста "Зарегистрироваться"
        binding.textRegister.setOnClickListener {
            (activity as? MainActivity)?.showRegisterFragment()
        }

        // Обработчик текста "Забыли пароль?"
        binding.textForgotPassword.setOnClickListener {
            Toast.makeText(requireContext(), "Функция восстановления пароля в разработке", Toast.LENGTH_SHORT).show()
        }
    }

    private fun performLogin() {
        val login = binding.editTextLogin.text.toString().trim()
        val password = binding.editTextPassword.text.toString()

        if (login.isEmpty() || password.isEmpty()) {
            Toast.makeText(requireContext(), "Введите логин и пароль", Toast.LENGTH_SHORT).show()
            return
        }

        binding.buttonLogin.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            var success = false
            var userId = -1
            var roleId = -1
            var userLogin = ""
            var email = ""

            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement(
                    "SELECT id, password_hash, role_id, login, email FROM users WHERE login = ? OR email = ?"
                )
                stmt.setString(1, login)
                stmt.setString(2, login)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    val storedHash = rs.getString("password_hash")
                    if (hashPassword(password) == storedHash) {
                        success = true
                        userId = rs.getInt("id")
                        roleId = rs.getInt("role_id")
                        userLogin = rs.getString("login")
                        email = rs.getString("email") ?: ""
                    }
                }
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                binding.buttonLogin.isEnabled = true

                if (success) {
                    // Сохраняем сессию
                    val prefs = requireActivity().getSharedPreferences("user_session", MODE_PRIVATE)
                    prefs.edit()
                        .putBoolean("is_logged_in", true)
                        .putInt("user_id", userId)
                        .putInt("role_id", roleId)
                        .putString("login", userLogin)
                        .putString("email", email)
                        .apply()

                    // Переходим в основное приложение
                    (activity as? MainActivity)?.onLoginSuccess()
                } else {
                    Toast.makeText(requireContext(), "Неверный логин или пароль", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}