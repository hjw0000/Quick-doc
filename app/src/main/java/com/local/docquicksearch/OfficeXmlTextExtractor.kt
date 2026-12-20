package com.local.docquicksearch

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipException
import java.util.zip.ZipFile

/**
 * JDK ZipFile + Android XmlPullParser 기반 초경량 XML 문서 본문 추출기.
 * - HWPX, DOCX, XLSX/XLSM, PPTX, ODT/ODS/ODP, CSV (UTF-8 우선, CP949 폴백)
 * - 암호화된 OOXML(OLE2 컨테이너) 감지 시 ENCRYPTED 반환
 */
object OfficeXmlTextExtractor {

    private val HWPX_SEC_REGEX = Regex("(?i)^Contents/section(\\d+)\\.xml$")
    private val DOCX_PART_REGEX = Regex("(?i)^word/(header|footer|footnotes|endnotes)\\d*\\.xml$")
    private val XLSX_SHEET_REGEX = Regex("(?i)^xl/worksheets/sheet(\\d+)\\.xml$")
    private val PPTX_SLIDE_REGEX = Regex("(?i)^ppt/slides/slide(\\d+)\\.xml$")
    private val PPTX_NOTE_REGEX = Regex("(?i)^ppt/notesSlides/notesSlide(\\d+)\\.xml$")

    fun extract(
        file: File,
        ext: String,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ): ExtractResult {
        if (ext == "csv") {
            return extractCsv(file, maxChars, maxStreamBytes)
        }

        return try {
            ZipFile(file).use { zf ->
                val sb = StringBuilder(minOf(maxChars, 16384))
                when (ext) {
                    "hwpx" -> extractHwpx(zf, sb, maxChars, maxStreamBytes, isCancelled)
                    "docx" -> extractDocx(zf, sb, maxChars, maxStreamBytes, isCancelled)
                    "xlsx", "xlsm" -> extractXlsx(zf, sb, maxChars, maxStreamBytes, isCancelled)
                    "pptx" -> extractPptx(zf, sb, maxChars, maxStreamBytes, isCancelled)
                    "odt", "ods", "odp" -> extractOdf(zf, sb, maxChars, maxStreamBytes, isCancelled)
                    else -> return ExtractResult(IndexStatus.UNSUPPORTED, "")
                }
                if (isCancelled()) return ExtractResult(IndexStatus.ERROR, "")
                val clean = TextExtractor.normalizeText(sb, maxChars)
                if (clean.isEmpty()) ExtractResult(IndexStatus.EMPTY_SCAN, "")
                else ExtractResult(IndexStatus.OK, clean)
            }
        } catch (_: ZipException) {
            // 암호·DRM 적용 OOXML(DOCX/XLSX/PPTX)은 OLE2(CFB) 컨테이너로 저장됨
            if (TextExtractor.hasOle2Magic(file)) {
                ExtractResult(IndexStatus.ENCRYPTED, "")
            } else {
                ExtractResult(IndexStatus.ERROR, "")
            }
        }
    }

    private fun extractHwpx(
        zf: ZipFile,
        sb: StringBuilder,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ) {
        val entries = zf.entries().toList()
            .mapNotNull { e ->
                val m = HWPX_SEC_REGEX.find(e.name) ?: return@mapNotNull null
                (m.groupValues[1].toIntOrNull() ?: 0) to e
            }
            .sortedBy { it.first }

        for ((_, entry) in entries) {
            if (isCancelled() || sb.length >= maxChars) break
            parseSimpleXmlText(
                zf = zf,
                entry = entry,
                maxStreamBytes = maxStreamBytes,
                maxChars = maxChars,
                out = sb,
                textTags = setOf("t"),
                breakEndTags = setOf("p", "tr", "tc"),
                spaceStartTags = setOf("tab", "lineBreak", "fwSpace", "nbSpace"),
                isCancelled = isCancelled
            )
        }
    }

    private fun extractDocx(
        zf: ZipFile,
        sb: StringBuilder,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ) {
        val mainEntry = zf.getEntry("word/document.xml")
        val targets = ArrayList<java.util.zip.ZipEntry>()
        if (mainEntry != null) targets.add(mainEntry)
        val extras = zf.entries().toList()
            .filter { DOCX_PART_REGEX.matches(it.name) }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
        targets.addAll(extras)

        for (entry in targets) {
            if (isCancelled() || sb.length >= maxChars) break
            parseSimpleXmlText(
                zf = zf,
                entry = entry,
                maxStreamBytes = maxStreamBytes,
                maxChars = maxChars,
                out = sb,
                textTags = setOf("t"),
                breakEndTags = setOf("p", "tr", "tc"),
                spaceStartTags = setOf("tab", "br", "cr"),
                isCancelled = isCancelled
            )
        }
    }

