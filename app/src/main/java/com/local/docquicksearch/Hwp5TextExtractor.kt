package com.local.docquicksearch

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.Inflater

/**
 * 외부 라이브러리 없이 순수 Kotlin으로 동작하는 경량 CFB(OLE2) + HWP 5.0 본문 추출기.
 * - FileHeader 속성 비트로 암호/배포용/DRM 문서 즉시 건너뜀
 * - BodyText/Section0..N 레코드 중 HWPTAG_PARA_TEXT(tagId=67) 전체 본문·표 텍스트 추출
 * - BodyText 결과가 비거나 파싱 실패 시 Preview/PrvText(UTF-16LE) 폴백 (OK_PREVIEW)
 */
object Hwp5TextExtractor {

    private const val MAX_REG_SECT = 0xFFFFFFFAL
    private const val MAX_DIR_BYTES = 2 * 1024 * 1024L
    private const val MAX_MINI_STREAM_BYTES = 16 * 1024 * 1024L
    private const val HWPTAG_PARA_TEXT = 67
    private val SECTION_REGEX = Regex("(?i)^BodyText/Section(\\d+)$")

    private data class DirEntry(
        val name: String,
        val objectType: Int,
        val leftId: Long,
        val rightId: Long,
        val childId: Long,
        val startSector: Long,
        val streamSize: Long
    )

