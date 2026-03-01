package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentUserManagementBinding
import com.example.neshinapolinadiplom.model.User
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager
import java.sql.Timestamp
import java.text.SimpleDateFormat
import java.util.*

class UserManagementFragment : Fragment() {

    private var _binding: FragmentUserManagementBinding? = null
    private val binding get() = _binding!!

    private lateinit var sessionManager: SessionManager
    private lateinit var adapter: UserAdapter

    private val users = mutableListOf<User>()
    private val filteredUsers = mutableListOf<User>()

    private var currentFilter = ""
    private var currentRoleFilter = "все"
    private var currentStatusFilter = "все"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentUserManagementBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())

        // Проверяем, что пользователь - администратор
        if (sessionManager.getRoleId() != 1) {
            Toast.makeText(requireContext(), "Доступ запрещен", Toast.LENGTH_SHORT).show()
            parentFragmentManager.popBackStack()
            return
        }

        setupToolbar()
        setupSearch()
        setupFilterButtons()
        setupRecyclerView()
        loadUsers()
    }

    private fun setupToolbar() {
        binding.toolbar.title = "Управление пользователями"
        binding.toolbar.setNavigationOnClickListener {
            parentFragmentManager.popBackStack()
        }
    }

    private fun setupSearch() {
        binding.editTextSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentFilter = s?.toString()?.lowercase() ?: ""
                filterUsers()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setupFilterButtons() {
        // Фильтр по ролям
        binding.chipAllRoles.setOnClickListener {
            currentRoleFilter = "все"
            updateRoleChipSelection()
            filterUsers()
        }

        binding.chipAdmins.setOnClickListener {
            currentRoleFilter = "админ"
            updateRoleChipSelection()
            filterUsers()
        }

        binding.chipEmployees.setOnClickListener {
            currentRoleFilter = "сотрудник"
            updateRoleChipSelection()
            filterUsers()
        }

        binding.chipManagers.setOnClickListener {
            currentRoleFilter = "менеджер"
            updateRoleChipSelection()
            filterUsers()
        }

        binding.chipGuests.setOnClickListener {
            currentRoleFilter = "гость"
            updateRoleChipSelection()
            filterUsers()
        }

        // Фильтр по статусу
        binding.chipAllStatus.setOnClickListener {
            currentStatusFilter = "все"
            updateStatusChipSelection()
            filterUsers()
        }

        binding.chipActive.setOnClickListener {
            currentStatusFilter = "активные"
            updateStatusChipSelection()
            filterUsers()
        }

        binding.chipBlocked.setOnClickListener {
            currentStatusFilter = "заблокированные"
            updateStatusChipSelection()
            filterUsers()
        }

        updateRoleChipSelection()
        updateStatusChipSelection()
    }

    private fun updateRoleChipSelection() {
        binding.chipAllRoles.isChecked = currentRoleFilter == "все"
        binding.chipAdmins.isChecked = currentRoleFilter == "админ"
        binding.chipEmployees.isChecked = currentRoleFilter == "сотрудник"
        binding.chipManagers.isChecked = currentRoleFilter == "менеджер"
        binding.chipGuests.isChecked = currentRoleFilter == "гость"
    }

    private fun updateStatusChipSelection() {
        binding.chipAllStatus.isChecked = currentStatusFilter == "все"
        binding.chipActive.isChecked = currentStatusFilter == "активные"
        binding.chipBlocked.isChecked = currentStatusFilter == "заблокированные"
    }

    private fun setupRecyclerView() {
        adapter = UserAdapter(
            users = filteredUsers,
            currentRoleId = sessionManager.getRoleId(),
            onUserClick = { user ->
                showUserDetailsDialog(user)
            },
            onToggleStatus = { user ->
                toggleUserStatus(user)
            },
            onDeleteClick = { user ->
                showDeleteUserDialog(user)
            }
        )

        binding.recyclerViewUsers.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@UserManagementFragment.adapter
        }
    }

    private fun loadUsers() {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement("""
                    SELECT u.*, r.name as role_name
                    FROM users u
                    JOIN roles r ON u.role_id = r.id
                    ORDER BY 
                        CASE 
                            WHEN u.role_id = 1 THEN 1
                            WHEN u.role_id = 2 THEN 2
                            WHEN u.role_id = 3 THEN 3
                            ELSE 4
                        END,
                        u.created_at DESC
                """.trimIndent())

                val rs = stmt.executeQuery()
                val loadedUsers = mutableListOf<User>()

                while (rs.next()) {
                    loadedUsers.add(
                        User(
                            id = rs.getInt("id"),
                            login = rs.getString("login"),
                            email = rs.getString("email"),
                            firstName = rs.getString("first_name"),
                            lastName = rs.getString("last_name"),
                            middleName = rs.getString("middle_name"),
                            phone = rs.getString("phone"),
                            avatarUrl = rs.getString("avatar_url"),
                            roleId = rs.getInt("role_id"),
                            roleName = rs.getString("role_name"),
                            isActive = rs.getBoolean("is_active"),
                            createdAt = rs.getTimestamp("created_at")
                        )
                    )
                }

                rs.close()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    users.clear()
                    users.addAll(loadedUsers)
                    filterUsers()
                    binding.progressBar.visibility = View.GONE
                    binding.textEmpty.visibility = if (users.isEmpty()) View.VISIBLE else View.GONE
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun filterUsers() {
        val filtered = users.filter { user ->
            // Текстовый поиск
            val matchesSearch = if (currentFilter.isEmpty()) true else {
                user.login.lowercase().contains(currentFilter) ||
                        user.email.lowercase().contains(currentFilter) ||
                        user.fullName.lowercase().contains(currentFilter) ||
                        (user.phone?.lowercase()?.contains(currentFilter) == true)
            }

            // Фильтр по роли
            val matchesRole = when (currentRoleFilter) {
                "админ" -> user.roleId == 1
                "сотрудник" -> user.roleId == 2
                "менеджер" -> user.roleId == 3
                "гость" -> user.roleId == 4
                else -> true
            }

            // Фильтр по статусу
            val matchesStatus = when (currentStatusFilter) {
                "активные" -> user.isActive
                "заблокированные" -> !user.isActive
                else -> true
            }

            matchesSearch && matchesRole && matchesStatus
        }

        filteredUsers.clear()
        filteredUsers.addAll(filtered)
        adapter.notifyDataSetChanged()

        binding.textEmpty.visibility = if (filteredUsers.isEmpty()) View.VISIBLE else View.GONE
        binding.textTotalUsers.text = "Всего пользователей: ${filteredUsers.size}"
    }

    private fun showUserDetailsDialog(user: User) {
        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

        val items = arrayOf(
            "ID: ${user.id}",
            "Логин: ${user.login}",
            "Email: ${user.email}",
            "Имя: ${user.fullName}",
            "Телефон: ${user.phone ?: "Не указан"}",
            "Роль: ${user.roleName}",
            "Статус: ${if (user.isActive) "Активен" else "Заблокирован"}",
            "Дата регистрации: ${dateFormat.format(user.createdAt)}"
        )

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Информация о пользователе")
            .setItems(items) { _, _ -> }
            .setPositiveButton("OK", null)
            .show()
    }

    private fun toggleUserStatus(user: User) {
        val action = if (user.isActive) "заблокировать" else "активировать"

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("${action.uppercase()} пользователя")
            .setMessage("Вы уверены, что хотите ${action} пользователя ${user.login}?")
            .setPositiveButton("Да") { _, _ ->
                performToggleStatus(user)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun performToggleStatus(user: User) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                val stmt = conn.prepareStatement(
                    "UPDATE users SET is_active = ? WHERE id = ?"
                )
                stmt.setBoolean(1, !user.isActive)
                stmt.setInt(2, user.id)

                stmt.executeUpdate()
                stmt.close()
                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        requireContext(),
                        "Пользователь ${if (!user.isActive) "активирован" else "заблокирован"}",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadUsers()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(requireContext(), "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showDeleteUserDialog(user: User) {
        if (user.id == sessionManager.getUserId()) {
            Toast.makeText(requireContext(), "Нельзя удалить самого себя", Toast.LENGTH_SHORT).show()
            return
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("УДАЛЕНИЕ ПОЛЬЗОВАТЕЛЯ")
            .setMessage("Вы уверены, что хотите удалить пользователя ${user.login}?\n\nЭто действие нельзя отменить!")
            .setPositiveButton("Удалить") { _, _ ->
                performDeleteUser(user)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun performDeleteUser(user: User) {
        binding.progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)

                // Удаляем связанные записи
                val deleteLikes = conn.prepareStatement("DELETE FROM news_likes WHERE user_id = ?")
                deleteLikes.setInt(1, user.id)
                deleteLikes.executeUpdate()

                val deleteNews = conn.prepareStatement("DELETE FROM news WHERE user_id = ?")
                deleteNews.setInt(1, user.id)
                deleteNews.executeUpdate()

                val deleteEmployee = conn.prepareStatement("DELETE FROM user_employee WHERE user_id = ?")
                deleteEmployee.setInt(1, user.id)
                deleteEmployee.executeUpdate()

                // Удаляем пользователя
                val deleteUser = conn.prepareStatement("DELETE FROM users WHERE id = ?")
                deleteUser.setInt(1, user.id)
                deleteUser.executeUpdate()

                conn.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Пользователь удалён", Toast.LENGTH_SHORT).show()
                    loadUsers()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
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