    private fun extractPptx(
        zf: ZipFile,
        sb: StringBuilder,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ) {
        val all = zf.entries().toList()
        val slides = all.mapNotNull { e ->
            val m = PPTX_SLIDE_REGEX.find(e.name) ?: return@mapNotNull null
            (m.groupValues[1].toIntOrNull() ?: 0) to e
        }.sortedBy { it.first }
        val notes = all.mapNotNull { e ->
            val m = PPTX_NOTE_REGEX.find(e.name) ?: return@mapNotNull null
            (m.groupValues[1].toIntOrNull() ?: 0) to e
        }.sortedBy { it.first }

        for ((_, entry) in slides + notes) {
            if (isCancelled() || sb.length >= maxChars) break
            parseSimpleXmlText(
                zf = zf,
                entry = entry,
                maxStreamBytes = maxStreamBytes,
                maxChars = maxChars,
                out = sb,
                textTags = setOf("t"),
                breakEndTags = setOf("p", "tr", "tc"),
                spaceStartTags = setOf("br", "tab"),
                isCancelled = isCancelled
            )
        }
    }

    private fun extractXlsx(
        zf: ZipFile,
        sb: StringBuilder,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ) {
        // 1. 공유 문자열(sharedStrings.xml): 실제 텍스트 셀 전체 포함
        val ss = zf.getEntry("xl/sharedStrings.xml")
        if (ss != null && !isCancelled() && sb.length < maxChars) {
            parseSimpleXmlText(
                zf = zf,
                entry = ss,
                maxStreamBytes = maxStreamBytes,
                maxChars = maxChars,
                out = sb,
                textTags = setOf("t"),
                breakEndTags = setOf("si", "r"),
                spaceStartTags = emptySet(),
                isCancelled = isCancelled
            )
        }

        // 2. 각 시트의 인라인 문자열(<is><t>) 및 비인덱스 값(<v>) 추출 (공유 문자열 인덱스 숫자는 제외)
        val sheets = zf.entries().toList()
            .mapNotNull { e ->
                val m = XLSX_SHEET_REGEX.find(e.name) ?: return@mapNotNull null
                (m.groupValues[1].toIntOrNull() ?: 0) to e
            }
            .sortedBy { it.first }

        for ((_, entry) in sheets) {
            if (isCancelled() || sb.length >= maxChars) break
            parseXlsxSheet(zf, entry, maxStreamBytes, maxChars, sb, isCancelled)
        }
    }

