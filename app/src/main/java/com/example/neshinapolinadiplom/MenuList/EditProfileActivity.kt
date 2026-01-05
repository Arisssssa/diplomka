package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.ActivityEditProfileBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class EditProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditProfileBinding
    private lateinit var sessionManager: SessionManager
    private var currentAvatarUrl: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionManager = SessionManager(this)

        setupUI()
        loadProfileData()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnSave.setOnClickListener {
            saveProfileChanges()
        }

        binding.btnChangeAvatar.setOnClickListener {
            // TODO: Реализовать выбор нового аватара
            Toast.makeText(this, "Изменение аватара", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadProfileData() {
        val userId = sessionManager.getUserId()

        if (userId == -1) {
            Toast.makeText(this, "Ошибка сессии", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement("""
                    SELECT 
                        u.login, u.email,
                        u.first_name, u.last_name, u.middle_name,
                        u.phone, u.avatar_url
                    FROM users u
                    WHERE u.id = ?
                """.trimIndent())

                stmt.setInt(1, userId)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    val firstName = rs.getString("first_name") ?: ""
                    val lastName = rs.getString("last_name") ?: ""
                    val middleName = rs.getString("middle_name") ?: ""
                    val phone = rs.getString("phone") ?: ""
                    val email = rs.getString("email") ?: ""
                    currentAvatarUrl = rs.getString("avatar_url") ?: ""

                    withContext(Dispatchers.Main) {
                        binding.etFirstName.setText(firstName)
                        binding.etLastName.setText(lastName)
                        binding.etMiddleName.setText(middleName)
                        binding.etPhone.setText(phone)
                        binding.etEmail.setText(email)

                        // Загружаем аватар
                        if (currentAvatarUrl.isNotEmpty()) {
                            Glide.with(this@EditProfileActivity)
                                .load(currentAvatarUrl)
                                .placeholder(R.drawable.ic_user)
                                .error(R.drawable.ic_user)
                                .into(binding.imageAvatar)
                        }
                    }
                }

                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EditProfileActivity, "Ошибка загрузки данных", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveProfileChanges() {
        val firstName = binding.etFirstName.text.toString().trim()
        val lastName = binding.etLastName.text.toString().trim()
        val middleName = binding.etMiddleName.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()

        // Валидация
        if (email.isEmpty()) {
            binding.etEmail.error = "Введите email"
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Некорректный email"
            return
        }

        binding.btnSave.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement("""
                    UPDATE users 
                    SET first_name = ?, last_name = ?, middle_name = ?,
                        phone = ?, email = ?
                    WHERE id = ?
                """.trimIndent())

                stmt.setString(1, firstName)
                stmt.setString(2, lastName)
                stmt.setString(3, middleName)
                stmt.setString(4, phone)
                stmt.setString(5, email)
                stmt.setInt(6, sessionManager.getUserId())

                val rowsUpdated = stmt.executeUpdate()

                conn.close()

                withContext(Dispatchers.Main) {
                    if (rowsUpdated > 0) {
                        // Обновляем данные в SessionManager
                        sessionManager.updateUserData(firstName, lastName, email)

                        Toast.makeText(this@EditProfileActivity, "Профиль успешно обновлен", Toast.LENGTH_SHORT).show()

                        // Возвращаем результат обновления
                        setResult(RESULT_OK)
                        finish()
                    } else {
                        Toast.makeText(this@EditProfileActivity, "Ошибка обновления", Toast.LENGTH_SHORT).show()
                        binding.btnSave.isEnabled = true
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EditProfileActivity, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                    binding.btnSave.isEnabled = true
                }
            }
        }
    }
}