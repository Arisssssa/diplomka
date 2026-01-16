package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.Category

class CategoryAdapter(private var categories: List<Category>) :
    RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder>() {

    private var selectedCategoryId: Int? = null

    inner class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivImage: ImageView = itemView.findViewById(R.id.ivCategoryImage)
        val tvName: TextView = itemView.findViewById(R.id.tvCategoryName)
        val cardView: com.google.android.material.card.MaterialCardView = itemView as com.google.android.material.card.MaterialCardView

        init {
            itemView.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val category = categories[position]
                    selectedCategoryId = if (selectedCategoryId == category.id) {
                        null // Снимаем выбор
                    } else {
                        category.id
                    }
                    notifyDataSetChanged()
                    onCategoryClick?.invoke(selectedCategoryId)
                }
            }
        }
    }

    var onCategoryClick: ((Int?) -> Unit)? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return CategoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = categories[position]
        val context = holder.itemView.context

        // Устанавливаем название категории
        holder.tvName.text = category.name

        // Загружаем изображение категории
        if (!category.imageUrl.isNullOrEmpty()) {
            Glide.with(context)
                .load(category.imageUrl)
                .apply(RequestOptions.circleCropTransform())
                .placeholder(R.color.placeholder_gray)
                .into(holder.ivImage)
        }

        // Подсвечиваем выбранную категорию
        val isSelected = selectedCategoryId == category.id
        holder.cardView.strokeWidth = if (isSelected) 2 else 0
        holder.cardView.strokeColor = if (isSelected) {
            context.resources.getColor(R.color.accent_orange)
        } else {
            context.resources.getColor(android.R.color.transparent)
        }
    }

    fun updateCategories(newCategories: List<Category>) {
        this.categories = newCategories
        notifyDataSetChanged()
    }

    fun setSelectedCategory(categoryId: Int?) {
        selectedCategoryId = categoryId
        notifyDataSetChanged()
    }

    override fun getItemCount() = categories.size
}