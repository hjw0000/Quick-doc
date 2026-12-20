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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    private val uiScope = CoroutineScope(Dispatchers.Main + Job())
    private var scanJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupRecycler()
        setupListeners()
        updateModeUi()
        updateChipStyles()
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

    private fun bindViews() {
        etSearch = findViewById(R.id.etSearch)
        btnClear = findViewById(R.id.btnClear)
        btnSort = findViewById(R.id.btnSort)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnModeDoc = findViewById(R.id.btnModeDoc)
        btnModeImg = findViewById(R.id.btnModeImg)
        docFilterScroll = findViewById(R.id.docFilterScroll)
        imgFilterScroll = findViewById(R.id.imgFilterScroll)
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
        imgFilterScroll.visibility = if (!isDoc) View.VISIBLE else View.GONE
        etSearch.setHint(if (isDoc) R.string.search_hint_doc else R.string.search_hint_img)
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
        val isDoc = (currentMode == SearchMode.DOCUMENT)
        val sourceList = if (isDoc) docItems else imgItems
        val selectedCat = if (isDoc) selectedDocCategory else selectedImgCategory
        val allCat = if (isDoc) DocCategory.ALL else DocCategory.IMG_ALL

        val rawQuery = etSearch.text?.toString()?.trim() ?: ""
        val tokens = if (rawQuery.isEmpty()) emptyList() else rawQuery.split(Regex("\\s+"))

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

        val sorted = when (currentSort) {
            SortOrder.DATE_DESC -> filtered.sortedByDescending { it.lastModified }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.nameLower }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
        }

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
