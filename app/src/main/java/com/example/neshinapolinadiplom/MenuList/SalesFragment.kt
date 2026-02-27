package com.example.neshinapolinadiplom.MenuList

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentSalesBinding
import com.example.neshinapolinadiplom.databinding.DialogAddSaleBinding
import com.example.neshinapolinadiplom.model.Sales
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.utils.ColorTemplate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    private var currentUserName = ""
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
        setHasOptionsMenu(true)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())
        currentRoleId = sessionManager.getRoleId()
        currentUserId = sessionManager.getUserId()
        currentUserName = "${sessionManager.getFirstName()} ${sessionManager.getLastName()}"

        setupToolbar()
        setupSearch()
        setupFilterButtons()
        setupActionButtons()
        setupRecyclerView()

        loadSales()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_sales, menu)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_create_report -> {
                showReportDialog()
                true
            }
            R.id.action_create_chart -> {
                showChartDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun setupToolbar() {
        binding.toolbar.title = "Продажи"
        binding.toolbar.setNavigationOnClickListener {
            parentFragmentManager.popBackStack()
        }
        binding.toolbar.inflateMenu(R.menu.menu_sales)
        binding.toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_create_report -> {
                    showReportDialog()
                    true
                }
                R.id.action_create_chart -> {
                    showChartDialog()
                    true
                }
                else -> false
            }
        }
    }

    private fun showReportDialog() {
        val options = arrayOf("Отчёт за сегодня", "Отчёт за неделю", "Отчёт за месяц", "Отчёт за всё время")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Создать отчёт о продажах")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> generateHtmlReport(DateFilter.TODAY, "за сегодня")
                    1 -> generateHtmlReport(DateFilter.WEEK, "за неделю")
                    2 -> generateHtmlReport(DateFilter.MONTH, "за месяц")
                    3 -> generateHtmlReport(DateFilter.ALL, "за всё время")
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun generateHtmlReport(filter: DateFilter, periodName: String) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val filteredData = when (filter) {
                    DateFilter.TODAY -> getSalesForPeriod("day")
                    DateFilter.WEEK -> getSalesForPeriod("week")
                    DateFilter.MONTH -> getSalesForPeriod("month")
                    DateFilter.ALL -> getAllSales()
                }

                val html = createHtmlReportContent(filteredData, periodName)

                val dateFormat = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault())
                val fileName = "Отчёт_о_продажах_${periodName}_${dateFormat.format(Date())}.doc"

                val file = saveHtmlAsWord(html, fileName)

                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    openHtmlDocument(file)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка создания отчёта: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun createHtmlReportContent(salesData: List<Sales>, periodName: String): String {
        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val totalAmount = salesData.sumOf { it.totalAmount.toDouble() }
        val avgAmount = if (salesData.isNotEmpty()) totalAmount / salesData.size else 0.0
        val cashCount = salesData.count { it.paymentMethod?.lowercase() == "наличные" }
        val cardCount = salesData.count { it.paymentMethod?.lowercase() == "карта" }

        val currentDate = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())
        val currentTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val currentYear = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date())

        val rowsHtml = salesData.mapIndexed { index, sale ->
            """
            <tr>
                <td align="center">${index + 1}</td>
                <td>${sale.orderNumber ?: "Без заказа"}</td>
                <td>${sale.customerName ?: "Не указан"}</td>
                <td align="center">${dateFormat.format(sale.saleDate)}</td>
                <td align="right">${String.format("%,.2f", sale.totalAmount.toDouble())} ₽</td>
                <td align="center">${sale.paymentMethod ?: "—"}</td>
                <td>${sale.soldByName}</td>
            </tr>
            """.trimIndent()
        }.joinToString("")

        return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="UTF-8">
            <style>
                body { 
                    font-family: 'Times New Roman', Times, serif; 
                    margin: 40px; 
                    background: white;
                }
                h1 { 
                    color: #2E74B5; 
                    text-align: center; 
                    font-size: 24pt;
                    margin-bottom: 5px;
                    font-weight: bold;
                }
                h2 { 
                    color: #404040; 
                    text-align: center; 
                    font-size: 18pt;
                    margin-top: 0;
                    font-weight: normal;
                }
                .info { 
                    margin: 30px 0; 
                    font-size: 12pt;
                    line-height: 1.5;
                }
                .stats { 
                    background: #f5f5f5; 
                    padding: 20px; 
                    border-radius: 5px; 
                    margin: 20px 0;
                    border-left: 5px solid #2E74B5;
                }
                .stats h3 {
                    color: #2E74B5;
                    margin-top: 0;
                    margin-bottom: 15px;
                }
                table { 
                    width: 100%; 
                    border-collapse: collapse; 
                    margin: 30px 0; 
                    font-size: 11pt;
                }
                th { 
                    background: #2E74B5; 
                    color: white; 
                    padding: 12px; 
                    font-weight: bold;
                    text-align: center;
                }
                td { 
                    padding: 10px; 
                    border: 1px solid #aaa; 
                }
                tr:nth-child(even) { 
                    background: #f9f9f9; 
                }
                .total { 
                    font-weight: bold; 
                    color: #2E74B5; 
                    text-align: right; 
                    font-size: 14pt;
                    margin-top: 20px;
                }
                .signature { 
                    margin-top: 80px; 
                    font-size: 12pt;
                }
                .signature-line {
                    border-bottom: 1px solid black;
                    width: 300px;
                    margin-top: 40px;
                }
                .footer {
                    margin-top: 50px;
                    text-align: right;
                }
                .label {
                    font-weight: bold;
                }
            </style>
        </head>
        <body>
            <h1>ОТЧЁТ О ПРОДАЖАХ</h1>
            <h2>${periodName.uppercase()}</h2>
            
            <div class="info">
                <p><span class="label">Дата формирования:</span> $currentDate</p>
                <p><span class="label">Время формирования:</span> $currentTime</p>
                <p><span class="label">Ответственный:</span> $currentUserName</p>
                <p><span class="label">Количество продаж:</span> ${salesData.size}</p>
            </div>
            
            <div class="stats">
                <h3>СТАТИСТИКА ПРОДАЖ</h3>
                <p><span class="label">Общая сумма продаж:</span> ${String.format("%,.2f", totalAmount)} ₽</p>
                <p><span class="label">Средняя сумма продажи:</span> ${String.format("%,.2f", avgAmount)} ₽</p>
                <p><span class="label">Продаж за наличные:</span> $cashCount</p>
                <p><span class="label">Продаж по карте:</span> $cardCount</p>
            </div>
            
            <h3>ДЕТАЛИЗАЦИЯ ПРОДАЖ</h3>
            <table>
                <thead>
                    <tr>
                        <th width="5%">№</th>
                        <th width="15%">Заказ</th>
                        <th width="20%">Клиент</th>
                        <th width="20%">Дата</th>
                        <th width="15%">Сумма (₽)</th>
                        <th width="10%">Оплата</th>
                        <th width="15%">Продавец</th>
                    </tr>
                </thead>
                <tbody>
                    $rowsHtml
                </tbody>
            </table>
            
            <p class="total">ИТОГО: ${String.format("%,.2f", totalAmount)} ₽</p>
            
            <div class="signature">
                <p>Ответственный за подготовку отчёта:</p>
                <p style="margin-top: 60px;">___________________  $currentUserName</p>
                <p style="margin-left: 200px;">(подпись)</p>
            </div>
            
            <div class="footer">
                <p>"___" ___________ $currentYear г.</p>
            </div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun saveHtmlAsWord(html: String, fileName: String): File {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }

        val file = File(downloadsDir, fileName)
        file.writeText(html, Charsets.UTF_8)

        return file
    }

    private fun openHtmlDocument(file: File) {
        try {
            val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)

            // Пробуем открыть как Word документ
            intent.setDataAndType(uri, "application/msword")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

            try {
                startActivity(Intent.createChooser(intent, "Открыть документ"))
                Toast.makeText(requireContext(), "Отчёт сохранён в папке Downloads", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                // Если не получилось как Word, пробуем как HTML
                intent.setDataAndType(uri, "text/html")
                startActivity(Intent.createChooser(intent, "Открыть документ"))
            }

        } catch (e: Exception) {
            e.printStackTrace()

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Отчёт сохранён")
                .setMessage("Файл сохранён в папке Downloads:\n${file.name}")
                .setPositiveButton("OK", null)
                .setNeutralButton("Открыть папку") { _, _ ->
                    openDownloadsFolder()
                }
                .show()
        }
    }

    private fun openDownloadsFolder() {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            val downloadsFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val uri = FileProvider.getUriForFile(requireContext(), "${requireContext().packageName}.fileprovider", downloadsFolder)
                intent.setDataAndType(uri, "resource/folder")
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(intent, "Открыть папку Downloads"))
            } else {
                Toast.makeText(requireContext(), "Путь к файлу: ${downloadsFolder.absolutePath}", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Не удалось открыть папку", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getSalesForPeriod(period: String): List<Sales> {
        return sales.filter { sale ->
            val calendar = Calendar.getInstance()
            when (period) {
                "day" -> {
                    val today = calendar.get(Calendar.DAY_OF_YEAR)
                    val saleCal = Calendar.getInstance().apply { time = sale.saleDate }
                    today == saleCal.get(Calendar.DAY_OF_YEAR) &&
                            calendar.get(Calendar.YEAR) == saleCal.get(Calendar.YEAR)
                }
                "week" -> {
                    val weekAgo = calendar.apply { add(Calendar.DAY_OF_YEAR, -7) }.time
                    sale.saleDate.after(weekAgo)
                }
                "month" -> {
                    val monthAgo = calendar.apply { add(Calendar.MONTH, -1) }.time
                    sale.saleDate.after(monthAgo)
                }
                else -> true
            }
        }
    }

    private fun getAllSales(): List<Sales> = sales

    private fun showChartDialog() {
        val options = arrayOf("Продажи по дням (неделя)", "Продажи по неделям (месяц)", "Продажи по месяцам (год)")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Построить диаграмму")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showDailyChart()
                    1 -> showWeeklyChart()
                    2 -> showMonthlyChart()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showDailyChart() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_chart, null)
        val barChart = dialogView.findViewById<BarChart>(R.id.barChart)

        val calendar = Calendar.getInstance()
        val entries = mutableListOf<BarEntry>()
        val labels = mutableListOf<String>()

        for (i in 6 downTo 0) {
            calendar.time = Date()
            calendar.add(Calendar.DAY_OF_YEAR, -i)
            val date = calendar.time

            val dateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())
            labels.add(dateFormat.format(date))

            val daySales = sales.filter { sale ->
                val saleCal = Calendar.getInstance().apply { time = sale.saleDate }
                saleCal.get(Calendar.DAY_OF_YEAR) == calendar.get(Calendar.DAY_OF_YEAR) &&
                        saleCal.get(Calendar.YEAR) == calendar.get(Calendar.YEAR)
            }

            val total = daySales.sumOf { it.totalAmount.toDouble() }
            entries.add(BarEntry(i.toFloat(), total.toFloat()))
        }

        setupBarChart(barChart, entries, labels, "Продажи по дням")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Диаграмма продаж (по дням)")
            .setView(dialogView)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showWeeklyChart() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_chart, null)
        val barChart = dialogView.findViewById<BarChart>(R.id.barChart)

        val entries = mutableListOf<BarEntry>()
        val labels = mutableListOf<String>()
        val calendar = Calendar.getInstance()

        for (i in 3 downTo 0) {
            calendar.time = Date()
            calendar.add(Calendar.WEEK_OF_YEAR, -i)
            val weekNumber = calendar.get(Calendar.WEEK_OF_YEAR)
            labels.add("Неделя $weekNumber")

            val weekSales = sales.filter { sale ->
                val saleCal = Calendar.getInstance().apply { time = sale.saleDate }
                saleCal.get(Calendar.WEEK_OF_YEAR) == weekNumber &&
                        saleCal.get(Calendar.YEAR) == calendar.get(Calendar.YEAR)
            }

            val total = weekSales.sumOf { it.totalAmount.toDouble() }
            entries.add(BarEntry(i.toFloat(), total.toFloat()))
        }

        setupBarChart(barChart, entries, labels, "Продажи по неделям")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Диаграмма продаж (по неделям)")
            .setView(dialogView)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showMonthlyChart() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_chart, null)
        val barChart = dialogView.findViewById<BarChart>(R.id.barChart)

        val entries = mutableListOf<BarEntry>()
        val labels = mutableListOf<String>()
        val calendar = Calendar.getInstance()

        for (i in 11 downTo 0) {
            calendar.time = Date()
            calendar.add(Calendar.MONTH, -i)
            val monthFormat = SimpleDateFormat("MMM yyyy", Locale.getDefault())
            labels.add(monthFormat.format(calendar.time))

            val monthSales = sales.filter { sale ->
                val saleCal = Calendar.getInstance().apply { time = sale.saleDate }
                saleCal.get(Calendar.MONTH) == calendar.get(Calendar.MONTH) &&
                        saleCal.get(Calendar.YEAR) == calendar.get(Calendar.YEAR)
            }

            val total = monthSales.sumOf { it.totalAmount.toDouble() }
            entries.add(BarEntry(i.toFloat(), total.toFloat()))
        }

        setupBarChart(barChart, entries, labels, "Продажи по месяцам")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Диаграмма продаж (по месяцам)")
            .setView(dialogView)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun setupBarChart(barChart: BarChart, entries: List<BarEntry>, labels: List<String>, description: String) {
        val dataSet = BarDataSet(entries, description).apply {
            colors = ColorTemplate.MATERIAL_COLORS.toList()
            valueTextColor = Color.BLACK
            valueTextSize = 12f
        }

        val barData = BarData(dataSet)
        barData.barWidth = 0.9f

        barChart.apply {
            data = barData
            axisLeft.setDrawGridLines(false)
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            xAxis.granularity = 1f
            axisRight.isEnabled = false
            legend.isEnabled = true
            setScaleEnabled(false)
            animateY(1000)
            invalidate()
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
                    today == saleCal.get(Calendar.DAY_OF_YEAR) &&
                            calendar.get(Calendar.YEAR) == saleCal.get(Calendar.YEAR)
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