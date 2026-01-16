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

class CategoryDropdownAdapter(private var categories: List<Category>) :
    RecyclerView.Adapter<CategoryDropdownAdapter.CategoryViewHolder>() {

    inner class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivImage: ImageView = itemView.findViewById(R.id.ivCategoryImage)
        val tvName: TextView = itemView.findViewById(R.id.tvCategoryName)
        val rootView: View = itemView.findViewById(R.id.categoryItemRoot)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category_dropdown, parent, false)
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
                .error(R.color.placeholder_gray)
                .into(holder.ivImage)
        } else {
            holder.ivImage.setBackgroundColor(
                context.resources.getColor(R.color.placeholder_gray)
            )
        }

        // Обработчик клика
        holder.rootView.setOnClickListener {
            onCategoryClick?.invoke(category)
        }
    }

    var onCategoryClick: ((Category) -> Unit)? = null

    fun updateCategories(newCategories: List<Category>) {
        this.categories = newCategories
        notifyDataSetChanged()
    }

    override fun getItemCount() = categories.size
}