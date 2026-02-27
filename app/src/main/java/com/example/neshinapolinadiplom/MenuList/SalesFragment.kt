package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentSalesBinding
import com.example.neshinapolinadiplom.databinding.DialogAddSaleBinding
import com.example.neshinapolinadiplom.model.Sales
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.sql.DriverManager
import java.sql.Timestamp
import java.text.SimpleDateFormat
import java.util.*

class SalesFragment : Fragment() {

    private var _binding: FragmentSalesBinding? = null
    private val binding get() = _binding!!

    private lateinit var sessionManager: SessionManager
    private lateinit var adapter: SalesAdapter

    private val sales = mutableListOf<Sales>()
    private val filteredSales = mutableListOf<Sales>()

    private var currentRoleId = -1
    private var currentUserId = -1
    private var currentFilter = ""
    private var dateFilter: DateFilter = DateFilter.ALL
    private var selectedSale: Sales? = null

    private var dialogBinding: DialogAddSaleBinding? = null
    private var selectedOrder: OrderInfo? = null
    private val ordersList = mutableListOf<OrderInfo>()

    private enum class DateFilter {
        ALL, TODAY, WEEK, MONTH
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSalesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())
        currentRoleId = sessionManager.getRoleId()
        currentUserId = sessionManager.getUserId()

        setupToolbar()
        setupSearch()
        setupFilterButtons()
        setupActionButtons()
        setupRecyclerView()

