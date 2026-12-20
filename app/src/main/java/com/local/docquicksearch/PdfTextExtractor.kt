package com.local.docquicksearch

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

/**
 * PDFBox-Android (Apache 2.0) 기반 오프라인 PDF 텍스트 추출기.
 * - 앞 1~2쪽을 먼저 점검해 공백 제외 10자 미만이면 스캔본으로 판정하고 빠르게 건너뜀
 * - 페이지별 순회하며 최대 글자 수 도달 또는 사용자 중단 시 즉시 종료
 */
object PdfTextExtractor {

    @Volatile
    private var initialized = false

    private fun ensureInit(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                PDFBoxResourceLoader.init(context.applicationContext)
                initialized = true
            }
        }
    }

    fun extract(
        context: Context,
        file: File,
        maxChars: Int,
        isCancelled: () -> Boolean
    ): ExtractResult {
        ensureInit(context)
        var doc: PDDocument? = null
        return try {
            doc = PDDocument.load(file)
            if (doc.isEncrypted) {
                return ExtractResult(IndexStatus.ENCRYPTED, "")
            }
            val totalPages = doc.numberOfPages
            if (totalPages <= 0) {
                return ExtractResult(IndexStatus.EMPTY_SCAN, "")
            }

            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }

            // 1~2쪽 사전 점검으로 스캔 이미지 PDF 빠른 스킵
            val probeEnd = minOf(2, totalPages)
            stripper.startPage = 1
            stripper.endPage = probeEnd
            val probeText = stripper.getText(doc) ?: ""
            if (TextExtractor.countNonWhitespace(probeText) < 10) {
                return ExtractResult(IndexStatus.EMPTY_SCAN, "")
            }

            val sb = StringBuilder(minOf(maxChars, 16384))
            sb.append(probeText)

            if (totalPages > probeEnd && sb.length < maxChars) {
                for (p in (probeEnd + 1)..totalPages) {
                    if (isCancelled() || sb.length >= maxChars) break
                    stripper.startPage = p
                    stripper.endPage = p
                    val pageText = stripper.getText(doc) ?: ""
                    if (pageText.isNotEmpty()) {
                        if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') sb.append(' ')
                        val remain = maxChars - sb.length
                        if (pageText.length <= remain) sb.append(pageText)
                        else sb.append(pageText, 0, remain)
                    }
                }
            }

            if (isCancelled()) return ExtractResult(IndexStatus.ERROR, "")
            val clean = TextExtractor.normalizeText(sb, maxChars)
            if (clean.isEmpty()) ExtractResult(IndexStatus.EMPTY_SCAN, "")
            else ExtractResult(IndexStatus.OK, clean)
        } catch (_: InvalidPasswordException) {
            ExtractResult(IndexStatus.ENCRYPTED, "")
        } catch (_: OutOfMemoryError) {
            ExtractResult(IndexStatus.ERROR, "")
        } catch (_: Throwable) {
            ExtractResult(IndexStatus.ERROR, "")
        } finally {
            try {
                doc?.close()
            } catch (_: Throwable) {
            }
        }
    }
}
