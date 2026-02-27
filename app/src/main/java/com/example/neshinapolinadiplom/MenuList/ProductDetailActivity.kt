package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.ActivityProductDetailBinding
import com.example.neshinapolinadiplom.model.Product
import java.io.File
import java.sql.DriverManager
import java.text.NumberFormat
import java.util.Locale

class ProductDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductDetailBinding
    private lateinit var product: Product
    private lateinit var sessionManager: SessionManager

    companion object {
        private const val REQUEST_CODE_ORDER = 1001
        private const val TAG = "ProductDetail"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Получаем товар из Intent с проверкой
        product = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("product", Product::class.java) ?: run {
                finish()
                return
            }
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("product") as? Product ?: run {
                finish()
                return
            }
        }

        sessionManager = SessionManager(this)

        setupViews()
        setupClickListeners()
        recordProductView()
    }

    private fun setupViews() {
        try {
            // Название товара
            binding.tvProductName.text = product.name

            // Артикул
            binding.tvArticle.text = product.article ?: "Н/Д"

            // Категория
            binding.tvCategory.text = product.categoryName ?: "Без категории"

            // Единица измерения
            binding.tvUnit.text = product.unit ?: "шт"

            // Цены
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))

            binding.tvSalePrice.text = "${formatter.format(product.salePrice.toLong())} ₽"

            if (product.costPrice != null && product.costPrice!! > 0) {
                binding.tvCostPrice.text = "${formatter.format(product.costPrice!!.toLong())} ₽"
                binding.tvCostPrice.visibility = android.view.View.VISIBLE
            } else {
                binding.tvCostPrice.visibility = android.view.View.GONE
            }

            // Наличие
            val stockText = when {
                product.stockQuantity <= 0 -> "Нет в наличии"
                product.stockQuantity < 10 -> "Осталось всего: ${product.stockQuantity} шт"
                else -> "В наличии: ${product.stockQuantity} шт"
            }
            binding.tvStockStatus.text = stockText

            // Статус наличия (цвет)
            when {
                product.stockQuantity <= 0 -> {
                    binding.tvStockStatus.setTextColor(getColor(R.color.error_red))
                }
                product.stockQuantity < 10 -> {
                    binding.tvStockStatus.setTextColor(getColor(R.color.warning_orange))
                }
                else -> {
                    binding.tvStockStatus.setTextColor(getColor(R.color.success_green))
                }
            }

            // Описание
            if (!product.description.isNullOrEmpty()) {
                binding.tvDescription.text = product.description
            } else {
                binding.tvDescription.text = "Описание отсутствует"
            }

            // Дополнительная информация
            binding.tvProductId.text = product.id.toString()
            binding.tvCreatedAt.text = product.createdAt ?: "Н/Д"

            // Загрузка изображения
            loadProductImage()

            // Проверяем роль пользователя для кнопки заказа
            val roleId = sessionManager.getRoleId()
            Log.d(TAG, "Текущая роль пользователя: $roleId")

            if (roleId == 4) {
                Log.d(TAG, "Роль 4: показываем кнопку")
                binding.btnOrder.visibility = android.view.View.VISIBLE
                binding.btnOrder.text = "Добавить в заказ"
                binding.btnOrder.isEnabled = product.stockQuantity > 0

                // Принудительно обновляем layout
                binding.btnOrder.requestLayout()
                binding.btnOrder.invalidate()

                Log.d(TAG, "Кнопка видима: ${binding.btnOrder.visibility}")
                Log.d(TAG, "Текст кнопки: ${binding.btnOrder.text}")
            } else {
                Log.d(TAG, "Роль не 4 ($roleId): скрываем кнопку")
                binding.btnOrder.visibility = android.view.View.GONE
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка загрузки данных: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadProductImage() {
        try {
            val requestOptions = RequestOptions()
                .transform(RoundedCorners(12))
                .placeholder(R.drawable.placeholder_product)
                .error(R.drawable.placeholder_product)
                .centerCrop()

            if (!product.imageUrl.isNullOrEmpty()) {
                val imageFile = File(product.imageUrl)

                if (imageFile.exists()) {
                    // Загружаем из файла
                    Glide.with(this)
                        .load(imageFile)
                        .apply(requestOptions)
                        .into(binding.ivProductImage)
                } else {
                    // Загружаем как URL
                    Glide.with(this)
                        .load(product.imageUrl)
                        .apply(requestOptions)
                        .into(binding.ivProductImage)
                }
            } else {
                // Тестовые изображения
                when {
                    product.name.contains("Фитнес-браслет", ignoreCase = true) -> {
                        Glide.with(this)
                            .load("https://picsum.photos/id/20/400/400")
                            .apply(requestOptions)
                            .into(binding.ivProductImage)
                    }
                    product.name.contains("Наушники", ignoreCase = true) -> {
                        Glide.with(this)
                            .load("https://picsum.photos/id/26/400/400")
                            .apply(requestOptions)
                            .into(binding.ivProductImage)
                    }
                    product.name.contains("MacBook", ignoreCase = true) -> {
                        Glide.with(this)
                            .load("https://picsum.photos/id/0/400/400")
                            .apply(requestOptions)
                            .into(binding.ivProductImage)
                    }
                    product.name.contains("Samsung", ignoreCase = true) -> {
                        Glide.with(this)
                            .load("https://picsum.photos/id/1/400/400")
                            .apply(requestOptions)
                            .into(binding.ivProductImage)
                    }
                    else -> {
                        binding.ivProductImage.setImageResource(R.drawable.placeholder_product)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            binding.ivProductImage.setImageResource(R.drawable.placeholder_product)
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnOrder.setOnClickListener {
            // Проверяем наличие перед заказом
            if (product.stockQuantity > 0) {
                createOrder()
            } else {
                Toast.makeText(this, "Товара нет в наличии", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun createOrder() {
        // Показываем индикатор загрузки
        binding.btnOrder.isEnabled = false
        binding.btnOrder.text = "Оформление..."

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val userId = sessionManager.getUserId()
                var orderId = -1

                try {
                    // Начинаем транзакцию
                    connection.autoCommit = false

                    // Создаем заказ
                    val orderQuery = """
                        INSERT INTO orders (user_id, order_date, status, total_amount) 
                        VALUES (?, NOW(), 'pending', ?)
                    """.trimIndent()

                    val orderStmt = connection.prepareStatement(orderQuery, java.sql.Statement.RETURN_GENERATED_KEYS)
                    orderStmt.setInt(1, userId)
                    orderStmt.setDouble(2, product.salePrice)

                    val orderRows = orderStmt.executeUpdate()
                    if (orderRows > 0) {
                        val generatedKeys = orderStmt.generatedKeys
                        if (generatedKeys.next()) {
                            orderId = generatedKeys.getInt(1)
                        }
                    }
                    orderStmt.close()

                    // Добавляем товар в заказ
                    if (orderId > 0) {
                        val itemQuery = """
                            INSERT INTO order_items (order_id, product_id, quantity, price) 
                            VALUES (?, ?, 1, ?)
                        """.trimIndent()

                        val itemStmt = connection.prepareStatement(itemQuery)
                        itemStmt.setInt(1, orderId)
                        itemStmt.setInt(2, product.id)
                        itemStmt.setDouble(3, product.salePrice)
                        itemStmt.executeUpdate()
                        itemStmt.close()

                        // Подтверждаем транзакцию
                        connection.commit()
                    } else {
                        connection.rollback()
                    }

                } catch (e: Exception) {
                    connection.rollback()
                    e.printStackTrace()
                } finally {
                    connection.autoCommit = true
                    connection.close()
                }

                val finalOrderId = orderId
                Handler(Looper.getMainLooper()).post {
                    if (finalOrderId > 0) {
                        Toast.makeText(
                            this@ProductDetailActivity,
                            "Заказ №$finalOrderId создан!",
                            Toast.LENGTH_LONG
                        ).show()

                        // Переходим на экран оформления заказа
                        openOrderDetails(finalOrderId)
                    } else {
                        binding.btnOrder.isEnabled = true
                        binding.btnOrder.text = "Добавить в заказ"
                        Toast.makeText(
                            this@ProductDetailActivity,
                            "Ошибка при создании заказа",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    binding.btnOrder.isEnabled = true
                    binding.btnOrder.text = "Добавить в заказ"
                    Toast.makeText(
                        this@ProductDetailActivity,
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }

    private fun openOrderDetails(orderId: Int) {
        val intent = Intent(this, OrderDetailsActivity::class.java).apply {
            putExtra("order_id", orderId)
            putExtra("product", product)
        }
        startActivityForResult(intent, REQUEST_CODE_ORDER)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CODE_ORDER && resultCode == RESULT_OK) {
            // Заказ подтвержден, закрываем детали товара
            finish()
        }
    }

    private fun recordProductView() {
        // Записываем просмотр товара (опционально)
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )
                connection.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }
}