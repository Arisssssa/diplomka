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
import java.text.SimpleDateFormat
import java.util.*
import java.sql.Timestamp

class CommentFragment : Fragment() {

    private var _binding: FragmentCommentsBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: android.content.SharedPreferences
    private var newsId: Int = -1
    private lateinit var commentsAdapter: CommentsAdapter
    private val samaraTimeZone = TimeZone.getTimeZone("Europe/Samara")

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
        val firstName = prefs.getString("first_name", "") ?: ""
        val lastName = prefs.getString("last_name", "") ?: ""

        val displayName = if (firstName.isNotEmpty() && lastName.isNotEmpty()) {
            "$firstName $lastName"
        } else {
            prefs.getString("login", "Аноним") ?: "Аноним"
        }

        binding.btnSendComment.isEnabled = false

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Используем NOW() на сервере, он вернет время сервера БД
                val stmt = conn.prepareStatement(
                    "INSERT INTO comments (news_id, user_id, content, created_at) VALUES (?, ?, ?, NOW())",
                    java.sql.Statement.RETURN_GENERATED_KEYS
                )
                stmt.setInt(1, newsId)
                stmt.setInt(2, userId)
                stmt.setString(3, content)
                stmt.executeUpdate()

                val rs = stmt.generatedKeys
                var commentId = -1
                if (rs.next()) {
                    commentId = rs.getInt(1)
                }

                // Получаем время в правильной временной зоне (Самара)
                val timeStmt = conn.prepareStatement(
                    "SELECT CONVERT_TZ(created_at, @@session.time_zone, 'Europe/Samara') as samara_time FROM comments WHERE id = ?"
                )
                timeStmt.setInt(1, commentId)
                val timeRs = timeStmt.executeQuery()
                var createdAt: Timestamp? = null
                if (timeRs.next()) {
                    val samaraTimeStr = timeRs.getString("samara_time")
                    if (samaraTimeStr != null) {
                        createdAt = Timestamp.valueOf(samaraTimeStr)
                    } else {
                        // Fallback: берем как есть
                        val fallbackStmt = conn.prepareStatement("SELECT created_at FROM comments WHERE id = ?")
                        fallbackStmt.setInt(1, commentId)
                        val fallbackRs = fallbackStmt.executeQuery()
                        if (fallbackRs.next()) {
                            createdAt = fallbackRs.getTimestamp("created_at")
                        }
                        fallbackStmt.close()
                    }
                }
                timeStmt.close()

                // Обновляем счетчик комментариев
                val updateStmt = conn.prepareStatement(
                    "UPDATE news SET comments_count = comments_count + 1 WHERE id = ?"
                )
                updateStmt.setInt(1, newsId)
                updateStmt.executeUpdate()
                updateStmt.close()

                conn.close()

                withContext(Dispatchers.Main) {
                    binding.etComment.text?.clear()
                    binding.btnSendComment.isEnabled = true

                    if (commentId != -1 && createdAt != null) {
                        val newComment = CommentItem(
                            id = commentId,
                            newsId = newsId,
                            userId = userId,
                            authorName = displayName,
                            content = content,
                            createdAt = createdAt
                        )
                        commentsAdapter.addComment(newComment)
                        binding.recyclerViewComments.scrollToPosition(commentsAdapter.itemCount - 1)
                        binding.textEmpty.visibility = View.GONE
                    } else {
                        // Если не получили время, перезагружаем все комментарии
                        loadComments()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Ошибка отправки комментария: ${e.message}", Toast.LENGTH_SHORT).show()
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

                // Получаем комментарии с временем в Самарской временной зоне
                val stmt = conn.prepareStatement("""
                    SELECT c.id, c.news_id, c.user_id, c.content,
                           COALESCE(
                               NULLIF(CONCAT(u.first_name, ' ', u.last_name), ' '),
                               u.login
                           ) as author_name,
                           CONVERT_TZ(c.created_at, '+00:00', 'Europe/Samara') as created_at_samara
                    FROM comments c
                    JOIN users u ON c.user_id = u.id
                    WHERE c.news_id = ?
                    ORDER BY c.created_at ASC
                """)
                stmt.setInt(1, newsId)

                val rs = stmt.executeQuery()
                val comments = mutableListOf<CommentItem>()

                while (rs.next()) {
                    val samaraTime = rs.getString("created_at_samara")
                    val createdAt = if (samaraTime != null) {
                        Timestamp.valueOf(samaraTime)
                    } else {
                        // Fallback
                        Timestamp(System.currentTimeMillis())
                    }

                    comments.add(CommentItem(
                        id = rs.getInt("id"),
                        newsId = rs.getInt("news_id"),
                        userId = rs.getInt("user_id"),
                        authorName = rs.getString("author_name"),
                        content = rs.getString("content"),
                        createdAt = createdAt
                    ))
                }

                rs.close()
                stmt.close()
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
                    Toast.makeText(requireContext(), "Ошибка загрузки комментариев: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}