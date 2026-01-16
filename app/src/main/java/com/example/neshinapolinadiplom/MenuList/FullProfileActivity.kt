package com.example.neshinapolinadiplom.MenuList

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.MainActivity
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.ActivityFullProfileBinding
import com.example.neshinapolinadiplom.fragments.LoginFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.sql.Date
import java.sql.DriverManager
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Locale

class FullProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFullProfileBinding
    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFullProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionManager = SessionManager(this)

        setupUI()
        loadFullProfileData()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }
    }

    private fun showLogoutDialog() {
        AlertDialog.Builder(this)
            .setTitle("Выход")
            .setMessage("Вы действительно хотите выйти из аккаунта?")
            .setPositiveButton("Выйти") { dialog, _ ->
                sessionManager.clearSession()

                // НЕПРАВИЛЬНО: LoginFragment - это фрагмент, а не Activity
                // val intent = Intent(this, LoginFragment::class.java)

                // ПРАВИЛЬНО: Запускаем MainActivity, которая должна показать LoginFragment
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
                dialog.dismiss()
            }
            .setNegativeButton("Отмена") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun loadFullProfileData() {
        val userId = sessionManager.getUserId()

        if (userId == -1) {
            Toast.makeText(this, "Ошибка сессии", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Исправленный запрос - учитываем что данные могут быть только в users
                val stmt = conn.prepareStatement("""
                    SELECT 
                        u.id as user_id,
                        u.login, 
                        u.email, 
                        r.name AS role_name,
                        u.first_name, 
                        u.last_name, 
                        u.middle_name,
                        u.phone, 
                        u.avatar_url as user_avatar,
                        COALESCE(e.position, 'Не указана') as position,
                        COALESCE(e.department, 'Не указан') as department,
                        e.hire_date, 
                        e.salary,
                        e.avatar_url as employee_avatar
                    FROM users u
                    JOIN roles r ON u.role_id = r.id
                    LEFT JOIN user_employee ue ON u.id = ue.user_id
                    LEFT JOIN employees e ON ue.employee_id = e.id
                    WHERE u.id = ?
                """.trimIndent())

                stmt.setInt(1, userId)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    // Получаем все данные
                    val userIdFromDb = rs.getInt("user_id")
                    val login = rs.getString("login") ?: ""
                    val email = rs.getString("email") ?: ""
                    val role = rs.getString("role_name") ?: "Пользователь"
                    val firstName = rs.getString("first_name") ?: ""
                    val lastName = rs.getString("last_name") ?: ""
                    val middleName = rs.getString("middle_name") ?: ""
                    val phone = rs.getString("phone") ?: "Не указан"

                    // Определяем аватар (приоритет у employee_avatar)
                    val employeeAvatar = rs.getString("employee_avatar")
                    val userAvatar = rs.getString("user_avatar")
                    val avatarUrl = if (!employeeAvatar.isNullOrEmpty()) {
                        employeeAvatar
                    } else if (!userAvatar.isNullOrEmpty()) {
                        userAvatar
                    } else {
                        ""
                    }

                    val position = rs.getString("position") ?: "Не указана"
                    val department = rs.getString("department") ?: "Не указан"
                    val hireDate = rs.getDate("hire_date")
                    val salary = rs.getBigDecimal("salary")

                    println("DEBUG: Загружен профиль userId=$userIdFromDb, login=$login, position=$position")

                    val fullProfile = FullProfileData(
                        login = login,
                        email = email,
                        role = role,
                        firstName = firstName,
                        lastName = lastName,
                        middleName = middleName,
                        phone = phone,
                        avatarUrl = avatarUrl,
                        position = position,
                        department = department,
                        hireDate = hireDate,
                        salary = salary
                    )

                    withContext(Dispatchers.Main) {
                        displayFullProfile(fullProfile)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@FullProfileActivity, "Пользователь не найден", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }

                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@FullProfileActivity,
                        "Ошибка загрузки данных: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun displayFullProfile(profile: FullProfileData) {
        // ФИО
        val fullName = buildString {
            if (profile.lastName.isNotEmpty()) append(profile.lastName)
            if (profile.firstName.isNotEmpty()) append(" ${profile.firstName}")
            if (profile.middleName.isNotEmpty()) append(" ${profile.middleName}")
        }.trim()

        binding.textFullName.text = if (fullName.isNotEmpty()) fullName else profile.login
        binding.textPosition.text = profile.position
        binding.textRole.text = profile.role

        // Личная информация
        binding.textLogin.text = "Логин: ${profile.login}"
        binding.textEmail.text = "Email: ${profile.email}"
        binding.textPhone.text = "Телефон: ${profile.phone}"

        // Отдел - если не указан, показываем роль
        val departmentText = if (profile.department != "Не указан") {
            profile.department
        } else {
            profile.role
        }
        binding.textDepartment.text = "Отдел: $departmentText"

        // Рабочая информация
        val hireDateText = if (profile.hireDate != null) {
            val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            "Дата приема: ${dateFormat.format(profile.hireDate)}"
        } else {
            "Дата приема: Не указана"
        }
        binding.textHireDate.text = hireDateText

        val salaryText = if (profile.salary != null) {
            val formatter = DecimalFormat("#,###")
            "Оклад: ${formatter.format(profile.salary)} ₽"
        } else {
            "Оклад: Не указан"
        }
        binding.textSalary.text = salaryText

        // Аватар
        if (profile.avatarUrl.isNotEmpty()) {
            Glide.with(this)
                .load(profile.avatarUrl)
                .placeholder(R.drawable.ic_user)
                .error(R.drawable.ic_user)
                .into(binding.imageAvatar)
        } else {
            binding.imageAvatar.setImageResource(R.drawable.ic_user)
        }
    }

    data class FullProfileData(
        val login: String,
        val email: String,
        val role: String,
        val firstName: String,
        val lastName: String,
        val middleName: String,
        val phone: String,
        val avatarUrl: String,
        val position: String,
        val department: String,
        val hireDate: Date? = null,
        val salary: BigDecimal? = null
    )
}