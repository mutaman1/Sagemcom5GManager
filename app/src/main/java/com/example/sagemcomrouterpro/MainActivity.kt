package com.example.sagemcomrouterpro

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var engine: RouterWebEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("router_prefs", Context.MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        // الشريط العلوي
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(36, 36, 36, 24)
        }
        val tvTitle = TextView(this).apply {
            text = "Sagemcom F@st 5866T 5G Pro"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        }
        val tvStatus = TextView(this).apply {
            text = "الحالة: غير متصل"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 13f
        }
        header.addView(tvTitle)
        header.addView(tvStatus)
        root.addView(header)

        // شريط التبويبات
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(16, 0, 16, 16)
        }
        fun makeTabBtn(label: String): Button = Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, 105, 1f).apply { setMargins(6, 0, 6, 0) }
        }
        val tabSignal = makeTabBtn("الإشارة والتردد")
        val tabDevices = makeTabBtn("الأجهزة والواي فاي")
        val tabTools = makeTabBtn("الرسائل والأدوات")
        tabBar.addView(tabSignal)
        tabBar.addView(tabDevices)
        tabBar.addView(tabTools)
        root.addView(tabBar)

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 48)
        }
        scroll.addView(content)
        root.addView(scroll)

        // الأقسام الثلاثة
        val secSignal = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val secDevices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val secTools = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        // 1. قسم الإشارة والتردد
        val loginCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(28, 28, 28, 28)
        }
        fun makeInput(hintText: String, defaultVal: String, isPass: Boolean = false): EditText = EditText(this).apply {
            hint = hintText
            setText(defaultVal)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            if (isPass) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etIp = makeInput("IP الراوتر", prefs.getString("ip", "192.168.1.1") ?: "192.168.1.1")
        val etUser = makeInput("اسم المستخدم", prefs.getString("user", "admin") ?: "admin")
        val etPass = makeInput("كلمة المرور (تُحفظ تلقائياً)", prefs.getString("pass", "") ?: "", true)
        val btnConnect = Button(this).apply {
            text = "اتصال وتشغيل المراقبة"
            setBackgroundColor(Color.parseColor("#10B981"))
            setTextColor(Color.WHITE)
        }
        loginCard.addView(etIp)
        loginCard.addView(etUser)
        loginCard.addView(etPass)
        loginCard.addView(btnConnect)
        secSignal.addView(loginCard)

        // بطاقات الإشارة
        fun makeMetricCard(label: String): Pair<LinearLayout, TextView> {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(24, 20, 24, 20)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(8, 8, 8, 8)
                }
            }
            val lbl = TextView(this).apply { text = label; setTextColor(Color.parseColor("#94A3B8")); textSize = 12f }
            val valTv = TextView(this).apply { text = "-"; setTextColor(Color.WHITE); textSize = 17f; setTypeface(null, Typeface.BOLD) }
            box.addView(lbl)
            box.addView(valTv)
            return Pair(box, valTv)
        }

        fun addMetricRow(c1: LinearLayout, c2: LinearLayout) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(c1)
            row.addView(c2)
            secSignal.addView(row)
        }

        val (cRsrp, tvRsrp) = makeMetricCard("RSRP (قوة الإشارة)")
        val (cSinr, tvSinr) = makeMetricCard("SINR (نقاء الإشارة)")
        addMetricRow(cRsrp, cSinr)

        val (cRsrq, tvRsrq) = makeMetricCard("RSRQ (الجودة)")
        val (cRssi, tvRssi) = makeMetricCard("RSSI")
        addMetricRow(cRsrq, cRssi)

        val (cBand, tvEarfcn) = makeMetricCard("التردد (EARFCN)")
        val (cBw, tvBandwidth) = makeMetricCard("عرض النطاق (BW)")
        addMetricRow(cBand, cBw)

        val (cPci, tvPci) = makeMetricCard("PCI (القطاع)")
        val (cGci, tvGci) = makeMetricCard("GCI (الخلية)")
        addMetricRow(cPci, cGci)

        // اختيار الترددات
        val bandNames = listOf("B1", "B3", "B7", "B8", "B20", "B28", "B38", "B40", "B41", "n78")
        val checkBoxes = mutableMapOf<String, CheckBox>()
        val bandBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 16, 0, 12)
            }
        }
        bandBox.addView(TextView(this).apply { text = "تحديد الترددات وفك قفلها:"; setTextColor(Color.WHITE); textSize = 14f })

        var currentRow: LinearLayout? = null
        bandNames.forEachIndexed { idx, bName ->
            if (idx % 5 == 0) {
                currentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                bandBox.addView(currentRow)
            }
            val cb = CheckBox(this).apply {
                text = bName
                setTextColor(Color.WHITE)
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            checkBoxes[bName] = cb
            currentRow?.addView(cb)
        }

        val btnApplyBands = Button(this).apply {
            text = "فك القفل وتطبيق الترددات المختارة"
            setBackgroundColor(Color.parseColor("#0284C7"))
            setTextColor(Color.WHITE)
        }
        bandBox.addView(btnApplyBands)
        secSignal.addView(bandBox)

        // 2. قسم الأجهزة والواي فاي
        val btnRefreshDevices = Button(this).apply {
            text = "تحديث قائمة الأجهزة المتصلة"
            setBackgroundColor(Color.parseColor("#0284C7"))
            setTextColor(Color.WHITE)
        }
        val btnOpenWifi = Button(this).apply {
            text = "فتح إعدادات الواي فاي (اسم الشبكة والرمز)"
            setBackgroundColor(Color.parseColor("#4F46E5"))
            setTextColor(Color.WHITE)
        }
        val tvDevicesList = TextView(this).apply {
            text = "اضغط على تحديث لجلب الأجهزة المتصلة..."
            setTextColor(Color.parseColor("#E2E8F0"))
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(28, 28, 28, 28)
            textSize = 14f
        }
        secDevices.addView(btnRefreshDevices)
        secDevices.addView(btnOpenWifi)
        secDevices.addView(tvDevicesList)

        // 3. قسم الرسائل والأدوات
        val btnReadSms = Button(this).apply {
            text = "قراءة رسائل الشريحة (SMS)"
            setBackgroundColor(Color.parseColor("#0284C7"))
            setTextColor(Color.WHITE)
        }
        val tvSmsList = TextView(this).apply {
            text = "اضغط لقراءة الرسائل الواردة..."
            setTextColor(Color.parseColor("#E2E8F0"))
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(28, 28, 28, 28)
            textSize = 14f
        }
        val btnReboot = Button(this).apply {
            text = "إعادة تشغيل الراوتر (Reboot)"
            setBackgroundColor(Color.parseColor("#DC2626"))
            setTextColor(Color.WHITE)
        }
        secTools.addView(btnReadSms)
        secTools.addView(tvSmsList)
        secTools.addView(btnReboot)

        content.addView(secSignal)
        content.addView(secDevices)
        content.addView(secTools)

        // حاوية المتصفح المباشر
        val btnToggleWeb = Button(this).apply {
            text = "إظهار / إخفاء صفحة الراوتر المباشرة"
            setBackgroundColor(Color.parseColor("#334155"))
            setTextColor(Color.WHITE)
        }
        val webContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1100)
            visibility = View.GONE
        }
        content.addView(btnToggleWeb)
        content.addView(webContainer)

        setContentView(root)

        fun switchTab(index: Int) {
