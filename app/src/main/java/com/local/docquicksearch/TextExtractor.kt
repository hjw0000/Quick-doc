package com.local.docquicksearch

import android.content.Context
import java.io.File
import java.io.InputStream
import java.util.Locale

enum class IndexStatus(val code: String, val label: String) {
    OK("OK", "본문 색인"),
    OK_PREVIEW("OK_PREVIEW", "HWP 미리보기"),
    EMPTY_SCAN("EMPTY_SCAN", "텍스트 없음(스캔)"),
    ENCRYPTED("ENCRYPTED", "암호·배포용"),
    TOO_LARGE("TOO_LARGE", "15MB 초과"),
    UNSUPPORTED("UNSUPPORTED", "미지원"),
    ERROR("ERROR", "오류");

    companion object {
        fun fromCode(code: String): IndexStatus {
            return values().firstOrNull { it.code == code } ?: ERROR
        }
    }
}

data class ExtractResult(
    val status: IndexStatus,
    val text: String
)

object TextExtractor {
    const val MAX_FILE_BYTES: Long = 15L * 1024L * 1024L      // 15 MB
    const val MAX_TEXT_CHARS: Int = 50_000                    // 문서당 최대 5만 자
    const val MAX_STREAM_BYTES: Int = 8 * 1024 * 1024         // 단일 스트림 8 MB
    const val MAX_DB_WARN_BYTES: Long = 150L * 1024L * 1024L  // 누적 텍스트 경고선 150 MB

    val BASE_INDEX_EXTENSIONS = setOf(
        "hwp", "hwpx",
        "docx", "xlsx", "xlsm", "pptx",
        "odt", "ods", "odp",
        "csv"
    )

    val ALL_INDEX_EXTENSIONS = BASE_INDEX_EXTENSIONS + "pdf"

    private val OLE2_MAGIC = byteArrayOf(
        0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
        0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
    )

    fun isOle2Header(header: ByteArray, length: Int = header.size): Boolean {
        if (length < OLE2_MAGIC.size) return false
        for (i in OLE2_MAGIC.indices) {
            if (header[i] != OLE2_MAGIC[i]) return false
        }
        return true
    }

    fun hasOle2Magic(file: File): Boolean {
        return try {
            val buf = ByteArray(8)
            file.inputStream().use { ins ->
                val n = ins.read(buf)
                isOle2Header(buf, n)
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun extract(
        context: Context,
        file: File,
        ext: String,
        includePdf: Boolean,
        isCancelled: () -> Boolean
    ): ExtractResult {
        if (!file.exists() || !file.isFile || !file.canRead()) {
            return ExtractResult(IndexStatus.ERROR, "")
        }
        if (file.length() > MAX_FILE_BYTES) {
            return ExtractResult(IndexStatus.TOO_LARGE, "")
        }

        val lowerExt = ext.lowercase(Locale.ROOT)
        return try {
            when (lowerExt) {
                "hwp" -> Hwp5TextExtractor.extract(file, MAX_TEXT_CHARS, MAX_STREAM_BYTES, isCancelled)
                "hwpx", "docx", "xlsx", "xlsm", "pptx", "odt", "ods", "odp", "csv" ->
                    OfficeXmlTextExtractor.extract(file, lowerExt, MAX_TEXT_CHARS, MAX_STREAM_BYTES, isCancelled)
                "pdf" -> {
                    if (!includePdf) {
                        ExtractResult(IndexStatus.UNSUPPORTED, "")
                    } else {
                        PdfTextExtractor.extract(context, file, MAX_TEXT_CHARS, isCancelled)
                    }
                }
                else -> ExtractResult(IndexStatus.UNSUPPORTED, "")
            }
        } catch (_: OutOfMemoryError) {
            ExtractResult(IndexStatus.ERROR, "")
        } catch (_: Throwable) {
            ExtractResult(IndexStatus.ERROR, "")
        }
    }

    fun normalizeText(raw: CharSequence, maxChars: Int = MAX_TEXT_CHARS): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(minOf(raw.length, maxChars))
        var prevSpace = true
        for (i in 0 until raw.length) {
            if (sb.length >= maxChars) break
            val ch = raw[i]
            val code = ch.code
            val isWs = ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n' ||
                code == 0x00A0 || code == 0x200B || code == 0x3000 || code == 0x0000
            if (isWs || code < 32) {
                if (!prevSpace) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(ch)
                prevSpace = false
            }
        }
        val len = sb.length
        if (len > 0 && sb[len - 1] == ' ') {
            sb.setLength(len - 1)
        }
        return sb.toString()
    }

    fun countNonWhitespace(text: String): Int {
        var cnt = 0
        for (ch in text) {
            if (!ch.isWhitespace()) cnt++
        }
        return cnt
    }
}

/**
 * 단일 스트림 압축 폭탄 방어용 읽기 제한 InputStream.
 */
class BoundedInputStream(
    private val delegate: InputStream,
    private val maxBytes: Long
) : InputStream() {
    private var bytesRead: Long = 0L

    override fun read(): Int {
        if (bytesRead >= maxBytes) return -1
        val b = delegate.read()
        if (b >= 0) bytesRead++
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (bytesRead >= maxBytes) return -1
        val allowed = minOf(len.toLong(), maxBytes - bytesRead).toInt()
        if (allowed <= 0) return -1
        val n = delegate.read(b, off, allowed)
        if (n > 0) bytesRead += n
        return n
    }

    override fun close() {
        delegate.close()
    }
}
