package com.local.docquicksearch

import java.io.File

enum class SearchMode {
    DOCUMENT, IMAGE
}

enum class DocCategory {
    ALL, PDF, HWP, WORD, EXCEL, PPT,
    IMG_ALL, IMG_JPG, IMG_PNG, IMG_OTHER
}

enum class SortOrder(val label: String) {
    DATE_DESC("최신순 ▾"),
    NAME_ASC("이름순 ▾"),
    SIZE_DESC("용량순 ▾")
}

data class DocItem(
    val file: File,
    val name: String,
    val nameLower: String,
    val nameChosung: String,
    val ext: String,
    val category: DocCategory,
    val isImage: Boolean,
    val relativeFolder: String,
    val folderLower: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val bodySnippet: String? = null,
    val bodyMatchStatus: String? = null
)
