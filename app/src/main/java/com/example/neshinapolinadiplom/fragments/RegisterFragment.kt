package com.example.neshinapolinadiplom.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.hashPassword
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.MainActivity
import com.example.neshinapolinadiplom.databinding.FragmentRegisterBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Обработчик кнопки регистрации
        binding.btnRegister.setOnClickListener {
            performRegistration()
        }

        // Проверяем, какой TextView использовать
        val textBackToLogin = binding.textBackToLogin ?: binding.textLoginLink

        // Обработчик текста "Уже есть аккаунт? Войти"
        textBackToLogin.setOnClickListener {
            returnToLogin()
        }

        // Если есть второй TextView для входа (textLoginLink), тоже настраиваем его
        binding.textLoginLink?.setOnClickListener {
            returnToLogin()
        }
    }

    private fun returnToLogin() {
        // Возвращаемся на экран авторизации
        (activity as? MainActivity)?.showLoginFromRegister()
    }

    private fun performRegistration() {
        val login = binding.editTextLogin.text.toString().trim()
        val email = binding.editTextEmail.text.toString().trim()
        val password = binding.editTextPassword.text.toString()
        val firstName = binding.editTextFirstName.text.toString().trim()
        val lastName = binding.editTextLastName.text.toString().trim()

        // Валидация полей
        if (login.isEmpty() || email.isEmpty() || password.isEmpty() || firstName.isEmpty() || lastName.isEmpty()) {
            Toast.makeText(requireContext(), "Заполните все поля", Toast.LENGTH_SHORT).show()
            return
        }

        if (!isValidEmail(email)) {
            Toast.makeText(requireContext(), "Введите корректный email", Toast.LENGTH_SHORT).show()
            return
        }

        if (password.length < 6) {
            Toast.makeText(requireContext(), "Пароль должен содержать минимум 6 символов", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnRegister.isEnabled = false
        // Показываем индикатор загрузки, если есть
        binding.progressBar?.visibility = View.VISIBLE

        lifecycleScope.launch(Dispatchers.IO) {
            var success = false
            var message = "Ошибка регистрации"

            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Проверяем, нет ли уже такого логина или email
                val checkStmt = conn.prepareStatement(
                    "SELECT id FROM users WHERE login = ? OR email = ?"
                )
                checkStmt.setString(1, login)
                checkStmt.setString(2, email)
                val rs = checkStmt.executeQuery()

                if (rs.next()) {
                    message = "Логин или email уже заняты"
                } else {
                    // Создаем нового пользователя
                    val stmt = conn.prepareStatement(
                        "INSERT INTO users (login, email, password_hash, first_name, last_name, role_id, is_active) VALUES (?, ?, ?, ?, ?, 4, 1)"
                    )
                    stmt.setString(1, login)
                    stmt.setString(2, email)
                    stmt.setString(3, hashPassword(password))
                    stmt.setString(4, firstName)
                    stmt.setString(5, lastName)

                    val rows = stmt.executeUpdate()

                    if (rows > 0) {
                        success = true
                        message = "Регистрация успешна!"
                    }
                }
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
                message = "Ошибка подключения к базе данных"
            }

            withContext(Dispatchers.Main) {
                binding.btnRegister.isEnabled = true
                binding.progressBar?.visibility = View.GONE

                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()

                if (success) {
                    // Возвращаемся на экран входа
                    returnToLogin()
                }
            }
        }
    }

    private fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}