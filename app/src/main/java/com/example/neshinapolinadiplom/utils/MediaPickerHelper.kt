package com.example.neshinapolinadiplom.utils

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MediaPickerHelper(
    private val activity: AppCompatActivity,
    private val onMediaSelected: (List<Uri>, List<String>) -> Unit,
    private val onError: (String) -> Unit
) {

    private lateinit var cameraLauncher: ActivityResultLauncher<Uri>
    private lateinit var galleryLauncher: ActivityResultLauncher<Intent>
    private lateinit var multipleGalleryLauncher: ActivityResultLauncher<Intent>

    private var currentPhotoUri: Uri? = null

    init {
        registerLaunchers()
    }

    private fun registerLaunchers() {
        // Для камеры
        cameraLauncher = activity.registerForActivityResult(
            ActivityResultContracts.TakePicture()
        ) { success ->
            if (success) {
                currentPhotoUri?.let {
                    onMediaSelected(listOf(it), listOf("photo"))
                }
            } else {
                onError("Не удалось сделать фото")
            }
        }

        // Для выбора одного файла из галереи
        galleryLauncher = activity.registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri ->
                    val type = getMediaType(uri)
                    onMediaSelected(listOf(uri), listOf(type))
                }
            }
        }

        // Для выбора нескольких файлов из галереи
        multipleGalleryLauncher = activity.registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.let { data ->
                    val uris = mutableListOf<Uri>()
                    if (data.clipData != null) {
                        val clipData = data.clipData!!
                        for (i in 0 until clipData.itemCount) {
                            uris.add(clipData.getItemAt(i).uri)
                        }
                    } else {
                        data.data?.let { uri -> uris.add(uri) }
                    }

                    if (uris.isNotEmpty()) {
                        val types = uris.map { getMediaType(it) }
                        onMediaSelected(uris, types)
                    }
                }
            }
        }
    }

    fun openCamera() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.CAMERA)
        } else {
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }

        if (hasPermissions(*permissions)) {
            val photoFile = createImageFile()
            currentPhotoUri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.provider",
                photoFile
            )
          //  cameraLauncher.launch(currentPhotoUri)
        } else {
            onError("Необходимы разрешения для использования камеры")
        }
    }

    fun openGalleryForSingle() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            emptyArray<String>()
        } else {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }

        if (permissions.isEmpty() || hasPermissions(*permissions)) {
            val intent = Intent(Intent.ACTION_PICK)
            intent.type = "*/*"
            intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            galleryLauncher.launch(intent)
        } else {
            onError("Необходимы разрешения для доступа к галерее")
        }
    }

    fun openGalleryForMultiple() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            emptyArray<String>()
        } else {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }

        if (permissions.isEmpty() || hasPermissions(*permissions)) {
            val intent = Intent(Intent.ACTION_GET_CONTENT)
            intent.type = "*/*"
            intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            multipleGalleryLauncher.launch(intent)
        } else {
            onError("Необходимы разрешения для доступа к галерее")
        }
    }

    private fun hasPermissions(vararg permissions: String): Boolean {
        return permissions.all { permission ->
            ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun createImageFile(): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = activity.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
        return File.createTempFile(
            "JPEG_${timeStamp}_",
            ".jpg",
            storageDir
        ).apply {
            createNewFile()
        }
    }

    private fun getMediaType(uri: Uri): String {
        val contentResolver = activity.contentResolver
        val mimeType = contentResolver.getType(uri)

        return when {
            mimeType?.startsWith("image/") == true -> "photo"
            mimeType?.startsWith("video/") == true -> "video"
            else -> {
                // Определяем по расширению файла
                val path = uri.toString().lowercase(Locale.getDefault())
                when {
                    path.contains(".jpg") || path.contains(".jpeg") ||
                            path.contains(".png") || path.contains(".gif") -> "photo"
                    path.contains(".mp4") || path.contains(".avi") ||
                            path.contains(".mov") || path.contains(".mkv") -> "video"
                    else -> "unknown"
                }
            }
        }
    }
}

// Extension для Fragment
fun androidx.fragment.app.Fragment.createMediaPickerHelper(
    onMediaSelected: (List<Uri>, List<String>) -> Unit,
    onError: (String) -> Unit
): MediaPickerHelper {
    return MediaPickerHelper(requireActivity() as AppCompatActivity, onMediaSelected, onError)
}