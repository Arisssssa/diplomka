package com.example.neshinapolinadiplom.MenuList

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.MainActivity
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.databinding.FragmentProfileBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }

        loadProfileData()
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
        // Очищаем сессию
        SessionManager.clearSession(requireContext())

        // Переходим на экран входа
        (activity as? MainActivity)?.onLogout()
    }

    private fun loadProfileData() {
        val userId = SessionManager.getUserId(requireContext())

        if (userId == -1) {
            // Сессия невалидна - выходим
            performLogout()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            var profile: ProfileData? = null
            try {
                val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                val stmt = conn.prepareStatement(
                    """
                    SELECT 
                        u.login, u.email, r.name AS role_name,
                        e.first_name, e.last_name, e.middle_name,
                        e.position, e.department, e.phone, e.avatar_url
                    FROM users u
                    JOIN roles r ON u.role_id = r.id
                    LEFT JOIN user_employee ue ON u.id = ue.user_id
                    LEFT JOIN employees e ON ue.employee_id = e.id
                    WHERE u.id = ?
                    """.trimIndent()
                )
                stmt.setInt(1, userId)
                val rs = stmt.executeQuery()

                if (rs.next()) {
                    profile = ProfileData(
                        login = rs.getString("login"),
                        email = rs.getString("email"),
                        role = rs.getString("role_name"),
                        firstName = rs.getString("first_name") ?: "",
                        lastName = rs.getString("last_name") ?: "",
                        middleName = rs.getString("middle_name") ?: "",
                        position = rs.getString("position") ?: "–",
                        department = rs.getString("department") ?: "–",
                        phone = rs.getString("phone") ?: "–",
                        avatarUrl = rs.getString("avatar_url") ?: ""
                    )
                }
                conn.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            withContext(Dispatchers.Main) {
                if (profile != null) {
                    displayProfileData(profile)
                } else {
                    // Если данные не загрузились, показываем базовую информацию
                    displayBasicInfo()
                }
            }
        }
    }

    private fun displayProfileData(profile: ProfileData) {
        val fullName = "${profile.lastName} ${profile.firstName} ${profile.middleName}".trim()
        binding.textFullName.text = if (fullName.isEmpty()) profile.login else fullName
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
        }
    }

    private fun displayBasicInfo() {
        val login = SessionManager.getUserLogin(requireContext())
        binding.textFullName.text = login
        binding.textLogin.text = "Логин: $login"
        binding.textPosition.text = "Должность не указана"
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
        val avatarUrl: String
    )
}