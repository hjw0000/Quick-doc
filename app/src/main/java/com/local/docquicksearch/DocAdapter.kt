package com.local.docquicksearch

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DocAdapter(
    private val onClick: (DocItem) -> Unit,
    private val onLongClick: (DocItem) -> Unit
) : RecyclerView.Adapter<DocAdapter.DocViewHolder>() {

    private var items: List<DocItem> = emptyList()
    private val dateFmt = SimpleDateFormat("yy.MM.dd HH:mm", Locale.KOREA)

    fun submitList(newItems: List<DocItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DocViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_document, parent, false)
        return DocViewHolder(view)
    }

    override fun onBindViewHolder(holder: DocViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item)
    }

    override fun getItemCount(): Int = items.size

    inner class DocViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvBadge: TextView = itemView.findViewById(R.id.tvBadge)
        private val tvName: TextView = itemView.findViewById(R.id.tvName)
        private val tvFolder: TextView = itemView.findViewById(R.id.tvFolder)
        private val tvMeta: TextView = itemView.findViewById(R.id.tvMeta)

        fun bind(item: DocItem) {
            tvBadge.text = item.ext.uppercase(Locale.ROOT)
            val colorRes = when (item.category) {
                DocCategory.PDF -> R.color.badge_pdf
                DocCategory.HWP -> R.color.badge_hwp
                DocCategory.EXCEL -> R.color.badge_xls
                DocCategory.PPT -> R.color.badge_ppt
                DocCategory.ALL -> R.color.navy_primary
            }
            val bg = tvBadge.background.mutate()
            if (bg is GradientDrawable) {
                bg.setColor(ContextCompat.getColor(itemView.context, colorRes))
            }

            tvName.text = item.name
            tvFolder.text = item.relativeFolder
            tvMeta.text = "${formatSize(item.sizeBytes)}  ·  ${dateFmt.format(Date(item.lastModified))}"

            itemView.setOnClickListener { onClick(item) }
            itemView.setOnLongClickListener {
                onLongClick(item)
                true
            }
        }
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
