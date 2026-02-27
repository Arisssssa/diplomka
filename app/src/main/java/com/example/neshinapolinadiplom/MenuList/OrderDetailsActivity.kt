package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.model.Order
import com.example.neshinapolinadiplom.model.OrderItem
import java.sql.DriverManager
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderDetailsActivity : AppCompatActivity() {

    private lateinit var tvOrderNumber: TextView
    private lateinit var tvOrderStatus: TextView
    private lateinit var tvCustomerName: TextView
    private lateinit var tvCustomerPhone: TextView
    private lateinit var tvCustomerEmail: TextView
    private lateinit var tvCreatedBy: TextView
    private lateinit var tvAssignedTo: TextView
    private lateinit var tvCreatedAt: TextView
    private lateinit var tvUpdatedAt: TextView
    private lateinit var tvTotalAmount: TextView
    private lateinit var recyclerOrderItems: RecyclerView
    private lateinit var btnChangeStatus: Button
    private lateinit var btnAssignEmployee: Button
    private lateinit var btnCancelOrder: Button
    private lateinit var btnBack: Button
    private lateinit var sessionManager: SessionManager

    private lateinit var order: Order
    private lateinit var orderItemsAdapter: OrderItemsAdapter
    private val employees = mutableListOf<Employee>()

    data class Employee(
        val id: Int,
        val firstName: String,
        val lastName: String,
        val position: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_details)

        sessionManager = SessionManager(this)

        // Получаем заказ из Intent
        order = intent.getSerializableExtra("order") as Order

        initViews()
        setupRecyclerView()
        displayOrderDetails()
        setupButtons()
        loadEmployees()
    }

    private fun initViews() {
        tvOrderNumber = findViewById(R.id.tvOrderNumber)
        tvOrderStatus = findViewById(R.id.tvOrderStatus)
        tvCustomerName = findViewById(R.id.tvCustomerName)
        tvCustomerPhone = findViewById(R.id.tvCustomerPhone)
        tvCustomerEmail = findViewById(R.id.tvCustomerEmail)
        tvCreatedBy = findViewById(R.id.tvCreatedBy)
        tvAssignedTo = findViewById(R.id.tvAssignedTo)
        tvCreatedAt = findViewById(R.id.tvCreatedAt)
        tvUpdatedAt = findViewById(R.id.tvUpdatedAt)
        tvTotalAmount = findViewById(R.id.tvTotalAmount)
        recyclerOrderItems = findViewById(R.id.recyclerOrderItems)
        btnChangeStatus = findViewById(R.id.btnChangeStatus)
        btnAssignEmployee = findViewById(R.id.btnAssignEmployee)
        btnCancelOrder = findViewById(R.id.btnCancelOrder)
        btnBack = findViewById(R.id.btnBack)

        btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun setupRecyclerView() {
        orderItemsAdapter = OrderItemsAdapter(order.items)
        recyclerOrderItems.apply {
            layoutManager = LinearLayoutManager(this@OrderDetailsActivity)
            adapter = orderItemsAdapter
        }
    }

    private fun displayOrderDetails() {
        val roleId = sessionManager.getRoleId()
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))

        // Основная информация
        tvOrderNumber.text = "Заказ №${order.orderNumber}"

        // Статус с цветом
        val statusText = when (order.status.lowercase()) {
            "новый" -> "Новый"
            "в обработке" -> "В обработке"
            "подтвержден" -> "Подтвержден"
            "доставлен" -> "Доставлен"
            "отменен" -> "Отменен"
            else -> order.status
        }
        tvOrderStatus.text = statusText

        val statusColor = when (order.status.lowercase()) {
            "новый" -> R.color.warning_orange
            "подтвержден", "доставлен" -> R.color.success_green
            "отменен" -> R.color.error_red
            else -> R.color.text_primary
        }
        tvOrderStatus.setTextColor(getColor(statusColor))

        // Информация о клиенте
        tvCustomerName.text = "Имя: ${order.customerName ?: "Не указано"}"
        tvCustomerPhone.text = "Телефон: ${order.customerPhone ?: "Не указан"}"
        tvCustomerEmail.text = "Email: ${order.customerEmail ?: "Не указан"}"

        // Даты
        try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val outputFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))

            val createdDate = inputFormat.parse(order.createdAt)
            tvCreatedAt.text = "Создан: ${outputFormat.format(createdDate ?: Date())}"

            if (!order.updatedAt.isNullOrEmpty()) {
                val updatedDate = inputFormat.parse(order.updatedAt)
                tvUpdatedAt.text = "Обновлен: ${outputFormat.format(updatedDate ?: Date())}"
            } else {
                tvUpdatedAt.text = "Обновлен: никогда"
            }
        } catch (e: Exception) {
            tvCreatedAt.text = "Создан: ${order.createdAt}"
            tvUpdatedAt.text = "Обновлен: ${order.updatedAt ?: "никогда"}"
        }

        // Общая сумма
        tvTotalAmount.text = "Итого: ${formatter.format(order.totalAmount)} ₽"

        // Для разных ролей показываем разную информацию
        if (roleId == 4) {
            // Обычный пользователь - видит только базовую информацию
            tvCreatedBy.visibility = TextView.GONE
            tvAssignedTo.visibility = TextView.GONE
            btnChangeStatus.visibility = TextView.GONE
            btnAssignEmployee.visibility = TextView.GONE
            btnCancelOrder.visibility = TextView.GONE
        } else {
            // Админ/менеджер - видит полную информацию
            tvCreatedBy.visibility = TextView.VISIBLE
            tvAssignedTo.visibility = TextView.VISIBLE

            tvCreatedBy.text = "Создатель: ${order.createdByName}"
            tvAssignedTo.text = if (order.assignedToName != null) {
                "Ответственный: ${order.assignedToName}"
            } else {
                "Ответственный: не назначен"
            }

            // Показываем кнопки управления
            btnChangeStatus.visibility = TextView.VISIBLE
            btnAssignEmployee.visibility = TextView.VISIBLE

            // Кнопка отмены только если заказ не доставлен и не отменен
            val canCancel = order.status.lowercase() !in listOf("доставлен", "отменен")
            btnCancelOrder.visibility = if (canCancel) TextView.VISIBLE else TextView.GONE
        }
    }

    private fun setupButtons() {
        btnChangeStatus.setOnClickListener {
            showChangeStatusDialog()
        }

        btnAssignEmployee.setOnClickListener {
            showAssignEmployeeDialog()
        }

        btnCancelOrder.setOnClickListener {
            showCancelConfirmation()
        }
    }

    private fun loadEmployees() {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val query = """
                    SELECT id, first_name, last_name, position 
                    FROM employees 
                    WHERE is_active = 1
                    ORDER BY last_name, first_name
                """.trimIndent()

                val stmt = connection.createStatement()
                val rs = stmt.executeQuery(query)

                val loadedEmployees = mutableListOf<Employee>()
                while (rs.next()) {
                    loadedEmployees.add(
                        Employee(
                            id = rs.getInt("id"),
                            firstName = rs.getString("first_name"),
                            lastName = rs.getString("last_name"),
                            position = rs.getString("position") ?: ""
                        )
                    )
                }

                rs.close()
                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    employees.clear()
                    employees.addAll(loadedEmployees)
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun showChangeStatusDialog() {
        val statuses = arrayOf("новый", "в обработке", "подтвержден", "доставлен", "отменен")
        val currentStatusIndex = statuses.indexOfFirst {
            it.equals(order.status, ignoreCase = true)
        }.takeIf { it >= 0 } ?: 0

        AlertDialog.Builder(this)
            .setTitle("Изменить статус заказа")
            .setSingleChoiceItems(statuses, currentStatusIndex) { dialog, which ->
                val newStatus = statuses[which]
                updateOrderStatus(newStatus)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showAssignEmployeeDialog() {
        if (employees.isEmpty()) {
            Toast.makeText(this, "Список сотрудников пуст", Toast.LENGTH_SHORT).show()
            return
        }

        val employeeNames = employees.map {
            "${it.lastName} ${it.firstName} (${it.position})"
        }.toTypedArray()

        val currentEmployeeIndex = employees.indexOfFirst {
            it.id == order.assignedTo
        }.takeIf { it >= 0 } ?: -1

        AlertDialog.Builder(this)
            .setTitle("Назначить ответственного")
            .setSingleChoiceItems(employeeNames, currentEmployeeIndex) { dialog, which ->
                val employee = employees[which]
                assignEmployee(employee.id)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showCancelConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Отмена заказа")
            .setMessage("Вы уверены, что хотите отменить заказ ${order.orderNumber}?")
            .setPositiveButton("Да, отменить") { _, _ ->
                updateOrderStatus("отменен")
            }
            .setNegativeButton("Нет", null)
            .show()
    }

    private fun updateOrderStatus(newStatus: String) {
        // Показываем прогресс
        findViewById<android.widget.ProgressBar>(R.id.progressBar).visibility = TextView.VISIBLE

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val updateQuery = """
                    UPDATE orders 
                    SET status = ?, updated_at = NOW() 
                    WHERE id = ?
                """.trimIndent()

                val stmt = connection.prepareStatement(updateQuery)
                stmt.setString(1, newStatus)
                stmt.setInt(2, order.id)
                val rowsUpdated = stmt.executeUpdate()
                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    findViewById<android.widget.ProgressBar>(R.id.progressBar).visibility = TextView.GONE

                    if (rowsUpdated > 0) {
                        order.status = newStatus
                        displayOrderDetails()
                        Toast.makeText(
                            this,
                            "Статус заказа изменен на '$newStatus'",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            this,
                            "Ошибка при изменении статуса",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    findViewById<android.widget.ProgressBar>(R.id.progressBar).visibility = TextView.GONE
                    Toast.makeText(
                        this,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }

    private fun assignEmployee(employeeId: Int) {
        // Показываем прогресс
        findViewById<android.widget.ProgressBar>(R.id.progressBar).visibility = TextView.VISIBLE

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val updateQuery = """
                    UPDATE orders 
                    SET assigned_to = ?, updated_at = NOW() 
                    WHERE id = ?
                """.trimIndent()

                val stmt = connection.prepareStatement(updateQuery)
                stmt.setInt(1, employeeId)
                stmt.setInt(2, order.id)
                val rowsUpdated = stmt.executeUpdate()
                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    findViewById<android.widget.ProgressBar>(R.id.progressBar).visibility = TextView.GONE

                    if (rowsUpdated > 0) {
                        val employee = employees.find { it.id == employeeId }
                        order.assignedTo = employeeId
                        order.assignedToName = "${employee?.lastName} ${employee?.firstName}"
                        displayOrderDetails()
                        Toast.makeText(
                            this,
                            "Ответственный назначен",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            this,
                            "Ошибка при назначении ответственного",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    findViewById<android.widget.ProgressBar>(R.id.progressBar).visibility = TextView.GONE
                    Toast.makeText(
                        this,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }
}