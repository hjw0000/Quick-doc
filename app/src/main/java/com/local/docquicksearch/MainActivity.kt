package com.local.docquicksearch

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var etSearch: EditText
    private lateinit var btnClear: TextView
    private lateinit var btnSort: TextView
    private lateinit var btnRefresh: TextView
    private lateinit var btnModeDoc: TextView
    private lateinit var btnModeImg: TextView
    private lateinit var docFilterScroll: HorizontalScrollView
    private lateinit var imgFilterScroll: HorizontalScrollView
    private lateinit var bodySearchBar: LinearLayout
    private lateinit var chipBodyMode: TextView
    private lateinit var tvBodyBadge: TextView
    private lateinit var btnIndexManage: TextView
    private lateinit var indexProgressBarContainer: LinearLayout
    private lateinit var tvIndexProgress: TextView
    private lateinit var btnCancelIndex: TextView
    private lateinit var progressIndex: ProgressBar
    private lateinit var tvStatus: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var permissionView: LinearLayout
    private lateinit var contentView: View
    private lateinit var btnGrantPermission: Button
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var recyclerView: RecyclerView

    // Document chips
    private lateinit var chipAll: TextView
    private lateinit var chipPdf: TextView
    private lateinit var chipHwp: TextView
    private lateinit var chipWord: TextView
    private lateinit var chipExcel: TextView
    private lateinit var chipPpt: TextView

    // Image chips
    private lateinit var chipImgAll: TextView
    private lateinit var chipImgJpg: TextView
    private lateinit var chipImgPng: TextView
    private lateinit var chipImgOther: TextView

    private lateinit var adapter: DocAdapter
    private lateinit var indexManager: IndexManager

    private var currentMode: SearchMode = SearchMode.DOCUMENT
    private var docItems: List<DocItem> = emptyList()
    private var imgItems: List<DocItem> = emptyList()
    private var hasScannedDocs: Boolean = false
    private var hasScannedImgs: Boolean = false

    private var selectedDocCategory: DocCategory = DocCategory.ALL
    private var selectedImgCategory: DocCategory = DocCategory.IMG_ALL
    private var currentSort: SortOrder = SortOrder.DATE_DESC

    private var lastDocElapsedMs: Long = 0L
    private var lastImgElapsedMs: Long = 0L
    private var lastDocScanTimeMs: Long = 0L
    private var lastImgScanTimeMs: Long = 0L
    private var cachedIndexStats: IndexStats = IndexStats()

    private val uiScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var scanJob: Job? = null
    private var bodySearchJob: Job? = null
    private var indexJob: Job? = null

    private val statDateFmt = SimpleDateFormat("yy.MM.dd HH:mm", Locale.KOREA)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        indexManager = IndexManager(this)
        bindViews()
        setupRecycler()
        setupListeners()
        updateModeUi()
        updateChipStyles()
        refreshBodyIndexBadgeAsync()
    }

    override fun onResume() {
        super.onResume()
        if (hasStoragePermission()) {
            permissionView.visibility = View.GONE
            contentView.visibility = View.VISIBLE
            val now = System.currentTimeMillis()
            if (currentMode == SearchMode.DOCUMENT) {
                if (!hasScannedDocs || now - lastDocScanTimeMs > 15_000L) startScan(SearchMode.DOCUMENT)
            } else {
                if (!hasScannedImgs || now - lastImgScanTimeMs > 15_000L) startScan(SearchMode.IMAGE)
            }
        } else {
            permissionView.visibility = View.VISIBLE
            contentView.visibility = View.GONE
            tvStatus.text = "권한 허용 후 문서 및 이미지를 검색할 수 있습니다."
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        uiScope.cancel()
    }

    private fun bindViews() {
        etSearch = findViewById(R.id.etSearch)
        btnClear = findViewById(R.id.btnClear)
        btnSort = findViewById(R.id.btnSort)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnModeDoc = findViewById(R.id.btnModeDoc)
        btnModeImg = findViewById(R.id.btnModeImg)
        docFilterScroll = findViewById(R.id.docFilterScroll)
        imgFilterScroll = findViewById(R.id.imgFilterScroll)
        bodySearchBar = findViewById(R.id.bodySearchBar)
        chipBodyMode = findViewById(R.id.chipBodyMode)
        tvBodyBadge = findViewById(R.id.tvBodyBadge)
        btnIndexManage = findViewById(R.id.btnIndexManage)
        indexProgressBarContainer = findViewById(R.id.indexProgressBarContainer)
        tvIndexProgress = findViewById(R.id.tvIndexProgress)
        btnCancelIndex = findViewById(R.id.btnCancelIndex)
        progressIndex = findViewById(R.id.progressIndex)
        tvStatus = findViewById(R.id.tvStatus)
        tvEmpty = findViewById(R.id.tvEmpty)
        permissionView = findViewById(R.id.permissionView)
        contentView = findViewById(R.id.contentView)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        recyclerView = findViewById(R.id.recyclerView)

        chipAll = findViewById(R.id.chipAll)
        chipPdf = findViewById(R.id.chipPdf)
        chipHwp = findViewById(R.id.chipHwp)
        chipWord = findViewById(R.id.chipWord)
        chipExcel = findViewById(R.id.chipExcel)
        chipPpt = findViewById(R.id.chipPpt)

        chipImgAll = findViewById(R.id.chipImgAll)
        chipImgJpg = findViewById(R.id.chipImgJpg)
        chipImgPng = findViewById(R.id.chipImgPng)
        chipImgOther = findViewById(R.id.chipImgOther)
    }

    private fun setupRecycler() {
        adapter = DocAdapter(
            onClick = { item -> openDocument(item, forceChooser = false) },
            onLongClick = { item -> showDocumentOptions(item) }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun setupListeners() {
        btnGrantPermission.setOnClickListener { requestStoragePermission() }

        btnModeDoc.setOnClickListener { switchMode(SearchMode.DOCUMENT) }
        btnModeImg.setOnClickListener { switchMode(SearchMode.IMAGE) }

        btnRefresh.setOnClickListener {
            if (hasStoragePermission()) startScan(currentMode) else requestStoragePermission()
        }

        swipeRefresh.setOnRefreshListener {
            if (hasStoragePermission()) startScan(currentMode) else swipeRefresh.isRefreshing = false
        }

        btnClear.setOnClickListener { etSearch.setText("") }

        chipBodyMode.setOnClickListener { onBodyToggleClicked() }
        btnIndexManage.setOnClickListener { showIndexManageDialog() }
        btnCancelIndex.setOnClickListener {
            indexJob?.cancel()
            tvIndexProgress.text = "색인 중단 중..."
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                btnClear.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                applyFilterAndSort()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnSort.setOnClickListener {
            currentSort = when (currentSort) {
                SortOrder.DATE_DESC -> SortOrder.NAME_ASC
                SortOrder.NAME_ASC -> SortOrder.SIZE_DESC
                SortOrder.SIZE_DESC -> SortOrder.DATE_DESC
            }
            btnSort.text = currentSort.label
            applyFilterAndSort()
        }

        chipAll.setOnClickListener { selectDocCategory(DocCategory.ALL) }
        chipPdf.setOnClickListener { selectDocCategory(DocCategory.PDF) }
        chipHwp.setOnClickListener { selectDocCategory(DocCategory.HWP) }
        chipWord.setOnClickListener { selectDocCategory(DocCategory.WORD) }
        chipExcel.setOnClickListener { selectDocCategory(DocCategory.EXCEL) }
        chipPpt.setOnClickListener { selectDocCategory(DocCategory.PPT) }

        chipImgAll.setOnClickListener { selectImgCategory(DocCategory.IMG_ALL) }
        chipImgJpg.setOnClickListener { selectImgCategory(DocCategory.IMG_JPG) }
        chipImgPng.setOnClickListener { selectImgCategory(DocCategory.IMG_PNG) }
        chipImgOther.setOnClickListener { selectImgCategory(DocCategory.IMG_OTHER) }
    }

    private fun switchMode(mode: SearchMode) {
        if (currentMode == mode) return
        currentMode = mode
        updateModeUi()
        updateChipStyles()

        if (!hasStoragePermission()) return

        if (mode == SearchMode.DOCUMENT && !hasScannedDocs) {
            startScan(SearchMode.DOCUMENT)
        } else if (mode == SearchMode.IMAGE && !hasScannedImgs) {
            startScan(SearchMode.IMAGE)
        } else {
            applyFilterAndSort()
            recyclerView.scrollToPosition(0)
        }
    }

    private fun updateModeUi() {
        val isDoc = (currentMode == SearchMode.DOCUMENT)
        btnModeDoc.setBackgroundResource(if (isDoc) R.drawable.bg_mode_selected else R.drawable.bg_mode_normal)
        btnModeDoc.setTextColor(if (isDoc) 0xFFFFFFFF.toInt() else 0xFFCBD5E1.toInt())

        btnModeImg.setBackgroundResource(if (!isDoc) R.drawable.bg_mode_selected else R.drawable.bg_mode_normal)
        btnModeImg.setTextColor(if (!isDoc) 0xFFFFFFFF.toInt() else 0xFFCBD5E1.toInt())

        docFilterScroll.visibility = if (isDoc) View.VISIBLE else View.GONE
        bodySearchBar.visibility = if (isDoc) View.VISIBLE else View.GONE
        imgFilterScroll.visibility = if (!isDoc) View.VISIBLE else View.GONE

        updateBodyModeChipUi()
    }

    private fun updateBodyModeChipUi() {
        val isDoc = (currentMode == SearchMode.DOCUMENT)
        val hasDb = SearchIndexDb.hasDbFile(this)
        val bodyOn = isDoc && indexManager.isBodyModeEnabled && hasDb

        chipBodyMode.text = if (bodyOn) "본문 포함 ON" else "본문 포함 OFF"
        chipBodyMode.setBackgroundResource(if (bodyOn) R.drawable.bg_body_chip_on else R.drawable.bg_body_chip_off)
        chipBodyMode.setTextColor(
            ContextCompat.getColor(this, if (bodyOn) android.R.color.white else R.color.text_primary)
        )

        etSearch.setHint(
            when {
                !isDoc -> R.string.search_hint_img
                bodyOn -> R.string.search_hint_doc_body
                else -> R.string.search_hint_doc
            }
        )

        tvBodyBadge.text = when {
            !hasDb -> "본문 색인 미생성 (파일명 검색만)"
            cachedIndexStats.totalRows == 0 -> "색인 DB 비어 있음"
            else -> {
                val searchable = cachedIndexStats.okCount + cachedIndexStats.okPreviewCount
                val mb = String.format(Locale.US, "%.1fMB", cachedIndexStats.dbFileBytes / (1024.0 * 1024.0))
                "색인 ${searchable}건 · $mb"
            }
        }
    }

    private fun refreshBodyIndexBadgeAsync() {
        uiScope.launch {
            val stats = withContext(Dispatchers.IO) {
                if (SearchIndexDb.hasDbFile(this@MainActivity)) {
                    SearchIndexDb.getInstance(this@MainActivity).getStats()
                } else {
                    IndexStats()
                }
            }
            cachedIndexStats = stats
            if (stats.totalRows == 0 && !SearchIndexDb.hasDbFile(this@MainActivity)) {
                indexManager.isBodyModeEnabled = false
            }
            updateBodyModeChipUi()
        }
    }

    private fun onBodyToggleClicked() {
        if (!hasStoragePermission()) {
            requestStoragePermission()
            return
        }
        val hasDb = SearchIndexDb.hasDbFile(this)
        if (!hasDb) {
            showFirstIndexPromptDialog()
            return
        }
        val next = !indexManager.isBodyModeEnabled
        indexManager.isBodyModeEnabled = next
        updateBodyModeChipUi()
        applyFilterAndSort()
        if (next) {
            Toast.makeText(this, "본문 포함 검색 ON (새 파일은 '색인 관리'에서 반영)", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showFirstIndexPromptDialog() {
        val msg = "본문 색인을 시작할까요?\n\n" +
            "• 저장 위치: 이 기기 내부 전용 DB (외부 전송·클라우드 백업 없음)\n" +
            "• 지원 형식: HWP(5.0 본문·표+미리보기), HWPX, DOCX, XLSX, XLSM, PPTX, ODT/ODS/ODP, CSV, PDF(선택)\n" +
            "• 안전장치: 파일당 15MB·5만 자 상한, 암호·스캔본 자동 건너뜀, 백그라운드 상시 실행 없음\n" +
            "• '색인 관리'에서 언제든 DB를 즉시 삭제할 수 있습니다."

        AlertDialog.Builder(this)
            .setTitle("오프라인 본문 색인 시작")
            .setMessage(msg)
            .setPositiveButton("색인 시작 (PDF 포함)") { _, _ ->
                indexManager.isIncludePdf = true
                indexManager.isBodyModeEnabled = true
                startIncrementalIndexing(includePdf = true)
            }
            .setNeutralButton("PDF 제외 빠르게") { _, _ ->
                indexManager.isIncludePdf = false
                indexManager.isBodyModeEnabled = true
                startIncrementalIndexing(includePdf = false)
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun showIndexManageDialog() {
        if (!hasStoragePermission()) {
            requestStoragePermission()
            return
        }
        uiScope.launch {
            val stats = withContext(Dispatchers.IO) {
                if (SearchIndexDb.hasDbFile(this@MainActivity)) {
                    SearchIndexDb.getInstance(this@MainActivity).getStats()
                } else {
                    IndexStats()
                }
            }
            cachedIndexStats = stats
            updateBodyModeChipUi()

            val excluded = indexManager.getExcludedFolders()
            val excludedStr = if (excluded.isEmpty()) "없음" else excluded.sorted().joinToString(", ")
            val pdfLabel = if (indexManager.isIncludePdf) "포함" else "제외"
            val lastAtStr = if (stats.lastIndexedAt > 0L) {
                statDateFmt.format(Date(stats.lastIndexedAt))
            } else {
                "기록 없음"
            }
            val dbMb = String.format(Locale.US, "%.2f MB", stats.dbFileBytes / (1024.0 * 1024.0))

            val summaryText = StringBuilder().apply {
                if (!SearchIndexDb.hasDbFile(this@MainActivity)) {
                    append("아직 생성된 본문 색인 DB가 없습니다.\n")
                    append("파일명·초성 검색만 사용하는 상태입니다.\n\n")
                } else {
                    append("• 최근 색인: $lastAtStr\n")
                    append("• DB 용량: $dbMb\n")
                    append("• 본문 색인 성공: ${stats.okCount}건\n")
                    append("• HWP 미리보기 폴백: ${stats.okPreviewCount}건\n")
                    append("• 텍스트 없음(스캔본): ${stats.emptyScanCount}건\n")
                    append("• 암호·배포용 건너뜀: ${stats.encryptedCount}건\n")
                    append("• 15MB 초과 건너뜀: ${stats.tooLargeCount}건\n")
                    append("• 오류/미지원: ${stats.errorCount + stats.unsupportedCount}건\n\n")
                }
                append("• PDF 본문 추출: $pdfLabel\n")
                append("• 제외 폴더 키워드: $excludedStr\n")
                append("※ 백그라운드 상시 실행 없음 / 수정·이동 파일만 증분 반영")
            }.toString()

            val actions = if (SearchIndexDb.hasDbFile(this@MainActivity)) {
                arrayOf(
                    "증분 업데이트 실행 (PDF $pdfLabel)",
                    "PDF 포함 설정 전환 (현재: $pdfLabel)",
                    "제외 폴더 설정 ($excludedStr)",
                    "색인 DB 즉시 삭제"
                )
            } else {
                arrayOf(
                    "본문 색인 시작 (PDF 포함)",
                    "PDF 제외하고 빠르게 시작",
                    "제외 폴더 설정 ($excludedStr)"
                )
            }

            val dialogTitle = if (SearchIndexDb.hasDbFile(this@MainActivity)) {
                "색인 관리 (${stats.okCount + stats.okPreviewCount}건 · $dbMb)"
            } else {
                "본문 색인 관리 (미생성)"
            }

            AlertDialog.Builder(this@MainActivity)
                .setTitle(dialogTitle)
                .setItems(actions) { _, which ->
                    if (SearchIndexDb.hasDbFile(this@MainActivity)) {
                        when (which) {
                            0 -> startIncrementalIndexing(indexManager.isIncludePdf)
                            1 -> {
                                val next = !indexManager.isIncludePdf
                                indexManager.isIncludePdf = next
                                Toast.makeText(
                                    this@MainActivity,
                                    "PDF 본문 추출: ${if (next) "포함" else "제외"} (증분 업데이트 시 반영)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            2 -> showExcludedFoldersDialog()
                            3 -> confirmDeleteIndexDb()
                        }
                    } else {
                        when (which) {
                            0 -> {
                                indexManager.isIncludePdf = true
                                indexManager.isBodyModeEnabled = true
                                startIncrementalIndexing(true)
                            }
                            1 -> {
                                indexManager.isIncludePdf = false
                                indexManager.isBodyModeEnabled = true
                                startIncrementalIndexing(false)
                            }
                            2 -> showExcludedFoldersDialog()
                        }
                    }
                }
                .setNeutralButton("통계 상세") { _, _ ->
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("색인 상태 요약")
                        .setMessage(summaryText)
                        .setPositiveButton("확인", null)
                        .show()
                }
                .setNegativeButton("닫기", null)
                .show()
        }
    }

    private fun showExcludedFoldersDialog() {
        val current = indexManager.getExcludedFolders()
        val presets = arrayOf("보안", "개인", "비밀", "인사")
        val input = EditText(this).apply {
            hint = "제외할 폴더명/경로 키워드 (쉼표로 구분)"
            setText(current.sorted().joinToString(", "))
            setPadding(48, 32, 48, 24)
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(input)
            val tip = TextView(this@MainActivity).apply {
                text = "예시: 보안, 개인, 비밀, 인사 (입력한 단어가 경로에 포함된 문서는 색인·검색 DB에서 제외됩니다)"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
                setPadding(48, 0, 48, 16)
            }
            addView(tip)
        }

        AlertDialog.Builder(this)
            .setTitle("색인 제외 폴더 설정")
            .setView(wrap)
            .setPositiveButton("저장") { _, _ ->
                val raw = input.text?.toString() ?: ""
                val set = raw.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                indexManager.saveExcludedFolders(set)
                Toast.makeText(this, "제외 폴더 ${set.size}건 저장됨 (다음 업데이트 시 적용)", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("추천 추가(보안·개인)") { _, _ ->
                val merged = current + presets.take(2)
                indexManager.saveExcludedFolders(merged)
                Toast.makeText(this, "'보안', '개인' 폴더가 제외 목록에 추가되었습니다.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun confirmDeleteIndexDb() {
        AlertDialog.Builder(this)
            .setTitle("색인 DB 즉시 삭제")
            .setMessage("기기에 저장된 본문 텍스트 색인 DB(doc_body_index.db)를 완전히 삭제하시겠습니까?\n(원본 문서 파일은 전혀 삭제되지 않습니다.)")
            .setPositiveButton("삭제") { _, _ ->
                indexJob?.cancel()
                val ok = SearchIndexDb.deleteDatabaseFile(this)
                indexManager.isBodyModeEnabled = false
                cachedIndexStats = IndexStats()
                updateBodyModeChipUi()
                applyFilterAndSort()
                Toast.makeText(
                    this,
                    if (ok) "본문 색인 DB를 삭제했습니다." else "삭제할 DB 파일이 없습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun startIncrementalIndexing(includePdf: Boolean) {
        if (indexJob?.isActive == true) {
            Toast.makeText(this, "이미 본문 색인이 진행 중입니다.", Toast.LENGTH_SHORT).show()
            return
        }
        indexProgressBarContainer.visibility = View.VISIBLE
        progressIndex.progress = 0
        tvIndexProgress.text = "대상 문서를 확인하는 중..."
        updateBodyModeChipUi()

        indexJob = uiScope.launch {
            try {
                val targetDocs = if (hasScannedDocs && docItems.isNotEmpty()) {
                    docItems
                } else {
                    val scanned = withContext(Dispatchers.IO) { DocumentScanner.scanDocuments() }
                    docItems = scanned
                    hasScannedDocs = true
                    lastDocScanTimeMs = System.currentTimeMillis()
                    scanned
                }

                val summary = indexManager.runIncrementalIndex(
                    docItems = targetDocs,
                    includePdf = includePdf
                ) { prog ->
                    val pct = if (prog.total > 0) (prog.current * 100) / prog.total else 100
                    progressIndex.progress = pct
                    tvIndexProgress.text = "본문 색인 (${prog.current}/${prog.total}) · ${prog.currentFileName}"
                }

                cachedIndexStats = summary.stats
                indexProgressBarContainer.visibility = View.GONE
                updateBodyModeChipUi()
                applyFilterAndSort()

                val secStr = String.format(Locale.US, "%.1f초", summary.elapsedMs / 1000.0)
                val statusMsg = if (summary.cancelled) {
                    "색인 중단됨 (저장됨 ${summary.processedCount}건 · 이어하기 가능)"
                } else {
                    "색인 완료 ($secStr): 신규·갱신 ${summary.processedCount}건 · 유지 ${summary.unchangedCount}건 · 정리 ${summary.removedOrphans}건"
                }
                Toast.makeText(this@MainActivity, statusMsg, Toast.LENGTH_LONG).show()

                if (summary.dbSizeWarning) {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("색인 DB 용량 안내")
                        .setMessage("누적 본문 색인 용량이 권장 기준(약 150MB)에 근접했습니다.\n필요 시 '색인 관리 → 제외 폴더 설정'으로 범위를 줄이거나 DB를 정리해 주세요.")
                        .setPositiveButton("확인", null)
                        .show()
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                indexProgressBarContainer.visibility = View.GONE
                refreshBodyIndexBadgeAsync()
                Toast.makeText(this@MainActivity, "색인이 중단되었습니다. (진행분 보존됨)", Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                indexProgressBarContainer.visibility = View.GONE
                Toast.makeText(this@MainActivity, "색인 중 오류가 발생했습니다.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun selectDocCategory(cat: DocCategory) {
        selectedDocCategory = cat
        updateChipStyles()
        applyFilterAndSort()
    }

    private fun selectImgCategory(cat: DocCategory) {
        selectedImgCategory = cat
        updateChipStyles()
        applyFilterAndSort()
    }

    private fun updateChipStyles() {
        val docPairs = listOf(
            chipAll to DocCategory.ALL,
            chipPdf to DocCategory.PDF,
            chipHwp to DocCategory.HWP,
            chipWord to DocCategory.WORD,
            chipExcel to DocCategory.EXCEL,
            chipPpt to DocCategory.PPT
        )
        for ((view, cat) in docPairs) {
            val selected = (cat == selectedDocCategory)
            view.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_normal)
            view.setTextColor(
                ContextCompat.getColor(this, if (selected) android.R.color.white else R.color.text_primary)
            )
        }

        val imgPairs = listOf(
            chipImgAll to DocCategory.IMG_ALL,
            chipImgJpg to DocCategory.IMG_JPG,
            chipImgPng to DocCategory.IMG_PNG,
            chipImgOther to DocCategory.IMG_OTHER
        )
        for ((view, cat) in imgPairs) {
            val selected = (cat == selectedImgCategory)
            view.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_normal)
            view.setTextColor(
                ContextCompat.getColor(this, if (selected) android.R.color.white else R.color.text_primary)
            )
        }
    }

    private fun startScan(mode: SearchMode) {
        scanJob?.cancel()
        swipeRefresh.isRefreshing = true
        tvStatus.text = if (mode == SearchMode.DOCUMENT) {
            "스마트폰 문서를 스캔하는 중..."
        } else {
            "스마트폰 이미지를 스캔하는 중..."
        }

        scanJob = uiScope.launch {
            val start = System.currentTimeMillis()
            val scanned = withContext(Dispatchers.IO) {
                if (mode == SearchMode.DOCUMENT) DocumentScanner.scanDocuments()
                else DocumentScanner.scanImages()
            }
            val elapsed = System.currentTimeMillis() - start
            val now = System.currentTimeMillis()
            if (mode == SearchMode.DOCUMENT) {
                docItems = scanned
                hasScannedDocs = true
                lastDocElapsedMs = elapsed
                lastDocScanTimeMs = now
            } else {
                imgItems = scanned
                hasScannedImgs = true
                lastImgElapsedMs = elapsed
                lastImgScanTimeMs = now
            }
            swipeRefresh.isRefreshing = false
            if (currentMode == mode) {
                applyFilterAndSort()
            }
        }
    }

    private fun applyFilterAndSort() {
        bodySearchJob?.cancel()

        val isDoc = (currentMode == SearchMode.DOCUMENT)
        val sourceList = if (isDoc) docItems else imgItems
        val selectedCat = if (isDoc) selectedDocCategory else selectedImgCategory
        val allCat = if (isDoc) DocCategory.ALL else DocCategory.IMG_ALL

        val rawQuery = etSearch.text?.toString()?.trim() ?: ""
        val tokens = if (rawQuery.isEmpty()) emptyList() else rawQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }

        val useBodySearch = isDoc &&
            indexManager.isBodyModeEnabled &&
            tokens.isNotEmpty() &&
            SearchIndexDb.hasDbFile(this)

        if (!useBodySearch) {
            val filtered = sourceList.filter { item ->
                if (selectedCat != allCat && item.category != selectedCat) {
                    return@filter false
                }
                if (tokens.isEmpty()) return@filter true

                tokens.all { token ->
                    val lower = token.lowercase(Locale.ROOT)
                    if (KoreanChosung.isChosungOnly(token)) {
                        item.nameChosung.contains(token)
                    } else {
                        item.nameLower.contains(lower) || item.folderLower.contains(lower)
                    }
                }
            }

            val sorted = sortItems(filtered)
            adapter.submitList(sorted)
            tvEmpty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE

            val elapsed = if (isDoc) lastDocElapsedMs else lastImgElapsedMs
            val secStr = String.format(Locale.US, "%.2f초", elapsed / 1000.0)
            val label = if (isDoc) "문서" else "이미지"
            tvStatus.text = if (rawQuery.isEmpty() && selectedCat == allCat) {
                "전체 $label ${sourceList.size}건 ($secStr)"
            } else {
                "검색 결과 ${sorted.size}건 / 전체 $label ${sourceList.size}건"
            }
            return
        }

        // 하이브리드 본문 포함 검색 (파일명·초성·폴더명 OR 본문 FTS4/LIKE, 180ms 디바운스)
        tvStatus.text = "파일명 + 본문 검색 중..."
        val categorySnapshot = selectedCat
        val sortSnapshot = currentSort
        val sourceSnapshot = sourceList

        bodySearchJob = uiScope.launch {
            delay(180L)
            val result = withContext(Dispatchers.IO) {
                val db = SearchIndexDb.getInstance(this@MainActivity)
                val bodySetsByToken = HashMap<String, Set<String>>()
                for (tok in tokens) {
                    if (!KoreanChosung.isChosungOnly(tok)) {
                        bodySetsByToken[tok] = db.queryTokenPaths(tok)
                    }
                }

                val matched = ArrayList<DocItem>()
                val bodyHitPaths = ArrayList<String>()

                for (item in sourceSnapshot) {
                    if (categorySnapshot != DocCategory.ALL && item.category != categorySnapshot) continue
                    val path = item.file.absolutePath
                    var matchedAll = true
                    var anyBodyHit = false

                    for (tok in tokens) {
                        val lower = tok.lowercase(Locale.ROOT)
                        val nameHit = if (KoreanChosung.isChosungOnly(tok)) {
                            item.nameChosung.contains(tok)
                        } else {
                            item.nameLower.contains(lower) || item.folderLower.contains(lower)
                        }
                        val bodyHit = bodySetsByToken[tok]?.contains(path) == true
                        if (bodyHit) anyBodyHit = true
                        if (!nameHit && !bodyHit) {
                            matchedAll = false
                            break
                        }
                    }

                    if (matchedAll) {
                        matched.add(item)
                        if (anyBodyHit) bodyHitPaths.add(path)
                    }
                }

                val sortedBase = when (sortSnapshot) {
                    SortOrder.DATE_DESC -> matched.sortedByDescending { it.lastModified }
                    SortOrder.NAME_ASC -> matched.sortedBy { it.nameLower }
                    SortOrder.SIZE_DESC -> matched.sortedByDescending { it.sizeBytes }
                }

                // 상위 200건의 본문 매칭 항목에 스니펫 부착
                val bodyHitSet = bodyHitPaths.toHashSet()
                val snippetTargetPaths = sortedBase
                    .map { it.file.absolutePath }
                    .filter { it in bodyHitSet }
                    .take(200)
                val snippets = db.fetchSnippets(snippetTargetPaths, tokens)

                val finalItems = sortedBase.map { item ->
                    val sInfo = snippets[item.file.absolutePath]
                    if (sInfo != null) {
                        item.copy(bodySnippet = sInfo.snippet, bodyMatchStatus = sInfo.status)
                    } else {
                        item
                    }
                }
                finalItems to bodyHitSet.size
            }

            val (finalItems, bodyMatchedCount) = result
            adapter.submitList(finalItems, tokens)
            tvEmpty.visibility = if (finalItems.isEmpty()) View.VISIBLE else View.GONE
            tvStatus.text = "검색 ${finalItems.size}건 (본문 ${bodyMatchedCount}건) / 전체 문서 ${sourceSnapshot.size}건"
        }
    }

    private fun sortItems(items: List<DocItem>): List<DocItem> {
        return when (currentSort) {
            SortOrder.DATE_DESC -> items.sortedByDescending { it.lastModified }
            SortOrder.NAME_ASC -> items.sortedBy { it.nameLower }
            SortOrder.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
        }
    }

    private fun openDocument(item: DocItem, forceChooser: Boolean) {
        if (!item.file.exists()) {
            Toast.makeText(this, "파일을 찾을 수 없습니다. 새로고침해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        // .hwpx 파일은 기본 터치 시 앱 내장 100% 오프라인 HWPX 뷰어로 즉시 열기
        if (!forceChooser && item.ext == "hwpx") {
            val viewerIntent = Intent(this, HwpxViewerActivity::class.java).apply {
                putExtra(HwpxViewerActivity.EXTRA_FILE_PATH, item.file.absolutePath)
            }
            startActivity(viewerIntent)
            return
        }
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", item.file)
        val mime = if (forceChooser) "*/*" else DocumentScanner.getMimeType(item.ext)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            if (forceChooser) {
                startActivity(Intent.createChooser(intent, "열기 앱 선택"))
            } else {
                startActivity(intent)
            }
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(Intent.createChooser(fallback, "이 파일을 열 앱 선택"))
            } catch (_: Exception) {
                Toast.makeText(this, "이 형식을 열 수 있는 앱이 설치되어 있지 않습니다.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun shareDocument(item: DocItem) {
        if (!item.file.exists()) return
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", item.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = DocumentScanner.getMimeType(item.ext)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "파일 공유"))
    }

    private fun showDocumentOptions(item: DocItem) {
        val options = arrayOf(
            "다른 앱으로 열기 (앱 선택)",
            "파일 공유 (카톡·메일 등)",
            "저장 경로 복사"
        )
        AlertDialog.Builder(this)
            .setTitle(item.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openDocument(item, forceChooser = true)
                    1 -> shareDocument(item)
                    2 -> {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("path", item.file.absolutePath))
                        Toast.makeText(this, "경로를 복사했습니다: ${item.relativeFolder}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE),
                1001
            )
        }
    }
}
