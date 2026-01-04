package com.example.neshinapolinadiplom

import android.Manifest
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.databinding.ActivityAddNewsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class AddNewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddNewsBinding
    private var imageUrl: String? = null
    private var currentPhotoUri: Uri? = null
    private var isVideo = false

    private val selectedMediaUris = mutableListOf<Uri>()
    private val mediaTypes = mutableMapOf<Uri, String>()

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val photoUri = currentPhotoUri
        if (success && photoUri != null) {
            selectedMediaUris.add(photoUri)
            mediaTypes[photoUri] = "image"
            showMediaPreview(photoUri, "image")
            Toast.makeText(this, "Фото добавлено", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Не удалось сделать фото", Toast.LENGTH_SHORT).show()
        }
    }

    private val videoCameraLauncher = registerForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { success ->
        val videoUri = currentPhotoUri
        if (success && videoUri != null) {
            selectedMediaUris.add(videoUri)
            mediaTypes[videoUri] = "video"
            showMediaPreview(videoUri, "video")
            Toast.makeText(this, "Видео добавлено", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Не удалось записать видео", Toast.LENGTH_SHORT).show()
        }
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val mimeType = getMimeType(it)
            selectedMediaUris.add(it)
            mediaTypes[it] = mimeType
            showMediaPreview(it, mimeType)
            Toast.makeText(this,
                if (mimeType == "video") "Видео добавлено" else "Изображение добавлено",
                Toast.LENGTH_SHORT).show()
        }
    }

    private val multipleGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                val mimeType = getMimeType(uri)
                selectedMediaUris.add(uri)
                mediaTypes[uri] = mimeType
            }
            showMediaPreview(uris.first(), mediaTypes[uris.first()] ?: "image")
            Toast.makeText(this, "Добавлено ${uris.size} файлов", Toast.LENGTH_SHORT).show()
        }
    }

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            Toast.makeText(this, "Все разрешения предоставлены!", Toast.LENGTH_SHORT).show()
        } else {
            val deniedPermissions = permissions.filter { !it.value }.keys
            if (deniedPermissions.any { shouldShowRequestPermissionRationale(it) }) {
                showPermissionRationaleDialog(deniedPermissions.toList())
            } else {
                showPermissionSettingsDialog()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddNewsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        checkAndRequestPermissions()
    }

    private fun setupUI() {
        binding.topAppBar.setNavigationOnClickListener {
            finish()
        }

        binding.btnPublish.setOnClickListener {
            publishNews()
        }

        binding.btnAddPhoto.setOnClickListener {
            showMediaSelectionDialog()
        }

        binding.btnRemovePhoto.setOnClickListener {
            selectedMediaUris.clear()
            mediaTypes.clear()
            imageUrl = null
            isVideo = false
            binding.cardImagePreview.isVisible = false
            binding.btnRemovePhoto.isVisible = false
            binding.videoPreview.isVisible = false
            binding.imagePreview.isVisible = true
        }

        binding.btnSetupAccess.setOnClickListener {
            checkAndRequestPermissions()
        }

        binding.btnPlayVideo.setOnClickListener {
            val currentUri = selectedMediaUris.firstOrNull()
            if (currentUri != null && mediaTypes[currentUri] == "video") {
                playVideo(currentUri)
            }
        }
    }

    private fun showMediaSelectionDialog() {
        val hasCameraPermission = hasPermission(Manifest.permission.CAMERA)
        val hasStoragePermission = hasStoragePermission()

        MaterialAlertDialogBuilder(this)
            .setTitle("Добавить медиа")
            .setItems(arrayOf(
                "📷 Сделать фото",
                "🎥 Записать видео",
                "🖼️ Выбрать из галереи",
                "📹 Выбрать несколько файлов",
                "🔗 Из URL",
                "❌ Отмена"
            )) { _, which ->
                when (which) {
                    0 -> {
                        if (hasCameraPermission) openCamera() else {
                            Toast.makeText(this, "Нужно разрешение для камеры", Toast.LENGTH_SHORT).show()
                            requestPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        }
                    }
                    1 -> {
                        if (hasCameraPermission && hasPermission(Manifest.permission.RECORD_AUDIO)) {
                            openVideoCamera()
                        } else {
                            Toast.makeText(this, "Нужны разрешения для камеры и микрофона", Toast.LENGTH_SHORT).show()
                            requestPermissionsLauncher.launch(arrayOf(
                                Manifest.permission.CAMERA,
                                Manifest.permission.RECORD_AUDIO
                            ))
                        }
                    }
                    2 -> {
                        if (hasStoragePermission) openGalleryForImages() else {
                            Toast.makeText(this, "Нужно разрешение для доступа к хранилищу", Toast.LENGTH_SHORT).show()
                            requestStoragePermissions()
                        }
                    }
                    3 -> {
                        if (hasStoragePermission) openGalleryForMultiple() else {
                            Toast.makeText(this, "Нужно разрешение для доступа к хранилищу", Toast.LENGTH_SHORT).show()
                            requestStoragePermissions()
                        }
                    }
                    4 -> showUrlInputDialog()
                    // 5 - Отмена
                }
            }
            .show()
    }

    private fun openCamera() {
        val photoFile = createImageFile()
        val photoUri = FileProvider.getUriForFile(
            this,
            "${packageName}.provider",
            photoFile
        )
        currentPhotoUri = photoUri
        cameraLauncher.launch(photoUri)
    }

    private fun openVideoCamera() {
        val videoFile = createVideoFile()
        val videoUri = FileProvider.getUriForFile(
            this,
            "${packageName}.provider",
            videoFile
        )
        currentPhotoUri = videoUri
        videoCameraLauncher.launch(videoUri)
    }

    private fun openGalleryForImages() {
        galleryLauncher.launch("*/*")
    }

    private fun openGalleryForMultiple() {
        multipleGalleryLauncher.launch("*/*")
    }

    private fun getMimeType(uri: Uri): String {
        return if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            contentResolver.getType(uri) ?: "unknown"
        } else {
            val path = uri.toString()
            when {
                path.contains(".mp4") || path.contains(".avi") ||
                        path.contains(".mov") || path.contains(".mkv") -> "video"
                path.contains(".jpg") || path.contains(".jpeg") ||
                        path.contains(".png") || path.contains(".gif") -> "image"
                else -> "unknown"
            }
        }.let { mime ->
            if (mime.startsWith("video/")) "video"
            else if (mime.startsWith("image/")) "image"
            else "unknown"
        }
    }

    private fun showMediaPreview(uri: Uri, mediaType: String?) {
        binding.cardImagePreview.isVisible = true
        binding.btnRemovePhoto.isVisible = true

        when (mediaType) {
            "video" -> {
                isVideo = true
                binding.videoPreview.isVisible = true
                binding.imagePreview.isVisible = false
                binding.btnPlayVideo.isVisible = true

                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(this, uri)
                    val bitmap = retriever.frameAtTime
                    bitmap?.let {
                        Glide.with(this)
                            .load(it)
                            .into(binding.imagePreview)
                    }
                    retriever.release()
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                binding.videoPreview.setVideoURI(uri)
            }
            else -> {
                isVideo = false
                binding.videoPreview.isVisible = false
                binding.imagePreview.isVisible = true
                binding.btnPlayVideo.isVisible = false

                Glide.with(this)
                    .load(uri)
                    .placeholder(R.drawable.placeholder_image)
                    .error(R.drawable.placeholder_image)
                    .into(binding.imagePreview)
            }
        }
    }

    private fun playVideo(uri: Uri) {
        val intent = Intent(this, VideoPlayerActivity::class.java).apply {
            putExtra("video_uri", uri.toString())
        }
        startActivity(intent)
    }

    private fun showUrlInputDialog() {
        val dialogBinding = com.example.neshinapolinadiplom.databinding.DialogImageUrlBinding.inflate(layoutInflater)

        MaterialAlertDialogBuilder(this)
            .setTitle("Введите URL изображения")
            .setView(dialogBinding.root)
            .setPositiveButton("Загрузить") { dialog, _ ->
                val url = dialogBinding.etImageUrl.text.toString().trim()
                if (url.isNotEmpty()) {
                    val workingUrl = if (url.contains("picsum.photos")) {
                        "https://placekitten.com/600/400"
                    } else {
                        url
                    }
                    imageUrl = workingUrl
                    showMediaPreview(Uri.parse(workingUrl), "image")
                }
                dialog.dismiss()
            }
            .setNegativeButton("Отмена") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun createImageFile(): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return File(getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES),
            "IMG_${timeStamp}.jpg")
    }

    private fun createVideoFile(): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return File(getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES),
            "VID_${timeStamp}.mp4")
    }

    // ДОБАВЛЕННЫЕ МЕТОДЫ, КОТОРЫХ НЕ ХВАТАЛО:

    private fun checkAndRequestPermissions() {
        val neededPermissions = getNeededPermissions()

        if (neededPermissions.isEmpty()) {
            Toast.makeText(this, "Все разрешения уже предоставлены", Toast.LENGTH_SHORT).show()
            return
        }

        requestPermissionsLauncher.launch(neededPermissions)
    }

    private fun getNeededPermissions(): Array<String> {
        val permissions = mutableListOf<String>()

        if (!hasPermission(Manifest.permission.CAMERA)) {
            permissions.add(Manifest.permission.CAMERA)
        }

        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            permissions.add(Manifest.permission.RECORD_AUDIO)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                if (!hasPermission(Manifest.permission.READ_MEDIA_IMAGES)) {
                    permissions.add(Manifest.permission.READ_MEDIA_IMAGES)
                }
                if (!hasPermission(Manifest.permission.READ_MEDIA_VIDEO)) {
                    permissions.add(Manifest.permission.READ_MEDIA_VIDEO)
                }
            }
        } else {
            if (!hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (!hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        return permissions.toTypedArray()
    }

    private fun requestStoragePermissions() {
        val storagePermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO
                )
            } else {
                emptyArray()
            }
        } else {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }

        if (storagePermissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(storagePermissions)
        }
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                hasPermission(Manifest.permission.READ_MEDIA_IMAGES) &&
                        hasPermission(Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                true
            }
        } else {
            hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun showPermissionRationaleDialog(deniedPermissions: List<String>) {
        val message = buildString {
            append("Для работы с медиафайлами нужны следующие разрешения:\n\n")
            deniedPermissions.forEach { permission ->
                when (permission) {
                    Manifest.permission.CAMERA -> append("• Камера - для фотосъемки\n")
                    Manifest.permission.RECORD_AUDIO -> append("• Микрофон - для записи видео\n")
                    Manifest.permission.READ_EXTERNAL_STORAGE -> append("• Хранилище - для выбора файлов\n")
                    Manifest.permission.WRITE_EXTERNAL_STORAGE -> append("• Хранилище - для сохранения файлов\n")
                    Manifest.permission.READ_MEDIA_IMAGES -> append("• Медиа - для доступа к фото\n")
                    Manifest.permission.READ_MEDIA_VIDEO -> append("• Медиа - для доступа к видео\n")
                }
            }
            append("\nНажмите \"Запросить снова\" для предоставления разрешений.")
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Нужны разрешения")
            .setMessage(message)
            .setPositiveButton("Запросить снова") { _, _ ->
                requestPermissionsLauncher.launch(deniedPermissions.toTypedArray())
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showPermissionSettingsDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Разрешения заблокированы")
            .setMessage("Вы запретили запрос разрешений. Для работы приложения нужно предоставить разрешения в настройках.\n\nПерейти в настройки?")
            .setPositiveButton("Настройки") { _, _ ->
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
            .setNegativeButton("Отмена", null)
            .show()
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
                    "INSERT INTO news (user_id, title, content, image_url) VALUES (?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS
                )
                stmt.setInt(1, userId)
                stmt.setString(2, title)
                stmt.setString(3, content)

                val firstMediaUri = selectedMediaUris.firstOrNull()
                val imageUrlForDb = if (firstMediaUri != null) {
                    firstMediaUri.toString()
                } else {
                    imageUrl
                }

                stmt.setString(4, imageUrlForDb)
                stmt.executeUpdate()

                val rs = stmt.generatedKeys
                var newsId = -1
                if (rs.next()) {
                    newsId = rs.getInt(1)
                }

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