    private class CfbReader(
        private val raf: RandomAccessFile,
        private val fileLength: Long
    ) {
        var sectorSize: Int = 512
        var miniSectorSize: Int = 64
        var miniCutoff: Long = 4096L

        private var fat: LongArray = LongArray(0)
        private var miniFat: LongArray = LongArray(0)
        private var miniStream: ByteArray? = null
        val entries = ArrayList<DirEntry>()
        val streamsByLowerPath = HashMap<String, DirEntry>()

        fun parse(): Boolean {
            if (fileLength < 512L) return false
            val header = ByteArray(512)
            raf.seek(0L)
            raf.readFully(header)
            if (!TextExtractor.isOle2Header(header, 8)) return false

            val sectorShift = readU16(header, 0x1E)
            val miniShift = readU16(header, 0x20)
            if (sectorShift !in 7..16 || miniShift !in 4..sectorShift) return false
            sectorSize = 1 shl sectorShift
            miniSectorSize = 1 shl miniShift

            val numFatSectors = readU32(header, 0x2C).coerceAtMost(65536L).toInt()
            val firstDirSector = readU32(header, 0x30)
            val cutoffRaw = readU32(header, 0x38)
            miniCutoff = if (cutoffRaw in 1L..65536L) cutoffRaw else 4096L
            val firstMiniFatSector = readU32(header, 0x3C)
            val numMiniFatSectors = readU32(header, 0x40).coerceAtMost(8192L).toInt()
            val firstDifatSector = readU32(header, 0x44)
            val numDifatSectors = readU32(header, 0x48).coerceAtMost(4096L).toInt()

            // 1. DIFAT 수집 (헤더 109개 + DIFAT 섹터 체인)
            val fatSectorIds = ArrayList<Long>(numFatSectors.coerceAtMost(4096))
            for (i in 0 until 109) {
                val sid = readU32(header, 0x4C + i * 4)
                if (sid <= MAX_REG_SECT) fatSectorIds.add(sid)
            }
            var curDifat = firstDifatSector
            val difatVisited = HashSet<Long>()
            val entriesPerSector = sectorSize / 4
            val tmpSector = ByteArray(sectorSize)
            var difatCount = 0
            while (curDifat <= MAX_REG_SECT && difatCount < numDifatSectors + 2 && difatVisited.add(curDifat)) {
                if (!readSector(curDifat, tmpSector)) break
                for (i in 0 until entriesPerSector - 1) {
                    val sid = readU32(tmpSector, i * 4)
                    if (sid <= MAX_REG_SECT) fatSectorIds.add(sid)
                }
                curDifat = readU32(tmpSector, (entriesPerSector - 1) * 4)
                difatCount++
            }
            if (fatSectorIds.isEmpty()) return false

            // 2. FAT 테이블 구축
            val fatList = ArrayList<Long>(fatSectorIds.size * entriesPerSector)
            val limitFatSectors = if (numFatSectors > 0) minOf(fatSectorIds.size, numFatSectors) else fatSectorIds.size
            for (idx in 0 until limitFatSectors) {
                if (!readSector(fatSectorIds[idx], tmpSector)) break
                for (i in 0 until entriesPerSector) {
                    fatList.add(readU32(tmpSector, i * 4))
                }
            }
            fat = fatList.toLongArray()

            // 3. 디렉터리 엔트리 읽기
            val dirBytes = readRegularChain(firstDirSector, MAX_DIR_BYTES, -1L) ?: return false
            val entryCount = dirBytes.size / 128
            if (entryCount == 0) return false
            for (i in 0 until entryCount) {
                val base = i * 128
                val objType = dirBytes[base + 0x42].toInt() and 0xFF
                val nameLen = readU16(dirBytes, base + 0x40)
                val name = if (objType != 0 && nameLen in 2..64) {
                    val usable = (nameLen - 2).coerceAtLeast(0)
                    String(dirBytes, base, usable, StandardCharsets.UTF_16LE)
                } else {
                    ""
                }
                val leftId = readU32(dirBytes, base + 0x44)
                val rightId = readU32(dirBytes, base + 0x48)
                val childId = readU32(dirBytes, base + 0x4C)
                val startSect = readU32(dirBytes, base + 0x74)
                val rawSize = if (sectorSize == 512) {
                    readU32(dirBytes, base + 0x78)
                } else {
                    readU64(dirBytes, base + 0x78)
                }
                entries.add(DirEntry(name, objType, leftId, rightId, childId, startSect, rawSize))
            }

            // 4. Root Entry의 트리 순회로 경로 맵 구성
            val root = entries[0]
            if (root.objectType != 5) return false
            val visitedDir = HashSet<Int>()
            walkSiblings(root.childId, "", visitedDir)

            // 5. Mini-FAT 및 Mini-Stream 지연 준비 (필요 시 사용)
            if (firstMiniFatSector <= MAX_REG_SECT && numMiniFatSectors > 0) {
                val mfBytes = readRegularChain(firstMiniFatSector, (numMiniFatSectors.toLong() * sectorSize).coerceAtMost(2 * 1024 * 1024L), -1L)
                if (mfBytes != null) {
                    val cnt = mfBytes.size / 4
                    val arr = LongArray(cnt)
                    for (i in 0 until cnt) arr[i] = readU32(mfBytes, i * 4)
                    miniFat = arr
                }
            }
            if (root.startSector <= MAX_REG_SECT && root.streamSize > 0L) {
                miniStream = readRegularChain(
                    root.startSector,
                    minOf(root.streamSize, MAX_MINI_STREAM_BYTES),
                    minOf(root.streamSize, MAX_MINI_STREAM_BYTES)
                )
            }
            return true
        }

        private fun walkSiblings(nodeIdLong: Long, parentPath: String, visited: MutableSet<Int>) {
            if (nodeIdLong > MAX_REG_SECT || nodeIdLong >= entries.size.toLong()) return
            val stack = ArrayDeque<Pair<Int, String>>()
            stack.addLast(nodeIdLong.toInt() to parentPath)
            while (stack.isNotEmpty()) {
                val (idx, prefix) = stack.removeLast()
                if (idx < 0 || idx >= entries.size || !visited.add(idx)) continue
                val e = entries[idx]
                if (e.leftId <= MAX_REG_SECT && e.leftId < entries.size.toLong()) {
                    stack.addLast(e.leftId.toInt() to prefix)
                }
                if (e.rightId <= MAX_REG_SECT && e.rightId < entries.size.toLong()) {
                    stack.addLast(e.rightId.toInt() to prefix)
                }
                val curPath = if (prefix.isEmpty()) e.name else "$prefix/${e.name}"
                if (e.objectType == 2 && e.name.isNotEmpty()) {
                    streamsByLowerPath[curPath.lowercase(Locale.ROOT)] = e
                } else if (e.objectType == 1 && e.childId <= MAX_REG_SECT && e.childId < entries.size.toLong()) {
                    stack.addLast(e.childId.toInt() to curPath)
                }
            }
        }

        fun readStream(entry: DirEntry, maxBytes: Int): ByteArray? {
            if (entry.streamSize <= 0L) return ByteArray(0)
            val targetSize = minOf(entry.streamSize, maxBytes.toLong())
            return if (entry.streamSize < miniCutoff) {
                readMiniChain(entry.startSector, targetSize)
            } else {
                readRegularChain(entry.startSector, maxBytes.toLong(), targetSize)
            }
        }

        private fun readSector(sectorId: Long, outBuf: ByteArray): Boolean {
            if (sectorId < 0L) return false
            val offset = (sectorId + 1L) * sectorSize.toLong()
            if (offset < 0L || offset >= fileLength) return false
            val toRead = minOf(sectorSize.toLong(), fileLength - offset).toInt()
            raf.seek(offset)
            if (toRead < sectorSize) {
                outBuf.fill(0)
                var got = 0
                while (got < toRead) {
                    val n = raf.read(outBuf, got, toRead - got)
                    if (n <= 0) break
                    got += n
                }
                return got > 0
            } else {
                raf.readFully(outBuf, 0, sectorSize)
                return true
            }
        }

        private fun readRegularChain(startSector: Long, maxBytes: Long, declaredSize: Long): ByteArray? {
            if (startSector > MAX_REG_SECT) return ByteArray(0)
            val target = if (declaredSize >= 0L) minOf(declaredSize, maxBytes) else maxBytes
            val bos = ByteArrayOutputStream(minOf(target, 65536L).toInt())
            val buf = ByteArray(sectorSize)
            val visited = HashSet<Long>()
            var cur = startSector
            while (cur <= MAX_REG_SECT && bos.size().toLong() < target && visited.add(cur)) {
                if (!readSector(cur, buf)) break
                val remain = (target - bos.size().toLong()).toInt()
                bos.write(buf, 0, minOf(sectorSize, remain))
                val idx = cur.toInt()
                if (idx < 0 || idx >= fat.size) break
                cur = fat[idx]
            }
            return bos.toByteArray()
        }

        private fun readMiniChain(startMiniSect: Long, targetSize: Long): ByteArray? {
            val ms = miniStream ?: return null
            if (startMiniSect > MAX_REG_SECT) return ByteArray(0)
            val bos = ByteArrayOutputStream(minOf(targetSize, 16384L).toInt())
            val visited = HashSet<Long>()
            var cur = startMiniSect
            while (cur <= MAX_REG_SECT && bos.size().toLong() < targetSize && visited.add(cur)) {
                val off = cur * miniSectorSize.toLong()
                if (off < 0L || off >= ms.size.toLong()) break
                val avail = (ms.size.toLong() - off).toInt()
                val remain = (targetSize - bos.size().toLong()).toInt()
                bos.write(ms, off.toInt(), minOf(miniSectorSize, minOf(avail, remain)))
                val idx = cur.toInt()
                if (idx < 0 || idx >= miniFat.size) break
                cur = miniFat[idx]
            }
            return bos.toByteArray()
        }
    }

