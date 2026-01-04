package com.example.neshinapolinadiplom

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.databinding.ActivityAddNewsBinding
import com.example.neshinapolinadiplom.databinding.DialogImageUrlBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class AddNewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddNewsBinding
    private var imageUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddNewsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
    }

    private fun setupUI() {
        // Настройка верхней панели
        binding.topAppBar.setNavigationOnClickListener {
            finish()
        }

        // Кнопка публикации
        binding.btnPublish.setOnClickListener {
            publishNews()
        }

        // Кнопка добавления фото
        binding.btnAddPhoto.setOnClickListener {
            showImagePickerDialog()
        }

        // Удаление фото
        binding.btnRemovePhoto.setOnClickListener {
            imageUrl = null
            binding.cardImagePreview.isVisible = false
            binding.btnRemovePhoto.isVisible = false
        }

        // Кнопка настройки доступа (имитация)
        binding.btnSetupAccess.setOnClickListener {
            Toast.makeText(this, "Функционал загрузки фото с устройства в разработке", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showImagePickerDialog() {
        val options = arrayOf("Из URL", "Демо изображение", "Отмена")

        MaterialAlertDialogBuilder(this)
            .setTitle("Добавить изображение")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showUrlInputDialog()
                    1 -> useDemoImage()
                    // 2 - Отмена, ничего не делаем
                }
            }
            .show()
    }

    private fun showUrlInputDialog() {
        // Создаем кастомный макет для диалога
        val dialogBinding = DialogImageUrlBinding.inflate(layoutInflater)

        MaterialAlertDialogBuilder(this)
            .setTitle("Введите URL изображения")
            .setView(dialogBinding.root)
            .setPositiveButton("Загрузить") { dialog, _ ->
                val url = dialogBinding.etImageUrl.text.toString().trim()
                if (url.isNotEmpty()) {
                    loadImageFromUrl(url)
                }
                dialog.dismiss()
            }
            .setNegativeButton("Отмена") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun useDemoImage() {
        // Используем демо изображения
        val demoImages = listOf(
            "https://picsum.photos/600/400?random=1",
            "https://picsum.photos/600/400?random=2",
            "https://picsum.photos/600/400?random=3"
        )
        val randomImage = demoImages.random()
        loadImageFromUrl(randomImage)
    }

    private fun loadImageFromUrl(url: String) {
        imageUrl = url
        binding.cardImagePreview.isVisible = true
        binding.btnRemovePhoto.isVisible = true

        Glide.with(this)
            .load(url)
            .placeholder(R.drawable.placeholder_image)
            .into(binding.imagePreview)
    }

    private fun publishNews() {
        val title = binding.etTitle.text.toString().trim()
        val content = binding.etContent.text.toString().trim()

        if (title.isEmpty()) {
            Toast.makeText(this, "Введите заголовок", Toast.LENGTH_SHORT).show()
            binding.etTitle.requestFocus()
            return
        }

        if (content.isEmpty()) {
            Toast.makeText(this, "Введите текст новости", Toast.LENGTH_SHORT).show()
            binding.etContent.requestFocus()
            return
        }

        binding.btnPublish.isEnabled = false
        binding.progressBar.isVisible = true

        val prefs = getSharedPreferences("user_session", MODE_PRIVATE)
        val userId = prefs.getInt("user_id", -1)

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement(
                    "INSERT INTO news (user_id, title, content, image_url) VALUES (?, ?, ?, ?)"
                )
                stmt.setInt(1, userId)
                stmt.setString(2, title)
                stmt.setString(3, content)
                stmt.setString(4, imageUrl)
                stmt.executeUpdate()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddNewsActivity, "Новость опубликована!", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK)
                    finish()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddNewsActivity, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                    binding.btnPublish.isEnabled = true
                    binding.progressBar.isVisible = false
                }
            }
        }
    }
}