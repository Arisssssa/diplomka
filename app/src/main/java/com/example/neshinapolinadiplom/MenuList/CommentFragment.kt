package com.example.neshinapolinadiplom.MenuList

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.databinding.FragmentCommentsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class CommentFragment : Fragment() {

    private var _binding: FragmentCommentsBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: android.content.SharedPreferences
    private var newsId: Int = -1
    private lateinit var commentsAdapter: CommentsAdapter

    companion object {
        private const val ARG_NEWS_ID = "news_id"

        fun newInstance(newsId: Int): CommentFragment {
            val fragment = CommentFragment()
            val args = Bundle()
            args.putInt(ARG_NEWS_ID, newsId)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        newsId = arguments?.getInt(ARG_NEWS_ID) ?: -1
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCommentsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        prefs = requireActivity().getSharedPreferences("user_session", Context.MODE_PRIVATE)

        // Инициализация RecyclerView
        commentsAdapter = CommentsAdapter()
        binding.recyclerViewComments.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = commentsAdapter
        }

        setupUI()
        loadComments()

        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        binding.btnSendComment.setOnClickListener {
            sendComment()
        }
    }

    private fun setupUI() {
        // Проверяем, залогинен ли пользователь
        val isLoggedIn = prefs.getBoolean("is_logged_in", false)
        if (!isLoggedIn) {
            binding.inputComment.visibility = View.GONE
            binding.textLoginRequired.visibility = View.VISIBLE
        }
    }

    private fun sendComment() {
        val content = binding.etComment.text.toString().trim()
        if (content.isEmpty()) {
            Toast.makeText(requireContext(), "Введите комментарий", Toast.LENGTH_SHORT).show()
            return
        }

        val userId = prefs.getInt("user_id", -1)
        // Получаем ФИО из SharedPreferences
        val firstName = prefs.getString("first_name", "") ?: ""
        val lastName = prefs.getString("last_name", "") ?: ""

        // Формируем отображаемое имя
        val displayName = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
            "$firstName $lastName"
        } else {
            // Если нет ФИО, используем логин
            prefs.getString("login", "Аноним") ?: "Аноним"
        }

        binding.btnSendComment.isEnabled = false

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Вставляем комментарий
                val stmt = conn.prepareStatement(
                    "INSERT INTO comments (news_id, user_id, content) VALUES (?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS
                )
                stmt.setInt(1, newsId)
                stmt.setInt(2, userId)
                stmt.setString(3, content)
                stmt.executeUpdate()

                // Получаем ID нового комментария
                val rs = stmt.generatedKeys
                var commentId = -1
                if (rs.next()) {
                    commentId = rs.getInt(1)
                }

                // Получаем время создания комментария
                val timeStmt = conn.prepareStatement("SELECT created_at FROM comments WHERE id = ?")
                timeStmt.setInt(1, commentId)
                val timeRs = timeStmt.executeQuery()
                var createdAt: java.sql.Timestamp? = null
                if (timeRs.next()) {
                    createdAt = timeRs.getTimestamp("created_at")
                }

                // Обновляем счетчик комментариев
                val updateStmt = conn.prepareStatement(
                    "UPDATE news SET comments_count = comments_count + 1 WHERE id = ?"
                )
                updateStmt.setInt(1, newsId)
                updateStmt.executeUpdate()

                conn.close()

                withContext(Dispatchers.Main) {
                    binding.etComment.text?.clear()
                    binding.btnSendComment.isEnabled = true

                    // Добавляем новый комментарий в список
                    if (commentId != -1 && createdAt != null) {
                        val newComment = CommentItem(
                            id = commentId,
                            newsId = newsId,
                            userId = userId,
                            authorName = displayName, // Используем ФИО
                            content = content,
                            createdAt = createdAt
                        )
                        commentsAdapter.addComment(newComment)

                        // Прокручиваем к последнему комментарию
                        binding.recyclerViewComments.scrollToPosition(commentsAdapter.itemCount - 1)

                        // Скрываем текст "Нет комментариев"
                        binding.textEmpty.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Ошибка отправки комментария", Toast.LENGTH_SHORT).show()
                    binding.btnSendComment.isEnabled = true
                }
            }
        }
    }

    private fun loadComments() {
        binding.progressBar.visibility = View.VISIBLE

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                // Обновляем запрос, чтобы получить ФИО или логин
                val stmt = conn.prepareStatement("""
                    SELECT c.*, 
                           COALESCE(
                               NULLIF(CONCAT(u.first_name, ' ', u.last_name), ' '),
                               u.login
                           ) as author_name
                    FROM comments c
                    JOIN users u ON c.user_id = u.id
                    WHERE c.news_id = ?
                    ORDER BY c.created_at ASC
                """)
                stmt.setInt(1, newsId)

                val rs = stmt.executeQuery()
                val comments = mutableListOf<CommentItem>()

                while (rs.next()) {
                    comments.add(CommentItem(
                        id = rs.getInt("id"),
                        newsId = rs.getInt("news_id"),
                        userId = rs.getInt("user_id"),
                        authorName = rs.getString("author_name"),
                        content = rs.getString("content"),
                        createdAt = rs.getTimestamp("created_at")
                    ))
                }

                conn.close()

                withContext(Dispatchers.Main) {
                    commentsAdapter.updateComments(comments)
                    binding.progressBar.visibility = View.GONE

                    if (comments.isEmpty()) {
                        binding.textEmpty.visibility = View.VISIBLE
                    } else {
                        binding.textEmpty.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка загрузки комментариев", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