        loadSales()
    }

    private fun setupToolbar() {
        binding.toolbar.title = "Продажи"
        binding.toolbar.setNavigationOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }

    private fun setupSearch() {
        binding.editTextSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentFilter = s?.toString()?.lowercase() ?: ""
                filterSales()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setupFilterButtons() {
        binding.chipAll.setOnClickListener {
            dateFilter = DateFilter.ALL
            updateChipSelection()
            filterSales()
        }

        binding.chipToday.setOnClickListener {
            dateFilter = DateFilter.TODAY
            updateChipSelection()
            filterSales()
        }

        binding.chipWeek.setOnClickListener {
            dateFilter = DateFilter.WEEK
            updateChipSelection()
            filterSales()
        }

        binding.chipMonth.setOnClickListener {
            dateFilter = DateFilter.MONTH
            updateChipSelection()
            filterSales()
        }

        updateChipSelection()
    }

    private fun updateChipSelection() {
        binding.chipAll.isChecked = dateFilter == DateFilter.ALL
        binding.chipToday.isChecked = dateFilter == DateFilter.TODAY
        binding.chipWeek.isChecked = dateFilter == DateFilter.WEEK
        binding.chipMonth.isChecked = dateFilter == DateFilter.MONTH
    }

    private fun setupActionButtons() {
        if (currentRoleId == 1 || currentRoleId == 3) {
            binding.buttonAdd.visibility = View.VISIBLE
            binding.buttonAdd.setOnClickListener {
                showAddSaleDialog()
            }

            binding.buttonDelete.visibility = View.VISIBLE
            binding.buttonDelete.isEnabled = false
            binding.buttonDelete.alpha = 0.5f

            binding.buttonDelete.setOnClickListener {
                selectedSale?.let { sale ->
                    showDeleteDialog(sale)
                } ?: Toast.makeText(requireContext(), "Сначала выберите продажу", Toast.LENGTH_SHORT).show()
            }
        } else {
            binding.buttonAdd.visibility = View.GONE
            binding.buttonDelete.visibility = View.GONE
        }
    }

    private fun setupRecyclerView() {
        adapter = SalesAdapter(
            sales = filteredSales,
            onItemClick = { sale ->
                selectedSale = sale

                if (currentRoleId == 1 || currentRoleId == 3) {
                    binding.buttonDelete.isEnabled = true
                    binding.buttonDelete.alpha = 1.0f
                }

                showSaleDetailsDialog(sale)
            },
            currentRoleId = currentRoleId,
            onDeleteClick = { sale ->
                if (currentRoleId == 1 || currentRoleId == 3) {
                    showDeleteDialog(sale)
                }
            }
        )

        binding.recyclerViewSales.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SalesFragment.adapter
        }
    }

    private fun showAddSaleDialog() {
        dialogBinding = DialogAddSaleBinding.inflate(layoutInflater)
        selectedOrder = null

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Добавить продажу")
            .setView(dialogBinding!!.root)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton("Отмена", null)
            .show()

        loadOrdersForSpinner()

        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        dialogBinding!!.editTextDate.setText(dateFormat.format(Date()))

        setupOrdersSpinner()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val amountStr = dialogBinding!!.editTextAmount.text.toString().trim()
            val paymentMethod = when (dialogBinding!!.radioGroupPaymentMethod.checkedRadioButtonId) {
                R.id.radioCash -> "наличные"
                R.id.radioCard -> "карта"
                else -> "наличные"
            }
            val dateStr = dialogBinding!!.editTextDate.text.toString().trim()

            if (amountStr.isEmpty()) {
                Toast.makeText(requireContext(), "Введите сумму", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = try {
                BigDecimal(amountStr)
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Некорректная сумма", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val date = try {
                val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                Timestamp(sdf.parse(dateStr).time)
            } catch (e: Exception) {
                Timestamp(System.currentTimeMillis())
            }

            addSale(selectedOrder?.id, amount, paymentMethod, date)
            dialog.dismiss()
        }
    }

    private fun setupOrdersSpinner() {
        val adapter = object : ArrayAdapter<OrderInfo>(
            requireContext(),
            android.R.layout.simple_spinner_item,
            ordersList
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent)
                val textView = view as android.widget.TextView
                val order = getItem(position)
                textView.text = if (order?.id == -1) {
                    "Без заказа"
                } else {
                    val statusEmoji = when (order?.status?.lowercase()) {
                        "завершен" -> "✅ "
                        "в работе" -> "🔄 "
                        "новый" -> "🆕 "
                        else -> "📋 "
                    }
                    "$statusEmoji${order?.orderNumber} - ${order?.customerName} (${order?.totalAmount} ₽)"
                }
                textView.setTextColor(android.graphics.Color.WHITE)
                return view
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getDropDownView(position, convertView, parent)
                val textView = view as android.widget.TextView
                val order = getItem(position)
                textView.text = if (order?.id == -1) {
                    "Без заказа"
                } else {
                    val statusEmoji = when (order?.status?.lowercase()) {
                        "завершен" -> "✅ "
                        "в работе" -> "🔄 "
                        "новый" -> "🆕 "
                        else -> "📋 "
                    }
                    "$statusEmoji${order?.orderNumber} - ${order?.customerName} (${order?.totalAmount} ₽)"
                }
                textView.setTextColor(android.graphics.Color.BLACK)
                return view
            }
        }

        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        dialogBinding!!.spinnerOrders.adapter = adapter

        dialogBinding!!.spinnerOrders.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedOrder = ordersList[position]
                if (selectedOrder?.id != -1 && selectedOrder?.status?.lowercase() == "завершен") {
                    dialogBinding!!.editTextAmount.setText(selectedOrder?.totalAmount?.toString())
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun loadOrdersForSpinner() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement("""
                    SELECT id, order_number, customer_name, total_amount, status 
                    FROM orders 
                    ORDER BY 
                        CASE 
                            WHEN status = 'завершен' THEN 1
                            WHEN status = 'в работе' THEN 2
                            WHEN status = 'новый' THEN 3
                            ELSE 4
                        END,
                        created_at DESC
                """.trimIndent())

                val rs = stmt.executeQuery()
                val orders = mutableListOf<OrderInfo>()

                orders.add(OrderInfo(-1, "Без заказа", null, BigDecimal.ZERO, ""))

                while (rs.next()) {
                    orders.add(OrderInfo(
                        id = rs.getInt("id"),
                        orderNumber = rs.getString("order_number"),
                        customerName = rs.getString("customer_name"),
                        totalAmount = rs.getBigDecimal("total_amount"),
                        status = rs.getString("status")
                    ))
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    ordersList.clear()
                    ordersList.addAll(orders)

                    val spinnerAdapter = dialogBinding?.spinnerOrders?.adapter
                    if (spinnerAdapter is ArrayAdapter<*>) {
                        spinnerAdapter.notifyDataSetChanged()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun showSaleDetailsDialog(sale: Sales) {
        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val items = arrayOf(
            "Номер заказа: ${sale.orderNumber ?: "—"}",
            "Клиент: ${sale.customerName ?: "—"}",
            "Дата: ${dateFormat.format(sale.saleDate)}",
            "Сумма: ${sale.totalAmount} ₽",
            "Способ оплаты: ${sale.paymentMethod ?: "—"}",
            "Продавец: ${sale.soldByName}",
            "Товаров: ${sale.itemsCount}"
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Детали продажи")
            .setItems(items) { _, _ -> }
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showDeleteDialog(sale: Sales) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Удаление продажи")
            .setMessage("Вы уверены, что хотите удалить продажу №${sale.id} на сумму ${sale.totalAmount} ₽?")
            .setPositiveButton("Удалить") { _, _ ->
                deleteSale(sale.id)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun filterSales() {
        val filtered = sales.filter { sale ->
            val matchesSearch = if (currentFilter.isEmpty()) true else {
                sale.orderNumber?.lowercase()?.contains(currentFilter) == true ||
                        sale.customerName?.lowercase()?.contains(currentFilter) == true ||
                        sale.soldByName.lowercase().contains(currentFilter)
            }

            val matchesDate = when (dateFilter) {
                DateFilter.ALL -> true
                DateFilter.TODAY -> {
                    val calendar = Calendar.getInstance()
                    val today = calendar.get(Calendar.DAY_OF_YEAR)
                    val saleCal = Calendar.getInstance().apply { time = sale.saleDate }
                    today == saleCal.get(Calendar.DAY_OF_YEAR)
                }
                DateFilter.WEEK -> {
                    val calendar = Calendar.getInstance()
                    val weekAgo = calendar.apply { add(Calendar.DAY_OF_YEAR, -7) }.time
                    sale.saleDate.after(weekAgo)
                }
                DateFilter.MONTH -> {
                    val calendar = Calendar.getInstance()
                    val monthAgo = calendar.apply { add(Calendar.MONTH, -1) }.time
                    sale.saleDate.after(monthAgo)
                }
            }

            matchesSearch && matchesDate
        }

        filteredSales.clear()
        filteredSales.addAll(filtered.sortedByDescending { it.saleDate })
        adapter.notifyDataSetChanged()

        binding.textEmpty.visibility = if (filteredSales.isEmpty()) View.VISIBLE else View.GONE
        binding.textTotalAmount.text = "Общая сумма: ${calculateTotal(filtered)} ₽"

        selectedSale = null
        if (currentRoleId == 1 || currentRoleId == 3) {
            binding.buttonDelete.isEnabled = false
            binding.buttonDelete.alpha = 0.5f
        }
    }

    private fun calculateTotal(sales: List<Sales>): BigDecimal {
        return sales.fold(BigDecimal.ZERO) { acc, sale -> acc.add(sale.totalAmount) }
    }

    private fun addSale(orderId: Int?, amount: BigDecimal, paymentMethod: String, date: Timestamp) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement(
                    "INSERT INTO sales (order_id, sold_by, sale_date, total_amount, payment_method) VALUES (?, ?, ?, ?, ?)"
                )

                if (orderId != null && orderId != -1) {
                    stmt.setInt(1, orderId)
                } else {
                    stmt.setNull(1, java.sql.Types.INTEGER)
                }

                stmt.setInt(2, currentUserId)
                stmt.setTimestamp(3, date)
                stmt.setBigDecimal(4, amount)
                stmt.setString(5, paymentMethod)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Продажа добавлена", Toast.LENGTH_SHORT).show()
                    loadSales()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun deleteSale(saleId: Int) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement("DELETE FROM sales WHERE id = ?")
                stmt.setInt(1, saleId)
                stmt.executeUpdate()

                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Продажа удалена", Toast.LENGTH_SHORT).show()
                    loadSales()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadSales() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val query = if (currentRoleId == 1 || currentRoleId == 3) {
                    """
                    SELECT s.*, o.order_number, o.customer_name, 
                           u.first_name, u.last_name,
                           (SELECT COUNT(*) FROM order_items WHERE order_id = s.order_id) as items_count
                    FROM sales s
                    LEFT JOIN orders o ON s.order_id = o.id
                    LEFT JOIN users u ON s.sold_by = u.id
                    ORDER BY s.sale_date DESC
                    """.trimIndent()
                } else {
                    """
                    SELECT s.*, o.order_number, o.customer_name, 
                           u.first_name, u.last_name,
                           (SELECT COUNT(*) FROM order_items WHERE order_id = s.order_id) as items_count
                    FROM sales s
                    LEFT JOIN orders o ON s.order_id = o.id
                    LEFT JOIN users u ON s.sold_by = u.id
                    WHERE s.sold_by = ?
                    ORDER BY s.sale_date DESC
                    """.trimIndent()
                }

                val stmt = if (currentRoleId == 1 || currentRoleId == 3) {
                    conn.prepareStatement(query)
                } else {
                    conn.prepareStatement(query).apply {
                        setInt(1, currentUserId)
                    }
                }

                val rs = stmt.executeQuery()

                val loadedSales = mutableListOf<Sales>()
                while (rs.next()) {
                    loadedSales.add(
                        Sales(
                            id = rs.getInt("id"),
                            orderId = rs.getInt("order_id").takeIf { !rs.wasNull() },
                            soldBy = rs.getInt("sold_by"),
                            soldByName = "${rs.getString("first_name")} ${rs.getString("last_name")}",
                            saleDate = rs.getTimestamp("sale_date"),
                            totalAmount = rs.getBigDecimal("total_amount"),
                            paymentMethod = rs.getString("payment_method"),
                            orderNumber = rs.getString("order_number"),
                            customerName = rs.getString("customer_name"),
                            itemsCount = rs.getInt("items_count")
                        )
                    )
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    sales.clear()
                    sales.addAll(loadedSales)
                    filterSales()

                    binding.progressBar.visibility = View.GONE
                    binding.textEmpty.visibility = if (sales.isEmpty()) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        dialogBinding = null
    }

    data class OrderInfo(
        val id: Int,
        val orderNumber: String,
        val customerName: String?,
        val totalAmount: BigDecimal,
        val status: String = ""
    )
}