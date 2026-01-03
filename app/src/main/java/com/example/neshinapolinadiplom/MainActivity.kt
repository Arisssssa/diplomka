package com.example.neshinapolinadiplom

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.neshinapolinadiplom.MenuList.HomeFragment
import com.example.neshinapolinadiplom.MenuList.OrdersFragment
import com.example.neshinapolinadiplom.MenuList.ProductsFragment
import com.example.neshinapolinadiplom.MenuList.ProfileFragment
import com.example.neshinapolinadiplom.databinding.ActivityMainBinding
import com.example.neshinapolinadiplom.fragments.LoginFragment
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Проверяем сессию при запуске
        checkSessionAndNavigate()
    }

    private fun checkSessionAndNavigate() {
        lifecycleScope.launch {
            // Проверяем валидность сессии
            val isValid = SessionManager.validateSession(this@MainActivity)

            if (isValid && SessionManager.isLoggedIn(this@MainActivity)) {
                // Пользователь уже вошел - показываем главный интерфейс
                showMainInterface()
            } else {
                // Пользователь не авторизован или сессия невалидна
                SessionManager.clearSession(this@MainActivity)
                showLoginFragment()
            }
        }
    }

    private fun showMainInterface() {
        binding.bottomNav.visibility = View.VISIBLE

        // Если нет текущего фрагмента, показываем HomeFragment
        if (supportFragmentManager.findFragmentById(R.id.fragmentContainer) == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, HomeFragment())
                .commitNow()
        }

        // Настройка навигации
        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_orders -> OrdersFragment()
                R.id.nav_products -> ProductsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit()
            true
        }

        // Устанавливаем выбранный пункт навигации
        binding.bottomNav.selectedItemId = R.id.nav_home
    }

    private fun showLoginFragment() {
        binding.bottomNav.visibility = View.GONE
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, LoginFragment())
            .commitNow()
    }

    fun onLoginSuccess() {
        // Переход после успешного входа
        showMainInterface()
    }

    fun onLogout() {
        // Выход из аккаунта
        supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        showLoginFragment()
    }

    override fun onBackPressed() {
        // Обработка кнопки "Назад"
        val currentFragment = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        if (currentFragment is LoginFragment) {
            // Если на экране входа - выходим из приложения
            finish()
        } else {
            super.onBackPressed()
        }
    }
}