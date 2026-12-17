package app.practices

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.content.res.Configuration
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONArray
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notif.channels(this)
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.host == "appassets.androidplatform.net") return false
                startActivity(Intent(Intent.ACTION_VIEW, u)); return true
            }
        }
        web.addJavascriptInterface(Bridge(), "Android")
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        web.setBackgroundColor(if (night) 0xFF141632.toInt() else 0xFFFFF7EF.toInt())
        val fs = resources.configuration.fontScale
        web.settings.textZoom = (minOf(fs, 1.15f) * 100).toInt()
        val root = android.widget.FrameLayout(this)
        root.setBackgroundColor(if (night) 0xFF141632.toInt() else 0xFFFFF7EF.toInt())
        root.addView(web, android.widget.FrameLayout.LayoutParams(-1, -1))
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
                v.setPadding(b.left, b.top, b.right, b.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(root)
        root.requestApplyInsets()
        if (Build.VERSION.SDK_INT >= 30) {
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (night) 0 else light, light)
        }
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() { super.onResume(); Notif.clearTimer(this) }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }

    private fun js(code: String) = runOnUiThread { web.evaluateJavascript(code, null) }

    inner class Bridge {
        @JavascriptInterface fun keepScreen(on: Boolean) = runOnUiThread {
            if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        @JavascriptInterface fun scheduleAlarms(json: String) {
            Alarms.cancelTimer(this@MainActivity)
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                Alarms.timer(this@MainActivity, i, o.getLong("at"), o.optString("title"), o.optString("text"), o.optBoolean("last"))
            }
        }
        @JavascriptInterface fun cancelAlarms() = Alarms.cancelTimer(this@MainActivity)
        @JavascriptInterface fun setReminders(json: String) {
            getSharedPreferences("rem", MODE_PRIVATE).edit().putString("cfg", json).apply()
            Alarms.reminders(this@MainActivity)
        }
        @JavascriptInterface fun updateWidget(json: String) {
            getSharedPreferences("widget", MODE_PRIVATE).edit().putString("data", json).apply()
            PracticeWidget.refresh(this@MainActivity)
        }
        @JavascriptInterface fun versionCode(): Int =
            packageManager.getPackageInfo(packageName, 0).let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else @Suppress("DEPRECATION") it.versionCode }
        @JavascriptInterface fun installUpdate(url: String) {
            if (!url.startsWith("https://github.com/princelemonsb/practices-app/")) return
            Thread {
                try {
                    js("onUpd('Скачиваю…')")
                    var u = URL(url); var c: HttpURLConnection
                    var hops = 0
                    while (true) {
                        c = u.openConnection() as HttpURLConnection
                        c.instanceFollowRedirects = false; c.connectTimeout = 15000; c.readTimeout = 30000
                        val code = c.responseCode
                        if (code in 300..399 && hops++ < 5) { u = URL(u, c.getHeaderField("Location")); c.disconnect(); continue }
                        if (code != 200) throw Exception("HTTP $code")
                        break
                    }
                    val dir = File(cacheDir, "upd").apply { mkdirs() }
                    val f = File(dir, "practices.apk")
                    val total = c.contentLengthLong
                    c.inputStream.use { inp -> f.outputStream().use { out ->
                        val buf = ByteArray(65536); var n: Int; var got = 0L; var last = -1L
                        while (inp.read(buf).also { n = it } > 0) {
                            out.write(buf, 0, n); got += n
                            if (total > 0) { val p = got * 100 / total; if (p / 10 != last / 10) { last = p; js("onUpd('Скачиваю… $p%')") } }
                        }
                    } }
                    js("onUpd('Открываю установку…')")
                    val uri = FileProvider.getUriForFile(this@MainActivity, "app.practices.files", f)
                    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    runOnUiThread { startActivity(i) }
                } catch (e: Exception) {
                    js("onUpd('Не получилось скачать. Проверь интернет и нажми ещё раз.')")
                }
            }.start()
        }
        @JavascriptInterface fun openUrl(url: String) {
            if (url.startsWith("https://")) runOnUiThread { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
}
