package com.example.neshinapolinadiplom.MenuList

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentAddNewsBinding
import com.example.neshinapolinadiplom.utils.MediaPickerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.sql.DriverManager

class AddNewsFragment : Fragment() {

    private var _binding: FragmentAddNewsBinding? = null
    private val binding get() = _binding!!
    private lateinit var mediaPickerHelper: MediaPickerHelper
    private val selectedMedia = mutableListOf<Uri>()
    private val mediaTypes = mutableListOf<String>()
    private lateinit var mediaAdapter: MediaAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddNewsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Инициализация адаптера для медиа
        mediaAdapter = MediaAdapter(
            onRemoveClick = { position ->
                selectedMedia.removeAt(position)
                mediaTypes.removeAt(position)
                mediaAdapter.updateMedia(selectedMedia, mediaTypes)
            }
        )

        binding.recyclerViewMedia.apply {
            layoutManager = GridLayoutManager(requireContext(), 3)
            adapter = mediaAdapter
        }

        // Инициализация MediaPickerHelper
        mediaPickerHelper = MediaPickerHelper(
            requireActivity() as androidx.appcompat.app.AppCompatActivity,
            onMediaSelected = { uris, types ->
                selectedMedia.addAll(uris)
                mediaTypes.addAll(types)
                mediaAdapter.updateMedia(selectedMedia, mediaTypes)
            },
            onError = { error ->
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show()
            }
        )

        // Обработчики кнопок
        binding.btnAddPhoto.setOnClickListener {
            showMediaSelectionDialog()
        }

        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        binding.btnPublish.setOnClickListener {
            publishNews()
        }
    }

    private fun showMediaSelectionDialog() {
        val options = arrayOf("Сделать фото", "Выбрать из галереи", "Выбрать несколько файлов", "Отмена")

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Добавить медиа")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> mediaPickerHelper.openCamera()
                    1 -> mediaPickerHelper.openGalleryForSingle()
                    2 -> mediaPickerHelper.openGalleryForMultiple()
                }
            }
            .show()
    }

    private fun publishNews() {
        val title = binding.etTitle.text.toString().trim()
        val content = binding.etContent.text.toString().trim()

        if (title.isEmpty() || content.isEmpty()) {
            Toast.makeText(requireContext(), "Заполните заголовок и текст", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnPublish.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Вставляем новость
                val stmt = conn.prepareStatement(
                    "INSERT INTO news (title, content, author_id) VALUES (?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS
                )
                stmt.setString(1, title)
                stmt.setString(2, content)
                // Получаем ID пользователя из SharedPreferences
                val prefs = requireActivity().getSharedPreferences("user_session", android.content.Context.MODE_PRIVATE)
                val userId = prefs.getInt("user_id", 1)
                stmt.setInt(3, userId)
                stmt.executeUpdate()

                // Получаем ID новой новости
                val rs = stmt.generatedKeys
                var newsId = -1
                if (rs.next()) {
                    newsId = rs.getInt(1)
                }

                // Сохраняем медиафайлы
                if (selectedMedia.isNotEmpty() && newsId != -1) {
                    for ((index, uri) in selectedMedia.withIndex()) {
                        val type = mediaTypes[index]
                        saveMediaToDatabase(conn, newsId, uri, type)
                    }
                }

                conn.close()

                withContext(Dispatchers.Main) {
                    binding.btnPublish.isEnabled = true
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Новость опубликована!", Toast.LENGTH_SHORT).show()
                    requireActivity().supportFragmentManager.popBackStack()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.btnPublish.isEnabled = true
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка при публикации", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveMediaToDatabase(conn: java.sql.Connection, newsId: Int, uri: Uri, type: String) {
        try {
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            val fileName = getFileName(uri)
            val mimeType = requireContext().contentResolver.getType(uri)

            // Читаем файл в байтовый массив
            val bytes = inputStream?.readBytes()
            inputStream?.close()

            if (bytes != null) {
                val stmt = conn.prepareStatement(
                    "INSERT INTO news_media (news_id, file_name, mime_type, file_data, media_type) VALUES (?, ?, ?, ?, ?)"
                )
                stmt.setInt(1, newsId)
                stmt.setString(2, fileName)
                stmt.setString(3, mimeType)
                stmt.setBytes(4, bytes)
                stmt.setString(5, type)
                stmt.executeUpdate()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun getFileName(uri: Uri): String {
        var result = ""
        val cursor = requireContext().contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val displayName = it.getString(it.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DISPLAY_NAME))
                result = displayName ?: "file_${System.currentTimeMillis()}"
            }
        }
        return result
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}