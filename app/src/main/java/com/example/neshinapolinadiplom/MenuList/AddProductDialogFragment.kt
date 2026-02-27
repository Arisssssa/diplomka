package com.example.neshinapolinadiplom.MenuList

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.DialogFragment
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.DialogAddProductBinding
import com.example.neshinapolinadiplom.model.Category
import com.example.neshinapolinadiplom.model.Product
import java.io.File
import java.io.FileOutputStream
import java.sql.DriverManager
import java.sql.SQLException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AddProductDialogFragment : DialogFragment() {

    private var _binding: DialogAddProductBinding? = null
    private val binding get() = _binding!!
    private val categoryList = mutableListOf<Category>()
    private var selectedCategoryId: Int? = null
    private var selectedImageUri: Uri? = null
    private var savedImagePath: String? = null
    private var onProductAddedListener: OnProductAddedListener? = null

    // Функциональный интерфейс для лямбды
    fun interface OnProductAddedListener {
        fun onProductAdded(product: Product)
    }

    fun setOnProductAddedListener(listener: OnProductAddedListener) {
        this.onProductAddedListener = listener
    }

    // Регистрация для выбора изображения
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                selectedImageUri = uri
                loadImageToView(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.DialogTheme)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogAddProductBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Настраиваем диалог
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)

        setupSpinner()
        loadCategories()
        setupImagePicker()
        setupButtons()
    }

    private fun setupImagePicker() {
        // Клик по области изображения для выбора фото
        binding.llImagePlaceholder.setOnClickListener {
            openImagePicker()
        }

        binding.ivProductImage.setOnClickListener {
            openImagePicker()
        }

        // Кнопка удаления изображения
        binding.btnRemoveImage.setOnClickListener {
            removeImage()
        }

        // Кнопка закрытия
        binding.btnClose.setOnClickListener {
            dismiss()
        }
    }

    private fun openImagePicker() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        pickImageLauncher.launch(intent)
    }

    private fun loadImageToView(uri: Uri) {
        binding.progressBar.visibility = View.VISIBLE
        binding.llImagePlaceholder.visibility = View.GONE
        binding.ivProductImage.visibility = View.VISIBLE
        binding.btnRemoveImage.visibility = View.VISIBLE

        val requestOptions = RequestOptions()
            .transform(RoundedCorners(12))
            .placeholder(R.drawable.placeholder_product)
            .error(R.drawable.placeholder_product)
            .centerCrop()

        Glide.with(requireContext())
            .load(uri)
            .apply(requestOptions)
            .into(binding.ivProductImage)
            .also {
                binding.progressBar.visibility = View.GONE
            }
    }

    private fun removeImage() {
        selectedImageUri = null
        savedImagePath = null
        binding.ivProductImage.visibility = View.GONE
        binding.llImagePlaceholder.visibility = View.VISIBLE
        binding.btnRemoveImage.visibility = View.GONE
        binding.ivProductImage.setImageDrawable(null)
    }

    private fun setupSpinner() {
        // Создаем адаптер для категорий
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, mutableListOf<String>())
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerCategory.adapter = adapter

        // Обработчик выбора категории
        binding.spinnerCategory.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedCategoryId = if (position > 0) {
                    categoryList[position - 1].id
                } else {
                    null
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                selectedCategoryId = null
            }
        }
    }

    private fun loadCategories() {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val statement = connection.createStatement()
                val resultSet = statement.executeQuery("SELECT id, name FROM categories ORDER BY name")

                val loadedCategories = mutableListOf<Category>()
                while (resultSet.next()) {
                    loadedCategories.add(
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
                    categoryList.clear()
                    categoryList.addAll(loadedCategories)
                    updateSpinnerData()
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(requireContext(), "Ошибка загрузки категорий", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun updateSpinnerData() {
        val categoryNames = mutableListOf<String>()
        categoryNames.add("Выберите категорию")
        categoryNames.addAll(categoryList.map { it.name })

        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, categoryNames)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerCategory.adapter = adapter
    }

    private fun setupButtons() {
        binding.btnCancel.setOnClickListener {
            dismiss()
        }

        binding.btnSave.setOnClickListener {
            saveProduct()
        }
    }

    private fun saveProduct() {
        // Получаем значения из полей
        val name = binding.etProductName.text.toString().trim()
        val article = binding.etArticle.text.toString().trim()
        val unit = binding.etUnit.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        val costPriceStr = binding.etCostPrice.text.toString().trim()
        val salePriceStr = binding.etSalePrice.text.toString().trim()
        val stockStr = binding.etStock.text.toString().trim()

        // Валидация
        if (name.isEmpty()) {
            binding.etProductName.error = "Введите название товара"
            binding.etProductName.requestFocus()
            return
        }

        if (salePriceStr.isEmpty()) {
            binding.etSalePrice.error = "Введите цену продажи"
            binding.etSalePrice.requestFocus()
            return
        }

        // Парсим числа
        val salePrice = try {
            salePriceStr.toDouble()
        } catch (e: NumberFormatException) {
            binding.etSalePrice.error = "Некорректная цена"
            return
        }

        val costPrice = if (costPriceStr.isNotEmpty()) {
            try {
                costPriceStr.toDouble()
            } catch (e: NumberFormatException) {
                binding.etCostPrice.error = "Некорректная цена"
                return
            }
        } else {
            null
        }

        val stockQuantity = if (stockStr.isNotEmpty()) {
            try {
                stockStr.toInt()
            } catch (e: NumberFormatException) {
                binding.etStock.error = "Некорректное число"
                return
            }
        } else {
            0
        }

        val finalUnit = if (unit.isNotEmpty()) unit else "шт"

        // Отключаем кнопку сохранения
        binding.btnSave.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        // Сохраняем изображение если есть
        if (selectedImageUri != null) {
            saveImageToInternalStorage(selectedImageUri!!) { imagePath ->
                savedImagePath = imagePath
                // Сохраняем в БД
                saveProductToDatabase(name, article, finalUnit, description, costPrice, salePrice, stockQuantity, selectedCategoryId, savedImagePath)
            }
        } else {
            // Сохраняем без изображения
            saveProductToDatabase(name, article, finalUnit, description, costPrice, salePrice, stockQuantity, selectedCategoryId, null)
        }
    }

    private fun saveImageToInternalStorage(uri: Uri, callback: (String?) -> Unit) {
        Thread {
            try {
                val inputStream = requireContext().contentResolver.openInputStream(uri)

                // Создаем директорию для изображений товаров
                val productsDir = File(requireContext().filesDir, "product_images")
                if (!productsDir.exists()) {
                    productsDir.mkdirs()
                }

                // Генерируем уникальное имя файла
                val fileName = "product_${System.currentTimeMillis()}.jpg"
                val file = File(productsDir, fileName)
                val outputStream = FileOutputStream(file)

                inputStream?.copyTo(outputStream)
                inputStream?.close()
                outputStream.close()

                // Возвращаем абсолютный путь к файлу
                Handler(Looper.getMainLooper()).post {
                    callback(file.absolutePath)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(requireContext(), "Ошибка сохранения изображения", Toast.LENGTH_SHORT).show()
                    callback(null)
                }
            }
        }.start()
    }

    private fun saveProductToDatabase(
        name: String,
        article: String,
        unit: String,
        description: String,
        costPrice: Double?,
        salePrice: Double,
        stockQuantity: Int,
        categoryId: Int?,
        imagePath: String?
    ) {
        Thread {
            try {
                Class.forName("com.mysql.jdbc.Driver")
                val connection = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Генерируем артикул, если не указан
                val finalArticle = if (article.isEmpty()) {
                    "ART${System.currentTimeMillis()}"
                } else {
                    article
                }

                val currentDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

                val query = """
                    INSERT INTO products 
                    (name, article, description, unit, cost_price, sale_price, stock_quantity, category_id, image_url, created_at) 
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()

                val preparedStatement = connection.prepareStatement(query, java.sql.Statement.RETURN_GENERATED_KEYS)
                preparedStatement.setString(1, name)
                preparedStatement.setString(2, finalArticle)
                preparedStatement.setString(3, if (description.isNotEmpty()) description else null)
                preparedStatement.setString(4, unit)

                if (costPrice != null) {
                    preparedStatement.setDouble(5, costPrice)
                } else {
                    preparedStatement.setNull(5, java.sql.Types.DOUBLE)
                }

                preparedStatement.setDouble(6, salePrice)
                preparedStatement.setInt(7, stockQuantity)

                if (categoryId != null) {
                    preparedStatement.setInt(8, categoryId)
                } else {
                    preparedStatement.setNull(8, java.sql.Types.INTEGER)
                }

                preparedStatement.setString(9, imagePath)
                preparedStatement.setString(10, currentDate)

                val rowsAffected = preparedStatement.executeUpdate()

                val generatedId = if (rowsAffected > 0) {
                    val generatedKeys = preparedStatement.generatedKeys
                    if (generatedKeys.next()) {
                        generatedKeys.getInt(1)
                    } else {
                        -1
                    }
                } else {
                    -1
                }

                preparedStatement.close()
                connection.close()

                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE

                    if (rowsAffected > 0 && generatedId > 0) {
                        // Создаем объект товара для возврата
                        val newProduct = Product(
                            id = generatedId,
                            name = name,
                            article = finalArticle,
                            description = if (description.isNotEmpty()) description else null,
                            unit = unit,
                            costPrice = costPrice,
                            salePrice = salePrice,
                            stockQuantity = stockQuantity,
                            imageUrl = imagePath, // Сохраняем локальный путь
                            categoryId = categoryId,
                            categoryName = categoryList.find { it.id == categoryId }?.name,
                            createdAt = currentDate
                        )

                        Toast.makeText(requireContext(), "Товар успешно добавлен", Toast.LENGTH_SHORT).show()
                        onProductAddedListener?.onProductAdded(newProduct)
                        dismiss()
                    } else {
                        binding.btnSave.isEnabled = true
                        Toast.makeText(requireContext(), "Ошибка при добавлении товара", Toast.LENGTH_SHORT).show()
                    }
                }

            } catch (e: SQLException) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSave.isEnabled = true
                    Toast.makeText(requireContext(), "Ошибка SQL: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSave.isEnabled = true
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "AddProductDialog"
    }
}