package com.example.neshinapolinadiplom.MenuList

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.AddNewsActivity
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentHomeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: SharedPreferences
    private lateinit var newsAdapter: NewsAdapter
    private var isRefreshing = false
    private val newsList = mutableListOf<NewsItem>()
    private var currentUserId = -1

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        prefs = requireActivity().getSharedPreferences("user_session", Context.MODE_PRIVATE)
        currentUserId = prefs.getInt("user_id", -1)

        setupRecyclerView()
        setupAddNewsButton()
        loadNews()

        binding.swipeRefreshLayout.setOnRefreshListener {
            loadNews()
        }
    }

    private fun setupRecyclerView() {
        newsAdapter = NewsAdapter(
            newsList = newsList,
            onLikeClick = { newsId, isCurrentlyLiked ->
                // isCurrentlyLiked - текущее состояние лайка (true = уже лайкнут)
                toggleLike(newsId, isCurrentlyLiked)
            },
            onCommentClick = { newsId ->
                openCommentFragment(newsId)
            },
            onVideoClick = { videoUrl, title ->
                showVideoPlayerDialog(videoUrl, title)
            },
            onImageClick = { imageUrl ->
                showFullScreenImageDialog(imageUrl)
            },
            onDeleteClick = { newsId ->
                deleteNews(newsId)
            },
            currentUserId = currentUserId
        )

        binding.recyclerViewNews.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = newsAdapter
        }
    }

    // ============ ИСПРАВЛЕННАЯ ЛОГИКА ЛАЙКОВ ============

    private fun toggleLike(newsId: Int, isCurrentlyLiked: Boolean) {
        if (currentUserId == -1) {
            Toast.makeText(requireContext(), "Войдите, чтобы ставить лайки", Toast.LENGTH_SHORT).show()
            return
        }

        // Сначала обновляем UI оптимистично
        updateNewsItemLikeState(newsId, !isCurrentlyLiked)

        // Затем отправляем запрос в БД
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                if (isCurrentlyLiked) {
                    // Убираем лайк
                    removeLike(conn, newsId, currentUserId)
                } else {
                    // Ставим лайк
                    addLike(conn, newsId, currentUserId)
                }

                // Получаем актуальное количество лайков из БД
                val actualLikesCount = getLikesCount(conn, newsId)

                // Проверяем актуальное состояние лайка
                val actualIsLiked = isNewsLikedByUser(conn, newsId, currentUserId)

                conn.close()

                // Обновляем UI с актуальными данными из БД
                withContext(Dispatchers.Main) {
                    updateNewsItemWithActualData(newsId, actualLikesCount, actualIsLiked)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                    // Откатываем UI при ошибке
                    updateNewsItemLikeState(newsId, isCurrentlyLiked)
                }
            }
        }
    }

    private fun addLike(conn: java.sql.Connection, newsId: Int, userId: Int) {
        // Проверяем, нет ли уже лайка
        val checkStmt = conn.prepareStatement("SELECT id FROM news_likes WHERE news_id = ? AND user_id = ?")
        checkStmt.setInt(1, newsId)
        checkStmt.setInt(2, userId)
        val rs = checkStmt.executeQuery()

        if (!rs.next()) {
            // Лайка нет - добавляем
            val insertStmt = conn.prepareStatement(
                "INSERT INTO news_likes (news_id, user_id) VALUES (?, ?)"
            )
            insertStmt.setInt(1, newsId)
            insertStmt.setInt(2, userId)
            insertStmt.executeUpdate()
            insertStmt.close()

            // Обновляем счетчик в таблице news
            val updateStmt = conn.prepareStatement(
                "UPDATE news SET likes_count = likes_count + 1 WHERE id = ?"
            )
            updateStmt.setInt(1, newsId)
            updateStmt.executeUpdate()
            updateStmt.close()
        }
        checkStmt.close()
    }

    private fun removeLike(conn: java.sql.Connection, newsId: Int, userId: Int) {
        // Удаляем лайк
        val deleteStmt = conn.prepareStatement(
            "DELETE FROM news_likes WHERE news_id = ? AND user_id = ?"
        )
        deleteStmt.setInt(1, newsId)
        deleteStmt.setInt(2, userId)
        val deleted = deleteStmt.executeUpdate()
        deleteStmt.close()

        if (deleted > 0) {
            // Обновляем счетчик в таблице news (уменьшаем, но не ниже 0)
            val updateStmt = conn.prepareStatement(
                "UPDATE news SET likes_count = GREATEST(likes_count - 1, 0) WHERE id = ?"
            )
            updateStmt.setInt(1, newsId)
            updateStmt.executeUpdate()
            updateStmt.close()
        }
    }

    private fun getLikesCount(conn: java.sql.Connection, newsId: Int): Int {
        val stmt = conn.prepareStatement("SELECT likes_count FROM news WHERE id = ?")
        stmt.setInt(1, newsId)
        val rs = stmt.executeQuery()
        val count = if (rs.next()) rs.getInt("likes_count") else 0
        stmt.close()
        return count
    }

    private fun isNewsLikedByUser(conn: java.sql.Connection, newsId: Int, userId: Int): Boolean {
        val stmt = conn.prepareStatement(
            "SELECT id FROM news_likes WHERE news_id = ? AND user_id = ?"
        )
        stmt.setInt(1, newsId)
        stmt.setInt(2, userId)
        val rs = stmt.executeQuery()
        val exists = rs.next()
        stmt.close()
        return exists
    }

    private fun updateNewsItemLikeState(newsId: Int, isLiked: Boolean) {
        val index = newsList.indexOfFirst { it.id == newsId }
        if (index != -1) {
            val news = newsList[index]
            val delta = if (isLiked && !news.isLiked) 1 else if (!isLiked && news.isLiked) -1 else 0
            val updatedNews = news.copy(
                likesCount = (news.likesCount + delta).coerceAtLeast(0),
                isLiked = isLiked
            )
            newsList[index] = updatedNews
            newsAdapter.updateNewsItem(index, updatedNews)
        }
    }

    private fun updateNewsItemWithActualData(newsId: Int, actualLikesCount: Int, actualIsLiked: Boolean) {
        val index = newsList.indexOfFirst { it.id == newsId }
        if (index != -1) {
            val news = newsList[index]
            val updatedNews = news.copy(
                likesCount = actualLikesCount,
                isLiked = actualIsLiked
            )
            newsList[index] = updatedNews
            newsAdapter.updateNewsItem(index, updatedNews)
        }
    }

    // Остальные методы (loadNews, deleteNews, и т.д.) остаются без изменений
    private fun openCommentFragment(newsId: Int) {
        val commentFragment = CommentFragment.newInstance(newsId)
        requireActivity().supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, commentFragment)
            .addToBackStack("comments")
            .commit()
    }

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

                    val news = NewsItem(
                        id = rs.getInt("id"),
                        userId = rs.getInt("user_id"),
                        authorName = rs.getString("author_name") ?: "Аноним",
                        authorEmail = rs.getString("author_email") ?: "",
                        title = rs.getString("title") ?: "",
                        content = rs.getString("content") ?: "",
                        mediaUrl = mediaUrl,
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

    private fun deleteNews(newsId: Int) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Удаление новости")
            .setMessage("Вы уверены, что хотите удалить эту новость?")
            .setPositiveButton("Удалить") { _, _ ->
                performDeleteNews(newsId)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun performDeleteNews(newsId: Int) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val deleteLikesStmt = conn.prepareStatement("DELETE FROM news_likes WHERE news_id = ?")
                deleteLikesStmt.setInt(1, newsId)
                deleteLikesStmt.executeUpdate()
                deleteLikesStmt.close()

                val deleteNewsStmt = conn.prepareStatement("DELETE FROM news WHERE id = ?")
                deleteNewsStmt.setInt(1, newsId)
                val rowsDeleted = deleteNewsStmt.executeUpdate()
                deleteNewsStmt.close()

                conn.close()

                withContext(Dispatchers.Main) {
                    if (rowsDeleted > 0) {
                        val index = newsList.indexOfFirst { it.id == newsId }
                        if (index != -1) {
                            newsList.removeAt(index)
                            newsAdapter.updateList(newsList.toList())
                            Toast.makeText(requireContext(), "Новость удалена", Toast.LENGTH_SHORT).show()
                        }

                        if (newsList.isEmpty()) {
                            binding.textEmpty.visibility = View.VISIBLE
                            binding.textEmpty.text = "Нет новостей\nДобавьте первую новость!"
                        }
                    } else {
                        Toast.makeText(requireContext(), "Ошибка при удалении", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}