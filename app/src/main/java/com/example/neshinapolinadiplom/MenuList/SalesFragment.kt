package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentSalesBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.neshinapolinadiplom.model.Sales
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.sql.DriverManager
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

    private fun setupRecyclerView() {
        adapter = SalesAdapter(
            sales = filteredSales,
            onItemClick = { sale ->
                selectedSale = sale
                showSaleDetailsDialog(sale)
            },
            currentRoleId = currentRoleId
        )

        binding.recyclerViewSales.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SalesFragment.adapter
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

    private fun filterSales() {
        val filtered = sales.filter { sale ->
            // Текстовый фильтр
            val matchesSearch = if (currentFilter.isEmpty()) true else {
                sale.orderNumber?.lowercase()?.contains(currentFilter) == true ||
                        sale.customerName?.lowercase()?.contains(currentFilter) == true ||
                        sale.soldByName.lowercase().contains(currentFilter)
            }

            // Фильтр по дате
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
    }

    private fun calculateTotal(sales: List<Sales>): BigDecimal {
        return sales.fold(BigDecimal.ZERO) { acc, sale -> acc.add(sale.totalAmount) }
    }

    private fun loadSales() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Для админов показываем все продажи, для обычных пользователей - только их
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
                    loadedSales.add(Sales(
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
                    ))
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
    }
}