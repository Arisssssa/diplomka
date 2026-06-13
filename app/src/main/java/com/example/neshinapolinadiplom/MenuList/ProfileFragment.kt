package com.example.neshinapolinadiplom.MenuList

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.*
import com.example.neshinapolinadiplom.databinding.FragmentProfileBinding
import com.example.neshinapolinadiplom.databinding.ItemNewsBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.sql.Date
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.*

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var sessionManager: SessionManager
    private lateinit var prefs: SharedPreferences
    private var currentRoleId = -1
    private lateinit var newsAdapter: NewsAdapter
    private val newsList = mutableListOf<NewsItem>()
    private var isRefreshing = false
    private var currentUserId = -1

    private val editProfileResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            loadProfileData()
            loadUserNews()
            Toast.makeText(requireContext(), "Данные профиля обновлены", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())
        prefs = requireActivity().getSharedPreferences("user_session", Context.MODE_PRIVATE)
        currentUserId = sessionManager.getUserId()

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.setDisplayHomeAsUpEnabled(false)
        binding.toolbar.title = "#Arisssssa"

        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }

        binding.swipeRefreshLayout.setOnRefreshListener {
            loadProfileData()
            loadUserNews()
        }

        setupNewsRecyclerView()
        loadProfileData()
        loadUserNews()
    }

    override fun onResume() {
        super.onResume()
        loadProfileData()
        loadUserNews()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.profile_menu, menu)
        currentRoleId = sessionManager.getRoleId()
        val editItem = menu.findItem(R.id.action_edit_profile)
        editItem?.isVisible = (currentRoleId != 4)
        val userManagementItem = menu.findItem(R.id.action_user_management)
        userManagementItem?.isVisible = (currentRoleId == 1)
        super.onCreateOptionsMenu(menu, inflater)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_edit_profile -> {
                openEditProfile()
                true
            }
            R.id.action_full_profile -> {
                openFullProfile()
                true
            }
            R.id.action_settings -> {
                openSales()
                true
            }
            R.id.action_categories -> {
                openCategories()
                true
            }
            R.id.action_user_management -> {
                openUserManagement()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun openUserManagement() {
        val userManagementFragment = UserManagementFragment()
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, userManagementFragment)
            .addToBackStack("userManagement")
            .commit()
    }

    private fun openCategories() {
        val categoriesFragment = CategoriesFragment()
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, categoriesFragment)
            .addToBackStack("categories")
            .commit()
    }

    private fun openSales() {
        val salesFragment = SalesFragment()
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, salesFragment)
            .addToBackStack("sales")
            .commit()
    }

    private fun setupNewsRecyclerView() {
        newsAdapter = NewsAdapter(
            newsList = newsList,
            onLikeClick = { newsId, isCurrentlyLiked ->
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

        binding.recyclerProfileFeed.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = newsAdapter
            setHasFixedSize(true)
        }
    }

    private fun openCommentFragment(newsId: Int) {
        val commentFragment = CommentFragment.newInstance(newsId)
        requireActivity().supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, commentFragment)
            .addToBackStack("comments")
            .commit()
    }

    private fun showVideoPlayerDialog(videoUrl: String, title: String) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_video_player, null)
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
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_fullscreen_image, null)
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

    private fun openEditProfile() {
        val userId = sessionManager.getUserId()
        currentRoleId = sessionManager.getRoleId()

        if (currentRoleId == 4) {
            Toast.makeText(requireContext(), "Доступ запрещен для гостей", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = if (currentRoleId == 1) {
            Intent(requireContext(), EditFullProfileActivity::class.java)
        } else {
            Intent(requireContext(), EditProfileActivity::class.java)
        }

        editProfileResult.launch(intent)
    }

    private fun openFullProfile() {
        val intent = Intent(requireContext(), FullProfileActivity::class.java)
        startActivity(intent)
    }

    private fun showLogoutDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Выход")
            .setMessage("Вы действительно хотите выйти из аккаунта?")
            .setPositiveButton("Выйти") { dialog, _ ->
                dialog.dismiss()
                performLogout()
            }
            .setNegativeButton("Отмена") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun performLogout() {
        sessionManager.clearSession()
        val intent = Intent(requireContext(), MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    private fun loadProfileData() {
        val userId = sessionManager.getUserId()
        if (userId == -1) {
            performLogout()
            return
        }
        displayDataFromSession()
        loadFullProfileDataFromDb(userId)
    }

    private fun displayDataFromSession() {
        val firstName = sessionManager.getFirstName()
        val lastName = sessionManager.getLastName()
        val email = sessionManager.getUserEmail()
        val login = sessionManager.getUserLogin()

        val fullName = if (firstName.isNotEmpty() || lastName.isNotEmpty()) {
            "$lastName $firstName".trim()
        } else {
            login
        }

        if (_binding != null && isAdded) {
            binding.textFullName.text = fullName
            binding.textLogin.text = "Логин: $login"
            binding.textEmail.text = "Email: ${email.ifEmpty { "Не указан" }}"
        }
    }

    private fun loadFullProfileDataFromDb(userId: Int) {
        lifecycleScope.launch(Dispatchers.IO) {
            var profile: ProfileData? = null
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement("""
                    SELECT 
                        u.login, u.email, r.name AS role_name, r.id as role_id,
                        u.first_name, u.last_name, u.middle_name,
                        e.position, e.department, u.phone, u.avatar_url,
                        e.hire_date, e.salary
                    FROM users u
                    JOIN roles r ON u.role_id = r.id
                    LEFT JOIN user_employee ue ON u.id = ue.user_id
                    LEFT JOIN employees e ON ue.employee_id = e.id
                    WHERE u.id = ?
                """.trimIndent())

                stmt.setInt(1, userId)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    val position = rs.getString("position") ?: rs.getString("role_name") ?: "Не указано"
                    val department = rs.getString("department") ?: "Не указано"
                    currentRoleId = rs.getInt("role_id")

                    profile = ProfileData(
                        login = rs.getString("login") ?: "",
                        email = rs.getString("email") ?: "",
                        role = rs.getString("role_name") ?: "Пользователь",
                        firstName = rs.getString("first_name") ?: "",
                        lastName = rs.getString("last_name") ?: "",
                        middleName = rs.getString("middle_name") ?: "",
                        position = position,
                        department = department,
                        phone = rs.getString("phone") ?: "Не указан",
                        avatarUrl = rs.getString("avatar_url") ?: "",
                        hireDate = rs.getDate("hire_date"),
                        salary = rs.getBigDecimal("salary"),
                        roleId = currentRoleId
                    )
                }
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                if (isAdded && _binding != null) {
                    if (profile != null) {
                        displayProfileData(profile)
                    } else {
                        displayBasicInfo()
                    }
                }
            }
        }
    }

    private fun displayProfileData(profile: ProfileData) {
        if (_binding == null || !isAdded) return

        val fullName = buildString {
            if (profile.lastName.isNotEmpty()) append(profile.lastName)
            if (profile.firstName.isNotEmpty()) append(" ${profile.firstName}")
            if (profile.middleName.isNotEmpty()) append(" ${profile.middleName}")
        }.trim()

        binding.textFullName.text = if (fullName.isNotEmpty()) fullName else profile.login
        binding.textPosition.text = profile.position
        binding.textRole.text = profile.role
        binding.textLogin.text = "Логин: ${profile.login}"
        binding.textEmail.text = "Email: ${profile.email}"
        binding.textPhone.text = "Телефон: ${profile.phone}"
        binding.textDepartment.text = "Отдел: ${profile.department}"

        if (profile.avatarUrl.isNotEmpty()) {
            Glide.with(this@ProfileFragment)
                .load(profile.avatarUrl)
                .placeholder(R.drawable.ic_user)
                .error(R.drawable.ic_user)
                .into(binding.imageAvatar)
        } else {
            binding.imageAvatar.setImageResource(R.drawable.ic_user)
        }
    }

    private fun displayBasicInfo() {
        if (_binding == null || !isAdded) return

        val login = sessionManager.getUserLogin()
        val firstName = sessionManager.getFirstName()
        val lastName = sessionManager.getLastName()
        val email = sessionManager.getUserEmail()

        val fullName = if (firstName.isNotEmpty() || lastName.isNotEmpty()) {
            "$lastName $firstName".trim()
        } else {
            login
        }

        binding.textFullName.text = fullName
        binding.textLogin.text = "Логин: $login"
        binding.textPosition.text = "Должность не указана"
        binding.textRole.text = "Пользователь"
        binding.textEmail.text = "Email: ${email.ifEmpty { "не указан" }}"
        binding.textPhone.text = "Телефон: не указан"
        binding.textDepartment.text = "Отдел: не указан"
        binding.imageAvatar.setImageResource(R.drawable.ic_user)
    }

    private fun loadUserNews() {
        val userId = sessionManager.getUserId()
        if (userId == -1) return
        if (isRefreshing) return

        isRefreshing = true
        binding.progressBar.visibility = View.VISIBLE
        binding.swipeRefreshLayout.isRefreshing = true

        lifecycleScope.launch(Dispatchers.IO) {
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
                    WHERE n.user_id = ?
                    ORDER BY n.created_at DESC
                    LIMIT 20
                """)

                stmt.setInt(1, userId)
                stmt.setInt(2, userId)
                stmt.setInt(3, userId)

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
                        binding.textEmptyFeed.visibility = View.VISIBLE
                    } else {
                        binding.textEmptyFeed.visibility = View.GONE
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    binding.swipeRefreshLayout.isRefreshing = false
                    isRefreshing = false
                    Toast.makeText(requireContext(), "Ошибка загрузки новостей", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ============ ИСПРАВЛЕННАЯ ЛОГИКА ЛАЙКОВ ============

    private fun toggleLike(newsId: Int, isCurrentlyLiked: Boolean) {
        val userId = sessionManager.getUserId()
        if (userId == -1) {
            Toast.makeText(requireContext(), "Войдите, чтобы ставить лайки", Toast.LENGTH_SHORT).show()
            return
        }

        // Оптимистичное обновление UI
        updateNewsItemLikeState(newsId, !isCurrentlyLiked)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                if (isCurrentlyLiked) {
                    removeLike(conn, newsId, userId)
                } else {
                    addLike(conn, newsId, userId)
                }

                val actualLikesCount = getLikesCount(conn, newsId)
                val actualIsLiked = isNewsLikedByUser(conn, newsId, userId)
                conn.close()

                withContext(Dispatchers.Main) {
                    updateNewsItemWithActualData(newsId, actualLikesCount, actualIsLiked)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                    updateNewsItemLikeState(newsId, isCurrentlyLiked)
                }
            }
        }
    }

    private fun addLike(conn: java.sql.Connection, newsId: Int, userId: Int) {
        val checkStmt = conn.prepareStatement("SELECT id FROM news_likes WHERE news_id = ? AND user_id = ?")
        checkStmt.setInt(1, newsId)
        checkStmt.setInt(2, userId)
        val rs = checkStmt.executeQuery()

        if (!rs.next()) {
            val insertStmt = conn.prepareStatement(
                "INSERT INTO news_likes (news_id, user_id) VALUES (?, ?)"
            )
            insertStmt.setInt(1, newsId)
            insertStmt.setInt(2, userId)
            insertStmt.executeUpdate()
            insertStmt.close()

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
        val deleteStmt = conn.prepareStatement(
            "DELETE FROM news_likes WHERE news_id = ? AND user_id = ?"
        )
        deleteStmt.setInt(1, newsId)
        deleteStmt.setInt(2, userId)
        val deleted = deleteStmt.executeUpdate()
        deleteStmt.close()

        if (deleted > 0) {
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

    // ============ УДАЛЕНИЕ НОВОСТИ ============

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
        lifecycleScope.launch(Dispatchers.IO) {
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
                            binding.textEmptyFeed.visibility = View.VISIBLE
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

    data class ProfileData(
        val login: String,
        val email: String,
        val role: String,
        val firstName: String,
        val lastName: String,
        val middleName: String,
        val position: String,
        val department: String,
        val phone: String,
        val avatarUrl: String,
        val hireDate: Date? = null,
        val salary: BigDecimal? = null,
        val roleId: Int = 4
    )
}