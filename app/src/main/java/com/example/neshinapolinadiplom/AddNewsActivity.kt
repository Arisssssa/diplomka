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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterInside
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.databinding.ActivityAddNewsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class AddNewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddNewsBinding
    private var imageUrl: String? = null
    private var currentPhotoUri: Uri? = null
    private var isVideo = false

    // Храним локальный путь к файлу
    private var localMediaPath: String? = null
    private var mediaType: String = "image"

    private val selectedMediaUris = mutableListOf<Uri>()
    private val mediaTypes = mutableMapOf<Uri, String>()

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val photoUri = currentPhotoUri
        if (success && photoUri != null) {
            selectedMediaUris.clear()
            mediaTypes.clear()
            selectedMediaUris.add(photoUri)
            mediaTypes[photoUri] = "image"

            // Для фото с камеры сохраняем локальный путь
            localMediaPath = photoUri.path
            mediaType = "image"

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
            selectedMediaUris.clear()
            mediaTypes.clear()
            selectedMediaUris.add(videoUri)
            mediaTypes[videoUri] = "video"

            // Для видео с камеры сохраняем локальный путь
            localMediaPath = videoUri.path
            mediaType = "video"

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
            // КОПИРУЕМ ФАЙЛ ИЗ ГАЛЕРЕИ В ЛОКАЛЬНОЕ ХРАНИЛИЩЕ
            copyMediaToLocalStorage(it) { localPath, type ->
                if (localPath != null) {
                    selectedMediaUris.clear()
                    mediaTypes.clear()

                    localMediaPath = localPath
                    mediaType = type

                    // Создаем URI из локального файла
                    val localUri = Uri.fromFile(File(localPath))
                    selectedMediaUris.add(localUri)
                    mediaTypes[localUri] = type

                    showMediaPreview(localUri, type)
                    Toast.makeText(this,
                        if (type == "video") "Видео добавлено" else "Изображение добавлено",
                        Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Ошибка копирования файла", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val multipleGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            // Берем только первый файл (для простоты)
            val uri = uris.first()
            copyMediaToLocalStorage(uri) { localPath, type ->
                if (localPath != null) {
                    selectedMediaUris.clear()
                    mediaTypes.clear()

                    localMediaPath = localPath
                    mediaType = type

                    val localUri = Uri.fromFile(File(localPath))
                    selectedMediaUris.add(localUri)
                    mediaTypes[localUri] = type

                    showMediaPreview(localUri, type)
                    Toast.makeText(this, "Добавлено ${uris.size} файлов", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Функция для копирования медиа в локальное хранилище
    private fun copyMediaToLocalStorage(uri: Uri, callback: (String?, String) -> Unit) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val inputStream: InputStream? = contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    withContext(Dispatchers.Main) {
                        callback(null, "unknown")
                    }
                    return@launch
                }

                // Определяем тип файла
                val mimeType = contentResolver.getType(uri) ?: "image/*"
                val isVideo = mimeType.startsWith("video/")
                val fileType = if (isVideo) "video" else "image"
                val extension = if (isVideo) ".mp4" else ".jpg"

                // Создаем уникальное имя файла
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val random = (1000..9999).random()
                val fileName = if (isVideo) "VID_${timeStamp}_$random" else "IMG_${timeStamp}_$random"

                // Создаем директорию если не существует
                val storageDir = if (isVideo) {
                    getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
                        ?: getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
                        ?: filesDir
                } else {
                    getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
                        ?: filesDir
                }

                // Создаем файл в локальном хранилище приложения
                val outputFile = File(storageDir, "$fileName$extension")

                // Копируем файл
                FileOutputStream(outputFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                inputStream.close()

                println("DEBUG: Файл скопирован в: ${outputFile.absolutePath}")

                withContext(Dispatchers.Main) {
                    callback(outputFile.absolutePath, fileType)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    callback(null, "unknown")
                }
            }
        }
    }

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }

        if (allGranted) {
            Toast.makeText(this, "Разрешения предоставлены!", Toast.LENGTH_SHORT).show()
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
            localMediaPath = null
            binding.cardImagePreview.isVisible = false
            binding.btnRemovePhoto.isVisible = false
            binding.videoPreview.isVisible = false
            binding.imagePreview.isVisible = true
            binding.btnPlayVideo.isVisible = false
        }

        binding.btnSetupAccess.setOnClickListener {
            checkAndRequestPermissions()
        }

        binding.btnPlayVideo.setOnClickListener {
            val currentUri = selectedMediaUris.firstOrNull()
            if (currentUri != null && mediaTypes[currentUri] == "video") {
                playVideo(currentUri)
            } else {
                Toast.makeText(this, "Видео не выбрано", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showMediaSelectionDialog() {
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
                    0 -> handleCameraAction { openCamera() }
                    1 -> handleVideoCameraAction()
                    2 -> handleGalleryAction { openGalleryForImages() }
                    3 -> handleGalleryAction { openGalleryForMultiple() }
                    4 -> showUrlInputDialog()
                    // 5 - Отмена
                }
            }
            .show()
    }

    private fun handleCameraAction(action: () -> Unit) {
        showCameraPermissionDialog(
            "Для съемки фото нужно разрешение на использование камеры",
            action
        )
    }

    private fun handleVideoCameraAction() {
        showVideoCameraPermissionDialog()
    }

    private fun handleGalleryAction(action: () -> Unit) {
        if (hasStoragePermission()) {
            action()
        } else {
            showStoragePermissionDialog(
                "Для выбора файлов из галереи нужно разрешение на доступ к файлам",
                action
            )
        }
    }

    private fun showCameraPermissionDialog(message: String, action: () -> Unit) {
        if (hasPermission(Manifest.permission.CAMERA)) {
            action()
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle("Разрешение на камеру")
                .setMessage(message)
                .setPositiveButton("Предоставить") { _, _ ->
                    requestPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                    Toast.makeText(this, "После предоставления разрешения нажмите кнопку снова", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun showVideoCameraPermissionDialog() {
        val neededPermissions = mutableListOf<String>()

        if (!hasPermission(Manifest.permission.CAMERA)) {
            neededPermissions.add(Manifest.permission.CAMERA)
        }
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            neededPermissions.add(Manifest.permission.RECORD_AUDIO)
        }

        if (neededPermissions.isEmpty()) {
            openVideoCamera()
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle("Разрешения для видео")
                .setMessage("Для записи видео нужно разрешение на использование камеры и микрофона")
                .setPositiveButton("Предоставить") { _, _ ->
                    requestPermissionsLauncher.launch(neededPermissions.toTypedArray())
                    Toast.makeText(this, "После предоставления разрешений нажмите кнопку снова", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun showStoragePermissionDialog(message: String, action: () -> Unit) {
        val storagePermissions = getStoragePermissionArray()
        if (storagePermissions.isEmpty() || hasStoragePermission()) {
            action()
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle("Доступ к файлам")
                .setMessage(message)
                .setPositiveButton("Предоставить") { _, _ ->
                    requestPermissionsLauncher.launch(storagePermissions)
                    Toast.makeText(this, "После предоставления разрешения нажмите кнопку снова", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    // ✅ ИСПРАВЛЕНО: изменен authority с .provider на .fileprovider
    private fun openCamera() {
        if (!hasPermission(Manifest.permission.CAMERA)) {
            Toast.makeText(this, "Разрешение на камеру не предоставлено", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val photoFile = createImageFile()
            val photoUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",  // ✅ ИСПРАВЛЕНО!
                photoFile
            )
            currentPhotoUri = photoUri
            cameraLauncher.launch(photoUri)
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка при создании файла: ${e.message}", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }

    // ✅ ИСПРАВЛЕНО: изменен authority с .provider на .fileprovider
    private fun openVideoCamera() {
        if (!hasPermission(Manifest.permission.CAMERA)) {
            Toast.makeText(this, "Разрешение на камеру не предоставлено", Toast.LENGTH_SHORT).show()
            return
        }
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            Toast.makeText(this, "Разрешение на микрофон не предоставлено", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val videoFile = createVideoFile()
            val videoUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",  // ✅ ИСПРАВЛЕНО!
                videoFile
            )
            currentPhotoUri = videoUri
            videoCameraLauncher.launch(videoUri)
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка при создании файла: ${e.message}", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }

    private fun openGalleryForImages() {
        galleryLauncher.launch("image/*")
    }

    private fun openGalleryForMultiple() {
        multipleGalleryLauncher.launch("image/*")
    }

    private fun getMimeType(uri: Uri): String {
        return if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            contentResolver.getType(uri) ?: "unknown"
        } else {
            val path = uri.toString()
            when {
                path.contains(".mp4") || path.contains(".avi") ||
                        path.contains(".mov") || path.contains(".mkv") ||
                        path.contains(".3gp") || path.contains(".webm") ||
                        path.contains(".flv") || path.contains(".wmv") -> "video"
                path.contains(".jpg") || path.contains(".jpeg") ||
                        path.contains(".png") || path.contains(".gif") ||
                        path.contains(".bmp") || path.contains(".webp") ||
                        path.contains(".heic") || path.contains(".heif") -> "image"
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
                binding.videoPreview.isVisible = false
                binding.imagePreview.isVisible = true
                binding.btnPlayVideo.isVisible = true

                createVideoThumbnail(uri)
                Toast.makeText(this, "Видео загружено, нажмите кнопку для воспроизведения", Toast.LENGTH_SHORT).show()
            }
            else -> {
                isVideo = false
                binding.videoPreview.isVisible = false
                binding.imagePreview.isVisible = true
                binding.btnPlayVideo.isVisible = false

                Glide.with(this)
                    .load(uri)
                    .apply(RequestOptions()
                        .transform(CenterInside())
                        .override(binding.imagePreview.width, binding.imagePreview.height)
                    )
                    .placeholder(R.drawable.placeholder_image)
                    .error(R.drawable.placeholder_image)
                    .into(binding.imagePreview)
            }
        }
    }

    private fun createVideoThumbnail(uri: Uri) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()

                if (uri.scheme == "content" || uri.scheme == "file") {
                    retriever.setDataSource(this@AddNewsActivity, uri)
                } else {
                    retriever.setDataSource(uri.path)
                }

                val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                retriever.release()

                GlobalScope.launch(Dispatchers.Main) {
                    bitmap?.let {
                        Glide.with(this@AddNewsActivity)
                            .load(it)
                            .apply(RequestOptions()
                                .transform(CenterInside())
                                .override(binding.imagePreview.width, binding.imagePreview.height)
                            )
                            .into(binding.imagePreview)
                    } ?: run {
                        binding.imagePreview.setImageResource(R.drawable.placeholder_image)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                GlobalScope.launch(Dispatchers.Main) {
                    binding.imagePreview.setImageResource(R.drawable.placeholder_image)
                }
            }
        }
    }

    private fun playVideo(videoUri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(videoUri, "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                try {
                    val playerIntent = Intent(this, VideoPlayerActivity::class.java).apply {
                        putExtra("video_path", videoUri.toString())
                        putExtra("VIDEO_URI", videoUri.toString())
                    }
                    startActivity(playerIntent)
                } catch (e: Exception) {
                    Toast.makeText(this, "Нет приложения для воспроизведения видео", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Ошибка воспроизведения видео: ${e.message}", Toast.LENGTH_SHORT).show()
        }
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
                    selectedMediaUris.clear()
                    mediaTypes.clear()
                    localMediaPath = null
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
        val storageDir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
            ?: filesDir
        return File.createTempFile(
            "IMG_${timeStamp}_",
            ".jpg",
            storageDir
        )
    }

    private fun createVideoFile(): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
            ?: getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
            ?: filesDir
        return File.createTempFile(
            "VID_${timeStamp}_",
            ".mp4",
            storageDir
        )
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!hasPermission(Manifest.permission.READ_MEDIA_IMAGES)) {
                permissionsToRequest.add(Manifest.permission.READ_MEDIA_IMAGES)
            }
            if (!hasPermission(Manifest.permission.READ_MEDIA_VIDEO)) {
                permissionsToRequest.add(Manifest.permission.READ_MEDIA_VIDEO)
            }
        } else {
            if (!hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)) {
                permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        if (!hasPermission(Manifest.permission.CAMERA)) {
            permissionsToRequest.add(Manifest.permission.CAMERA)
        }

        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            Toast.makeText(this, "Все разрешения уже получены", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getStoragePermissionArray(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.READ_MEDIA_IMAGES) &&
                    hasPermission(Manifest.permission.READ_MEDIA_VIDEO)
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

        if (userId == -1) {
            Toast.makeText(this, "Ошибка: пользователь не авторизован", Toast.LENGTH_SHORT).show()
            binding.btnPublish.isEnabled = true
            binding.progressBar.isVisible = false
            return
        }

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // ВАЖНО: Правильное определение пути для сохранения
                var mediaUrlToSave = ""
                var mediaTypeToSave = mediaType

                // ПРИОРИТЕТ 1: Если есть URI от камеры (content://...)
                val cameraUri = selectedMediaUris.firstOrNull()
                if (cameraUri != null && cameraUri.toString().startsWith("content://")) {
                    mediaUrlToSave = cameraUri.toString()
                    mediaTypeToSave = if (mediaTypes[cameraUri] == "video") "video" else "image"
                    println("DEBUG: Используем camera content URI: $mediaUrlToSave")
                }
                // ПРИОРИТЕТ 2: Локальный файл (скопированный из галереи)
                else if (!localMediaPath.isNullOrEmpty()) {
                    mediaUrlToSave = localMediaPath!!
                    println("DEBUG: Используем локальный файл: $mediaUrlToSave")
                }
                // ПРИОРИТЕТ 3: Внешний URL
                else if (!imageUrl.isNullOrEmpty()) {
                    mediaUrlToSave = imageUrl!!
                    mediaTypeToSave = "image"
                    println("DEBUG: Используем внешний URL: $mediaUrlToSave")
                }

                println("DEBUG: Финальные данные для БД - URL: $mediaUrlToSave, Type: $mediaTypeToSave")

                val stmt = conn.prepareStatement(
                    "INSERT INTO news (user_id, title, content, image_url, media_type) VALUES (?, ?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS
                )
                stmt.setInt(1, userId)
                stmt.setString(2, title)
                stmt.setString(3, content)
                stmt.setString(4, mediaUrlToSave)
                stmt.setString(5, mediaTypeToSave)
                stmt.executeUpdate()

                val rs = stmt.generatedKeys
                if (rs.next()) {
                    val newsId = rs.getInt(1)
                    println("DEBUG: Новость опубликована с ID: $newsId")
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
                    Toast.makeText(this@AddNewsActivity, "Ошибка публикации: ${e.message}", Toast.LENGTH_SHORT).show()
                    binding.btnPublish.isEnabled = true
                    binding.progressBar.isVisible = false
                }
            }
        }
    }
}