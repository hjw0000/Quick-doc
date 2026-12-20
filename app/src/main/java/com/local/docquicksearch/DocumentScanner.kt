package com.local.docquicksearch

import android.os.Environment
import java.io.File
import java.util.Locale

object DocumentScanner {
    val TARGET_EXTENSIONS = setOf("pdf", "hwp", "hwpx", "xlsx", "xls", "pptx")

    private val SKIP_DIRS = setOf(
        "Android",
        "LOST.DIR",
        ".thumbnails"
    )

    fun scanAllDocuments(): List<DocItem> {
        val root = Environment.getExternalStorageDirectory()
        if (!root.exists() || !root.canRead()) return emptyList()

        val rootPath = root.absolutePath
        val result = ArrayList<DocItem>(256)
        val stack = ArrayDeque<File>()
        stack.addLast(root)

        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                val name = child.name
                if (name.startsWith(".")) continue

                if (child.isDirectory) {
                    if (dir == root && name in SKIP_DIRS) continue
                    stack.addLast(child)
                } else {
                    val dotIdx = name.lastIndexOf('.')
                    if (dotIdx <= 0 || dotIdx == name.length - 1) continue
                    val ext = name.substring(dotIdx + 1).lowercase(Locale.ROOT)
                    if (ext !in TARGET_EXTENSIONS) continue

                    val parentPath = child.parent ?: rootPath
                    val relFolder = if (parentPath.startsWith(rootPath)) {
                        val sub = parentPath.removePrefix(rootPath).trimStart('/')
                        if (sub.isEmpty()) "내장 저장소" else sub
                    } else {
                        parentPath
                    }

                    val nameLower = name.lowercase(Locale.ROOT)
                    val category = when (ext) {
                        "pdf" -> DocCategory.PDF
                        "hwp", "hwpx" -> DocCategory.HWP
                        "xlsx", "xls" -> DocCategory.EXCEL
                        "pptx" -> DocCategory.PPT
                        else -> DocCategory.ALL
                    }

                    result.add(
                        DocItem(
                            file = child,
                            name = name,
                            nameLower = nameLower,
                            nameChosung = KoreanChosung.extract(name),
                            ext = ext,
                            category = category,
                            relativeFolder = relFolder,
                            folderLower = relFolder.lowercase(Locale.ROOT),
                            sizeBytes = child.length(),
                            lastModified = child.lastModified()
                        )
                    )
                }
            }
        }
        return result
    }

    fun getMimeType(ext: String): String {
        return when (ext.lowercase(Locale.ROOT)) {
            "pdf" -> "application/pdf"
            "hwp" -> "application/x-hwp"
            "hwpx" -> "application/hwp+zip"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            else -> "*/*"
        }
    }
}
