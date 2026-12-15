package com.example.sagemcom5gmanager

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var engine: RouterWebEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val etIp = findViewById<EditText>(R.id.etIp)
        val etUser = findViewById<EditText>(R.id.etUser)
        val etPass = findViewById<EditText>(R.id.etPass)
        val btnConnect = findViewById<Button>(R.id.btnConnect)

        val tvRsrp = findViewById<TextView>(R.id.tvRsrp)
        val tvSinr = findViewById<TextView>(R.id.tvSinr)
        val tvRsrq = findViewById<TextView>(R.id.tvRsrq)
        val tvRssi = findViewById<TextView>(R.id.tvRssi)
        val tvEarfcn = findViewById<TextView>(R.id.tvEarfcn)
        val tvBandwidth = findViewById<TextView>(R.id.tvBandwidth)
        val tvPci = findViewById<TextView>(R.id.tvPci)
        val tvGci = findViewById<TextView>(R.id.tvGci)
        val tvDevicesList = findViewById<TextView>(R.id.tvDevicesList)

        val btnUnlockBands = findViewById<Button>(R.id.btnUnlockBands)
        val btnRefreshDevices = findViewById<Button>(R.id.btnRefreshDevices)
        val btnToggleWebView = findViewById<Button>(R.id.btnToggleWebView)
        val btnReboot = findViewById<Button>(R.id.btnReboot)
        val webViewContainer = findViewById<FrameLayout>(R.id.webViewContainer)

        engine = RouterWebEngine(
            context = this,
            onSignalUpdated = { data ->
                runOnUiThread {
                    tvRsrp.text = "${data.rsrp} dBm"
                    tvRsrp.setTextColor(getRsrpColor(data.rsrp))

                    tvSinr.text = "${data.sinr} dB"
                    tvSinr.setTextColor(getSinrColor(data.sinr))

                    tvRsrq.text = "${data.rsrq} dB"
                    tvRssi.text = "${data.rssi} dBm"

                    val bandName = earfcnToBand(data.earfcn)
                    tvEarfcn.text = "${data.earfcn} ($bandName)"
                    tvBandwidth.text = data.bandwidth
                    tvPci.text = data.pci
                    tvGci.text = data.gci
                    tvStatus.text = "متصل (${data.provider})"
                }
            },
            onDevicesUpdated = { devices ->
                runOnUiThread {
                    if (devices.isEmpty()) {
                        tvDevicesList.text = "لم يتم العثور على أجهزة متصلة."
                    } else {
                        val sb = StringBuilder()
                        devices.forEachIndexed { index, dev ->
                            sb.append("${index + 1}. ${dev.name}\n   IP: ${dev.ip}  |  MAC: ${dev.mac}\n\n")
                        }
                        tvDevicesList.text = sb.toString().trim()
                    }
                }
            },
            onStatusMessage = { msg ->
                runOnUiThread { tvStatus.text = "الحالة: $msg" }
            }
        )

        webViewContainer.addView(engine.webView)

        btnConnect.setOnClickListener {
            engine.login(
                etIp.text.toString().trim(),
                etUser.text.toString().trim(),
                etPass.text.toString().trim()
            )
        }

        btnUnlockBands.setOnClickListener {
            engine.unlockHiddenElements()
            webViewContainer.visibility = View.VISIBLE
            Toast.makeText(this, "تم فك قفل القوائم المخفية في الصفحة أدناه", Toast.LENGTH_SHORT).show()
        }

        btnRefreshDevices.setOnClickListener {
            engine.fetchConnectedDevices(etIp.text.toString().trim())
        }

        btnToggleWebView.setOnClickListener {
            webViewContainer.visibility =
                if (webViewContainer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        btnReboot.setOnClickListener {
            engine.rebootRouter(etIp.text.toString().trim())
        }
    }

    private fun getRsrpColor(rsrpStr: String): Int {
        val valNum = rsrpStr.toIntOrNull() ?: return Color.WHITE
        return when {
            valNum >= -85 -> Color.parseColor("#4CAF50")
            valNum >= -100 -> Color.parseColor("#FFCA28")
            else -> Color.parseColor("#F44336")
        }
    }

    private fun getSinrColor(sinrStr: String): Int {
        val valNum = sinrStr.toIntOrNull() ?: return Color.WHITE
        return when {
            valNum >= 15 -> Color.parseColor("#4CAF50")
            valNum >= 5 -> Color.parseColor("#FFCA28")
            else -> Color.parseColor("#F44336")
        }
    }

    private fun earfcnToBand(earfcnStr: String): String {
        val earfcn = earfcnStr.toIntOrNull() ?: return "Unknown"
        return when (earfcn) {
            in 0..599 -> "B1 - 2100MHz"
            in 1200..1949 -> "B3 - 1800MHz"
            in 2750..3449 -> "B7 - 2600MHz"
            in 3450..3799 -> "B8 - 900MHz"
            in 6150..6449 -> "B20 - 800MHz"
            in 9210..9659 -> "B28 - 700MHz"
            in 37750..38249 -> "B38 - 2600 TDD"
            in 38650..39649 -> "B40 - 2300 TDD"
            in 39650..41589 -> "B41 - 2500 TDD"
            else -> "4G/5G"
        }
    }
}
