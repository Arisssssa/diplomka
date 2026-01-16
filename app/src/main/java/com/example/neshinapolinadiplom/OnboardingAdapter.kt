package com.example.neshinapolinadiplom
//ПЕРЕХОД ПО СЛАЙДАМ

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.neshinapolinadiplom.fragments.Slide1Fragment
import com.example.neshinapolinadiplom.fragments.Slide2Fragment
import com.example.neshinapolinadiplom.fragments.Slide3Fragment
import com.example.neshinapolinadiplom.fragments.LoginFragment

class OnboardingAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {
    override fun getItemCount(): Int = 4

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> Slide1Fragment()
            1 -> Slide2Fragment()
            2 -> Slide3Fragment()
            3 -> LoginFragment()
            else -> Slide1Fragment()
        }
    }
}