package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.R
import java.text.NumberFormat
import java.util.Locale



class ProductSelectionAdapter(
    private var products: List<Product>,
    private val onAddToCart: (Product) -> Unit
) : RecyclerView.Adapter<ProductSelectionAdapter.ProductViewHolder>() {

    inner class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvProductName: TextView = itemView.findViewById(R.id.tvProductName)
        val tvProductCategory: TextView = itemView.findViewById(R.id.tvProductCategory)
        val tvProductPrice: TextView = itemView.findViewById(R.id.tvProductPrice)
        val tvProductStock: TextView = itemView.findViewById(R.id.tvProductStock)
        val btnAddToCart: Button = itemView.findViewById(R.id.btnAddToCart)

        init {
            btnAddToCart.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onAddToCart(products[position])
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product_selection, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))

        holder.tvProductName.text = product.name
        holder.tvProductCategory.text = "Категория: ${product.category}"
        holder.tvProductPrice.text = "${formatter.format(product.salePrice)} ₽/${product.unit}"
        holder.tvProductStock.text = "В наличии: ${product.stockQuantity} ${product.unit}"

        // Делаем кнопку неактивной, если товара нет в наличии
        holder.btnAddToCart.isEnabled = product.stockQuantity > 0
        holder.btnAddToCart.alpha = if (product.stockQuantity > 0) 1.0f else 0.5f
    }

    fun updateProducts(newProducts: List<Product>) {
        products = newProducts
        notifyDataSetChanged()
    }

    override fun getItemCount() = products.size
}