package com.local.docquicksearch

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.Locale

data class IndexProgress(
    val current: Int,
    val total: Int,
    val currentFileName: String
)

data class IndexRunSummary(
    val processedCount: Int,
    val unchangedCount: Int,
    val removedOrphans: Int,
    val cancelled: Boolean,
    val elapsedMs: Long,
    val stats: IndexStats,
    val dbSizeWarning: Boolean
)

/**
 * 사용자 선택형(Opt-in) 증분 본문 색인 매니저.
 * - 백그라운드 상시 감시 서비스 없음 (대기 배터리 소모 최소화)
 * - Dispatchers.IO.limitedParallelism(1) 단일 워커로 발열·메모리 피크 억제
 */
class IndexManager(private val context: Context) {

    companion object {
        private const val PREF_NAME = "doc_quick_search_prefs"
        private const val KEY_BODY_MODE = "body_mode_enabled"
        private const val KEY_INCLUDE_PDF = "include_pdf_in_index"
        private const val KEY_EXCLUDED_FOLDERS = "excluded_folders"
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val indexDispatcher = Dispatchers.IO.limitedParallelism(1)

    var isBodyModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_BODY_MODE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BODY_MODE, value).apply()
        }

    var isIncludePdf: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_PDF, true)
        set(value) {
            prefs.edit().putBoolean(KEY_INCLUDE_PDF, value).apply()
        }

    fun getExcludedFolders(): MutableSet<String> {
        val raw = prefs.getStringSet(KEY_EXCLUDED_FOLDERS, emptySet()) ?: emptySet()
        return raw.toMutableSet()
    }

    fun saveExcludedFolders(folders: Set<String>) {
        val cleaned = folders.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        prefs.edit().putStringSet(KEY_EXCLUDED_FOLDERS, cleaned).apply()
    }

    private fun isExcludedPath(item: DocItem, excludedLower: List<String>): Boolean {
        if (excludedLower.isEmpty()) return false
        val fullLower = item.file.absolutePath.lowercase(Locale.ROOT)
        return excludedLower.any { kw ->
            item.folderLower.contains(kw) || fullLower.contains(kw)
        }
    }

    suspend fun runIncrementalIndex(
        docItems: List<DocItem>,
        includePdf: Boolean,
        onProgress: suspend (IndexProgress) -> Unit
    ): IndexRunSummary = withContext(indexDispatcher) {
        val startMs = System.currentTimeMillis()
        val db = SearchIndexDb.getInstance(appContext)
        val existingMeta = db.getAllIndexedMeta()
        val excludedLower = getExcludedFolders().map { it.lowercase(Locale.ROOT) }

        val targetExts = if (includePdf) {
            TextExtractor.ALL_INDEX_EXTENSIONS
        } else {
            TextExtractor.BASE_INDEX_EXTENSIONS
        }

        // 1. 삭제·이동되거나 제외 폴더로 지정된 고아 레코드 자동 정리
        val validPaths = HashSet<String>(docItems.size)
        val eligibleItems = ArrayList<DocItem>()
        for (item in docItems) {
            if (item.ext !in TextExtractor.ALL_INDEX_EXTENSIONS) continue
            if (isExcludedPath(item, excludedLower)) continue
            validPaths.add(item.file.absolutePath)
            if (item.ext in targetExts) {
                eligibleItems.add(item)
            }
        }
        val orphans = existingMeta.keys.filter { it !in validPaths }
        if (orphans.isNotEmpty()) {
            db.deletePaths(orphans)
        }

        // 2. 증분 비교: 경로+용량+수정일시가 바뀌지 않은 파일은 건너뜀
        val pending = ArrayList<DocItem>()
        var unchanged = 0
        for (item in eligibleItems) {
            val path = item.file.absolutePath
            val meta = existingMeta[path]
            val needsPdfReindex = includePdf &&
                item.ext == "pdf" &&
                meta != null &&
                meta.status == IndexStatus.UNSUPPORTED.code

            if (meta != null &&
                meta.sizeBytes == item.sizeBytes &&
                meta.lastModified == item.lastModified &&
                !needsPdfReindex
            ) {
                unchanged++
            } else {
                pending.add(item)
            }
        }

        val total = pending.size
        var processed = 0
        var cancelled = false
        val ctx = currentCoroutineContext()

        for (i in 0 until total) {
            if (!ctx.isActive) {
                cancelled = true
                break
            }
            val item = pending[i]
            withContext(Dispatchers.Main) {
                onProgress(IndexProgress(i + 1, total, item.name))
            }

            val extract = TextExtractor.extract(
                context = appContext,
                file = item.file,
                ext = item.ext,
                includePdf = includePdf,
                isCancelled = { !ctx.isActive }
            )

            if (!ctx.isActive) {
                cancelled = true
                break
            }

            db.upsert(
                path = item.file.absolutePath,
                sizeBytes = item.sizeBytes,
                lastModified = item.lastModified,
                ext = item.ext,
                status = extract.status,
                bodyText = extract.text,
                indexedAt = System.currentTimeMillis()
            )
            processed++
            yield()
        }

        val stats = db.getStats()
        val approxBodyBytes = stats.totalBodyChars * 2L
        val warn = approxBodyBytes >= TextExtractor.MAX_DB_WARN_BYTES ||
            stats.dbFileBytes >= TextExtractor.MAX_DB_WARN_BYTES

        IndexRunSummary(
            processedCount = processed,
            unchangedCount = unchanged,
            removedOrphans = orphans.size,
            cancelled = cancelled,
            elapsedMs = System.currentTimeMillis() - startMs,
            stats = stats,
            dbSizeWarning = warn
        )
    }
}
