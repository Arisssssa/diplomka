package com.example.neshinapolinadiplom.MenuList

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.AddNewsActivity
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentHomeBinding
import com.example.neshinapolinadiplom.databinding.ItemNewsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: SharedPreferences
    private lateinit var newsAdapter: NewsAdapter
    private var isRefreshing = false
    private val newsList = mutableListOf<NewsItem>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        prefs = requireActivity().getSharedPreferences("user_session", Context.MODE_PRIVATE)
        setupRecyclerView()
        setupAddNewsButton()
        loadNews()

        binding.swipeRefreshLayout.setOnRefreshListener {
            loadNews()
        }
    }

    private fun setupRecyclerView() {
        newsAdapter = NewsAdapter(newsList,
            onLikeClick = { newsId, liked ->
                toggleLike(newsId, liked)
            },
            onCommentClick = { newsId ->
                // ВАЖНО: Открываем существующий CommentFragment
                openCommentFragment(newsId)
            },
            onVideoClick = { videoUrl, title ->
                showVideoPlayerDialog(videoUrl, title)
            },
            onImageClick = { imageUrl ->
                showFullScreenImageDialog(imageUrl)
            }
        )

        binding.recyclerViewNews.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = newsAdapter
        }
    }

    // Функция для открытия CommentFragment
    private fun openCommentFragment(newsId: Int) {
        val commentFragment = CommentFragment.newInstance(newsId)

        // Добавляем фрагмент в стек навигации
        requireActivity().supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, commentFragment) // Используйте ваш контейнер
            .addToBackStack("comments") // Добавляем в стек, чтобы можно было вернуться
            .commit()
    }

    // Остальной код БЕЗ ИЗМЕНЕНИЙ (кроме убранных функций для комментариев)
    private fun showVideoPlayerDialog(videoUrl: String, title: String) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_video_player, null)
        val videoView = dialogView.findViewById<android.widget.VideoView>(R.id.videoViewDialog)
        val mediaController = android.widget.MediaController(requireContext())
        mediaController.setAnchorView(videoView)

        val videoUri = if (videoUrl.startsWith("/")) {
            Uri.fromFile(File(videoUrl))
        } else if (videoUrl.startsWith("content://")) {
            Uri.parse(videoUrl)
        } else {
            Uri.parse(videoUrl)
        }

        videoView.setMediaController(mediaController)
        videoView.setVideoURI(videoUri)
        videoView.requestFocus()
        videoView.start()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(dialogView)
            .setPositiveButton("Закрыть") { dialog, _ ->
                videoView.stopPlayback()
                dialog.dismiss()
            }
            .show()
    }

    private fun showFullScreenImageDialog(imageUrl: String) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_fullscreen_image, null)
        val imageView = dialogView.findViewById<android.widget.ImageView>(R.id.fullscreenImageView)

        val uri = if (imageUrl.startsWith("/")) {
            Uri.fromFile(File(imageUrl))
        } else if (imageUrl.startsWith("content://")) {
            Uri.parse(imageUrl)
        } else {
            Uri.parse(imageUrl)
        }

        Glide.with(requireContext())
            .load(uri)
            .placeholder(R.drawable.placeholder_image)
            .error(R.drawable.placeholder_image)
            .into(imageView)

        MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .setPositiveButton("Закрыть") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun setupAddNewsButton() {
        val userId = prefs.getInt("user_id", -1)
        val isLoggedIn = prefs.getBoolean("is_logged_in", false)

        if (isLoggedIn && userId != -1) {
            binding.fabAddNews.visibility = View.VISIBLE
            binding.fabAddNews.setOnClickListener {
                val intent = Intent(requireContext(), AddNewsActivity::class.java)
                startActivityForResult(intent, REQUEST_ADD_NEWS)
            }
        } else {
            binding.fabAddNews.visibility = View.GONE
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_ADD_NEWS && resultCode == android.app.Activity.RESULT_OK) {
            loadNews()
        }
    }

    companion object {
        private const val REQUEST_ADD_NEWS = 100
    }

    private fun loadNews() {
        if (isRefreshing) return

        isRefreshing = true
        binding.swipeRefreshLayout.isRefreshing = true
        binding.progressBar.visibility = View.VISIBLE

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement("""
                SELECT 
                    n.*, 
                    u.login as author_name,
                    u.email as author_email,
                    COALESCE((SELECT COUNT(*) FROM news_likes nl WHERE nl.news_id = n.id), 0) as likes_count,
                    COALESCE(n.comments_count, 0) as comments_count,
                    CASE 
                        WHEN ? > 0 THEN EXISTS(SELECT 1 FROM news_likes nl WHERE nl.news_id = n.id AND nl.user_id = ?)
                        ELSE FALSE 
                    END as is_liked
                FROM news n
                JOIN users u ON n.user_id = u.id
                ORDER BY n.created_at DESC
                LIMIT 50
            """)

                val currentUserId = prefs.getInt("user_id", -1)
                stmt.setInt(1, currentUserId)
                stmt.setInt(2, currentUserId)

                val rs = stmt.executeQuery()
                val loadedNewsList = mutableListOf<NewsItem>()

                while (rs.next()) {
                    val mediaUrl = rs.getString("image_url")
                    val mediaType = try {
                        rs.getString("media_type") ?: "image"
                    } catch (e: Exception) {
                        "image"
                    }

                    println("DEBUG: Загружаем новость ID: ${rs.getInt("id")}")
                    println("DEBUG: Media URL из БД: $mediaUrl")
                    println("DEBUG: Media Type из БД: $mediaType")

                    val validMediaUrl = if (!mediaUrl.isNullOrEmpty()) {
                        when {
                            mediaUrl.startsWith("content://") -> {
                                println("DEBUG: Content URI обнаружен: $mediaUrl")
                                try {
                                    val uri = Uri.parse(mediaUrl)
                                    requireContext().contentResolver.openInputStream(uri)?.close()
                                    mediaUrl
                                } catch (e: Exception) {
                                    println("DEBUG: Content URI недоступен: ${e.message}")
                                    findAlternativePathForContentUri(mediaUrl) ?: mediaUrl
                                }
                            }
                            mediaUrl.startsWith("/") -> {
                                val file = File(mediaUrl)
                                if (file.exists()) {
                                    println("DEBUG: Локальный файл существует: ${file.absolutePath}")
                                    mediaUrl
                                } else {
                                    println("DEBUG: Локальный файл НЕ найден: $mediaUrl")
                                    findMediaFile(mediaUrl) ?: mediaUrl
                                }
                            }
                            else -> {
                                println("DEBUG: Сетевой URL: $mediaUrl")
                                mediaUrl
                            }
                        }
                    } else {
                        ""
                    }

                    val news = NewsItem(
                        id = rs.getInt("id"),
                        userId = rs.getInt("user_id"),
                        authorName = rs.getString("author_name") ?: "Аноним",
                        authorEmail = rs.getString("author_email") ?: "",
                        title = rs.getString("title") ?: "",
                        content = rs.getString("content") ?: "",
                        mediaUrl = validMediaUrl,
                        mediaType = mediaType,
                        createdAt = rs.getTimestamp("created_at") ?: java.sql.Timestamp(System.currentTimeMillis()),
                        likesCount = rs.getInt("likes_count"),
                        commentsCount = rs.getInt("comments_count"),
                        isLiked = rs.getBoolean("is_liked")
                    )
                    loadedNewsList.add(news)
                }

                conn.close()

                withContext(Dispatchers.Main) {
                    newsList.clear()
                    newsList.addAll(loadedNewsList)
                    newsAdapter.updateList(newsList)
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefreshLayout.isRefreshing = false
                    isRefreshing = false

                    if (newsList.isEmpty()) {
                        binding.textEmpty.visibility = View.VISIBLE
                        binding.textEmpty.text = "Нет новостей\nДобавьте первую новость!"
                    } else {
                        binding.textEmpty.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefreshLayout.isRefreshing = false
                    isRefreshing = false
                    Toast.makeText(requireContext(), "Ошибка загрузки: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun findAlternativePathForContentUri(contentUri: String): String? {
        try {
            val uri = Uri.parse(contentUri)
            val projection = arrayOf(android.provider.MediaStore.MediaColumns.DATA)
            val cursor = requireContext().contentResolver.query(
                uri, projection, null, null, null
            )

            cursor?.use {
                if (it.moveToFirst()) {
                    val columnIndex = it.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DATA)
                    val filePath = it.getString(columnIndex)
                    if (!filePath.isNullOrEmpty() && File(filePath).exists()) {
                        println("DEBUG: Найден альтернативный путь для content URI: $filePath")
                        return filePath
                    }
                }
            }
        } catch (e: Exception) {
            println("DEBUG: Ошибка при поиске альтернативного пути: ${e.message}")
        }
        return null
    }

    private fun findMediaFile(filePath: String): String? {
        if (filePath.startsWith("content://")) {
            return filePath
        }

        val fileName = File(filePath).name
        val possiblePaths = listOf(
            filePath,
            "/storage/emulated/0/DCIM/Camera/$fileName",
            "/storage/emulated/0/Pictures/$fileName",
            "/storage/emulated/0/Download/$fileName",
            "/storage/emulated/0/Movies/$fileName",
            requireContext().getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)?.path + "/" + fileName,
            requireContext().getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)?.path + "/" + fileName,
            requireContext().filesDir.path + "/" + fileName
        )

        for (path in possiblePaths) {
            val file = File(path)
            if (file.exists()) {
                println("DEBUG: Найден файл по пути: $path")
                return path
            }
        }

        return null
    }

    private fun toggleLike(newsId: Int, liked: Boolean) {
        val userId = prefs.getInt("user_id", -1)
        if (userId == -1) {
            Toast.makeText(requireContext(), "Войдите, чтобы ставить лайки", Toast.LENGTH_SHORT).show()
            return
        }

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                if (liked) {
                    val deleteStmt = conn.prepareStatement(
                        "DELETE FROM news_likes WHERE news_id = ? AND user_id = ?"
                    )
                    deleteStmt.setInt(1, newsId)
                    deleteStmt.setInt(2, userId)
                    deleteStmt.executeUpdate()

                    val updateStmt = conn.prepareStatement(
                        "UPDATE news SET likes_count = likes_count - 1 WHERE id = ? AND likes_count > 0"
                    )
                    updateStmt.setInt(1, newsId)
                    updateStmt.executeUpdate()
                } else {
                    val insertStmt = conn.prepareStatement(
                        "INSERT IGNORE INTO news_likes (news_id, user_id) VALUES (?, ?)"
                    )
                    insertStmt.setInt(1, newsId)
                    insertStmt.setInt(2, userId)
                    insertStmt.executeUpdate()

                    if (insertStmt.updateCount > 0) {
                        val updateStmt = conn.prepareStatement(
                            "UPDATE news SET likes_count = likes_count + 1 WHERE id = ?"
                        )
                        updateStmt.setInt(1, newsId)
                        updateStmt.executeUpdate()
                    }
                }

                conn.close()

                withContext(Dispatchers.Main) {
                    updateNewsItem(newsId, !liked)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun updateNewsItem(newsId: Int, isLikedNow: Boolean) {
        val index = newsList.indexOfFirst { it.id == newsId }

        if (index != -1) {
            val news = newsList[index]
            val updatedNews = news.copy(
                likesCount = if (isLikedNow) news.likesCount + 1 else news.likesCount - 1,
                isLiked = isLikedNow
            )
            newsList[index] = updatedNews
            newsAdapter.updateNewsItem(index, updatedNews)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

data class NewsItem(
    val id: Int,
    val userId: Int,
    val authorName: String,
    val authorEmail: String,
    val title: String,
    val content: String,
    val mediaUrl: String?,
    val mediaType: String,
    val createdAt: java.sql.Timestamp,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean
)

class NewsAdapter(
    private var newsList: List<NewsItem>,
    private val onLikeClick: (Int, Boolean) -> Unit,
    private val onCommentClick: (Int) -> Unit,
    private val onVideoClick: (String, String) -> Unit,
    private val onImageClick: (String) -> Unit
) : RecyclerView.Adapter<NewsAdapter.NewsViewHolder>() {

    fun updateList(list: List<NewsItem>) {
        this.newsList = list
        notifyDataSetChanged()
    }

    fun updateNewsItem(position: Int, newsItem: NewsItem) {
        notifyItemChanged(position)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NewsViewHolder {
        val binding = ItemNewsBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return NewsViewHolder(binding, onLikeClick, onCommentClick, onVideoClick, onImageClick)
    }

    override fun onBindViewHolder(holder: NewsViewHolder, position: Int) {
        holder.bind(newsList[position])
    }

    override fun getItemCount(): Int = newsList.size

    class NewsViewHolder(
        private val binding: ItemNewsBinding,
        private val onLikeClick: (Int, Boolean) -> Unit,
        private val onCommentClick: (Int) -> Unit,
        private val onVideoClick: (String, String) -> Unit,
        private val onImageClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(news: NewsItem) {
            binding.textAuthor.text = news.authorName
            binding.textTime.text = formatDateTime(news.createdAt)
            binding.textTitle.text = news.title
            binding.textContent.text = news.content

            // Лайки и комментарии
            binding.textLikesCount.text = news.likesCount.toString()
            binding.textCommentsCount.text = "${news.commentsCount}"

            if (news.isLiked) {
                binding.buttonLike.setIconResource(R.drawable.ic_like_filled)
                binding.buttonLike.iconTint = ContextCompat.getColorStateList(binding.root.context, R.color.red)
            } else {
                binding.buttonLike.setIconResource(R.drawable.ic_like_outline)
                binding.buttonLike.iconTint = ContextCompat.getColorStateList(binding.root.context, R.color.gray)
            }

            binding.buttonLike.setOnClickListener {
                onLikeClick(news.id, news.isLiked)
            }

            // ВАЖНО: Кнопка комментариев теперь открывает CommentFragment
            binding.buttonComment.setOnClickListener {
                onCommentClick(news.id)
            }

            // ОТОБРАЖЕНИЕ МЕДИА
            if (!news.mediaUrl.isNullOrEmpty()) {
                binding.cardMedia.visibility = View.VISIBLE

                val isVideo = news.mediaType == "video" ||
                        news.mediaUrl.contains(".mp4") ||
                        news.mediaUrl.contains(".avi") ||
                        news.mediaUrl.contains(".mov")

                if (isVideo) {
                    // Видео
                    binding.imagePlayIcon.visibility = View.VISIBLE
                    binding.btnPlayVideo.visibility = View.VISIBLE

                    // Создаем превью
                    createVideoThumbnail(news.mediaUrl)

                    binding.cardMedia.setOnClickListener {
                        onVideoClick(news.mediaUrl, news.title)
                    }
                    binding.btnPlayVideo.setOnClickListener {
                        onVideoClick(news.mediaUrl, news.title)
                    }
                } else {
                    // Изображение
                    binding.imagePlayIcon.visibility = View.GONE
                    binding.btnPlayVideo.visibility = View.GONE

                    // Создаем URI для изображения
                    val imageUri = if (news.mediaUrl.startsWith("/")) {
                        // Локальный файл
                        Uri.fromFile(File(news.mediaUrl))
                    } else if (news.mediaUrl.startsWith("content://")) {
                        // Content URI
                        Uri.parse(news.mediaUrl)
                    } else {
                        // URL
                        Uri.parse(news.mediaUrl)
                    }

                    // Загружаем изображение с автоматической высотой
                    Glide.with(binding.root.context)
                        .load(imageUri)
                        .placeholder(R.drawable.placeholder_image)
                        .error(R.drawable.placeholder_image)
                        .into(binding.imageNews)

                    binding.cardMedia.setOnClickListener {
                        onImageClick(news.mediaUrl)
                    }
                }
            } else {
                binding.cardMedia.visibility = View.GONE
            }

            binding.buttonShare.setOnClickListener {
                val shareIntent = Intent(Intent.ACTION_SEND)
                shareIntent.type = "text/plain"
                shareIntent.putExtra(Intent.EXTRA_TEXT, "${news.title}\n\n${news.content}")
                binding.root.context.startActivity(
                    Intent.createChooser(shareIntent, "Поделиться новостью")
                )
            }
        }

        private fun createVideoThumbnail(videoUrl: String) {
            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val retriever = MediaMetadataRetriever()

                    if (videoUrl.startsWith("/")) {
                        retriever.setDataSource(videoUrl)
                    } else {
                        retriever.setDataSource(binding.root.context, Uri.parse(videoUrl))
                    }

                    val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    retriever.release()

                    GlobalScope.launch(Dispatchers.Main) {
                        if (bitmap != null) {
                            Glide.with(binding.root.context)
                                .load(bitmap)
                                .placeholder(R.drawable.placeholder_image)
                                .centerCrop()
                                .into(binding.imageNews)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }

        private fun formatDateTime(timestamp: java.sql.Timestamp): String {
            val date = Date(timestamp.time)
            val now = Date()
            val diff = now.time - date.time

            return when {
                diff < 60000 -> "только что"
                diff < 3600000 -> "${(diff / 60000).toInt()} мин назад"
                diff < 86400000 -> "${(diff / 3600000).toInt()} ч назад"
                else -> {
                    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(date)
                }
            }
        }
    }
}