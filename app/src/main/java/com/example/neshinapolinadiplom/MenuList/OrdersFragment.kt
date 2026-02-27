package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentOrdersBinding
import com.example.neshinapolinadiplom.model.Order
import com.example.neshinapolinadiplom.model.OrderItem
import java.sql.DriverManager
import java.text.NumberFormat
import java.util.Locale

class OrdersFragment : Fragment() {
    private var _binding: FragmentOrdersBinding? = null
    private val binding get() = _binding!!
    private lateinit var orderAdapter: OrderAdapter
    private val orderList = mutableListOf<Order>()
    private lateinit var sessionManager: SessionManager
    private lateinit var btnCreateOrder: Button

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOrdersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())
        btnCreateOrder = view.findViewById(R.id.btnCreateOrder)

        setupRecyclerView()
        setupCreateOrderButton()
        loadOrders()
        setupRefreshListener()
    }

    private fun setupRecyclerView() {
        val roleId = sessionManager.getRoleId()

        // Для ролей 1 и 3 добавляем обработчик отмены
        val onCancelClick = if (roleId == 1 || roleId == 3) {
            { order: Order -> showCancelConfirmation(order) }
        } else {
            null
        }

        orderAdapter = OrderAdapter(
            orderList,
            { order -> openOrderDetails(order) },
            onCancelClick,
            roleId
        )

        binding.recyclerViewOrders.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = orderAdapter
            setHasFixedSize(true)
        }
    }

    private fun setupCreateOrderButton() {
        val roleId = sessionManager.getRoleId()
        if (roleId == 4) {
            btnCreateOrder.visibility = View.VISIBLE
            btnCreateOrder.setOnClickListener {
                startActivity(Intent(requireContext(), CreateOrderActivity::class.java))
            }
        } else {
            btnCreateOrder.visibility = View.GONE
        }
    }

    private fun setupRefreshListener() {
        binding.swipeRefreshLayout.setOnRefreshListener {
            loadOrders()
        }
    }

    private fun openOrderDetails(order: Order) {
        val intent = Intent(requireContext(), OrderDetailsActivity::class.java)
        intent.putExtra("order", order)
        startActivity(intent)
    }

    private fun showCancelConfirmation(order: Order) {
        AlertDialog.Builder(requireContext())
            .setTitle("Отмена заказа")
            .setMessage("Вы уверены, что хотите отменить заказ ${order.orderNumber}?")
            .setPositiveButton("Да, отменить") { _, _ ->
                cancelOrder(order)
            }
            .setNegativeButton("Нет", null)
            .show()
    }

    private fun cancelOrder(order: Order) {
        // Показываем прогресс
        binding.progressBar.visibility = View.VISIBLE

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                // Обновляем статус заказа на "отменен"
                val updateQuery = """
                    UPDATE orders 
                    SET status = 'отменен', updated_at = NOW() 
                    WHERE id = ?
                """.trimIndent()

                val stmt = connection.prepareStatement(updateQuery)
                stmt.setInt(1, order.id)
                val rowsUpdated = stmt.executeUpdate()
                stmt.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE

                    if (rowsUpdated > 0) {
                        Toast.makeText(
                            requireContext(),
                            "Заказ ${order.orderNumber} отменен",
                            Toast.LENGTH_SHORT
                        ).show()
                        // Обновляем список заказов
                        loadOrders()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "Ошибка при отмене заказа",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(
                        requireContext(),
                        "Ошибка: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }.start()
    }

    private fun loadOrders() {
        binding.progressBar.visibility = View.VISIBLE
        binding.tvEmpty.visibility = View.GONE

        val roleId = sessionManager.getRoleId()
        val userId = sessionManager.getUserId()

        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val orders = mutableListOf<Order>()

                // Формируем запрос в зависимости от роли
                val query = if (roleId == 4) {
                    """
                        SELECT o.*, 
                               u.login as created_by_name,
                               e.last_name as assigned_to_name
                        FROM orders o
                        JOIN users u ON o.created_by = u.id
                        LEFT JOIN employees e ON o.assigned_to = e.id
                        WHERE o.created_by = ?
                        ORDER BY o.created_at DESC
                    """.trimIndent()
                } else {
                    """
                        SELECT o.*, 
                               u.login as created_by_name,
                               e.last_name as assigned_to_name
                        FROM orders o
                        JOIN users u ON o.created_by = u.id
                        LEFT JOIN employees e ON o.assigned_to = e.id
                        ORDER BY o.created_at DESC
                    """.trimIndent()
                }

                val stmt = if (roleId == 4) {
                    val ps = connection.prepareStatement(query)
                    ps.setInt(1, userId)
                    ps
                } else {
                    connection.createStatement()
                }

                val resultSet = if (roleId == 4) {
                    (stmt as java.sql.PreparedStatement).executeQuery()
                } else {
                    stmt.executeQuery(query)
                }

                while (resultSet.next()) {
                    val orderId = resultSet.getInt("id")

                    // Загружаем товары для этого заказа
                    val itemsQuery = """
                        SELECT oi.*, p.name as product_name 
                        FROM order_items oi
                        JOIN products p ON oi.product_id = p.id
                        WHERE oi.order_id = ?
                    """.trimIndent()

                    val itemsStmt = connection.prepareStatement(itemsQuery)
                    itemsStmt.setInt(1, orderId)
                    val itemsRs = itemsStmt.executeQuery()

                    val items = mutableListOf<OrderItem>()
                    while (itemsRs.next()) {
                        items.add(
                            OrderItem(
                                id = itemsRs.getInt("id"),
                                orderId = orderId,
                                productId = itemsRs.getInt("product_id"),
                                productName = itemsRs.getString("product_name"),
                                quantity = itemsRs.getInt("quantity"),
                                pricePerUnit = itemsRs.getDouble("price_per_unit"),
                                totalPrice = itemsRs.getDouble("total_price")
                            )
                        )
                    }
                    itemsRs.close()
                    itemsStmt.close()

                    orders.add(
                        Order(
                            id = orderId,
                            orderNumber = resultSet.getString("order_number"),
                            customerName = resultSet.getString("customer_name"),
                            customerPhone = resultSet.getString("customer_phone"),
                            customerEmail = resultSet.getString("customer_email"),
                            status = resultSet.getString("status") ?: "новый",
                            createdBy = resultSet.getInt("created_by"),
                            createdByName = resultSet.getString("created_by_name"),
                            assignedTo = resultSet.getInt("assigned_to").takeIf { !resultSet.wasNull() },
                            assignedToName = resultSet.getString("assigned_to_name"),
                            totalAmount = resultSet.getDouble("total_amount"),
                            createdAt = resultSet.getString("created_at"),
                            updatedAt = resultSet.getString("updated_at"),
                            items = items
                        )
                    )
                }

                resultSet.close()
                stmt.close()
                connection.close()

                // Обновляем статистику
                updateStatistics(orders)

                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefreshLayout.isRefreshing = false

                    orderList.clear()
                    orderList.addAll(orders)
                    orderAdapter.updateOrders(orderList)

                    if (orders.isEmpty()) {
                        binding.tvEmpty.visibility = View.VISIBLE
                        binding.tvEmpty.text = if (roleId == 4) {
                            "У вас пока нет заказов. Нажмите кнопку ниже, чтобы создать первый заказ!"
                        } else {
                            "Заказы отсутствуют"
                        }
                    } else {
                        binding.tvEmpty.visibility = View.GONE
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefreshLayout.isRefreshing = false
                    binding.tvEmpty.visibility = View.VISIBLE
                    binding.tvEmpty.text = "Ошибка загрузки: ${e.message}"
                    Toast.makeText(requireContext(), "Ошибка загрузки заказов", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun updateStatistics(orders: List<Order>) {
        val roleId = sessionManager.getRoleId()

        // Считаем статистику
        val newOrdersCount = orders.count { it.status.lowercase() == "новый" }
        val totalAmount = orders.sumOf { it.totalAmount }

        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))

        Handler(Looper.getMainLooper()).post {
            if (roleId == 4) {
                // Для role 4 показываем только его статистику
                binding.tvNewOrdersTitle.text = "Мои новые заказы"
                binding.tvNewOrdersCount.text = newOrdersCount.toString()

                binding.cardTotalAmount.visibility = View.VISIBLE
                binding.tvTotalAmountTitle.text = "Моя сумма заказов"
                binding.tvTotalAmount.text = "${formatter.format(totalAmount.toLong())} ₽"
            } else {
                // Для админов показываем общую статистику
                binding.tvNewOrdersTitle.text = "Новые заказы"
                binding.tvNewOrdersCount.text = newOrdersCount.toString()

                binding.cardTotalAmount.visibility = View.VISIBLE
                binding.tvTotalAmountTitle.text = "Общая сумма заказов"
                binding.tvTotalAmount.text = "${formatter.format(totalAmount.toLong())} ₽"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadOrders() // Обновляем при возвращении на экран
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}