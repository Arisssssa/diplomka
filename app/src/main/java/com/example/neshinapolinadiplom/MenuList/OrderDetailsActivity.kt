package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.ActivityOrderDetailsBinding
import com.example.neshinapolinadiplom.model.Product
import java.sql.DriverManager
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderDetailsBinding
    private lateinit var sessionManager: SessionManager
    private var orderId: Int = -1
    private var product: Product? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrderDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        orderId = intent.getIntExtra("order_id", -1)
        product = intent.getSerializableExtra("product") as? Product
        sessionManager = SessionManager(this)

        setupViews()
        setupClickListeners()
        loadOrderDetails()
    }

    private fun setupViews() {
        binding.tvOrderId.text = "Заказ №$orderId"
        binding.tvOrderDate.text = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date())

        product?.let {
            binding.tvProductName.text = it.name
            binding.tvQuantity.text = "1 шт"

            val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
            binding.tvPrice.text = "${formatter.format(it.salePrice.toLong())} ₽"
            binding.tvTotalAmount.text = "${formatter.format(it.salePrice.toLong())} ₽"
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnConfirmOrder.setOnClickListener {
            confirmOrder()
        }

        binding.btnCancel.setOnClickListener {
            cancelOrder()
        }
    }

    private fun loadOrderDetails() {
        // Здесь можно загрузить дополнительные детали заказа из БД
        binding.progressBar.visibility = android.view.View.GONE
    }

    private fun confirmOrder() {
        binding.btnConfirmOrder.isEnabled = false
        binding.btnConfirmOrder.text = "Подтверждение..."

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                // Обновляем статус заказа
                val query = "UPDATE orders SET status = 'confirmed' WHERE id = ?"
                val stmt = connection.prepareStatement(query)
                stmt.setInt(1, orderId)

                val rowsUpdated = stmt.executeUpdate()

                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    if (rowsUpdated > 0) {
                        Toast.makeText(
                            this@OrderDetailsActivity,
                            "Заказ подтвержден!",
                            Toast.LENGTH_LONG
                        ).show()
                        setResult(RESULT_OK)
                        finish()
                    } else {
                        binding.btnConfirmOrder.isEnabled = true
                        binding.btnConfirmOrder.text = "Подтвердить заказ"
                        Toast.makeText(
                            this@OrderDetailsActivity,
                            "Ошибка при подтверждении заказа",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    binding.btnConfirmOrder.isEnabled = true
                    binding.btnConfirmOrder.text = "Подтвердить заказ"
                    Toast.makeText(
                        this@OrderDetailsActivity,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }

    private fun cancelOrder() {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                // Отменяем заказ
                val query = "UPDATE orders SET status = 'cancelled' WHERE id = ?"
                val stmt = connection.prepareStatement(query)
                stmt.setInt(1, orderId)

                stmt.executeUpdate()
                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        this@OrderDetailsActivity,
                        "Заказ отменен",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        this@OrderDetailsActivity,
                        "Ошибка при отмене заказа",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }
}