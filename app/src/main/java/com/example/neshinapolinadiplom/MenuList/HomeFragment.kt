package com.example.neshinapolinadiplom.MenuList

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

        // Добавляем Pull-to-Refresh
        binding.swipeRefreshLayout.setOnRefreshListener {
            loadNews()
        }

        // Обновляем при возвращении на фрагмент
        requireActivity().supportFragmentManager.addOnBackStackChangedListener {
            if (isVisible) {
                loadNews()
            }
        }
    }

    private fun setupRecyclerView() {
        newsAdapter = NewsAdapter(newsList, { newsId, liked ->
            toggleLike(newsId, liked)
        }, { newsId ->
            // Открываем фрагмент с комментариями
            val commentFragment = CommentFragment.newInstance(newsId)
            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, commentFragment)
                .addToBackStack("comments")
                .commit()
        })

        binding.recyclerViewNews.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = newsAdapter
            setHasFixedSize(true)
        }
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

                // Упрощенный запрос без таблицы comments
                val stmt = conn.prepareStatement("""
                SELECT 
                    n.*, 
                    u.login as author_name,
                    u.email as author_email,
                    (SELECT COUNT(*) FROM news_likes nl WHERE nl.news_id = n.id) as likes_count,
                    n.comments_count, -- Берем из поля новости, а не из таблицы comments
                    CASE 
                        WHEN ? > 0 THEN EXISTS(SELECT 1 FROM news_likes nl WHERE nl.news_id = n.id AND nl.user_id = ?)
                        ELSE FALSE 
                    END as is_liked
                FROM news n
                JOIN users u ON n.user_id = u.id
                ORDER BY n.created_at DESC
            """)

                val currentUserId = prefs.getInt("user_id", -1)
                stmt.setInt(1, currentUserId)
                stmt.setInt(2, currentUserId)

                val rs = stmt.executeQuery()
                val loadedNewsList = mutableListOf<NewsItem>()

                while (rs.next()) {
                    val news = NewsItem(
                        id = rs.getInt("id"),
                        userId = rs.getInt("user_id"),
                        authorName = rs.getString("author_name"),
                        authorEmail = rs.getString("author_email"),
                        title = rs.getString("title"),
                        content = rs.getString("content"),
                        imageUrl = rs.getString("image_url"),
                        createdAt = rs.getTimestamp("created_at"),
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

                    // Показываем более информативное сообщение
                    if (e.message?.contains("doesn't exist") == true) {
                        Toast.makeText(requireContext(),
                            "Таблицы не созданы. Создайте таблицы в базе данных.",
                            Toast.LENGTH_LONG).show()
                        binding.textEmpty.visibility = View.VISIBLE
                        binding.textEmpty.text = "База данных не настроена\nОбратитесь к администратору"
                    } else {
                        Toast.makeText(requireContext(), "Ошибка загрузки новостей: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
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
                    // Удаляем лайк
                    val deleteStmt = conn.prepareStatement(
                        "DELETE FROM news_likes WHERE news_id = ? AND user_id = ?"
                    )
                    deleteStmt.setInt(1, newsId)
                    deleteStmt.setInt(2, userId)
                    deleteStmt.executeUpdate()

                    // Уменьшаем счетчик
                    val updateStmt = conn.prepareStatement(
                        "UPDATE news SET likes_count = likes_count - 1 WHERE id = ? AND likes_count > 0"
                    )
                    updateStmt.setInt(1, newsId)
                    updateStmt.executeUpdate()
                } else {
                    // Добавляем лайк
                    val insertStmt = conn.prepareStatement(
                        "INSERT IGNORE INTO news_likes (news_id, user_id) VALUES (?, ?)"
                    )
                    insertStmt.setInt(1, newsId)
                    insertStmt.setInt(2, userId)
                    insertStmt.executeUpdate()

                    // Увеличиваем счетчик только если вставка произошла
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
                    // Обновляем только конкретную новость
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

// Data класс для новости
data class NewsItem(
    val id: Int,
    val userId: Int,
    val authorName: String,
    val authorEmail: String,
    val title: String,
    val content: String,
    val imageUrl: String?,
    val createdAt: java.sql.Timestamp,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean
)

// Адаптер для RecyclerView
class NewsAdapter(
    private var newsList: List<NewsItem>,
    private val onLikeClick: (Int, Boolean) -> Unit,
    private val onCommentClick: (Int) -> Unit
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
        return NewsViewHolder(binding, onLikeClick, onCommentClick)
    }

    override fun onBindViewHolder(holder: NewsViewHolder, position: Int) {
        holder.bind(newsList[position])
    }

    override fun getItemCount(): Int = newsList.size

    class NewsViewHolder(
        private val binding: ItemNewsBinding,
        private val onLikeClick: (Int, Boolean) -> Unit,
        private val onCommentClick: (Int) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(news: NewsItem) {
            binding.textAuthor.text = news.authorName
            binding.textTime.text = formatDateTime(news.createdAt)
            binding.textTitle.text = news.title
            binding.textContent.text = news.content

            // Лайки
            binding.textLikesCount.text = news.likesCount.toString()
            binding.textCommentsCount.text = "${news.commentsCount}"

            // Настройка иконки лайка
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

            // Загрузка изображения если есть
            if (!news.imageUrl.isNullOrEmpty()) {
                binding.imageNews.visibility = View.VISIBLE
                Glide.with(binding.root.context)
                    .load(news.imageUrl)
                    .placeholder(R.drawable.placeholder_image)
                    .into(binding.imageNews)
            } else {
                binding.imageNews.visibility = View.GONE
            }

            // Комментарии
            binding.buttonComment.setOnClickListener {
                onCommentClick(news.id)
            }

            // Поделиться
            binding.buttonShare.setOnClickListener {
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND)
                shareIntent.type = "text/plain"
                shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, "${news.title}\n\n${news.content}")
                binding.root.context.startActivity(android.content.Intent.createChooser(shareIntent, "Поделиться новостью"))
            }
        }

        private fun formatDateTime(timestamp: java.sql.Timestamp): String {
            val date = Date(timestamp.time)
            val now = Date()
            val diff = now.time - date.time

            return when {
                diff < 60000 -> "только что"
                diff < 3600000 -> "${diff / 60000} мин назад"
                diff < 86400000 -> "${diff / 3600000} ч назад"
                else -> {
                    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    sdf.format(date)
                }
            }
        }
    }
}