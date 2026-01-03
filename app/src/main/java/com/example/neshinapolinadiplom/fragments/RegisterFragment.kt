package com.example.neshinapolinadiplom.fragments
//РЕГИСТРАЦИЯ

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.findNavController
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.hashPassword
import com.example.neshinapolinadiplom.Database
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.DriverManager

class RegisterFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_register, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnRegister = view.findViewById<View>(R.id.btnRegister)
        val etLogin = view.findViewById<View>(R.id.editTextLogin) as com.google.android.material.textfield.TextInputEditText
        val etEmail = view.findViewById<View>(R.id.editTextEmail) as com.google.android.material.textfield.TextInputEditText
        val etPassword = view.findViewById<View>(R.id.editTextPassword) as com.google.android.material.textfield.TextInputEditText
        val etFirstName = view.findViewById<View>(R.id.editTextFirstName) as com.google.android.material.textfield.TextInputEditText
        val etLastName = view.findViewById<View>(R.id.editTextLastName) as com.google.android.material.textfield.TextInputEditText

        btnRegister.setOnClickListener {
            val login = etLogin.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()
            val firstName = etFirstName.text.toString().trim()
            val lastName = etLastName.text.toString().trim()

            if (login.isEmpty() || email.isEmpty() || password.isEmpty() || firstName.isEmpty() || lastName.isEmpty()) {
                Toast.makeText(requireContext(), "Заполните все поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val conn = DriverManager.getConnection(Database.URL, Database.USER, Database.PASS)
                    val stmt = conn.prepareStatement(
                        "INSERT INTO users (login, email, password_hash, first_name, last_name, role_id, avatar_url, is_active) VALUES (?, ?, ?, ?, ?, 4, ?, 1)"
                    )
                    stmt.setString(1, login)
                    stmt.setString(2, email)
                    stmt.setString(3, hashPassword(password))
                    stmt.setString(4, firstName)
                    stmt.setString(5, lastName)
                    stmt.setString(6, "https://via.placeholder.com/100") // заглушка аватара

                    val rows = stmt.executeUpdate()
                    conn.close()

                    withContext(Dispatchers.Main) {
                        if (rows > 0) {
                            Toast.makeText(requireContext(), "Регистрация успешна!", Toast.LENGTH_SHORT).show()
                            view.findNavController().popBackStack() // вернуться на экран входа
                        } else {
                            Toast.makeText(requireContext(), "Ошибка регистрации", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    withContext(Dispatchers.Main) {
                        Toast.makeText(requireContext(), "Ошибка подключения", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}