package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.ActivityEditFullProfileBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class EditFullProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditFullProfileBinding
    private lateinit var sessionManager: SessionManager
    private var currentRoleId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditFullProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionManager = SessionManager(this)
        currentRoleId = sessionManager.getRoleId()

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

        // Показываем/скрываем поля в зависимости от роли
        if (currentRoleId == 1) { // Администратор
            // Показываем все поля
            binding.textWorkInfo.visibility = android.view.View.VISIBLE
            binding.etPositionLayout.visibility = android.view.View.VISIBLE
            binding.etDepartmentLayout.visibility = android.view.View.VISIBLE
            binding.etSalaryLayout.visibility = android.view.View.VISIBLE
            binding.etHireDateLayout.visibility = android.view.View.VISIBLE
        } else { // Роли 2, 3, 4
            // Скрываем рабочие поля
            binding.textWorkInfo.visibility = android.view.View.GONE
            binding.etPositionLayout.visibility = android.view.View.GONE
            binding.etDepartmentLayout.visibility = android.view.View.GONE
            binding.etSalaryLayout.visibility = android.view.View.GONE
            binding.etHireDateLayout.visibility = android.view.View.GONE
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
                        u.first_name, u.last_name, u.middle_name,
                        u.phone, u.email,
                        e.position, e.department, e.salary, e.hire_date
                    FROM users u
                    LEFT JOIN user_employee ue ON u.id = ue.user_id
                    LEFT JOIN employees e ON ue.employee_id = e.id
                    WHERE u.id = ?
                """.trimIndent())

                stmt.setInt(1, userId)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    withContext(Dispatchers.Main) {
                        binding.etFirstName.setText(rs.getString("first_name") ?: "")
                        binding.etLastName.setText(rs.getString("last_name") ?: "")
                        binding.etMiddleName.setText(rs.getString("middle_name") ?: "")
                        binding.etPhone.setText(rs.getString("phone") ?: "")
                        binding.etEmail.setText(rs.getString("email") ?: "")

                        // Загружаем рабочие данные только для администратора
                        if (currentRoleId == 1) {
                            binding.etPosition.setText(rs.getString("position") ?: "")
                            binding.etDepartment.setText(rs.getString("department") ?: "")

                            val salary = rs.getBigDecimal("salary")
                            binding.etSalary.setText(salary?.toString() ?: "")

                            val hireDate = rs.getDate("hire_date")
                            if (hireDate != null) {
                                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                                binding.etHireDate.setText(dateFormat.format(hireDate))
                            }
                        }
                    }
                }

                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EditFullProfileActivity, "Ошибка загрузки данных", Toast.LENGTH_SHORT).show()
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

        // Общие валидации
        if (email.isEmpty()) {
            binding.etEmail.error = "Введите email"
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Некорректный email"
            return
        }

        binding.btnSave.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Обновляем основную информацию (для всех ролей)
                val userStmt = conn.prepareStatement("""
                    UPDATE users 
                    SET first_name = ?, last_name = ?, middle_name = ?,
                        phone = ?, email = ?
                    WHERE id = ?
                """.trimIndent())

                userStmt.setString(1, firstName)
                userStmt.setString(2, lastName)
                userStmt.setString(3, middleName)
                userStmt.setString(4, phone)
                userStmt.setString(5, email)
                userStmt.setInt(6, sessionManager.getUserId())

                val userUpdated = userStmt.executeUpdate()

                // Обновляем рабочие данные только для администратора
                if (currentRoleId == 1) {
                    val position = binding.etPosition.text.toString().trim()
                    val department = binding.etDepartment.text.toString().trim()
                    val salaryStr = binding.etSalary.text.toString().trim()
                    val hireDateStr = binding.etHireDate.text.toString().trim()

                    val salary = if (salaryStr.isNotEmpty()) {
                        try {
                            salaryStr.toBigDecimal()
                        } catch (e: NumberFormatException) {
                            null
                        }
                    } else {
                        null
                    }

                    val employeeStmt = conn.prepareStatement("""
                        UPDATE employees e
                        JOIN user_employee ue ON e.id = ue.employee_id
                        SET e.position = ?, e.department = ?, e.salary = ?, e.hire_date = ?
                        WHERE ue.user_id = ?
                    """.trimIndent())

                    employeeStmt.setString(1, position)
                    employeeStmt.setString(2, department)

                    if (salary != null) {
                        employeeStmt.setBigDecimal(3, salary)
                    } else {
                        employeeStmt.setNull(3, java.sql.Types.DECIMAL)
                    }

                    if (hireDateStr.isNotEmpty()) {
                        try {
                            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            val hireDate = dateFormat.parse(hireDateStr)
                            employeeStmt.setDate(4, java.sql.Date(hireDate.time))
                        } catch (e: Exception) {
                            employeeStmt.setNull(4, java.sql.Types.DATE)
                        }
                    } else {
                        employeeStmt.setNull(4, java.sql.Types.DATE)
                    }

                    employeeStmt.setInt(5, sessionManager.getUserId())
                    employeeStmt.executeUpdate()
                }

                conn.close()

                withContext(Dispatchers.Main) {
                    if (userUpdated > 0) {
                        // Обновляем данные в SessionManager
                        sessionManager.updateUserData(firstName, lastName, email)

                        Toast.makeText(
                            this@EditFullProfileActivity,
                            "Профиль успешно обновлен",
                            Toast.LENGTH_SHORT
                        ).show()

                        // Возвращаем результат обновления
                        setResult(RESULT_OK)
                        finish()
                    } else {
                        Toast.makeText(
                            this@EditFullProfileActivity,
                            "Ошибка обновления",
                            Toast.LENGTH_SHORT
                        ).show()
                        binding.btnSave.isEnabled = true
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@EditFullProfileActivity,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                    binding.btnSave.isEnabled = true
                }
            }
        }
    }
}