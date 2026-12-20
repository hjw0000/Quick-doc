package com.local.docquicksearch

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream

class HwpxViewerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_FILE_PATH = "extra_file_path"
    }

    private lateinit var btnBack: TextView
    private lateinit var tvViewerTitle: TextView
    private lateinit var btnPrintPdf: TextView
    private lateinit var btnOpenExternal: TextView
    private lateinit var webView: WebView
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var tvLoadingMsg: TextView

    private val uiScope = CoroutineScope(Dispatchers.Main + Job())

    private var currentFilePath: String? = null
    private var currentFileName: String = "문서.hwpx"
    private var zipEntries: Map<String, ByteArray> = emptyMap()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hwpx_viewer)

        btnBack = findViewById(R.id.btnBack)
        tvViewerTitle = findViewById(R.id.tvViewerTitle)
        btnPrintPdf = findViewById(R.id.btnPrintPdf)
        btnOpenExternal = findViewById(R.id.btnOpenExternal)
        webView = findViewById(R.id.webView)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        tvLoadingMsg = findViewById(R.id.tvLoadingMsg)

        btnBack.setOnClickListener { finish() }
        btnPrintPdf.setOnClickListener { printCurrentDocument() }
        btnOpenExternal.setOnClickListener { openWithExternalApp() }

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = false
            allowFileAccess = true
            allowContentAccess = false
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        webView.addJavascriptInterface(HwpxJsBridge(), "AndroidHwpx")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                loadingOverlay.visibility = View.GONE
            }
        }

        resolveInputAndLoad()
    }

    private fun resolveInputAndLoad() {
        currentFilePath = intent.getStringExtra(EXTRA_FILE_PATH)
        if (currentFilePath == null) {
            Toast.makeText(this, "열 수 있는 HWPX 파일이 없습니다.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val file = File(currentFilePath!!)
        if (!file.exists()) {
            Toast.makeText(this, "파일을 찾을 수 없습니다.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        currentFileName = file.name
        tvViewerTitle.text = currentFileName
        tvLoadingMsg.text = "$currentFileName 불러오는 중..."

        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                loadZipArchive(file)
            }
            if (ok) {
                webView.loadUrl("file:///android_asset/hwpx_viewer.html")
            } else {
                loadingOverlay.visibility = View.GONE
                Toast.makeText(
                    this@HwpxViewerActivity,
                    "HWPX 파일을 읽지 못했습니다. '다른 앱'으로 열어보세요.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun loadZipArchive(file: File): Boolean {
        return try {
            val map = LinkedHashMap<String, ByteArray>()
            FileInputStream(file).use { fis ->
                ZipInputStream(fis).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val name = entry.name
                            // 뷰어 렌더링에 필요한 XML 및 BinData만 메모리에 적재
                            if (name.startsWith("Contents/", ignoreCase = true) ||
                                name.startsWith("BinData/", ignoreCase = true) ||
                                name.equals("version.xml", ignoreCase = true)
                            ) {
                                map[name] = readEntryBytes(zis)
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            if (map.isEmpty()) return false
            zipEntries = map
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun readEntryBytes(zis: ZipInputStream): ByteArray {
        val bos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = zis.read(buf)
            if (n <= 0) break
            bos.write(buf, 0, n)
        }
        return bos.toByteArray()
    }

    private fun printCurrentDocument() {
        try {
            val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
            val jobName = currentFileName.substringBeforeLast('.')
            val adapter = webView.createPrintDocumentAdapter(jobName)
            pm.print(jobName, adapter, PrintAttributes.Builder().build())
        } catch (_: Throwable) {
            Toast.makeText(this, "인쇄 기능을 실행할 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openWithExternalApp() {
        try {
            val path = currentFilePath ?: return
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", File(path))
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "다른 앱으로 열기"))
        } catch (_: Throwable) {
            Toast.makeText(this, "다른 앱으로 열 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    inner class HwpxJsBridge {
        @JavascriptInterface
        fun getFileName(): String = currentFileName

        @JavascriptInterface
        fun getEntryNamesJson(): String {
            val arr = JSONArray()
            for (k in zipEntries.keys) arr.put(k)
            return arr.toString()
        }

        @JavascriptInterface
        fun getEntryText(name: String): String {
            val bytes = zipEntries[name] ?: return ""
            return String(bytes, Charsets.UTF_8)
        }

        @JavascriptInterface
        fun getEntryBase64(name: String): String {
            val bytes = zipEntries[name] ?: return ""
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }
}
