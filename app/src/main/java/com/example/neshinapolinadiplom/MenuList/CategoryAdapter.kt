package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.R

class CategoryAdapter(
    private val categories: List<CategoriesFragment.Category>,
    private val onItemClick: (CategoriesFragment.Category) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(categories[position])
    }

    override fun getItemCount() = categories.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageCategory: ImageView = itemView.findViewById(R.id.imageCategory)
        private val textCategoryName: TextView = itemView.findViewById(R.id.textCategoryName)

        fun bind(category: CategoriesFragment.Category) {
            textCategoryName.text = category.name

            // Загрузка изображения
            if (!category.imageUrl.isNullOrEmpty()) {
                Glide.with(itemView.context)
                    .load(category.imageUrl)
                    .placeholder(R.drawable.placeholder_category)
                    .error(R.drawable.placeholder_category)
                    .centerCrop()
                    .into(imageCategory)
            } else {
                imageCategory.setImageResource(R.drawable.placeholder_category)
            }

            // ВАЖНО: клик устанавливается на ВСЮ itemView, а не на отдельные элементы
            // Это значит что клик по любому месту карточки (фото, текст, фон) сработает
            itemView.setOnClickListener {
                onItemClick(category)
            }
        }
    }
}