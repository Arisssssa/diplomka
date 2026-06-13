package com.example.neshinapolinadiplom.MenuList

import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentCategoriesBinding
import com.example.neshinapolinadiplom.databinding.DialogAddEditCategoryBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.sql.DriverManager
import java.sql.Timestamp
import java.text.SimpleDateFormat
import java.util.*

class CategoriesFragment : Fragment() {

    private var _binding: FragmentCategoriesBinding? = null
    private val binding get() = _binding!!

    private lateinit var sessionManager: SessionManager
    private lateinit var adapter: CategoryAdapter

    private val categories = mutableListOf<Category>()
    private val filteredCategories = mutableListOf<Category>()

    private var currentRoleId = -1
    private var selectedImageUri: Uri? = null
    private var currentSortOrder = SortOrder.NAME_ASC
    private var currentFilter = ""

    private enum class SortOrder {
        NAME_ASC, NAME_DESC, DATE_ASC, DATE_DESC
    }

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri
        dialogBinding?.imagePreview?.let { imagePreview ->
            if (uri != null) {
                Glide.with(this)
                    .load(uri)
                    .placeholder(R.drawable.placeholder_category)
                    .error(R.drawable.placeholder_category)
                    .centerCrop()
                    .into(imagePreview)
            } else {
                imagePreview.setImageResource(R.drawable.placeholder_category)
            }
        }
    }

    private var dialogBinding: DialogAddEditCategoryBinding? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCategoriesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())
        currentRoleId = sessionManager.getRoleId()

        setupToolbar()
        setupSearch()
        setupSortButton()
        setupAddButton()
        setupRecyclerView()

        loadCategories()
    }

    private fun setupToolbar() {
        binding.toolbar.title = "Категории"
        binding.toolbar.setNavigationOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }

    private fun setupSearch() {
        binding.editTextSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentFilter = s?.toString()?.lowercase() ?: ""
                filterAndSort()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setupSortButton() {
        binding.buttonSort.setOnClickListener {
            showSortDialog()
        }
    }

    private fun setupAddButton() {
        if (currentRoleId == 1 || currentRoleId == 3) {
            binding.buttonAdd.visibility = View.VISIBLE
            binding.buttonAdd.setOnClickListener {
                showAddEditDialog(null)
            }
        } else {
            binding.buttonAdd.visibility = View.GONE
        }
    }

    private fun setupRecyclerView() {
        adapter = CategoryAdapter(
            categories = filteredCategories,
            onEditClick = { category ->
                showAddEditDialog(category)
            },
            onDeleteClick = { category ->
                showDeleteDialog(category)
            }
        )
        adapter.setRoleId(currentRoleId)

        binding.recyclerViewCategories.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = this@CategoriesFragment.adapter
        }
    }

    private fun showSortDialog() {
        val options = arrayOf(
            "По имени (А-Я)",
            "По имени (Я-А)",
            "Сначала новые",
            "Сначала старые"
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Сортировка")
            .setItems(options) { _, which ->
                currentSortOrder = when (which) {
                    0 -> SortOrder.NAME_ASC
                    1 -> SortOrder.NAME_DESC
                    2 -> SortOrder.DATE_DESC
                    3 -> SortOrder.DATE_ASC
                    else -> SortOrder.NAME_ASC
                }
                filterAndSort()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun filterAndSort() {
        val filtered = if (currentFilter.isEmpty()) {
            categories.toList()
        } else {
            categories.filter { it.name.lowercase().contains(currentFilter) }
        }

        filteredCategories.clear()
        filteredCategories.addAll(when (currentSortOrder) {
            SortOrder.NAME_ASC -> filtered.sortedBy { it.name }
            SortOrder.NAME_DESC -> filtered.sortedByDescending { it.name }
            SortOrder.DATE_ASC -> filtered.sortedBy { it.createdAt }
            SortOrder.DATE_DESC -> filtered.sortedByDescending { it.createdAt }
        })

        adapter.updateList(filteredCategories)
    }

    private fun showAddEditDialog(category: Category?) {
        dialogBinding = DialogAddEditCategoryBinding.inflate(layoutInflater)
        selectedImageUri = null

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (category == null) "➕ Добавить категорию" else "✏️ Редактировать категорию")
            .setView(dialogBinding!!.root)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton("Отмена") { dialog, _ ->
                dialog.dismiss()
                selectedImageUri = null
            }
            .show()

        if (category != null) {
            dialogBinding!!.editTextName.setText(category.name)
            // Загружаем существующее изображение
            if (!category.imageUrl.isNullOrEmpty()) {
                val file = File(category.imageUrl)
                if (file.exists()) {
                    Glide.with(this)
                        .load(file)
                        .placeholder(R.drawable.placeholder_category)
                        .error(R.drawable.placeholder_category)
                        .centerCrop()
                        .into(dialogBinding!!.imagePreview)
                } else {
                    Glide.with(this)
                        .load(category.imageUrl)
                        .placeholder(R.drawable.placeholder_category)
                        .error(R.drawable.placeholder_category)
                        .centerCrop()
                        .into(dialogBinding!!.imagePreview)
                }
            }
        }

        dialogBinding!!.buttonSelectImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = dialogBinding!!.editTextName.text.toString().trim()

            if (name.isEmpty()) {
                Toast.makeText(requireContext(), "Введите название категории", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (category == null) {
                addCategory(name)
            } else {
                updateCategory(category.id, name, category.imageUrl)
            }

            dialog.dismiss()
            selectedImageUri = null
        }
    }

    private fun showDeleteDialog(category: Category) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("🗑️ Удаление категории")
            .setMessage("Вы уверены, что хотите удалить категорию \"${category.name}\"?\n\n⚠️ ВНИМАНИЕ: Категории с новостями нельзя удалить.")
            .setPositiveButton("Удалить") { _, _ ->
                deleteCategory(category.id)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun addCategory(name: String) {
        showProgress(true)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                var imagePath: String? = null

                if (selectedImageUri != null) {
                    imagePath = saveImageToStorage(selectedImageUri!!)
                }

                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement(
                    "INSERT INTO categories (name, image_url, created_at) VALUES (?, ?, ?)"
                )
                stmt.setString(1, name)
                stmt.setString(2, imagePath)
                stmt.setTimestamp(3, Timestamp(System.currentTimeMillis()))
                stmt.executeUpdate()

                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "✅ Категория добавлена", Toast.LENGTH_SHORT).show()
                    loadCategories()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "❌ Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun updateCategory(id: Int, name: String, oldImageUrl: String?) {
        showProgress(true)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                if (selectedImageUri != null) {
                    // Новое изображение выбрано
                    val imagePath = saveImageToStorage(selectedImageUri!!)

                    // Удаляем старое изображение если оно существует
                    if (!oldImageUrl.isNullOrEmpty()) {
                        val oldFile = File(oldImageUrl)
                        if (oldFile.exists()) {
                            oldFile.delete()
                        }
                    }

                    val stmt = conn.prepareStatement(
                        "UPDATE categories SET name = ?, image_url = ? WHERE id = ?"
                    )
                    stmt.setString(1, name)
                    stmt.setString(2, imagePath)
                    stmt.setInt(3, id)
                    stmt.executeUpdate()
                    stmt.close()
                } else {
                    // Обновляем только имя
                    val stmt = conn.prepareStatement(
                        "UPDATE categories SET name = ? WHERE id = ?"
                    )
                    stmt.setString(1, name)
                    stmt.setInt(2, id)
                    stmt.executeUpdate()
                    stmt.close()
                }

                conn.close()

                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "✅ Категория обновлена", Toast.LENGTH_SHORT).show()
                    loadCategories()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "❌ Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun deleteCategory(id: Int) {
        showProgress(true)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Проверяем, есть ли новости в этой категории
                val checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM news WHERE category_id = ?")
                checkStmt.setInt(1, id)
                val rs = checkStmt.executeQuery()
                rs.next()
                val newsCount = rs.getInt(1)
                rs.close()
                checkStmt.close()

                if (newsCount > 0) {
                    withContext(Dispatchers.Main) {
                        showProgress(false)
                        Toast.makeText(requireContext(),
                            "❌ Нельзя удалить категорию: в ней $newsCount новостей",
                            Toast.LENGTH_LONG).show()
                    }
                    conn.close()
                    return@launch
                }

                // Получаем путь к изображению перед удалением
                val getImageStmt = conn.prepareStatement("SELECT image_url FROM categories WHERE id = ?")
                getImageStmt.setInt(1, id)
                val imageRs = getImageStmt.executeQuery()
                var imagePath: String? = null
                if (imageRs.next()) {
                    imagePath = imageRs.getString("image_url")
                }
                imageRs.close()
                getImageStmt.close()

                // Удаляем категорию
                val stmt = conn.prepareStatement("DELETE FROM categories WHERE id = ?")
                stmt.setInt(1, id)
                stmt.executeUpdate()
                stmt.close()
                conn.close()

                // Удаляем файл изображения
                if (!imagePath.isNullOrEmpty()) {
                    val file = File(imagePath)
                    if (file.exists()) {
                        file.delete()
                    }
                }

                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "✅ Категория удалена", Toast.LENGTH_SHORT).show()
                    loadCategories()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "❌ Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveImageToStorage(uri: Uri): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.getDefault()).format(Date())
        val fileName = "category_$timestamp.jpg"
        val categoryDir = File(requireContext().filesDir, "categories")
        if (!categoryDir.exists()) {
            categoryDir.mkdirs()
        }
        val file = File(categoryDir, fileName)

        requireContext().contentResolver.openInputStream(uri)?.use { inputStream ->
            FileOutputStream(file).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }

        return file.absolutePath
    }

    private fun loadCategories() {
        showProgress(true)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.createStatement()
                val rs = stmt.executeQuery("SELECT * FROM categories ORDER BY name")

                val loadedCategories = mutableListOf<Category>()
                while (rs.next()) {
                    loadedCategories.add(Category(
                        id = rs.getInt("id"),
                        name = rs.getString("name"),
                        imageUrl = rs.getString("image_url"),
                        createdAt = rs.getTimestamp("created_at")
                    ))
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    categories.clear()
                    categories.addAll(loadedCategories)
                    filterAndSort()

                    showProgress(false)
                    binding.textEmpty.visibility = if (categories.isEmpty()) View.VISIBLE else View.GONE

                    if (categories.isEmpty()) {
                        binding.textEmpty.text = "📂 Нет категорий\nНажмите + чтобы добавить"
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showProgress(false)
                    Toast.makeText(requireContext(), "❌ Ошибка загрузки: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showProgress(show: Boolean) {
        if (show) {
            binding.progressBar.visibility = View.VISIBLE
        } else {
            binding.progressBar.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        dialogBinding = null
    }

    data class Category(
        val id: Int,
        val name: String,
        val imageUrl: String?,
        val createdAt: Timestamp
    )
}