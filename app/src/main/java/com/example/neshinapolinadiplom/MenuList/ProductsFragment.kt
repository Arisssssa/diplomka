package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentProductsBinding
import com.example.neshinapolinadiplom.model.Category
import com.example.neshinapolinadiplom.model.Product
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

class ProductsFragment : Fragment() {
    private var _binding: FragmentProductsBinding? = null
    private val binding get() = _binding!!
    private lateinit var productAdapter: ProductAdapter
    private val productList = mutableListOf<Product>()
    private val filteredProductList = mutableListOf<Product>()
    private val categoryList = mutableListOf<Category>()
    private var selectedCategoryId: Int? = null
    private var searchQuery: String = ""

    // Сортировка
    private enum class SortType {
        DEFAULT, NAME_ASC, NAME_DESC, PRICE_ASC, PRICE_DESC, STOCK_ASC, STOCK_DESC
    }
    private var currentSortType = SortType.DEFAULT

    // Цвета для категорий
    private val categoryColors = listOf(
        R.color.category_blue,
        R.color.category_green,
        R.color.category_purple,
        R.color.category_red,
        R.color.category_yellow,
        R.color.accent_orange
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProductsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Инициализируем адаптер
        initRecyclerView()

        // Настраиваем поиск
        setupSearch()

        // Настраиваем кнопку сортировки
        setupSortButton()

        // Настраиваем FAB для добавления товара
        setupFAB()

        // Загружаем данные
        loadCategoriesFromDatabase()
        loadProductsFromDatabase()
    }

