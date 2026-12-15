package com.sagemcom.manager

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

class MainActivity : Activity() {
    private val routerUrl = "http://192.168.1.1/"
    private lateinit var webView: WebView
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        configureWebView()
        updateConnectionStatus()
        if (savedInstanceState == null) webView.loadUrl(routerUrl)
        else webView.restoreState(savedInstanceState)
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(Color.rgb(245, 248, 250))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 14, 18, 12)
            setBackgroundColor(Color.rgb(16, 28, 38))
        }
        val title = TextView(this).apply {
            text = "Sagemcom 5G Manager"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.END
        }
        status = TextView(this).apply {
            text = "جارٍ فحص الاتصال بالراوتر..."
            textSize = 13f
            setTextColor(Color.rgb(190, 220, 230))
            gravity = Gravity.END
            setPadding(0, 6, 0, 0)
        }
        header.addView(title)
        header.addView(status)
        root.addView(header)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
        }
        root.addView(progress, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 4
        ))

        webView = WebView(this)
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.rgb(16, 28, 38))
        }
        nav.addView(navButton("رجوع") { if (webView.canGoBack()) webView.goBack() })
        nav.addView(navButton("الرئيسية") { webView.loadUrl(routerUrl) })
        nav.addView(navButton("تحديث") { updateConnectionStatus(); webView.reload() })
        nav.addView(navButton("فحص API") { probeRouterApi() })
        root.addView(nav)
        setContentView(root)
    }

    private fun navButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(8, 126, 155))
            setOnClickListener { action() }
            val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(5, 0, 5, 0)
            layoutParams = lp
        }

    private fun configureWebView() {
        CookieManager.getInstance().setAcceptCookie(true)
        webView.settings.apply {
            javaScriptEnabled = true // Required by the router's own administration interface.
            domStorageEnabled = true
            loadsImagesAutomatically = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                // Keep navigation within the router's local administration host.
                return !(uri.scheme == "http" && uri.host == "192.168.1.1") &&
                       !(uri.scheme == "https" && uri.host == "192.168.1.1")
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                progress.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String) {
                progress.visibility = View.GONE
                updateConnectionStatus()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    progress.visibility = View.GONE
                    status.text = "تعذّر الوصول. اتصل بشبكة الراوتر وافتح 192.168.1.1"
                }
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: android.webkit.SslErrorHandler,
                error: android.net.http.SslError
            ) {
                handler.cancel()
            }
        }
    }


    // Safe, unauthenticated endpoint discovery only. This does not submit credentials
    // or invoke configuration-changing router actions.
    private fun probeRouterApi() {
        status.text = "جارٍ فحص واجهات الراوتر محلياً..."
        Thread {
            fun probe(path: String): String {
                return try {
                    val connection = java.net.URL("http://192.168.1.1$path")
                        .openConnection() as java.net.HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 3500
                    connection.readTimeout = 3500
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("Accept", "application/json, text/plain, */*")
                    val code = connection.responseCode
                    connection.disconnect()
                    "$path = HTTP $code"
                } catch (e: Exception) {
                    "$path = ${e.javaClass.simpleName}"
                }
            }

            val legacy = probe("/cgi/json-req")
            val rest = probe("/api/v1/")
            runOnUiThread {
                status.text = "نتيجة الفحص (مؤشر أولي فقط):\\n$legacy\\n$rest"
                Toast.makeText(
                    this,
                    "اكتمل الفحص دون إرسال بيانات الدخول",
                    Toast.LENGTH_LONG
                ).show()
            }
        }.start()
    }

    private fun updateConnectionStatus() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(network)
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        status.text = if (onWifi) {
            "متصل عبر Wi‑Fi • افتح جلسة إدارة الراوتر"
        } else {
            "غير متصل عبر Wi‑Fi • اتصل بشبكة الراوتر أولاً"
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android API, retained for back navigation")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
