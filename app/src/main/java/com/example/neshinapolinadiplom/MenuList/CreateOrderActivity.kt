package com.example.neshinapolinadiplom.MenuList

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.model.CartItem
import com.example.neshinapolinadiplom.model.DeliveryInfo
import java.sql.DriverManager
import java.sql.Statement
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class Product(
    val id: Int,
    val name: String,
    val article: String?,
    val salePrice: Double,
    val category: String,
    val unit: String,
    val stockQuantity: Int
)

class CreateOrderActivity : AppCompatActivity() {

    private lateinit var recyclerProducts: RecyclerView
    private lateinit var recyclerCart: RecyclerView
    private lateinit var tvCartTotal: TextView
    private lateinit var tvCartEmpty: TextView
    private lateinit var btnCheckout: Button
    private lateinit var btnClearCart: Button
    private lateinit var sessionManager: SessionManager

    private val products = mutableListOf<Product>()
    private val cartItems = mutableListOf<CartItem>()
    private lateinit var productAdapter: ProductSelectionAdapter
    private lateinit var cartAdapter: CartAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_order)

        sessionManager = SessionManager(this)

        initViews()
        setupRecyclers()
        loadProducts()
        setupButtons()

        // Настройка toolbar
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun initViews() {
        recyclerProducts = findViewById(R.id.recyclerProducts)
        recyclerCart = findViewById(R.id.recyclerCart)
        tvCartTotal = findViewById(R.id.tvCartTotal)
        tvCartEmpty = findViewById(R.id.tvCartEmpty)
        btnCheckout = findViewById(R.id.btnCheckout)
        btnClearCart = findViewById(R.id.btnClearCart)
    }

    private fun setupRecyclers() {
        productAdapter = ProductSelectionAdapter(products) { product ->
            addToCart(product)
        }
        recyclerProducts.apply {
            layoutManager = LinearLayoutManager(this@CreateOrderActivity)
            adapter = productAdapter
        }

        cartAdapter = CartAdapter(
            cartItems,
            { item, change -> updateQuantity(item, change) },
            { item -> removeFromCart(item) }
        )
        recyclerCart.apply {
            layoutManager = LinearLayoutManager(this@CreateOrderActivity)
            adapter = cartAdapter
        }
    }

    private fun setupButtons() {
        btnClearCart.setOnClickListener {
            clearCart()
        }

        btnCheckout.setOnClickListener {
            if (cartItems.isEmpty()) {
                Toast.makeText(this, "Корзина пуста", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showDeliveryDialog()
        }
    }

    private fun loadProducts() {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val query = """
                    SELECT p.id, p.name, p.article, p.sale_price, p.unit, p.stock_quantity, 
                           c.name as category_name
                    FROM products p
                    LEFT JOIN categories c ON p.category_id = c.id
                    WHERE p.stock_quantity > 0
                    ORDER BY c.name, p.name
                """.trimIndent()

                val stmt = connection.createStatement()
                val rs = stmt.executeQuery(query)

                val loadedProducts = mutableListOf<Product>()
                while (rs.next()) {
                    loadedProducts.add(
                        Product(
                            id = rs.getInt("id"),
                            name = rs.getString("name"),
                            article = rs.getString("article"),
                            salePrice = rs.getDouble("sale_price"),
                            category = rs.getString("category_name") ?: "Без категории",
                            unit = rs.getString("unit") ?: "шт",
                            stockQuantity = rs.getInt("stock_quantity")
                        )
                    )
                }

                rs.close()
                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    products.clear()
                    products.addAll(loadedProducts)
                    productAdapter.updateProducts(products)

                    if (products.isEmpty()) {
                        Toast.makeText(this, "Нет доступных товаров", Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(this, "Ошибка загрузки товаров: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun addToCart(product: Product) {
        // Проверяем наличие на складе
        val currentInCart = cartItems.find { it.productId == product.id }?.quantity ?: 0
        if (currentInCart >= product.stockQuantity) {
            Toast.makeText(
                this,
                "Недостаточно товара на складе. Доступно: ${product.stockQuantity} ${product.unit}",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val existingItem = cartItems.find { it.productId == product.id }
        if (existingItem != null) {
            existingItem.quantity++
        } else {
            cartItems.add(
                CartItem(
                    productId = product.id,
                    productName = product.name,
                    price = product.salePrice,
                    quantity = 1,
                    unit = product.unit
                )
            )
        }
        updateCartDisplay()
    }

    private fun updateQuantity(item: CartItem, change: Int) {
        val index = cartItems.indexOf(item)
        if (index != -1) {
            val newQuantity = cartItems[index].quantity + change

            val product = products.find { it.id == item.productId }

            if (change > 0 && product != null) {
                if (newQuantity > product.stockQuantity) {
                    Toast.makeText(
                        this,
                        "Недостаточно товара на складе. Доступно: ${product.stockQuantity} ${product.unit}",
                        Toast.LENGTH_SHORT
                    ).show()
                    return
                }
            }

            if (newQuantity < 1) {
                cartItems[index].quantity = 1
            } else {
                cartItems[index].quantity = newQuantity
            }
            cartAdapter.notifyItemChanged(index)
            updateTotal()
        }
    }

    private fun removeFromCart(item: CartItem) {
        cartItems.remove(item)
        cartAdapter.updateItems(cartItems)
        updateCartDisplay()
    }

    private fun clearCart() {
        cartItems.clear()
        cartAdapter.updateItems(cartItems)
        updateCartDisplay()
    }

    private fun updateCartDisplay() {
        cartAdapter.updateItems(cartItems)
        updateTotal()

        if (cartItems.isEmpty()) {
            tvCartEmpty.visibility = TextView.VISIBLE
            recyclerCart.visibility = TextView.GONE
        } else {
            tvCartEmpty.visibility = TextView.GONE
            recyclerCart.visibility = TextView.VISIBLE
        }
    }

    private fun updateTotal() {
        val total = cartItems.sumOf { it.price * it.quantity }
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
        tvCartTotal.text = "Итого: ${formatter.format(total)} ₽"
    }

    @SuppressLint("MissingInflatedId")
    private fun showDeliveryDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_delivery_info, null)
        val tvCustomerInfo = dialogView.findViewById<TextView>(R.id.tvCustomerInfo)
        val tvDeliveryDate = dialogView.findViewById<TextView>(R.id.tvDeliveryDate)

        // Получаем данные пользователя из SessionManager
        val firstName = sessionManager.getFirstName()
        val lastName = sessionManager.getLastName()
        val email = sessionManager.getUserEmail()

        val fullName = if (lastName.isNotEmpty()) {
            "$lastName $firstName"
        } else {
            firstName
        }.trim()

        // Отображаем информацию о пользователе
        val infoText = StringBuilder()
        if (fullName.isNotEmpty()) {
            infoText.append("Клиент: $fullName")
        }
        if (email.isNotEmpty()) {
            if (infoText.isNotEmpty()) infoText.append("\n")
            infoText.append("Email: $email")
        }

        tvCustomerInfo.text = if (infoText.isNotEmpty()) infoText.toString() else "Данные пользователя не заполнены"

        // Устанавливаем дату доставки (+5 дней)
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, 5)
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale("ru"))
        val deliveryDate = dateFormat.format(calendar.time)
        tvDeliveryDate.text = "Ожидаемая доставка: $deliveryDate"

        AlertDialog.Builder(this)
            .setTitle("Подтверждение заказа")
            .setView(dialogView)
            .setPositiveButton("Подтвердить") { _, _ ->
                val deliveryInfo = DeliveryInfo(
                    customerName = fullName,
                    customerPhone = "", // Телефон можно добавить позже, если будет в БД
                    customerEmail = email,
                    deliveryDate = deliveryDate,
                    comment = ""
                )
                createOrder(deliveryInfo)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun createOrder(deliveryInfo: DeliveryInfo) {
        btnCheckout.isEnabled = false

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                connection.autoCommit = false

                try {
                    // Генерируем номер заказа
                    val orderNumber = "ORD-${System.currentTimeMillis()}"

                    // Общая сумма
                    val totalAmount = cartItems.sumOf { it.price * it.quantity }

                    // Создаем заказ
                    val orderQuery = """
                        INSERT INTO orders (
                            order_number, customer_name, customer_phone, customer_email,
                            status, created_by, total_amount, created_at
                        ) VALUES (?, ?, ?, ?, 'новый', ?, ?, NOW())
                    """.trimIndent()

                    val orderStmt = connection.prepareStatement(orderQuery, Statement.RETURN_GENERATED_KEYS)
                    orderStmt.setString(1, orderNumber)
                    orderStmt.setString(2, deliveryInfo.customerName)
                    orderStmt.setString(3, deliveryInfo.customerPhone)
                    orderStmt.setString(4, deliveryInfo.customerEmail)
                    orderStmt.setInt(5, sessionManager.getUserId())
                    orderStmt.setDouble(6, totalAmount)
                    orderStmt.executeUpdate()

                    val generatedKeys = orderStmt.generatedKeys
                    var orderId = -1
                    if (generatedKeys.next()) {
                        orderId = generatedKeys.getInt(1)
                    }
                    orderStmt.close()

                    // Добавляем товары в заказ
                    val itemQuery = """
                        INSERT INTO order_items (
                            order_id, product_id, quantity, price_per_unit, total_price
                        ) VALUES (?, ?, ?, ?, ?)
                    """.trimIndent()

                    val itemStmt = connection.prepareStatement(itemQuery)
                    for (item in cartItems) {
                        itemStmt.setInt(1, orderId)
                        itemStmt.setInt(2, item.productId)
                        itemStmt.setInt(3, item.quantity)
                        itemStmt.setDouble(4, item.price)
                        itemStmt.setDouble(5, item.price * item.quantity)
                        itemStmt.addBatch()

                        // Обновляем остатки на складе
                        val updateStockQuery = """
                            UPDATE products 
                            SET stock_quantity = stock_quantity - ? 
                            WHERE id = ?
                        """.trimIndent()
                        val stockStmt = connection.prepareStatement(updateStockQuery)
                        stockStmt.setInt(1, item.quantity)
                        stockStmt.setInt(2, item.productId)
                        stockStmt.executeUpdate()
                        stockStmt.close()
                    }
                    itemStmt.executeBatch()
                    itemStmt.close()

                    connection.commit()

                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            this,
                            "Заказ №$orderNumber успешно оформлен! Ожидаемая доставка: ${deliveryInfo.deliveryDate}",
                            Toast.LENGTH_LONG
                        ).show()
                        clearCart()
                        finish()
                    }

                } catch (e: Exception) {
                    connection.rollback()
                    throw e
                } finally {
                    connection.autoCommit = true
                    connection.close()
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    btnCheckout.isEnabled = true
                    Toast.makeText(
                        this,
                        "Ошибка при оформлении заказа: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }
}