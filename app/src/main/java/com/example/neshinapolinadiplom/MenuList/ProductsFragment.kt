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
            // Показываем диалог сортировки
            showSortDialog()
        }
    }

    private fun showSortDialog() {
        // TODO: Реализовать диалог сортировки
        Toast.makeText(requireContext(), "Сортировка пока не реализована", Toast.LENGTH_SHORT).show()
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

        productAdapter.updateProducts(filteredProductList)
        updateProductCounter()
    }

    private fun updateProductCounter() {
        val totalText = if (selectedCategoryId == null && searchQuery.isEmpty()) {
            "Всего: ${productList.size} товаров"
        } else if (selectedCategoryId != null && searchQuery.isEmpty()) {
            val categoryName = categoryList.find { it.id == selectedCategoryId }?.name ?: ""
            "$categoryName: ${filteredProductList.size} товаров"
        } else if (selectedCategoryId == null && searchQuery.isNotEmpty()) {
            "По запросу \"$searchQuery\": ${filteredProductList.size} товаров"
        } else {
            val categoryName = categoryList.find { it.id == selectedCategoryId }?.name ?: ""
            "🏷$categoryName + 🔍: ${filteredProductList.size} товаров"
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