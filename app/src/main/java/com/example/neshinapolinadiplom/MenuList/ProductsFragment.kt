package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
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

    // Режимы
    private enum class Mode {
        NORMAL, EDIT, DELETE
    }
    private var currentMode = Mode.NORMAL
    private var selectedProductForEdit: Product? = null

    // Анимации
    private lateinit var shakeAnimation: Animation
    private lateinit var pulseAnimation: Animation

    // Для сортировки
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(false)

        // Загружаем анимации
        shakeAnimation = AnimationUtils.loadAnimation(requireContext(), R.anim.shake)
        pulseAnimation = AnimationUtils.loadAnimation(requireContext(), R.anim.pulse)
    }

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

        initRecyclerView()
        setupSearch()
        setupSortButton()
        setupMenu()
        setupModeCloseButton()
        loadCategoriesFromDatabase()
        loadProductsFromDatabase()
    }

    private fun initRecyclerView() {
        productAdapter = ProductAdapter(filteredProductList, this::onProductClick)
        binding.recyclerViewProducts.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = productAdapter
            setHasFixedSize(true)
        }
    }

    private fun onProductClick(product: Product) {
        when (currentMode) {
            Mode.EDIT -> {
                // В режиме редактирования открываем окно редактирования
                selectedProductForEdit = product
                showEditProductDialog(product)
            }
            Mode.DELETE -> {
                // В режиме удаления показываем диалог подтверждения
                showDeleteConfirmationDialog(product)
            }
            else -> {
                // В обычном режиме показываем детали или что-то еще
                Toast.makeText(requireContext(), "Выбран: ${product.name}", Toast.LENGTH_SHORT).show()
            }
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
        updateSortButtonText()
    }

    private fun setupMenu() {
        val sessionManager = SessionManager(requireContext())
        val roleId = sessionManager.getRoleId()

        // Показываем меню только для ролей 1 (админ) и 3 (менеджер)
        if (roleId == 1 || roleId == 3) {
            binding.ivMenu.visibility = View.VISIBLE
            binding.ivMenu.setOnClickListener { view ->
                showPopupMenu(view)
            }
        } else {
            binding.ivMenu.visibility = View.GONE
        }
    }

    private fun setupModeCloseButton() {
        binding.btnCloseMode.setOnClickListener {
            exitCurrentMode()
        }
    }

    private fun showPopupMenu(view: View) {
        val popupMenu = PopupMenu(requireContext(), view)
        popupMenu.menuInflater.inflate(R.menu.products_menu, popupMenu.menu)

        popupMenu.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_add_product -> {
                    showAddProductDialog()
                    true
                }
                R.id.action_edit_products -> {
                    enterEditMode()
                    true
                }
                R.id.action_delete_products -> {
                    enterDeleteMode()
                    true
                }
                else -> false
            }
        }

        popupMenu.show()
    }

    private fun enterEditMode() {
        currentMode = Mode.EDIT
        binding.modeBar.visibility = View.VISIBLE
        binding.modeBar.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_orange))
        binding.tvModeInfo.text = "Режим редактирования: выберите товар для изменения"
        binding.ivModeIcon.setImageResource(R.drawable.ic_edit)
        binding.ivModeIcon.visibility = View.VISIBLE
        Toast.makeText(requireContext(), "Режим редактирования включен", Toast.LENGTH_SHORT).show()
    }

    private fun enterDeleteMode() {
        currentMode = Mode.DELETE
        binding.modeBar.visibility = View.VISIBLE
        binding.modeBar.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.error_red))
        binding.tvModeInfo.text = "Режим удаления: выберите товар для удаления"
        binding.ivModeIcon.visibility = View.VISIBLE

        // Запускаем анимацию для всех карточек
        productAdapter.startShakeAnimation()

        Toast.makeText(requireContext(), "Режим удаления включен", Toast.LENGTH_SHORT).show()
    }

    private fun exitCurrentMode() {
        when (currentMode) {
            Mode.EDIT -> {
                currentMode = Mode.NORMAL
                binding.modeBar.visibility = View.GONE
                Toast.makeText(requireContext(), "Режим редактирования выключен", Toast.LENGTH_SHORT).show()
            }
            Mode.DELETE -> {
                currentMode = Mode.NORMAL
                binding.modeBar.visibility = View.GONE
                // Останавливаем анимацию
                productAdapter.stopShakeAnimation()
                Toast.makeText(requireContext(), "Режим удаления выключен", Toast.LENGTH_SHORT).show()
            }
            else -> {}
        }
    }

    private fun showAddProductDialog() {
        val dialog = AddProductDialogFragment()
        dialog.setOnProductAddedListener { newProduct ->
            productList.add(0, newProduct)
            filterProducts()
            Toast.makeText(requireContext(), "Товар добавлен", Toast.LENGTH_SHORT).show()
        }
        dialog.show(parentFragmentManager, AddProductDialogFragment.TAG)
    }

    private fun showEditProductDialog(product: Product) {
        val dialog = EditProductDialogFragment.newInstance(product)
        dialog.setOnProductUpdatedListener(object : EditProductDialogFragment.OnProductUpdatedListener {
            override fun onProductUpdated(updatedProduct: Product) {
                // Обновляем товар в списке
                val index = productList.indexOfFirst { it.id == updatedProduct.id }
                if (index != -1) {
                    productList[index] = updatedProduct
                    filterProducts()
                    Toast.makeText(requireContext(), "Товар обновлен", Toast.LENGTH_SHORT).show()
                }
                // Выходим из режима редактирования
                exitCurrentMode()
            }
        })
        dialog.setOnDialogClosedListener {
            exitCurrentMode()
        }
        dialog.show(parentFragmentManager, EditProductDialogFragment.TAG)
    }

    private fun showDeleteConfirmationDialog(product: Product) {
        AlertDialog.Builder(requireContext())
            .setTitle("Удаление товара")
            .setMessage("Вы уверены, что хотите удалить товар \"${product.name}\"?")
            .setPositiveButton("Удалить") { _, _ ->
                deleteProduct(product)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun deleteProduct(product: Product) {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val query = "DELETE FROM products WHERE id = ?"
                val preparedStatement = connection.prepareStatement(query)
                preparedStatement.setInt(1, product.id)

                val rowsAffected = preparedStatement.executeUpdate()
                preparedStatement.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    if (rowsAffected > 0) {
                        // Удаляем из списка
                        productList.removeAll { it.id == product.id }
                        filterProducts()

                        // Удаляем изображение, если оно есть
                        if (!product.imageUrl.isNullOrEmpty()) {
                            val imageFile = java.io.File(product.imageUrl)
                            if (imageFile.exists()) {
                                imageFile.delete()
                            }
                        }

                        Toast.makeText(requireContext(), "Товар удален", Toast.LENGTH_SHORT).show()

                        // Выходим из режима удаления
                        exitCurrentMode()
                    } else {
                        Toast.makeText(requireContext(), "Ошибка при удалении товара", Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun showSortDialog() {
        val sortOptions = arrayOf(
            "По умолчанию",
            "Название (А-Я)",
            "Название (Я-А)",
            "Цена ↑ (по возрастанию)",
            "Цена ↓ (по убыванию)",
            "Остаток ↑",
            "Остаток ↓"
        )

        AlertDialog.Builder(requireContext())
            .setTitle("Сортировка")
            .setSingleChoiceItems(sortOptions, currentSortType.ordinal) { dialog, which ->
                currentSortType = SortType.values()[which]
                applySorting()
                dialog.dismiss()
                updateSortButtonText()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun updateSortButtonText() {
        val sortText = when (currentSortType) {
            SortType.DEFAULT -> "🔄 По умолчанию"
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
        chip.setPadding(24, 12, 24, 12)
        chip.textSize = 14f

        // Устанавливаем стиль
        if (isSelected || selectedCategoryId == category.id) {
            chip.setBackgroundResource(R.drawable.bg_category_chip_selected)
            chip.setTextColor(android.graphics.Color.WHITE)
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
                chip.setBackgroundResource(R.drawable.bg_category_chip_selected)
                chip.setTextColor(android.graphics.Color.WHITE)
            } else if (selectedCategoryId == categoryId) {
                chip.setBackgroundResource(R.drawable.bg_category_chip_selected)
                chip.setTextColor(android.graphics.Color.WHITE)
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

            val matchesCategory = selectedCategoryId == null || product.categoryId == selectedCategoryId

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
            "🏷️ $categoryName: ${filteredProductList.size}"
        } else if (selectedCategoryId == null && searchQuery.isNotEmpty()) {
            "🔍 Найдено: ${filteredProductList.size}"
        } else {
            "📦 Найдено: ${filteredProductList.size}"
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
                    if (isAdded) {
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
                    if (isAdded) {
                        productList.clear()
                        productList.addAll(loadedProducts)
                        filterProducts()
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
                showError("Ошибка подключения: ${e.message}")
            }
        }.start()
    }

    private fun showError(message: String) {
        if (!isAdded) return
        Handler(Looper.getMainLooper()).post {
            if (isAdded) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}