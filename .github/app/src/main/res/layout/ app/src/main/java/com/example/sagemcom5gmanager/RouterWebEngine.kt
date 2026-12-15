package com.example.sagemcom5gmanager

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class RouterWebEngine(
    context: Context,
    private val onSignalUpdated: (SignalData) -> Unit,
    private val onDevicesUpdated: (List<ConnectedDevice>) -> Unit,
    private val onStatusMessage: (String) -> Unit
) {
    data class SignalData(
        val rssi: String = "-",
        val rsrp: String = "-",
        val rsrq: String = "-",
        val sinr: String = "-",
        val pci: String = "-",
        val gci: String = "-",
        val earfcn: String = "-",
        val bandwidth: String = "-",
        val provider: String = "-"
    )

    data class ConnectedDevice(
        val name: String,
        val mac: String,
        val ip: String
    )

    private val handler = Handler(Looper.getMainLooper())
    private var isLoggedIn = false
    private var isPolling = false

    @SuppressLint("SetJavaScriptEnabled")
    val webView: WebView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true

        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!isLoggedIn) {
                    onStatusMessage("جاهز لتسجيل الدخول...")
                }
            }
        }
    }

    fun login(ip: String, username: String, password: String) {
        webView.loadUrl("http://$ip/#/")
        handler.postDelayed({
            val jsLogin = """
                (function() {
                    var inputs = document.querySelectorAll('input');
                    var userField = null, passField = null;
                    for (var i = 0; i < inputs.length; i++) {
                        if (inputs[i].type === 'text') userField = inputs[i];
                        if (inputs[i].type === 'password') passField = inputs[i];
                    }
                    if (userField && passField) {
                        userField.value = '$username';
                        userField.dispatchEvent(new Event('input', { bubbles: true }));
                        passField.value = '$password';
                        passField.dispatchEvent(new Event('input', { bubbles: true }));
                        var btn = document.querySelector('button[type="submit"], button.btn-primary, input[type="submit"]');
                        if (btn) btn.click();
                        return 'LOGIN_SUBMITTED';
                    }
                    return 'ALREADY_LOGGED_IN';
                })();
            """.trimIndent()

            webView.evaluateJavascript(jsLogin) {
                isLoggedIn = true
                onStatusMessage("تم الدخول، جاري جلب الأجهزة والإشارة...")
                handler.postDelayed({
                    scrapeDevicesFromHome()
                    handler.postDelayed({ navigateToMobileConfig(ip) }, 1500)
                }, 2500)
            }
        }, 2000)
    }

    fun fetchConnectedDevices(ip: String) {
        isPolling = false
        webView.loadUrl("http://$ip/#/")
        handler.postDelayed({
            scrapeDevicesFromHome()
        }, 2000)
    }

    private fun scrapeDevicesFromHome() {
        val jsDevices = """
            (function() {
                var list = [];
                var text = document.body.innerText;
                var lines = text.split('\n').map(l => l.trim()).filter(l => l.length > 0);
                for (var i = 0; i < lines.length; i++) {
                    if (lines[i].startsWith('MAC:')) {
                        var name = (i > 0) ? lines[i - 1] : 'Unknown Device';
                        var mac = lines[i].replace('MAC:', '').trim();
                        var ip = (i + 1 < lines.length && lines[i + 1].startsWith('IP:')) 
                                 ? lines[i + 1].replace('IP:', '').trim() : '-';
                        list.push({name: name, mac: mac, ip: ip});
                    }
                }
                return JSON.stringify(list);
            })();
        """.trimIndent()

        webView.evaluateJavascript(jsDevices) { rawJson ->
            try {
                val cleanJson = rawJson.removeSurrounding("\"").replace("\\\"", "\"")
                val arr = JSONArray(cleanJson)
                val devices = mutableListOf<ConnectedDevice>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    devices.add(
                        ConnectedDevice(
                            name = obj.optString("name", "جهاز غير معروف"),
                            mac = obj.optString("mac", "-"),
                            ip = obj.optString("ip", "-")
                        )
                    )
                }
                onDevicesUpdated(devices)
                onStatusMessage("تم تحديث قائمة الأجهزة (${devices.size} جهاز)")
            } catch (e: Exception) {
            }
        }
    }

    fun navigateToMobileConfig(ip: String) {
        webView.loadUrl("http://$ip/#/internetConnectivity/mobileConfiguration")
        val jsClickTile = """
            (function() {
                var elements = document.querySelectorAll('*');
                for (var i = 0; i < elements.length; i++) {
                    if (elements[i].innerText && elements[i].innerText.trim() === 'Mobile Configuration') {
                        elements[i].click();
                        break;
                    }
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(jsClickTile, null)
        startPollingSignal()
    }

    private fun startPollingSignal() {
        if (isPolling) return
        isPolling = true
        val pollRunnable = object : Runnable {
            override fun run() {
                if (!isPolling) return
                scrapeTableValues()
                handler.postDelayed(this, 3000)
            }
        }
        handler.post(pollRunnable)
    }

    private fun scrapeTableValues() {
        val jsScrape = """
            (function() {
                var data = {};
                var rows = document.querySelectorAll('tr');
                for (var i = 0; i < rows.length; i++) {
                    var cells = rows[i].querySelectorAll('td, th');
                    if (cells.length >= 2) {
                        var key = cells[0].innerText.trim();
                        var val = cells[1].innerText.trim();
                        data[key] = val;
                    }
                }
                return JSON.stringify(data);
            })();
        """.trimIndent()

        webView.evaluateJavascript(jsScrape) { rawJson ->
            try {
                val cleanJson = rawJson.removeSurrounding("\"").replace("\\\"", "\"")
                val json = JSONObject(cleanJson)

                val bwDl = json.optString("Bandwidth Dl", "-")
                val bwUl = json.optString("Bandwidth Ul", "-")

                val signal = SignalData(
                    rssi = json.optString("RSSI", "-"),
                    rsrp = json.optString("RSRP", "-"),
                    rsrq = json.optString("RSRQ", "-"),
                    sinr = json.optString("SINR", "-"),
                    pci = json.optString("PCI", "-"),
                    gci = json.optString("GCI", "-"),
                    earfcn = json.optString("Connection Info", "-"),
                    bandwidth = "$bwDl / $bwUl MHz",
                    provider = json.optString("Service Provider", "-")
                )
                onSignalUpdated(signal)
            } catch (e: Exception) {
            }
        }
    }

    fun unlockHiddenElements() {
        val jsUnlock = """
            (function() {
                var hidden = document.querySelectorAll('[style*="display: none"], [style*="display:none"], .hidden, .ng-hide');
                for (var i = 0; i < hidden.length; i++) {
                    hidden[i].style.display = 'block';
                    hidden[i].classList.remove('hidden', 'ng-hide');
                }
                var disabled = document.querySelectorAll('select[disabled], input[disabled]');
                for (var j = 0; j < disabled.length; j++) {
                    disabled[j].removeAttribute('disabled');
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(jsUnlock, null)
    }

    fun rebootRouter(ip: String) {
        isPolling = false
        webView.loadUrl("http://$ip/#/mybox/maintenance")
        handler.postDelayed({
            val jsReboot = """
                (function() {
                    var btns = document.querySelectorAll('button');
                    for (var i = 0; i < btns.length; i++) {
                        if (btns[i].innerText.toLowerCase().includes('reboot')) {
                            btns[i].click();
                            break;
                        }
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(jsReboot, null)
            onStatusMessage("تم إرسال أمر إعادة التشغيل")
        }, 2000)
    }
}
