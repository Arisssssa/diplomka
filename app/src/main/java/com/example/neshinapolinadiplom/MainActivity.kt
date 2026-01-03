package com.example.neshinapolinadiplom

import android.content.Context.MODE_PRIVATE
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.neshinapolinadiplom.MenuList.*
import com.example.neshinapolinadiplom.databinding.ActivityMainBinding
import com.example.neshinapolinadiplom.fragments.LoginFragment
import com.example.neshinapolinadiplom.fragments.RegisterFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var isOnLoginScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Настройка обработчика кнопки "Назад"
        setupBackPressHandler()

        // Проверяем, есть ли активная сессия
        checkSessionAndNavigate()
    }

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentFragment = supportFragmentManager.findFragmentById(R.id.fragmentContainer)

                when (currentFragment) {
                    is RegisterFragment -> {
                        // Если на экране регистрации - возвращаемся на логин
                        showFragment(LoginFragment())
                    }
                    is LoginFragment -> {
                        // Если на экране входа - выходим из приложения
                        finish()
                    }
                    else -> {
                        // Для других фрагментов - стандартное поведение
                        if (supportFragmentManager.backStackEntryCount > 0) {
                            supportFragmentManager.popBackStack()
                        } else {
                            // Если стек пуст - сворачиваем приложение
                            moveTaskToBack(true)
                        }
                    }
                }
            }
        })
    }

    private fun checkSessionAndNavigate() {
        val prefs = getSharedPreferences("user_session", MODE_PRIVATE)
        val isLoggedIn = prefs.getBoolean("is_logged_in", false)
        val userId = prefs.getInt("user_id", -1)

        if (isLoggedIn && userId != -1) {
            // Пользователь уже вошел - показываем главный интерфейс
            showMainInterface()
            showFragment(HomeFragment())
            isOnLoginScreen = false
        } else {
            // Пользователь не авторизован - показываем экран входа
            showLoginFragment()
            isOnLoginScreen = true
        }
    }

    private fun showMainInterface() {
        binding.bottomNav.visibility = View.VISIBLE

        // Настройка нижней навигации
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> showFragment(HomeFragment())
                R.id.nav_orders -> showFragment(OrdersFragment())
                R.id.nav_products -> showFragment(ProductsFragment())
                R.id.nav_profile -> showFragment(ProfileFragment())
            }
            true
        }
    }

    private fun showLoginFragment() {
        binding.bottomNav.visibility = View.GONE
        showFragment(LoginFragment())
        isOnLoginScreen = true
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(null) // Добавляем в стек для возможности возврата
            .commit()

        // Обновляем флаг экрана логина
        isOnLoginScreen = fragment is LoginFragment
    }

    // Метод для перехода на регистрацию
    fun showRegisterFragment() {
        showFragment(RegisterFragment())
        isOnLoginScreen = false
    }

    // Метод для возврата на логин
    fun showLoginFromRegister() {
        // Удаляем регистрацию из стека
        supportFragmentManager.popBackStack()
        showFragment(LoginFragment())
        isOnLoginScreen = true
    }

    fun onLoginSuccess() {
        // Переход после успешного входа
        showMainInterface()
        showFragment(HomeFragment())
        isOnLoginScreen = false
    }

    fun onLogout() {
        // Выход из аккаунта
        getSharedPreferences("user_session", MODE_PRIVATE).edit().clear().apply()
        // Очищаем стек фрагментов
        supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        showLoginFragment()
        isOnLoginScreen = true
    }
}