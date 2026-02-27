package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.Product
import java.io.File
import java.text.NumberFormat
import java.util.Locale

class ProductAdapter(
    private var products: List<Product>,
    private val onItemClick: (Product) -> Unit
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivImage: ImageView = itemView.findViewById(R.id.ivProductImage)
        val tvName: TextView = itemView.findViewById(R.id.tvProductName)
        val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)
        val tvPrice: TextView = itemView.findViewById(R.id.tvPrice)
        val tvStock: TextView = itemView.findViewById(R.id.tvStock)
        val btnAction: ImageView = itemView.findViewById(R.id.btnAction)
        val editOverlay: View = itemView.findViewById(R.id.editOverlay)

        init {
            itemView.setOnClickListener {
                onItemClick(products[adapterPosition])
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        val context = holder.itemView.context

        holder.tvName.text = product.name
        holder.tvCategory.text = product.categoryName ?: "Без категории"

        val stockText = when {
            product.stockQuantity <= 0 -> "Нет в наличии"
            product.stockQuantity < 10 -> "Осталось: ${product.stockQuantity}"
            else -> "В наличии"
        }
        holder.tvStock.text = stockText

        val stockColor = when {
            product.stockQuantity <= 0 -> R.color.error_red
            product.stockQuantity < 10 -> R.color.warning_orange
            else -> R.color.success_green
        }
        holder.tvStock.setBackgroundColor(ContextCompat.getColor(context, stockColor))

        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
        val formattedPrice = formatter.format(product.salePrice.toLong())
        holder.tvPrice.text = "$formattedPrice ₽"



        // Загрузка изображения
        loadProductImage(holder.ivImage, product)

        holder.btnAction.setOnClickListener {
            if (product.stockQuantity > 0) {
                Toast.makeText(context, "Добавлено в корзину: ${product.name}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Товара нет в наличии", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadProductImage(imageView: ImageView, product: Product) {
        val context = imageView.context

        val requestOptions = RequestOptions()
            .transform(RoundedCorners(12))
            .placeholder(R.drawable.placeholder_product)
            .error(R.drawable.placeholder_product)
            .centerCrop()

        when {
            // Если есть путь к файлу
            !product.imageUrl.isNullOrEmpty() -> {
                val imageFile = File(product.imageUrl)

                // Проверяем, существует ли файл
                if (imageFile.exists()) {
                    // Загружаем из файла
                    Glide.with(context)
                        .load(imageFile)
                        .apply(requestOptions)
                        .into(imageView)

                    android.util.Log.d("PRODUCT_IMAGE", "Загружаем из файла: ${product.imageUrl}")
                } else {
                    // Если файл не найден, пробуем загрузить как URL
                    Glide.with(context)
                        .load(product.imageUrl)
                        .apply(requestOptions)
                        .into(imageView)

                    android.util.Log.d("PRODUCT_IMAGE", "Загружаем как URL: ${product.imageUrl}")
                }
            }

            // Тестовые изображения по названию
            product.name.contains("Фитнес-браслет", ignoreCase = true) -> {
                Glide.with(context)
                    .load("https://picsum.photos/id/20/400/400")
                    .apply(requestOptions)
                    .into(imageView)
            }

            product.name.contains("Наушники", ignoreCase = true) -> {
                Glide.with(context)
                    .load("https://picsum.photos/id/26/400/400")
                    .apply(requestOptions)
                    .into(imageView)
            }

            product.name.contains("MacBook", ignoreCase = true) -> {
                Glide.with(context)
                    .load("https://picsum.photos/id/0/400/400")
                    .apply(requestOptions)
                    .into(imageView)
            }

            product.name.contains("Samsung", ignoreCase = true) -> {
                Glide.with(context)
                    .load("https://picsum.photos/id/1/400/400")
                    .apply(requestOptions)
                    .into(imageView)
            }

            else -> {
                // Заглушка по умолчанию
                imageView.setImageResource(R.drawable.placeholder_product)
            }
        }
    }

    fun updateProducts(newProducts: List<Product>) {
        this.products = newProducts
        notifyDataSetChanged()
    }

    override fun getItemCount() = products.size
}