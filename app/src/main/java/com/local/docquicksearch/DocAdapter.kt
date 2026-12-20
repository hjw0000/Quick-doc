package com.local.docquicksearch

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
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
    private var highlightTokens: List<String> = emptyList()
    private val dateFmt = SimpleDateFormat("yy.MM.dd HH:mm", Locale.KOREA)

    fun submitList(newItems: List<DocItem>, tokensToHighlight: List<String> = emptyList()) {
        items = newItems
        highlightTokens = tokensToHighlight.filter { it.isNotEmpty() }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DocViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_document, parent, false)
        return DocViewHolder(view)
    }

    override fun onBindViewHolder(holder: DocViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class DocViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvBadge: TextView = itemView.findViewById(R.id.tvBadge)
        private val ivThumb: ImageView = itemView.findViewById(R.id.ivThumb)
        private val tvName: TextView = itemView.findViewById(R.id.tvName)
        private val tvFolder: TextView = itemView.findViewById(R.id.tvFolder)
        private val tvMeta: TextView = itemView.findViewById(R.id.tvMeta)
        private val tvSnippet: TextView = itemView.findViewById(R.id.tvSnippet)

        init {
            ivThumb.clipToOutline = true
        }

        fun bind(item: DocItem) {
            if (item.isImage) {
                tvBadge.visibility = View.GONE
                ivThumb.visibility = View.VISIBLE
                ThumbnailLoader.load(ivThumb, item.file)
                tvMeta.text = "${item.ext.uppercase(Locale.ROOT)}  ·  ${formatSize(item.sizeBytes)}  ·  ${dateFmt.format(Date(item.lastModified))}"
            } else {
                ivThumb.visibility = View.GONE
                ivThumb.tag = null
                ivThumb.setImageDrawable(null)
                tvBadge.visibility = View.VISIBLE

                tvBadge.text = item.ext.uppercase(Locale.ROOT)
                val colorRes = when (item.category) {
                    DocCategory.PDF -> R.color.badge_pdf
                    DocCategory.HWP -> R.color.badge_hwp
                    DocCategory.WORD -> R.color.badge_word
                    DocCategory.EXCEL -> R.color.badge_xls
                    DocCategory.PPT -> R.color.badge_ppt
                    else -> R.color.navy_primary
                }
                val bg = tvBadge.background.mutate()
                if (bg is GradientDrawable) {
                    bg.setColor(ContextCompat.getColor(itemView.context, colorRes))
                }
                tvMeta.text = "${formatSize(item.sizeBytes)}  ·  ${dateFmt.format(Date(item.lastModified))}"
            }

            tvName.text = item.name
            tvFolder.text = item.relativeFolder

            val snippet = item.bodySnippet
            if (!item.isImage && !snippet.isNullOrEmpty()) {
                tvSnippet.visibility = View.VISIBLE
                val prefix = if (item.bodyMatchStatus == IndexStatus.OK_PREVIEW.code) {
                    "[HWP 미리보기] "
                } else {
                    ""
                }
                val ssb = SpannableStringBuilder(prefix + snippet)
                if (prefix.isNotEmpty()) {
                    ssb.setSpan(
                        ForegroundColorSpan(ContextCompat.getColor(itemView.context, R.color.badge_hwp)),
                        0,
                        prefix.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    ssb.setSpan(
                        StyleSpan(Typeface.BOLD),
                        0,
                        prefix.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                val hlColor = ContextCompat.getColor(itemView.context, R.color.highlight_yellow)
                val darkColor = ContextCompat.getColor(itemView.context, R.color.text_primary)
                val fullLower = (prefix + snippet).lowercase(Locale.ROOT)
                val searchStartBase = prefix.length

                for (tok in highlightTokens) {
                    val tokLower = tok.lowercase(Locale.ROOT)
                    if (tokLower.isEmpty() || KoreanChosung.isChosungOnly(tokLower)) continue
                    var idx = fullLower.indexOf(tokLower, searchStartBase)
                    while (idx >= 0 && idx + tokLower.length <= ssb.length) {
                        ssb.setSpan(
                            BackgroundColorSpan(hlColor),
                            idx,
                            idx + tokLower.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        ssb.setSpan(
                            ForegroundColorSpan(darkColor),
                            idx,
                            idx + tokLower.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        ssb.setSpan(
                            StyleSpan(Typeface.BOLD),
                            idx,
                            idx + tokLower.length,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                        )
                        idx = fullLower.indexOf(tokLower, idx + tokLower.length)
                    }
                }
                tvSnippet.text = ssb
            } else {
                tvSnippet.visibility = View.GONE
                tvSnippet.text = ""
            }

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
