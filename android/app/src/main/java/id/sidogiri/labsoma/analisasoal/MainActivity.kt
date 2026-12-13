package id.sidogiri.labsoma.analisasoal

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintManager
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    companion object {
        /** Alamat aplikasi web. Ganti di sini bila alamat GitHub Pages berubah. */
        const val APP_URL = "https://labsomapps.github.io/analisasoal/"

        /** Situs yang boleh dibuka di dalam aplikasi; selain ini dibuka di browser. */
        private val INTERNAL_HOSTS = setOf("labsomapps.github.io")

        const val CHANNEL_ID = "labsoma_umum"
        private const val OFFLINE_URL = "file:///android_asset/offline.html"
    }

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private var bridgeJs: String = ""
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var lastBackPress = 0L
    private var notifId = 1000

    /** true saat aplikasi sedang tidak tampil di layar (untuk notifikasi latar belakang) */
    @Volatile private var inBackground = false

    private val pickFile =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            fileCallback?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            )
            fileCallback = null
        }

    private val askNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webview)
        progress = findViewById(R.id.progress)

        // Jaga isi agar tidak tertutup status bar / tombol navigasi (Android 15 edge-to-edge)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById<View>(R.id.root)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            insets
        }

        bridgeJs = try {
            assets.open("bridge.js").bufferedReader().use { it.readText() }
        } catch (e: Exception) { "" }

        createNotificationChannel()
        requestNotificationPermissionIfNeeded()
        setupWebView()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(startUrlFrom(intent))
        }
    }

    private fun isInternal(uri: Uri): Boolean = uri.host?.let { it in INTERNAL_HOSTS } ?: false

    private fun startUrlFrom(intent: Intent?): String {
        val data = intent?.data
        return if (data != null && isInternal(data)) data.toString() else APP_URL
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val data = intent.data
        if (data != null && isInternal(data)) webView.loadUrl(data.toString())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        inBackground = false
        webView.onResume()
    }

    override fun onPause() {
        // WebView tetap berjalan (tidak dijeda) agar penyimpanan yang sedang berjalan selesai
        inBackground = true
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // WebView
    // ------------------------------------------------------------------
    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true          // login & pengaturan disimpan di localStorage
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            textZoom = 100                     // ukuran huruf HP tidak merusak tata letak
            mediaPlaybackRequiresUserGesture = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            userAgentString = "$userAgentString AnalisaSoalApp/1.0"
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.addJavascriptInterface(WebBridge(), "AndroidApp")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme ?: ""
                if ((scheme == "https" || scheme == "http") && isInternal(uri)) return false
                if (scheme == "file") return false
                openExternal(uri)          // WhatsApp, email, Google Sheets, dll. dibuka di aplikasinya
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                progress.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String?) {
                progress.visibility = View.GONE
                if (bridgeJs.isNotEmpty() && url != null && !url.startsWith(OFFLINE_URL)) {
                    view.evaluateJavascript(bridgeJs, null)
                }
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) view.loadUrl(OFFLINE_URL)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
            }

            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    pickFile.launch(params.createIntent())
                    true
                } catch (e: ActivityNotFoundException) {
                    fileCallback = null
                    toast("Tidak ada aplikasi untuk memilih file")
                    false
                }
            }
        }

        // Unduhan biasa (http/https). Unduhan blob:/data: ditangani bridge.js -> saveFile()
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (!url.startsWith("http")) return@setDownloadListener
            try {
                val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val req = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    addRequestHeader("User-Agent", userAgent)
                    addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                    setTitle(name)
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                }
                (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                toast("Mengunduh $name…")
            } catch (e: Exception) {
                openExternal(Uri.parse(url))
            }
        }
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            toast("Tidak ada aplikasi untuk membuka tautan ini")
        }
    }

    // ------------------------------------------------------------------
    // Tombol KEMBALI: tutup jendela/menu → menu sebelumnya → Dashboard → keluar (tekan 2x)
    // ------------------------------------------------------------------
    private fun handleBack() {
        if (webView.url?.startsWith(OFFLINE_URL) == true) {
            confirmExit(); return
        }
        webView.evaluateJavascript(
            "(function(){try{return window.__asBack?window.__asBack():false}catch(e){return false}})()"
        ) { result ->
            if (result == "true") return@evaluateJavascript
            if (webView.canGoBack()) {
                webView.goBack()
            } else {
                confirmExit()
            }
        }
    }

    private fun confirmExit() {
        val now = System.currentTimeMillis()
        if (now - lastBackPress < 2000) {
            finish()
        } else {
            lastBackPress = now
            toast("Tekan sekali lagi untuk keluar")
        }
    }

    // ------------------------------------------------------------------
    // Notifikasi
    // ------------------------------------------------------------------
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = getString(R.string.channel_desc) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            askNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun showNotification(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(ContextCompat.getColor(this, R.color.brand))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(notifId++, n)
        } catch (e: SecurityException) { /* izin notifikasi ditolak */ }
    }

    // ------------------------------------------------------------------
    // Cetak: window.print() di halaman web diarahkan ke layanan cetak Android
    // (bisa ke printer atau "Simpan sebagai PDF")
    // ------------------------------------------------------------------
    private fun printPage(jobName: String, landscape: Boolean) {
        val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
        val inner = webView.createPrintDocumentAdapter(jobName)
        val adapter = object : PrintDocumentAdapter() {
            override fun onStart() = inner.onStart()
            override fun onLayout(
                oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?, callback: PrintDocumentAdapter.LayoutResultCallback?, extras: Bundle?
            ) = inner.onLayout(oldAttributes, newAttributes, cancellationSignal, callback, extras)

            override fun onWrite(
                pages: Array<out PageRange>?, destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?, callback: PrintDocumentAdapter.WriteResultCallback?
            ) = inner.onWrite(pages, destination, cancellationSignal, callback)

            override fun onFinish() {
                inner.onFinish()
                // beri tahu halaman bahwa pencetakan selesai (membersihkan area cetak)
                webView.evaluateJavascript("window.__asAfterPrint && window.__asAfterPrint()", null)
            }
        }
        val media = if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape()
                    else PrintAttributes.MediaSize.ISO_A4.asPortrait()
        val attrs = PrintAttributes.Builder()
            .setMediaSize(media)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        pm.print(jobName, adapter, attrs)
    }

    // ------------------------------------------------------------------
    // Simpan file (unduhan blob:/data: dari halaman, mis. ekspor Excel/PDF)
    // ------------------------------------------------------------------
    private fun saveBase64File(fileName: String, mime: String, base64: String) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "unduhan" }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Tidak bisa membuat file")
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                FileOutputStream(File(dir, safeName)).use { it.write(bytes) }
            }
            toast("Tersimpan di folder Download: $safeName")
            showNotification("Unduhan selesai", "$safeName tersimpan di folder Download.")
        } catch (e: Exception) {
            toast("Gagal menyimpan file: ${e.message}")
        }
    }

    private fun toast(msg: String) = runOnUiThread {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    // ------------------------------------------------------------------
    // Jembatan yang dipanggil dari JavaScript (window.AndroidApp)
    // ------------------------------------------------------------------
    inner class WebBridge {
        @JavascriptInterface fun isApp(): Boolean = true

        @JavascriptInterface fun appVersion(): String = BuildConfigCompat.VERSION

        /** Tampilkan notifikasi. onlyBackground=true: hanya bila aplikasi sedang tidak dibuka. */
        @JavascriptInterface
        fun notify(title: String?, body: String?, onlyBackground: Boolean) {
            if (onlyBackground && !inBackground) return
            runOnUiThread { showNotification(title ?: getString(R.string.app_name), body ?: "") }
        }

        @JavascriptInterface
        fun print(jobName: String?, landscape: Boolean) {
            runOnUiThread { printPage(jobName?.ifBlank { null } ?: getString(R.string.app_name), landscape) }
        }

        @JavascriptInterface
        fun saveFile(fileName: String?, mime: String?, base64: String?) {
            if (base64.isNullOrEmpty()) return
            saveBase64File(fileName ?: "unduhan", mime ?: "application/octet-stream", base64)
        }

        @JavascriptInterface
        fun reload() = runOnUiThread { webView.loadUrl(APP_URL) }

        @JavascriptInterface
        fun toast(message: String?) = this@MainActivity.toast(message ?: "")

        @JavascriptInterface
        fun exitApp() = runOnUiThread { finish() }
    }
}

/** Versi aplikasi untuk ditampilkan di halaman (tanpa bergantung pada BuildConfig). */
object BuildConfigCompat {
    const val VERSION = "1.0"
}
