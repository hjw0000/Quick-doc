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
    private lateinit var tvStatus: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var permissionView: LinearLayout
    private lateinit var contentView: View
    private lateinit var btnGrantPermission: Button
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var recyclerView: RecyclerView

    private lateinit var chipAll: TextView
    private lateinit var chipPdf: TextView
    private lateinit var chipHwp: TextView
    private lateinit var chipExcel: TextView
    private lateinit var chipPpt: TextView

    private lateinit var adapter: DocAdapter
    private var allDocs: List<DocItem> = emptyList()
    private var selectedCategory: DocCategory = DocCategory.ALL
    private var currentSort: SortOrder = SortOrder.DATE_DESC
    private var lastScanElapsedMs: Long = 0L
    private var lastScanTimeMs: Long = 0L

    private val uiScope = CoroutineScope(Dispatchers.Main + Job())
    private var scanJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        setupRecycler()
        setupListeners()
        updateChipStyles()
    }

    override fun onResume() {
        super.onResume()
        if (hasStoragePermission()) {
            permissionView.visibility = View.GONE
            contentView.visibility = View.VISIBLE
            if (allDocs.isEmpty() || System.currentTimeMillis() - lastScanTimeMs > 15_000L) {
                startScan()
            }
        } else {
            permissionView.visibility = View.VISIBLE
            contentView.visibility = View.GONE
            tvStatus.text = "권한 허용 후 문서를 검색할 수 있습니다."
        }
    }

    private fun bindViews() {
        etSearch = findViewById(R.id.etSearch)
        btnClear = findViewById(R.id.btnClear)
        btnSort = findViewById(R.id.btnSort)
        btnRefresh = findViewById(R.id.btnRefresh)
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
        chipExcel = findViewById(R.id.chipExcel)
        chipPpt = findViewById(R.id.chipPpt)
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

        btnRefresh.setOnClickListener {
            if (hasStoragePermission()) startScan() else requestStoragePermission()
        }

        swipeRefresh.setOnRefreshListener {
            if (hasStoragePermission()) startScan() else swipeRefresh.isRefreshing = false
        }

        btnClear.setOnClickListener {
            etSearch.setText("")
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

        chipAll.setOnClickListener { selectCategory(DocCategory.ALL) }
        chipPdf.setOnClickListener { selectCategory(DocCategory.PDF) }
        chipHwp.setOnClickListener { selectCategory(DocCategory.HWP) }
        chipExcel.setOnClickListener { selectCategory(DocCategory.EXCEL) }
        chipPpt.setOnClickListener { selectCategory(DocCategory.PPT) }
    }

    private fun selectCategory(cat: DocCategory) {
        selectedCategory = cat
        updateChipStyles()
        applyFilterAndSort()
    }

    private fun updateChipStyles() {
        val pairs = listOf(
            chipAll to DocCategory.ALL,
            chipPdf to DocCategory.PDF,
            chipHwp to DocCategory.HWP,
            chipExcel to DocCategory.EXCEL,
            chipPpt to DocCategory.PPT
        )
        for ((view, cat) in pairs) {
            val selected = (cat == selectedCategory)
            view.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip_normal)
            view.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (selected) android.R.color.white else R.color.text_primary
                )
            )
        }
    }

    private fun startScan() {
        scanJob?.cancel()
        swipeRefresh.isRefreshing = true
        tvStatus.text = "스마트폰 문서를 스캔하는 중..."

        scanJob = uiScope.launch {
            val start = System.currentTimeMillis()
            val scanned = withContext(Dispatchers.IO) {
                DocumentScanner.scanAllDocuments()
            }
            lastScanElapsedMs = System.currentTimeMillis() - start
            lastScanTimeMs = System.currentTimeMillis()
            allDocs = scanned
            swipeRefresh.isRefreshing = false
            applyFilterAndSort()
        }
    }

    private fun applyFilterAndSort() {
        val rawQuery = etSearch.text?.toString()?.trim() ?: ""
        val tokens = if (rawQuery.isEmpty()) emptyList() else rawQuery.split(Regex("\\s+"))

        val filtered = allDocs.filter { item ->
            if (selectedCategory != DocCategory.ALL && item.category != selectedCategory) {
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

        val secStr = String.format(Locale.US, "%.2f초", lastScanElapsedMs / 1000.0)
        tvStatus.text = if (rawQuery.isEmpty() && selectedCategory == DocCategory.ALL) {
            "전체 문서 ${allDocs.size}건 ($secStr)"
        } else {
            "검색 결과 ${sorted.size}건 / 전체 ${allDocs.size}건"
        }
    }

    private fun openDocument(item: DocItem, forceChooser: Boolean) {
        if (!item.file.exists()) {
            Toast.makeText(this, "파일을 찾을 수 없습니다. 새로고침해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", item.file)
        val mime = DocumentScanner.getMimeType(item.ext)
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
                startActivity(Intent.createChooser(fallback, "이 문서를 열 앱 선택"))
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
        startActivity(Intent.createChooser(intent, "문서 공유"))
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
