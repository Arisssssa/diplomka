package com.example.neshinapolinadiplom.fragments

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.MainActivity
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.hashPassword
import com.example.neshinapolinadiplom.databinding.FragmentForgotPasswordBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.util.Random

class ForgotPasswordFragment : Fragment() {

    private var _binding: FragmentForgotPasswordBinding? = null
    private val binding get() = _binding!!

    private var currentEmail: String = ""
    private var generatedCode: String = ""
    private var userId: Int = -1

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentForgotPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
    }

    private fun setupUI() {
        // Шаг 1: Ввод email
        binding.btnSendCode.setOnClickListener {
            requestResetCode()
        }

        // Шаг 2: Ввод кода
        binding.btnVerifyCode.setOnClickListener {
            verifyCode()
        }

        // Шаг 3: Смена пароля
        binding.btnResetPassword.setOnClickListener {
            resetPassword()
        }

        // И замените на:
        binding.textBackToLogin.setOnClickListener {
            (activity as? MainActivity)?.showLoginFromForgotPassword()
        }
    }

    private fun requestResetCode() {
        val email = binding.editTextEmail.text.toString().trim()

        if (email.isEmpty()) {
            showSnackbar("Введите email")
            return
        }

        if (!isValidEmail(email)) {
            showSnackbar("Введите корректный email")
            return
        }

        binding.btnSendCode.isEnabled = false
        binding.progressBar1.visibility = View.VISIBLE

        lifecycleScope.launch(Dispatchers.IO) {
            var userExists = false
            var message = "Пользователь с таким email не найден"

            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement(
                    "SELECT id FROM users WHERE email = ?"
                )
                stmt.setString(1, email)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    userExists = true
                    userId = rs.getInt("id")
                    currentEmail = email

                    // Генерируем 6-значный код
                    generatedCode = generateRandomCode()
                    message = "Код отправлен на email\nДемо-код: $generatedCode"
                }
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
                message = "Ошибка подключения"
            }

            withContext(Dispatchers.Main) {
                binding.btnSendCode.isEnabled = true
                binding.progressBar1.visibility = View.GONE

                if (userExists) {
                    // Показываем Snackbar вместо Toast
                    showSnackbar(message)

                    // Переходим к шагу 2
                    binding.step1Container.visibility = View.GONE
                    binding.step2Container.visibility = View.VISIBLE
                } else {
                    showSnackbar(message)
                }
            }
        }
    }

    // Также обновите другие Toast сообщения в этом классе:
    private fun verifyCode() {
        val code = binding.editTextCode.text.toString().trim()

        if (code.isEmpty()) {
            showSnackbar("Введите код")
            return
        }

        if (code != generatedCode) {
            showSnackbar("Неверный код")
            return
        }

        // Код верный
        showSnackbar("Код подтвержден")

        // Переходим к шагу 3
        binding.step2Container.visibility = View.GONE
        binding.step3Container.visibility = View.VISIBLE
    }

    private fun resetPassword() {
        val newPassword = binding.editTextNewPassword.text.toString()
        val confirmPassword = binding.editTextConfirmPassword.text.toString()

        if (newPassword.isEmpty() || confirmPassword.isEmpty()) {
            showSnackbar("Заполните все поля")
            return
        }

        if (newPassword.length < 6) {
            showSnackbar("Пароль должен содержать минимум 6 символов")
            return
        }

        if (newPassword != confirmPassword) {
            showSnackbar("Пароли не совпадают")
            return
        }

        binding.btnResetPassword.isEnabled = false
        binding.progressBar3.visibility = View.VISIBLE

        lifecycleScope.launch(Dispatchers.IO) {
            var success = false
            var message = "Ошибка смены пароля"

            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement(
                    "UPDATE users SET password_hash = ? WHERE id = ?"
                )
                stmt.setString(1, hashPassword(newPassword))
                stmt.setInt(2, userId)

                val rows = stmt.executeUpdate()

                if (rows > 0) {
                    success = true
                    message = "Пароль успешно изменен!"
                }
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
                message = "Ошибка подключения к базе данных"
            }

            withContext(Dispatchers.Main) {
                binding.btnResetPassword.isEnabled = true
                binding.progressBar3.visibility = View.GONE

                showSnackbar(message)

                if (success) {
                    // Возвращаемся на экран входа
                    (activity as? MainActivity)?.showLoginFromForgotPassword()
                }
            }
        }
    }

    //ЭТО НАДО ДЛЯ СНЭКБАРА ЧТОБЫ НОРМАЛЬНО УВЕДОМЛЕНИЯ ОТОБРАЖАЛИСЬ

    // Замените все вызовы showSnackbar на:
    private fun showSnackbar(message: String) {
        val snackbar = Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)

        // Настраиваем отображение вверху
        val snackbarView = snackbar.view
        val params = snackbarView.layoutParams as? CoordinatorLayout.LayoutParams
            ?: FrameLayout.LayoutParams(snackbarView.layoutParams)

       // params.height = Gravity.TOP
        params.topMargin = 0 // или небольшой отступ от статус бара

        snackbarView.layoutParams = params

        // Стилизация
        snackbarView.setBackgroundColor(Color.parseColor("#FF4081")) // Розовый цвет для заметности
        snackbar.setTextColor(Color.BLACK)

        snackbar.show()
    }

    private fun getStatusBarHeight(): Int {
        var result = 0
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resourceId > 0) {
            result = resources.getDimensionPixelSize(resourceId)
        }
        return result
    }

    private fun generateRandomCode(): String {
        // Генерируем 6-значный код
        val random = Random()
        return String.format("%06d", random.nextInt(999999))
    }

    private fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}