    fun extract(
        file: File,
        maxChars: Int,
        maxStreamBytes: Int,
        isCancelled: () -> Boolean
    ): ExtractResult {
        RandomAccessFile(file, "r").use { raf ->
            val reader = CfbReader(raf, raf.length())
            if (!reader.parse()) {
                return ExtractResult(IndexStatus.UNSUPPORTED, "")
            }

            // 1. FileHeader 검사 (HWP 5.0 식별 + 암호/배포용/DRM 여부)
            val fhEntry = reader.streamsByLowerPath["fileheader"]
                ?: return ExtractResult(IndexStatus.UNSUPPORTED, "")
            val fh = reader.readStream(fhEntry, 512)
                ?: return ExtractResult(IndexStatus.ERROR, "")
            if (fh.size < 40) return ExtractResult(IndexStatus.UNSUPPORTED, "")

            val sig = String(fh, 0, minOf(32, fh.size), StandardCharsets.US_ASCII)
            if (!sig.startsWith("HWP Document File")) {
                return ExtractResult(IndexStatus.UNSUPPORTED, "")
            }

            val props = readU32(fh, 0x24)
            val isCompressed = (props and 0x01L) != 0L
            // bit1: 암호, bit2: 배포용, bit4: DRM, bit8: 공인인증서 암호화, bit10: 공인인증서 DRM
            val blockedMask = 0x02L or 0x04L or 0x10L or 0x100L or 0x400L
            if ((props and blockedMask) != 0L) {
                return ExtractResult(IndexStatus.ENCRYPTED, "")
            }

            // 2. 주 엔진: BodyText/Section0, Section1, ... 숫자순 순회
            val sectionEntries = reader.streamsByLowerPath.entries
                .mapNotNull { (path, entry) ->
                    val m = SECTION_REGEX.find(path) ?: return@mapNotNull null
                    val idx = m.groupValues[1].toIntOrNull() ?: 0
                    idx to entry
                }
                .sortedBy { it.first }

            val sb = StringBuilder(minOf(maxChars, 16384))
            var bodyError = false

            for ((_, entry) in sectionEntries) {
                if (isCancelled() || sb.length >= maxChars) break
                try {
                    val raw = reader.readStream(entry, maxStreamBytes) ?: continue
                    val data = if (isCompressed) inflateLimited(raw, maxStreamBytes) else raw
                    if (data.isNotEmpty()) {
                        parseSectionRecords(data, sb, maxChars, isCancelled)
                    }
                } catch (_: OutOfMemoryError) {
                    bodyError = true
                    break
                } catch (_: Throwable) {
                    bodyError = true
                }
            }

            if (isCancelled()) return ExtractResult(IndexStatus.ERROR, "")

            val bodyText = TextExtractor.normalizeText(sb, maxChars)
            if (bodyText.isNotEmpty()) {
                return ExtractResult(IndexStatus.OK, bodyText)
            }

            // 3. 폴백: Preview/PrvText (UTF-16LE 미리보기 텍스트)
            val prvEntry = reader.streamsByLowerPath["prvtext"]
            if (prvEntry != null) {
                val prvBytes = reader.readStream(prvEntry, minOf(maxStreamBytes, 256 * 1024))
                if (prvBytes != null && prvBytes.size >= 2) {
                    val rawPrv = String(prvBytes, 0, prvBytes.size - (prvBytes.size % 2), StandardCharsets.UTF_16LE)
                        .replace('<', ' ')
                        .replace('>', ' ')
                    val prvText = TextExtractor.normalizeText(rawPrv, maxChars)
                    if (prvText.isNotEmpty()) {
                        return ExtractResult(IndexStatus.OK_PREVIEW, prvText)
                    }
                }
            }

            return if (bodyError) {
                ExtractResult(IndexStatus.ERROR, "")
            } else {
                ExtractResult(IndexStatus.EMPTY_SCAN, "")
            }
        }
    }

