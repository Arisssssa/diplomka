package com.example.neshinapolinadiplom

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.widget.ViewPager2
import com.example.neshinapolinadiplom.MenuList.HomeFragment
import com.example.neshinapolinadiplom.MenuList.OrdersFragment
import com.example.neshinapolinadiplom.MenuList.ProductsFragment
import com.example.neshinapolinadiplom.MenuList.ProfileFragment
import com.example.neshinapolinadiplom.databinding.ActivityMainBinding
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Проверяем, авторизован ли пользователь
        val prefs = getSharedPreferences("user_session", Context.MODE_PRIVATE)
        val isLoggedIn = prefs.getBoolean("is_logged_in", false)

        // Загружаем фрагмент профиля при старте (или Home)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, ProfileFragment())
                .commit()
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_orders -> OrdersFragment()
                R.id.nav_products -> ProductsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> ProfileFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit()
            true
        }
    }
}