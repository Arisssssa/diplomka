package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.SessionManager
import com.google.android.material.button.MaterialButton
import java.io.File

class CategoryAdapter(
    private var categories: List<CategoriesFragment.Category>,
    private val onEditClick: (CategoriesFragment.Category) -> Unit,
    private val onDeleteClick: (CategoriesFragment.Category) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.ViewHolder>() {

    private var currentRoleId = -1

    fun setRoleId(roleId: Int) {
        currentRoleId = roleId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(categories[position])
    }

    override fun getItemCount() = categories.size

    fun updateList(newCategories: List<CategoriesFragment.Category>) {
        categories = newCategories
        notifyDataSetChanged()
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageCategory: ImageView = itemView.findViewById(R.id.imageCategory)
        private val textCategoryName: TextView = itemView.findViewById(R.id.textCategoryName)
        private val actionButtons: ViewGroup = itemView.findViewById(R.id.actionButtons)
        private val btnEdit: MaterialButton = itemView.findViewById(R.id.btnEdit)
        private val btnDelete: MaterialButton = itemView.findViewById(R.id.btnDelete)

        fun bind(category: CategoriesFragment.Category) {
            textCategoryName.text = category.name

            // Загрузка изображения
            if (!category.imageUrl.isNullOrEmpty()) {
                val file = File(category.imageUrl)
                if (file.exists()) {
                    Glide.with(itemView.context)
                        .load(file)
                        .placeholder(R.drawable.placeholder_category)
                        .error(R.drawable.placeholder_category)
                        .centerCrop()
                        .into(imageCategory)
                } else {
                    Glide.with(itemView.context)
                        .load(category.imageUrl)
                        .placeholder(R.drawable.placeholder_category)
                        .error(R.drawable.placeholder_category)
                        .centerCrop()
                        .into(imageCategory)
                }
            } else {
                imageCategory.setImageResource(R.drawable.placeholder_category)
            }

            // Для ролей 1 и 3 (админ и менеджер) показываем кнопки
            if (currentRoleId == 1 || currentRoleId == 3) {
                actionButtons.visibility = View.VISIBLE

                btnEdit.setOnClickListener {
                    onEditClick(category)
                }

                btnDelete.setOnClickListener {
                    onDeleteClick(category)
                }
            } else {
                actionButtons.visibility = View.GONE
            }

            // Клик по названию - показываем информацию
            textCategoryName.setOnClickListener {
                Toast.makeText(
                    itemView.context,
                    "📁 ${category.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }

            // Клик по изображению - тоже показывает информацию
            imageCategory.setOnClickListener {
                Toast.makeText(
                    itemView.context,
                    "📁 ${category.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}