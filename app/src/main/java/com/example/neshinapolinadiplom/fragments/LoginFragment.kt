package com.example.neshinapolinadiplom.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.Database
import com.example.neshinapolinadiplom.MainActivity
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.example.neshinapolinadiplom.hashPassword
import com.example.neshinapolinadiplom.databinding.FragmentLoginBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.DriverManager

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.buttonLogin.setOnClickListener {
            val login = binding.editTextLogin.text.toString().trim()
            val password = binding.editTextPassword.text.toString()

            if (login.isEmpty() || password.isEmpty()) {
                showSnackbar("Введите логин и пароль")
                return@setOnClickListener
            }

            binding.buttonLogin.isEnabled = false
          //  binding.progressBar.visibility = View.VISIBLE

            lifecycleScope.launch(Dispatchers.IO) {
                var success = false
                var userId = -1
                var roleId = -1
                var userLogin = ""
                var email = ""

                try {
                    val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                    val stmt = conn.prepareStatement(
                        "SELECT id, password_hash, role_id, login, email FROM users WHERE login = ? OR email = ?"
                    )
                    stmt.setString(1, login)
                    stmt.setString(2, login)
                    val rs = stmt.executeQuery()

                    if (rs.next()) {
                        val storedHash = rs.getString("password_hash")
                        if (hashPassword(password) == storedHash) {
                            success = true
                            userId = rs.getInt("id")
                            roleId = rs.getInt("role_id")
                            userLogin = rs.getString("login")
                            email = rs.getString("email") ?: ""
                        }
                    }
                    conn.close()
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                withContext(Dispatchers.Main) {
                    binding.buttonLogin.isEnabled = true
                   // binding.progressBar.visibility = View.GONE

                    if (success) {
                        // Сохраняем сессию
                        requireContext().let { context ->
                            SessionManager.saveSession(
                                context = context,
                                userId = userId,
                                roleId = roleId,
                                login = userLogin,
                                email = email
                            )
                        }

                        // Переходим в основное приложение
                        (activity as? MainActivity)?.onLoginSuccess()
                    } else {
                        showSnackbar("Неверный логин или пароль")
                    }
                }
            }
        }
    }

    private fun showSnackbar(message: String) {
        // Используем Snackbar вместо Toast для избежания лимита
        view?.let {
            Snackbar.make(it, message, Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}