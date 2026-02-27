package com.example.neshinapolinadiplom.MenuList

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.neshinapolinadiplom.R
import com.example.neshinapolinadiplom.model.Order
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderAdapter(
    private var orders: List<Order>,
    private val onItemClick: (Order) -> Unit,
    private val onCancelClick: ((Order) -> Unit)? = null,
    private val roleId: Int
) : RecyclerView.Adapter<OrderAdapter.OrderViewHolder>() {

    inner class OrderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardOrder: CardView = itemView.findViewById(R.id.cardOrder)
        val tvOrderNumber: TextView = itemView.findViewById(R.id.tvOrderNumber)
        val tvCustomerInfo: TextView = itemView.findViewById(R.id.tvCustomerInfo)
        val tvCreatedBy: TextView = itemView.findViewById(R.id.tvCreatedBy)
        val tvAssignedTo: TextView = itemView.findViewById(R.id.tvAssignedTo)
        val tvOrderDate: TextView = itemView.findViewById(R.id.tvOrderDate)
        val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
        val tvItemsCount: TextView = itemView.findViewById(R.id.tvItemsCount)
        val tvTotalAmount: TextView = itemView.findViewById(R.id.tvTotalAmount)
        val btnCancelOrder: Button = itemView.findViewById(R.id.btnCancelOrder)

        init {
            itemView.setOnClickListener {
                onItemClick(orders[adapterPosition])
            }

            btnCancelOrder.setOnClickListener {
                onCancelClick?.invoke(orders[adapterPosition])
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_order, parent, false)
        return OrderViewHolder(view)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        val order = orders[position]
        val context = holder.itemView.context

        holder.tvOrderNumber.text = order.orderNumber
        holder.tvItemsCount.text = "Товаров: ${order.items.size}"

        // Информация о клиенте
        val customerInfo = StringBuilder()
        if (!order.customerName.isNullOrEmpty()) {
            customerInfo.append(order.customerName)
        }
        if (!order.customerPhone.isNullOrEmpty()) {
            if (customerInfo.isNotEmpty()) customerInfo.append(" • ")
            customerInfo.append(order.customerPhone)
        }
        holder.tvCustomerInfo.text = if (customerInfo.isNotEmpty()) customerInfo.toString() else "Клиент не указан"

        // Форматирование даты
        try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val outputFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru"))
            val date = inputFormat.parse(order.createdAt)
            holder.tvOrderDate.text = outputFormat.format(date ?: Date())
        } catch (e: Exception) {
            holder.tvOrderDate.text = order.createdAt
        }

        // Форматирование суммы
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
        holder.tvTotalAmount.text = "${formatter.format(order.totalAmount.toLong())} ₽"

        // Статус заказа
        val statusText = when (order.status.lowercase()) {
            "новый" -> "Новый"
            "в обработке" -> "В обработке"
            "подтвержден" -> "Подтвержден"
            "доставлен" -> "Доставлен"
            "отменен" -> "Отменен"
            else -> order.status
        }
        holder.tvStatus.text = statusText

        // Цвет статуса
        val statusColor = when (order.status.lowercase()) {
            "новый" -> R.color.warning_orange
            "подтвержден" -> R.color.success_green
            "доставлен" -> R.color.success_green
            "отменен" -> R.color.error_red
            else -> R.color.text_secondary
        }
        holder.tvStatus.setTextColor(ContextCompat.getColor(context, statusColor))

        // Показываем кнопку отмены для ролей 1 и 3, если заказ можно отменить
        val canCancel = (roleId == 1 || roleId == 3) &&
                order.status.lowercase() !in listOf("доставлен", "отменен")

        if (canCancel) {
            holder.btnCancelOrder.visibility = View.VISIBLE
        } else {
            holder.btnCancelOrder.visibility = View.GONE
        }

        // Для разных ролей показываем разную информацию
        when (roleId) {
            4 -> {
                // Обычный пользователь - видит только базовую информацию
                holder.tvCreatedBy.visibility = View.GONE
                holder.tvAssignedTo.visibility = View.GONE
            }
            else -> {
                // Админ/менеджер - видит полную информацию
                holder.tvCreatedBy.visibility = View.VISIBLE
                holder.tvAssignedTo.visibility = View.VISIBLE

                holder.tvCreatedBy.text = "Создал: ${order.createdByName}"
                holder.tvAssignedTo.text = if (order.assignedToName != null) {
                    "Ответственный: ${order.assignedToName}"
                } else {
                    "Ответственный: не назначен"
                }
            }
        }
    }

    fun updateOrders(newOrders: List<Order>) {
        this.orders = newOrders
        notifyDataSetChanged()
    }

    override fun getItemCount() = orders.size
}