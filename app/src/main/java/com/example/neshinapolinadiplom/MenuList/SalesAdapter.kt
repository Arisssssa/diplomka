package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.Sales
import java.text.SimpleDateFormat
import java.util.*

class SalesAdapter(
    private val sales: List<Sales>,
    private val onItemClick: (Sales) -> Unit,
    private val currentRoleId: Int
) : RecyclerView.Adapter<SalesAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_sale, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(sales[position])
    }

    override fun getItemCount() = sales.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textOrderNumber: TextView = itemView.findViewById(R.id.textOrderNumber)
        private val textCustomerName: TextView = itemView.findViewById(R.id.textCustomerName)
        private val textDate: TextView = itemView.findViewById(R.id.textDate)
        private val textAmount: TextView = itemView.findViewById(R.id.textAmount)
        private val textSeller: TextView = itemView.findViewById(R.id.textSeller)
        private val textItemsCount: TextView = itemView.findViewById(R.id.textItemsCount)

        fun bind(sale: Sales) {
            textOrderNumber.text = sale.orderNumber ?: "Без номера"
            textCustomerName.text = sale.customerName ?: "Клиент не указан"
            textDate.text = dateFormat.format(sale.saleDate)
            textAmount.text = "${sale.totalAmount} ₽"
            textSeller.text = sale.soldByName
            textItemsCount.text = "${sale.itemsCount} шт."

            // Подсветка способа оплаты
            when (sale.paymentMethod?.lowercase()) {
                "наличные" -> itemView.setBackgroundColor(0x1A4CAF50) // Зеленый
                "карта" -> itemView.setBackgroundColor(0x1A2196F3) // Синий
                else -> itemView.setBackgroundColor(0x1A9E9E9E) // Серый
            }

            itemView.setOnClickListener {
                onItemClick(sale)
            }
        }
    }
}