    private fun inflateLimited(raw: ByteArray, maxOutput: Int): ByteArray {
        return try {
            doInflate(raw, nowrap = true, maxOutput = maxOutput)
        } catch (_: Throwable) {
            doInflate(raw, nowrap = false, maxOutput = maxOutput)
        }
    }

    private fun doInflate(raw: ByteArray, nowrap: Boolean, maxOutput: Int): ByteArray {
        val inflater = Inflater(nowrap)
        try {
            inflater.setInput(raw)
            val bos = ByteArrayOutputStream(minOf(raw.size * 3, 65536).coerceAtLeast(1024))
            val buf = ByteArray(8192)
            while (!inflater.finished() && bos.size() < maxOutput) {
                val n = inflater.inflate(buf)
                if (n > 0) {
                    val allow = minOf(n, maxOutput - bos.size())
                    bos.write(buf, 0, allow)
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break
                } else {
                    break
                }
            }
            return bos.toByteArray()
        } finally {
            inflater.end()
        }
    }

    /**
     * HWP 5.0 레코드 헤더(4B LE):
     *   tagId = header & 0x3FF
     *   size  = (header >>> 20) & 0xFFF  (0xFFF이면 다음 4B가 확장 길이)
     * HWPTAG_PARA_TEXT(67)의 UTF-16LE 제어 코드 폭 규칙 준수.
     */
    private fun parseSectionRecords(
        data: ByteArray,
        out: StringBuilder,
        maxChars: Int,
        isCancelled: () -> Boolean
    ) {
        var pos = 0
        val total = data.size
        var loopCount = 0

        while (pos + 4 <= total && out.length < maxChars) {
            if ((++loopCount and 0x3FF) == 0 && isCancelled()) return

            val header = readU32(data, pos)
            pos += 4
            val tagId = (header and 0x3FFL).toInt()
            var size = ((header ushr 20) and 0xFFFL).toInt()
            if (size == 0xFFF) {
                if (pos + 4 > total) break
                val extSize = readU32(data, pos)
                pos += 4
                if (extSize > (total - pos).toLong()) break
                size = extSize.toInt()
            }
            if (size < 0 || pos + size > total) break

            if (tagId == HWPTAG_PARA_TEXT && size >= 2) {
                decodeParaText(data, pos, pos + size, out, maxChars)
                if (out.isNotEmpty() && out[out.length - 1] != ' ' && out.length < maxChars) {
                    out.append(' ')
                }
            }
            pos += size
        }
    }

