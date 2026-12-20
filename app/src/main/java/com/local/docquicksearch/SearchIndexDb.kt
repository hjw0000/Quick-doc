package com.local.docquicksearch

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.util.Locale

data class IndexedMeta(
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val status: String
)

data class IndexStats(
    val totalRows: Int = 0,
    val okCount: Int = 0,
    val okPreviewCount: Int = 0,
    val emptyScanCount: Int = 0,
    val encryptedCount: Int = 0,
    val tooLargeCount: Int = 0,
    val unsupportedCount: Int = 0,
    val errorCount: Int = 0,
    val dbFileBytes: Long = 0L,
    val totalBodyChars: Long = 0L,
    val lastIndexedAt: Long = 0L
)

data class SnippetInfo(
    val status: String,
    val snippet: String
)

/**
 * 로컬 전용 본문 색인 DB (SQLite FTS4 unicode61 + Korean LIKE 하이브리드).
 * - Android 8.0+(minSdk 26) 전 기기 호환
 * - Opt-in 원칙: DB 파일이 없을 때는 자동 생성하지 않음
 */
class SearchIndexDb private constructor(private val appContext: Context) :
    SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "doc_body_index.db"
        private const val DB_VERSION = 1

        private val FTS_RESERVED = setOf("AND", "OR", "NOT", "NEAR")

        @Volatile
        private var instance: SearchIndexDb? = null

        fun getInstance(context: Context): SearchIndexDb {
            return instance ?: synchronized(this) {
                instance ?: SearchIndexDb(context.applicationContext).also { instance = it }
            }
        }

        fun hasDbFile(context: Context): Boolean {
            val f = context.getDatabasePath(DB_NAME)
            return f.exists() && f.length() > 0L
        }

        fun deleteDatabaseFile(context: Context): Boolean {
            synchronized(this) {
                try {
                    instance?.close()
                } catch (_: Throwable) {
                }
                instance = null
                return context.applicationContext.deleteDatabase(DB_NAME)
            }
        }

        fun getDiskUsageBytes(context: Context): Long {
            val base = context.getDatabasePath(DB_NAME)
            if (!base.exists()) return 0L
            val wal = File(base.absolutePath + "-wal")
            val shm = File(base.absolutePath + "-shm")
            return base.length() +
                (if (wal.exists()) wal.length() else 0L) +
                (if (shm.exists()) shm.length() else 0L)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS doc_index (
                path TEXT PRIMARY KEY,
                size_bytes INTEGER NOT NULL,
                last_modified INTEGER NOT NULL,
                ext TEXT NOT NULL,
                status TEXT NOT NULL,
                body_len INTEGER NOT NULL,
                body_text TEXT NOT NULL,
                indexed_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_doc_status ON doc_index(status)")
        try {
            db.execSQL(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS doc_fts USING fts4(
                    path,
                    body_text,
                    tokenize=unicode61
                )
                """.trimIndent()
            )
        } catch (_: Throwable) {
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS doc_fts USING fts4(path, body_text)"
            )
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 향후 스키마 변경 시 안전 재생성 가능
    }

    fun getAllIndexedMeta(): HashMap<String, IndexedMeta> {
        val map = HashMap<String, IndexedMeta>()
        readableDatabase.rawQuery(
            "SELECT path, size_bytes, last_modified, status FROM doc_index",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val p = c.getString(0)
                map[p] = IndexedMeta(p, c.getLong(1), c.getLong(2), c.getString(3))
            }
        }
        return map
    }

    fun upsert(
        path: String,
        sizeBytes: Long,
        lastModified: Long,
        ext: String,
        status: IndexStatus,
        bodyText: String,
        indexedAt: Long
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put("path", path)
                put("size_bytes", sizeBytes)
                put("last_modified", lastModified)
                put("ext", ext)
                put("status", status.code)
                put("body_len", bodyText.length)
                put("body_text", bodyText)
                put("indexed_at", indexedAt)
            }
            db.insertWithOnConflict("doc_index", null, cv, SQLiteDatabase.CONFLICT_REPLACE)

            db.delete("doc_fts", "path = ?", arrayOf(path))
            if (bodyText.isNotEmpty()) {
                val ftsCv = ContentValues().apply {
                    put("path", path)
                    put("body_text", bodyText)
                }
                db.insert("doc_fts", null, ftsCv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deletePaths(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val db = writableDatabase
        val chunks = paths.toList().chunked(400)
        db.beginTransaction()
        try {
            for (chunk in chunks) {
                val placeholders = chunk.joinToString(",") { "?" }
                val args = chunk.toTypedArray()
                db.execSQL("DELETE FROM doc_index WHERE path IN ($placeholders)", args)
                db.execSQL("DELETE FROM doc_fts WHERE path IN ($placeholders)", args)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getStats(): IndexStats {
        if (!hasDbFile(appContext)) return IndexStats()
        var total = 0
        var ok = 0
        var okPreview = 0
        var emptyScan = 0
        var encrypted = 0
        var tooLarge = 0
        var unsupported = 0
        var error = 0
        var totalChars = 0L
        var lastAt = 0L

        readableDatabase.rawQuery(
            "SELECT status, COUNT(*), COALESCE(SUM(body_len), 0), COALESCE(MAX(indexed_at), 0) FROM doc_index GROUP BY status",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val st = c.getString(0)
                val cnt = c.getInt(1)
                val chars = c.getLong(2)
                val mx = c.getLong(3)
                total += cnt
                totalChars += chars
                if (mx > lastAt) lastAt = mx
                when (IndexStatus.fromCode(st)) {
                    IndexStatus.OK -> ok += cnt
                    IndexStatus.OK_PREVIEW -> okPreview += cnt
                    IndexStatus.EMPTY_SCAN -> emptyScan += cnt
                    IndexStatus.ENCRYPTED -> encrypted += cnt
                    IndexStatus.TOO_LARGE -> tooLarge += cnt
                    IndexStatus.UNSUPPORTED -> unsupported += cnt
                    IndexStatus.ERROR -> error += cnt
                }
            }
        }
        return IndexStats(
            totalRows = total,
            okCount = ok,
            okPreviewCount = okPreview,
            emptyScanCount = emptyScan,
            encryptedCount = encrypted,
            tooLargeCount = tooLarge,
            unsupportedCount = unsupported,
            errorCount = error,
            dbFileBytes = getDiskUsageBytes(appContext),
            totalBodyChars = totalChars,
            lastIndexedAt = lastAt
        )
    }

    /**
     * 단일 키워드 하이브리드 본문 검색:
     * - 3자 이상 순수 한글/영숫자 단어: FTS4 prefix MATCH + LIKE 보완
     * - 2자 이하 한국어 단어(예: 예산, 안전, 감사) 또는 특수문자 포함: LIKE 직접 검색
     */
    fun queryTokenPaths(token: String): Set<String> {
        val trimmed = token.trim()
        if (trimmed.isEmpty() || !hasDbFile(appContext)) return emptySet()

        val result = HashSet<String>()
        val db = readableDatabase

        val isCleanWord = trimmed.length >= 3 &&
            trimmed.all { it.isLetterOrDigit() || it in '가'..'힣' } &&
            trimmed.uppercase(Locale.ROOT) !in FTS_RESERVED

        if (isCleanWord) {
            try {
                // FTS4 prefix wildcard는 따옴표 밖에 위치해야 정상 동작
                db.rawQuery(
                    "SELECT path FROM doc_fts WHERE body_text MATCH ?",
                    arrayOf("$trimmed*")
                ).use { c ->
                    while (c.moveToNext()) result.add(c.getString(0))
                }
            } catch (_: Throwable) {
            }
        }

        // 복합어(예: 노인무임수송) 및 2글자 이하 핵심어 누락 방지를 위한 LIKE 보완 검색
        val escaped = escapeLike(trimmed)
        db.rawQuery(
            "SELECT path FROM doc_index WHERE body_len > 0 AND body_text LIKE ? ESCAPE '\\'",
            arrayOf("%$escaped%")
        ).use { c ->
            while (c.moveToNext()) result.add(c.getString(0))
        }
        return result
    }

    /**
     * 최종 정렬된 상위 결과에 대해서만 본문 미리보기 스니펫(앞 30자 ~ 뒤 50자) 생성.
     */
    fun fetchSnippets(paths: List<String>, queryTokens: List<String>): Map<String, SnippetInfo> {
        if (paths.isEmpty() || queryTokens.isEmpty() || !hasDbFile(appContext)) return emptyMap()
        val nonChosung = queryTokens
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() && !KoreanChosung.isChosungOnly(it) }
        if (nonChosung.isEmpty()) return emptyMap()

        val result = HashMap<String, SnippetInfo>(paths.size)
        val db = readableDatabase
        for (chunk in paths.chunked(200)) {
            val placeholders = chunk.joinToString(",") { "?" }
            db.rawQuery(
                "SELECT path, status, body_text FROM doc_index WHERE body_len > 0 AND path IN ($placeholders)",
                chunk.toTypedArray()
            ).use { c ->
                while (c.moveToNext()) {
                    val path = c.getString(0)
                    val status = c.getString(1)
                    val body = c.getString(2)
                    val snippet = buildSnippet(body, nonChosung)
                    if (snippet != null) {
                        result[path] = SnippetInfo(status, snippet)
                    }
                }
            }
        }
        return result
    }

    private fun buildSnippet(body: String, tokensLower: List<String>): String? {
        val bodyLower = body.lowercase(Locale.ROOT)
        var bestIdx = -1
        var bestLen = 0
        for (tok in tokensLower) {
            val idx = bodyLower.indexOf(tok)
            if (idx >= 0 && (bestIdx < 0 || idx < bestIdx)) {
                bestIdx = idx
                bestLen = tok.length
            }
        }
        if (bestIdx < 0) return null

        val start = (bestIdx - 30).coerceAtLeast(0)
        val end = (bestIdx + bestLen + 50).coerceAtMost(body.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < body.length) "…" else ""
        return prefix + body.substring(start, end).trim() + suffix
    }

    private fun escapeLike(s: String): String {
        return s.replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }
}