    private fun initRecyclerView() {
        productAdapter = ProductAdapter(filteredProductList)
        binding.recyclerViewProducts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = productAdapter
            setHasFixedSize(true)
        }
    }

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s.toString().trim()
                filterProducts()
            }
        })
    }

    private fun setupSortButton() {
        binding.btnSort.setOnClickListener {
            showSortDialog()
        }
    }

    private fun setupFAB() {
        // Проверяем права доступа (роли 1 или 2 - админ и менеджер)
        val sessionManager = com.example.neshinapolinadiplom.SessionManager(requireContext())
        val roleId = sessionManager.getRoleId()

        if (roleId == 1 || roleId == 2) {
            binding.fabAdd.visibility = View.VISIBLE
            binding.fabAdd.setOnClickListener {
                showAddProductDialog()
            }
        } else {
            binding.fabAdd.visibility = View.GONE
        }
    }

    private fun showSortDialog() {
        val sortOptions = arrayOf(
            "По умолчанию (новые сначала)",
            "Название (А-Я)",
            "Название (Я-А)",
            "Цена (по возрастанию)",
            "Цена (по убыванию)",
            "Остаток (по возрастанию)",
            "Остаток (по убыванию)"
        )

        AlertDialog.Builder(requireContext())
            .setTitle("Сортировка товаров")
            .setSingleChoiceItems(sortOptions, currentSortType.ordinal) { dialog, which ->
                currentSortType = SortType.values()[which]
                applySorting()
                dialog.dismiss()

                // Обновляем текст кнопки
                updateSortButtonText()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun updateSortButtonText() {
        val sortText = when (currentSortType) {
            SortType.DEFAULT -> "🔄 Сортировка"
            SortType.NAME_ASC -> "🔤 А-Я"
            SortType.NAME_DESC -> "🔤 Я-А"
            SortType.PRICE_ASC -> "💰 ↑"
            SortType.PRICE_DESC -> "💰 ↓"
            SortType.STOCK_ASC -> "📦 ↑"
            SortType.STOCK_DESC -> "📦 ↓"
        }
        binding.btnSort.text = sortText
    }

    private fun applySorting() {
        val sortedList = when (currentSortType) {
            SortType.DEFAULT -> filteredProductList.sortedByDescending { it.id }
            SortType.NAME_ASC -> filteredProductList.sortedBy { it.name.lowercase() }
            SortType.NAME_DESC -> filteredProductList.sortedByDescending { it.name.lowercase() }
            SortType.PRICE_ASC -> filteredProductList.sortedBy { it.salePrice }
            SortType.PRICE_DESC -> filteredProductList.sortedByDescending { it.salePrice }
            SortType.STOCK_ASC -> filteredProductList.sortedBy { it.stockQuantity }
            SortType.STOCK_DESC -> filteredProductList.sortedByDescending { it.stockQuantity }
        }

        productAdapter.updateProducts(sortedList)
    }

    private fun showAddProductDialog() {
        // Проверяем права еще раз
        val sessionManager = com.example.neshinapolinadiplom.SessionManager(requireContext())
        val roleId = sessionManager.getRoleId()

        if (roleId != 1 && roleId != 2) {
            Toast.makeText(requireContext(), "У вас нет прав для добавления товаров", Toast.LENGTH_SHORT).show()
            return
        }

        // Создаем диалог для добавления товара
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_add_product, null)

        // Получаем ссылки на элементы
        val etName = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etProductName)
        val etArticle = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etArticle)
        val etDescription = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etDescription)
        val etCostPrice = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etCostPrice)
        val etSalePrice = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etSalePrice)
        val etStock = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etStock)
        val spinnerCategory = dialogView.findViewById<android.widget.Spinner>(R.id.spinnerCategory)

        // Загружаем категории для спиннера
        loadCategoriesForSpinner(spinnerCategory)

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("➕ Добавить новый товар")
            .setView(dialogView)
            .setPositiveButton("Добавить") { dialogInterface, _ ->
                // Валидация данных
                val name = etName.text.toString().trim()
                val article = etArticle.text.toString().trim()
                val description = etDescription.text.toString().trim()
                val costPrice = etCostPrice.text.toString().trim()
                val salePrice = etSalePrice.text.toString().trim()
                val stock = etStock.text.toString().trim()
                val categoryId = spinnerCategory.selectedItem as? Category ?: Category(0, "Без категории", null)

                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Введите название товара", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (salePrice.isEmpty()) {
                    Toast.makeText(requireContext(), "Введите цену продажи", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                // Добавляем товар в БД
                addProductToDatabase(
                    name = name,
                    article = if (article.isNotEmpty()) article else null,
                    description = if (description.isNotEmpty()) description else null,
                    costPrice = if (costPrice.isNotEmpty()) costPrice.toDouble() else null,
                    salePrice = salePrice.toDouble(),
                    stockQuantity = if (stock.isNotEmpty()) stock.toInt() else 0,
                    categoryId = if (categoryId.id > 0) categoryId.id else null
                )

                dialogInterface.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()
    }

    private fun loadCategoriesForSpinner(spinner: android.widget.Spinner) {
        val adapter = object : android.widget.ArrayAdapter<Category>(
            requireContext(),
            android.R.layout.simple_spinner_item,
            mutableListOf(Category(0, "Без категории", null))
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent) as TextView
                view.text = getItem(position)?.name ?: ""
                return view
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getDropDownView(position, convertView, parent) as TextView
                view.text = getItem(position)?.name ?: ""
                return view
            }
        }

        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        // Добавляем категории из списка
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection: Connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val statement = connection.createStatement()
                val resultSet = statement.executeQuery("SELECT id, name FROM categories ORDER BY name")

                val categories = mutableListOf<Category>()
                categories.add(Category(0, "Без категории", null))

                while (resultSet.next()) {
                    categories.add(
                        Category(
                            id = resultSet.getInt("id"),
                            name = resultSet.getString("name"),
                            imageUrl = null
                        )
                    )
                }

                resultSet.close()
                statement.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    adapter.clear()
                    adapter.addAll(categories)
                    adapter.notifyDataSetChanged()
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun addProductToDatabase(
        name: String,
        article: String?,
        description: String?,
        costPrice: Double?,
        salePrice: Double,
        stockQuantity: Int,
        categoryId: Int?
    ) {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection: Connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                // Подготавливаем запрос
                val sql = """
                    INSERT INTO products 
                    (name, article, description, cost_price, sale_price, stock_quantity, category_id, unit, created_at) 
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'шт', NOW())
                """.trimIndent()

                val preparedStatement = connection.prepareStatement(sql)
                preparedStatement.setString(1, name)

                if (article != null) {
                    preparedStatement.setString(2, article)
                } else {
                    preparedStatement.setNull(2, java.sql.Types.VARCHAR)
                }

                if (description != null) {
                    preparedStatement.setString(3, description)
                } else {
                    preparedStatement.setNull(3, java.sql.Types.VARCHAR)
                }

                if (costPrice != null) {
                    preparedStatement.setDouble(4, costPrice)
                } else {
                    preparedStatement.setNull(4, java.sql.Types.DECIMAL)
                }

                preparedStatement.setDouble(5, salePrice)
                preparedStatement.setInt(6, stockQuantity)

                if (categoryId != null) {
                    preparedStatement.setInt(7, categoryId)
                } else {
                    preparedStatement.setNull(7, java.sql.Types.INTEGER)
                }

                val rowsAffected = preparedStatement.executeUpdate()
                preparedStatement.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    if (rowsAffected > 0) {
                        Toast.makeText(requireContext(), "Товар успешно добавлен", Toast.LENGTH_SHORT).show()
                        // Обновляем список товаров
                        loadProductsFromDatabase()
                    } else {
                        Toast.makeText(requireContext(), "Ошибка при добавлении товара", Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (e: SQLException) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    if (e.message?.contains("Duplicate entry") == true) {
                        Toast.makeText(requireContext(), "Товар с таким артикулом уже существует", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(requireContext(), "Ошибка SQL: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(requireContext(), "Ошибка подключения: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun setupCategoriesUI(categories: List<Category>) {
        binding.llCategories.removeAllViews()

        // Добавляем кнопку "Все категории"
        addCategoryChip(Category(0, "Все", null), 0, true)

        // Добавляем остальные категории
        categories.forEachIndexed { index, category ->
            val colorIndex = (index + 1) % categoryColors.size
            addCategoryChip(category, categoryColors[colorIndex], false)
        }
    }

    private fun addCategoryChip(category: Category, colorRes: Int, isSelected: Boolean = false) {
        val chip = LayoutInflater.from(requireContext())
            .inflate(R.layout.item_category_chip, binding.llCategories, false) as TextView

        chip.text = category.name
        chip.tag = category.id

        // Устанавливаем стиль
        if (isSelected || selectedCategoryId == category.id) {
            chip.setBackgroundResource(R.drawable.bg_category_chip_selected)
            chip.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white))
        } else {
            chip.setBackgroundResource(R.drawable.bg_category_chip)
            chip.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
        }

        // Обработчик клика
        chip.setOnClickListener {
            selectedCategoryId = if (category.id == 0 || selectedCategoryId == category.id) {
                null
            } else {
                category.id
            }

            // Обновляем все чипы
            updateCategoryChips()
            filterProducts()
        }

        binding.llCategories.addView(chip)
    }

    private fun updateCategoryChips() {
        for (i in 0 until binding.llCategories.childCount) {
            val chip = binding.llCategories.getChildAt(i) as TextView
            val categoryId = chip.tag as Int

            if (selectedCategoryId == null && categoryId == 0) {
                // Выбрано "Все категории"
                chip.setBackgroundResource(R.drawable.bg_category_chip_selected)
                chip.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white))
            } else if (selectedCategoryId == categoryId) {
                chip.setBackgroundResource(R.drawable.bg_category_chip_selected)
                chip.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white))
            } else {
                chip.setBackgroundResource(R.drawable.bg_category_chip)
                val colorIndex = (i % categoryColors.size)
                chip.setTextColor(ContextCompat.getColor(requireContext(), categoryColors[colorIndex]))
            }
        }
    }

    private fun filterProducts() {
        filteredProductList.clear()

        productList.forEach { product ->
            val matchesSearch = searchQuery.isEmpty() ||
                    product.name.contains(searchQuery, ignoreCase = true) ||
                    (product.article?.contains(searchQuery, ignoreCase = true) == true) ||
                    (product.description?.contains(searchQuery, ignoreCase = true) == true)

            val matchesCategory = selectedCategoryId == null ||
                    product.categoryId == selectedCategoryId

            if (matchesSearch && matchesCategory) {
                filteredProductList.add(product)
            }
        }

        applySorting()
        updateProductCounter()
    }

    private fun updateProductCounter() {
        val totalText = if (selectedCategoryId == null && searchQuery.isEmpty()) {
            "📦 Всего: ${productList.size} товаров"
        } else if (selectedCategoryId != null && searchQuery.isEmpty()) {
            val categoryName = categoryList.find { it.id == selectedCategoryId }?.name ?: ""
            "🏷️ $categoryName: ${filteredProductList.size} товаров"
        } else if (selectedCategoryId == null && searchQuery.isNotEmpty()) {
            "🔍 По запросу \"$searchQuery\": ${filteredProductList.size} товаров"
        } else {
            val categoryName = categoryList.find { it.id == selectedCategoryId }?.name ?: ""
            "🏷️ $categoryName + 🔍: ${filteredProductList.size} товаров"
        }
        binding.tvTotalProducts.text = totalText
    }

    private fun loadCategoriesFromDatabase() {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection: Connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val statement = connection.createStatement()
                val resultSet = statement.executeQuery("""
                    SELECT id, name, image_url 
                    FROM categories 
                    ORDER BY name
                """.trimIndent())

                val loadedCategories = mutableListOf<Category>()
                while (resultSet.next()) {
                    loadedCategories.add(
                        Category(
                            id = resultSet.getInt("id"),
                            name = resultSet.getString("name"),
                            imageUrl = resultSet.getString("image_url")
                        )
                    )
                }

                resultSet.close()
                statement.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    if (isAdded && context != null) {
                        categoryList.clear()
                        categoryList.addAll(loadedCategories)
                        setupCategoriesUI(loadedCategories)
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                showError("Ошибка загрузки категорий: ${e.message}")
            }
        }.start()
    }

    private fun loadProductsFromDatabase() {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection: Connection = DriverManager.getConnection(
                    Database.URL,
                    Database.USER,
                    Database.PASS
                )

                val statement = connection.createStatement()
                val resultSet = statement.executeQuery("""
                    SELECT 
                        p.id, 
                        p.name, 
                        p.article, 
                        p.description, 
                        p.unit,
                        p.cost_price, 
                        p.sale_price, 
                        p.stock_quantity, 
                        p.image_url,
                        p.category_id,
                        c.name as category_name,
                        p.created_at 
                    FROM products p
                    LEFT JOIN categories c ON p.category_id = c.id
                    ORDER BY p.created_at DESC
                """.trimIndent())

                val loadedProducts = mutableListOf<Product>()
                while (resultSet.next()) {
                    loadedProducts.add(
                        Product(
                            id = resultSet.getInt("id"),
                            name = resultSet.getString("name") ?: "Без названия",
                            article = resultSet.getString("article"),
                            description = resultSet.getString("description"),
                            unit = resultSet.getString("unit"),
                            costPrice = resultSet.getDouble("cost_price").takeIf { !resultSet.wasNull() },
                            salePrice = resultSet.getDouble("sale_price"),
                            stockQuantity = resultSet.getInt("stock_quantity"),
                            imageUrl = resultSet.getString("image_url"),
                            categoryId = resultSet.getInt("category_id").takeIf { !resultSet.wasNull() },
                            categoryName = resultSet.getString("category_name"),
                            createdAt = resultSet.getString("created_at")
                        )
                    )
                }

                resultSet.close()
                statement.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    if (isAdded && context != null) {
                        productList.clear()
                        productList.addAll(loadedProducts)
                        filterProducts()

                        if (loadedProducts.isEmpty()) {
                            Toast.makeText(
                                requireContext(),
                                "Нет товаров для отображения",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

            } catch (e: SQLException) {
                e.printStackTrace()
                showError("Ошибка SQL: ${e.message}")
            } catch (e: ClassNotFoundException) {
                e.printStackTrace()
                showError("Драйвер MySQL не найден")
            } catch (e: Exception) {
                e.printStackTrace()
                showError("Ошибка подключения: ${e.message ?: "Неизвестная ошибка"}")
            }
        }.start()
    }

    private fun showError(message: String) {
        if (!isAdded) return
        Handler(Looper.getMainLooper()).post {
            if (isAdded && context != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                binding.tvTotalProducts.text = "❌ Ошибка загрузки"
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}