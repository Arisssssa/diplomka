package com.example.neshinapolinadiplom.MenuList

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.*
import com.example.neshinapolinadiplom.databinding.FragmentProfileBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.sql.Date
import java.sql.DriverManager

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var sessionManager: SessionManager
    private var currentRoleId = -1

    // Регистрация для получения результата из Activity редактирования
    private val editProfileResult = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Данные были обновлены, перезагружаем профиль
            loadProfileData()

            // Показываем уведомление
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

        // Настраиваем Toolbar
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.setDisplayHomeAsUpEnabled(false)

        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }

        loadProfileData()
    }

    override fun onResume() {
        super.onResume()
        // При возвращении на фрагмент также можно обновить данные
        loadProfileData()
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.profile_menu, menu)

        // Загружаем роль пользователя из сессии
        currentRoleId = sessionManager.getRoleId()

        // Скрываем "Редактировать" для роли 4 (гость)
        val editItem = menu.findItem(R.id.action_edit_profile)
        editItem?.isVisible = (currentRoleId != 4)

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
                Toast.makeText(requireContext(), "Настройки", Toast.LENGTH_SHORT).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun openEditProfile() {
        val userId = sessionManager.getUserId()
        currentRoleId = sessionManager.getRoleId()

        // Проверяем роль
        if (currentRoleId == 4) {
            Toast.makeText(requireContext(), "Доступ запрещен для гостей", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = if (currentRoleId == 1) {
            // Администратор - полное редактирование
            Intent(requireContext(), EditFullProfileActivity::class.java)
        } else {
            // Роли 2, 3 - только личная информация
            Intent(requireContext(), EditProfileActivity::class.java)
        }

        // Используем registerForActivityResult вместо startActivityForResult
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

        // Сначала показываем данные из сессии (быстрая загрузка)
        displayDataFromSession()

        // Затем загружаем полные данные из БД
        loadFullProfileDataFromDb(userId)
    }

    private fun displayDataFromSession() {
        val firstName = sessionManager.getFirstName()
        val lastName = sessionManager.getLastName()
        val email = sessionManager.getUserEmail()
        val login = sessionManager.getUserLogin()

        // Отображаем быстрые данные из сессии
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

                    // Сохраняем роль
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