    private fun parseXlsxSheet(
        zf: ZipFile,
        entry: java.util.zip.ZipEntry,
        maxStreamBytes: Int,
        maxChars: Int,
        out: StringBuilder,
        isCancelled: () -> Boolean
    ) {
        zf.getInputStream(entry).use { raw ->
            BoundedInputStream(raw, maxStreamBytes.toLong()).use { limited ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                parser.setInput(limited, "UTF-8")

                var cellType = ""
                var inInlineStr = false
                var inText = false
                var inValue = false
                var event = parser.eventType
                var steps = 0

                while (event != XmlPullParser.END_DOCUMENT && out.length < maxChars) {
                    if ((++steps and 0x3FF) == 0 && isCancelled()) return
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "c" -> cellType = parser.getAttributeValue(null, "t") ?: ""
                                "is" -> inInlineStr = true
                                "t" -> if (inInlineStr) inText = true
                                "v" -> if (cellType != "s" && cellType != "b" && cellType != "e") {
                                    inValue = true
                                }
                            }
                        }
                        XmlPullParser.TEXT -> {
                            if (inText || inValue) {
                                val t = parser.text
                                if (!t.isNullOrEmpty()) appendCapped(out, t, maxChars)
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "t" -> inText = false
                                "is" -> {
                                    inInlineStr = false
                                    appendSpace(out, maxChars)
                                }
                                "v" -> {
                                    inValue = false
                                    appendSpace(out, maxChars)
                                }
                                "c" -> {
                                    cellType = ""
                                    appendSpace(out, maxChars)
                                }
                                "row" -> appendSpace(out, maxChars)
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        }
    }

    private fun extractOdf(
        zf: ZipFile,
        sb: StringBuilder,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ) {
        val entry = zf.getEntry("content.xml") ?: return
        zf.getInputStream(entry).use { raw ->
            BoundedInputStream(raw, maxStreamBytes.toLong()).use { limited ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                parser.setInput(limited, "UTF-8")

                var depthInText = 0
                var event = parser.eventType
                var steps = 0

                while (event != XmlPullParser.END_DOCUMENT && outNotFull(sb, maxChars)) {
                    if ((++steps and 0x3FF) == 0 && isCancelled()) return
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "p", "h" -> depthInText++
                                "tab", "line-break", "s" -> if (depthInText > 0) appendSpace(sb, maxChars)
                            }
                        }
                        XmlPullParser.TEXT -> {
                            if (depthInText > 0) {
                                val t = parser.text
                                if (!t.isNullOrEmpty()) appendCapped(sb, t, maxChars)
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "p", "h" -> {
                                    if (depthInText > 0) depthInText--
                                    appendSpace(sb, maxChars)
                                }
                                "table-cell", "table-row" -> appendSpace(sb, maxChars)
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        }
    }

    private fun parseSimpleXmlText(
        zf: ZipFile,
        entry: java.util.zip.ZipEntry,
        maxStreamBytes: Int,
        maxChars: Int,
        out: StringBuilder,
        textTags: Set<String>,
        breakEndTags: Set<String>,
        spaceStartTags: Set<String>,
        isCancelled: () -> Boolean
    ) {
        zf.getInputStream(entry).use { raw ->
            BoundedInputStream(raw, maxStreamBytes.toLong()).use { limited ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                parser.setInput(limited, "UTF-8")

                var textDepth = 0
                var event = parser.eventType
                var steps = 0

                while (event != XmlPullParser.END_DOCUMENT && out.length < maxChars) {
                    if ((++steps and 0x3FF) == 0 && isCancelled()) return
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            val name = parser.name
                            if (name in textTags) textDepth++
                            else if (name in spaceStartTags) appendSpace(out, maxChars)
                        }
                        XmlPullParser.TEXT -> {
                            if (textDepth > 0) {
                                val t = parser.text
                                if (!t.isNullOrEmpty()) appendCapped(out, t, maxChars)
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            val name = parser.name
                            if (name in textTags && textDepth > 0) textDepth--
                            if (name in breakEndTags) appendSpace(out, maxChars)
                        }
                    }
                    event = parser.next()
                }
            }
        }
    }

    private fun extractCsv(file: File, maxChars: Int, maxStreamBytes: Int): ExtractResult {
        val bytes = ByteArrayOutputStream()
        file.inputStream().use { ins ->
            val buf = ByteArray(8192)
            val cap = minOf(maxStreamBytes.toLong(), 2L * 1024L * 1024L).toInt()
            while (bytes.size() < cap) {
                val n = ins.read(buf, 0, minOf(buf.size, cap - bytes.size()))
                if (n <= 0) break
                bytes.write(buf, 0, n)
            }
        }
        val raw = bytes.toByteArray()
        if (raw.isEmpty()) return ExtractResult(IndexStatus.EMPTY_SCAN, "")

        val decoded = decodeUtf8OrCp949(raw)
        val clean = TextExtractor.normalizeText(decoded, maxChars)
        return if (clean.isEmpty()) ExtractResult(IndexStatus.EMPTY_SCAN, "")
        else ExtractResult(IndexStatus.OK, clean)
    }

    private fun decodeUtf8OrCp949(raw: ByteArray): String {
        val start = if (raw.size >= 3 &&
            raw[0] == 0xEF.toByte() && raw[1] == 0xBB.toByte() && raw[2] == 0xBF.toByte()
        ) 3 else 0
        return try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(raw, start, raw.size - start)).toString()
        } catch (_: Throwable) {
            val cp949 = try {
                Charset.forName("MS949")
            } catch (_: Throwable) {
                Charset.forName("EUC-KR")
            }
            String(raw, cp949)
        }
    }

    private fun appendCapped(out: StringBuilder, text: String, maxChars: Int) {
        val remain = maxChars - out.length
        if (remain <= 0) return
        if (text.length <= remain) out.append(text)
        else out.append(text, 0, remain)
    }

    private fun appendSpace(out: StringBuilder, maxChars: Int) {
        if (out.isNotEmpty() && out.length < maxChars && out[out.length - 1] != ' ') {
            out.append(' ')
        }
    }

    private fun outNotFull(sb: StringBuilder, maxChars: Int): Boolean = sb.length < maxChars
}