    private fun decodeParaText(
        data: ByteArray,
        start: Int,
        end: Int,
        out: StringBuilder,
        maxChars: Int
    ) {
        var i = start
        while (i + 1 < end && out.length < maxChars) {
            val ch = (data[i].toInt() and 0xFF) or ((data[i + 1].toInt() and 0xFF) shl 8)
            i += 2
            when {
                ch == 9 -> { // 인라인 탭 (총 8 WCHAR)
                    if (out.isNotEmpty() && out[out.length - 1] != ' ') out.append(' ')
                    i += 14
                }
                ch in 1..8 || ch == 11 || ch == 12 || ch in 14..23 -> {
                    // 확장·인라인 컨트롤 (총 8 WCHAR -> 추가 7 WCHAR 건너뜀)
                    i += 14
                }
                ch == 10 || ch == 13 || ch == 30 || ch == 31 -> {
                    // 줄바꿈(10), 문단끝(13), 묶음빈칸(30), 고정폭빈칸(31)
                    if (out.isNotEmpty() && out[out.length - 1] != ' ') out.append(' ')
                }
                ch == 24 -> { // 하이픈
                    out.append('-')
                }
                ch == 0 || ch in 25..29 -> {
                    // 1 WCHAR 예약/무효 코드 건너뜀
                }
                ch >= 32 && ch != 0xFEFF && ch != 0xFFFD -> {
                    out.append(ch.toChar())
                }
            }
        }
    }

    private fun readU16(buf: ByteArray, off: Int): Int {
        return (buf[off].toInt() and 0xFF) or ((buf[off + 1].toInt() and 0xFF) shl 8)
    }

    private fun readU32(buf: ByteArray, off: Int): Long {
        return (buf[off].toLong() and 0xFFL) or
            ((buf[off + 1].toLong() and 0xFFL) shl 8) or
            ((buf[off + 2].toLong() and 0xFFL) shl 16) or
            ((buf[off + 3].toLong() and 0xFFL) shl 24)
    }

    private fun readU64(buf: ByteArray, off: Int): Long {
        val lo = readU32(buf, off)
        val hi = readU32(buf, off + 4)
        return (hi shl 32) or lo
    }
}
