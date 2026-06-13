package com.example.neshinapolinadiplom.MenuList

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentAddNewsBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class AddNewsFragment : Fragment() {

    private var _binding: FragmentAddNewsBinding? = null
    private val binding get() = _binding!!

    // Для хранения выбранных медиафайлов
    private val selectedMediaUris = mutableListOf<Uri>()

    // Launcher для камеры
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && currentPhotoUri != null) {
            selectedMediaUris.add(currentPhotoUri!!)
            Toast.makeText(requireContext(), "Фото добавлено", Toast.LENGTH_SHORT).show()
            // TODO: Добавить превью фото в UI
        } else {
            Toast.makeText(requireContext(), "Не удалось сделать фото", Toast.LENGTH_SHORT).show()
        }
    }

    // Launcher для галереи (поддержка фото и видео)
    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data = result.data
            if (data?.clipData != null) {
                val count = data.clipData?.itemCount ?: 0
                for (i in 0 until count) {
                    data.clipData?.getItemAt(i)?.uri?.let { uri ->
                        selectedMediaUris.add(uri)
                    }
                }
                Toast.makeText(requireContext(), "Добавлено $count файлов", Toast.LENGTH_SHORT).show()
            } else if (data?.data != null) {
                selectedMediaUris.add(data.data!!)
                Toast.makeText(requireContext(), "Добавлен 1 файл", Toast.LENGTH_SHORT).show()
            }
            // TODO: Добавить превью в UI
        }
    }

    private var currentPhotoUri: Uri? = null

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

        binding.btnAddMedia.setOnClickListener {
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
        val options = arrayOf("📷 Сделать фото", "🖼️ Выбрать из галереи", "❌ Отмена")

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Добавить медиа")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openCamera()
                    1 -> openGallery()
                }
            }
            .show()
    }

    private fun openCamera() {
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
                requireContext(),
                "${requireContext().packageName}.fileprovider", // ✅ исправлено!
                photoFile
            )
            cameraLauncher.launch(currentPhotoUri)
        } else {
            requestCameraPermission.launch(permissions)
        }
    }

    private fun openGallery() {
        val permission = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                Manifest.permission.READ_MEDIA_IMAGES
            }
            else -> Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (hasPermissions(permission)) {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            galleryLauncher.launch(intent)
        } else {
            requestGalleryPermission.launch(permission)
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            openCamera()
        } else {
            Toast.makeText(requireContext(), "Нужны разрешения для камеры", Toast.LENGTH_SHORT).show()
        }
    }

    private val requestGalleryPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openGallery()
        } else {
            Toast.makeText(requireContext(), "Нужно разрешение для доступа к галерее", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hasPermissions(vararg permissions: String): Boolean {
        return permissions.all { permission ->
            ContextCompat.checkSelfPermission(requireContext(), permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun createImageFile(): File {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = requireContext().getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
        return File.createTempFile(
            "JPEG_${timeStamp}_",
            ".jpg",
            storageDir
        ).apply {
            createNewFile()
        }
    }

    private fun publishNews() {
        val title = binding.etTitle.text.toString().trim()
        val content = binding.etContent.text.toString().trim()

        if (title.isEmpty() || content.isEmpty()) {
            Toast.makeText(requireContext(), "Заполните заголовок и текст", Toast.LENGTH_SHORT).show()
            return
        }

        // TODO: Сохранить новость с медиафайлами
        Toast.makeText(requireContext(), "Новость опубликована! Файлов: ${selectedMediaUris.size}", Toast.LENGTH_SHORT).show()

        binding.etTitle.text?.clear()
        binding.etContent.text?.clear()
        selectedMediaUris.clear()

        requireActivity().supportFragmentManager.popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}