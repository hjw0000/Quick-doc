package com.local.docquicksearch

import android.os.Environment
import java.io.File
import java.util.Locale

object DocumentScanner {
    val DOC_EXTENSIONS = setOf(
        "pdf",
        "hwp", "hwpx",
        "doc", "docx", "rtf", "odt", "gdoc",
        "xlsx", "xls", "xlsm", "csv", "ods", "gsheet",
        "pptx", "ppt", "odp", "gslides"
    )

    val IMG_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp"
    )

    private val SKIP_DIRS = setOf(
        "Android",
        "LOST.DIR",
        ".thumbnails"
    )

    fun scanDocuments(): List<DocItem> = scanByExtensions(DOC_EXTENSIONS, isImageMode = false)

    fun scanImages(): List<DocItem> = scanByExtensions(IMG_EXTENSIONS, isImageMode = true)

    private fun scanByExtensions(targetExts: Set<String>, isImageMode: Boolean): List<DocItem> {
        val root = Environment.getExternalStorageDirectory()
        if (!root.exists() || !root.canRead()) return emptyList()

        val rootPath = root.absolutePath
        val result = ArrayList<DocItem>(if (isImageMode) 512 else 256)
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
                    if (ext !in targetExts) continue

                    val parentPath = child.parent ?: rootPath
                    val relFolder = if (parentPath.startsWith(rootPath)) {
                        val sub = parentPath.removePrefix(rootPath).trimStart('/')
                        if (sub.isEmpty()) "내장 저장소" else sub
                    } else {
                        parentPath
                    }

                    val nameLower = name.lowercase(Locale.ROOT)
                    val category = if (isImageMode) {
                        when (ext) {
                            "jpg", "jpeg" -> DocCategory.IMG_JPG
                            "png" -> DocCategory.IMG_PNG
                            else -> DocCategory.IMG_OTHER
                        }
                    } else {
                        when (ext) {
                            "pdf" -> DocCategory.PDF
                            "hwp", "hwpx" -> DocCategory.HWP
                            "doc", "docx", "rtf", "odt", "gdoc" -> DocCategory.WORD
                            "xlsx", "xls", "xlsm", "csv", "ods", "gsheet" -> DocCategory.EXCEL
                            "pptx", "ppt", "odp", "gslides" -> DocCategory.PPT
                            else -> DocCategory.ALL
                        }
                    }

                    result.add(
                        DocItem(
                            file = child,
                            name = name,
                            nameLower = nameLower,
                            nameChosung = KoreanChosung.extract(name),
                            ext = ext,
                            category = category,
                            isImage = isImageMode,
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
            "hwpx" -> "application/vnd.hancom.hwpx"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "rtf" -> "application/rtf"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "xlsm" -> "application/vnd.ms-excel.sheet.macroEnabled.12"
            "csv" -> "text/csv"
            "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "odp" -> "application/vnd.oasis.opendocument.presentation"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            else -> "*/*"
        }
    }
}
