package com.example.macchanger

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val bg = Color.parseColor("#0F172A")
    private val cardBg = Color.parseColor("#1E293B")
    private val btnDark = Color.parseColor("#334155")
    private val accent = Color.parseColor("#38BDF8")
    private val txt = Color.parseColor("#F1F5F9")
    private val dim = Color.parseColor("#94A3B8")
    private val good = Color.parseColor("#22C55E")
    private val bad = Color.parseColor("#EF4444")

    private val macRe = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
    private val ifRe = Regex("^[A-Za-z0-9_.-]+$")

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var tabs: List<TextView>
    private lateinit var scrolls: List<ScrollView>
    private lateinit var pageMain: LinearLayout
    private lateinit var pageSaved: LinearLayout
    private lateinit var pageLog: LinearLayout
    private lateinit var ifaceInput: EditText
    private lateinit var macInput: EditText
    private lateinit var statusText: TextView
    private lateinit var currentText: TextView
    private lateinit var savedList: LinearLayout
    private lateinit var logList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        prefs = getSharedPreferences("mac", MODE_PRIVATE)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        pageMain = page(); pageSaved = page(); pageLog = page()
        buildMain(); buildSaved(); buildLog()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(8))
        }
        header.addView(label("MAC Changer", 26f, txt, true))
        header.addView(label("تغيير عنوان MAC بصلاحية root", 13f, dim))
        root.addView(header)

        val macRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(cardBg, 12)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(8), dp(16), dp(4)) }
            setOnClickListener { readCurrent() }
        }
        macRow.addView(label("العنوان الحالي:", 13f, dim))
        currentText = label("—", 16f, accent, true).apply {
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(8), 0, dp(8), 0)
        }
        macRow.addView(currentText)
        root.addView(macRow)

        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(4), dp(12), dp(8))
        }
        tabs = listOf("تغيير", "المحفوظة", "السجل").mapIndexed { idx, n ->
            TextView(this).apply {
                text = n; textSize = 15f; gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { setMargins(dp(4), 0, dp(4), 0) }
                setOnClickListener { showTab(idx) }
            }
        }
        tabs.forEach { tabBar.addView(it) }
        root.addView(tabBar)

        scrolls = listOf(pageMain, pageSaved, pageLog).map { p ->
            ScrollView(this).apply { addView(p) }
        }
        val holder = FrameLayout(this)
        scrolls.forEach { holder.addView(it) }
        root.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
        showTab(0)
        readCurrent()
    }

    // ---------- بناء الصفحات ----------

    private fun buildMain() {
        val c1 = card()
        c1.addView(label("الواجهة", 13f, dim))
        ifaceInput = input("wlan0", true).apply { setText("wlan0") }
        c1.addView(ifaceInput)
        c1.addView(label("عنوان MAC الجديد", 13f, dim).apply { setPadding(0, dp(12), 0, 0) })
        macInput = input("02:11:22:33:44:55", true)
        c1.addView(macInput)

        val sv = btn("حفظ في القائمة", btnDark, txt)
        c1.addView(sv)
        val go = btn("تطبيق التغيير")
        c1.addView(go)
        statusText = label("", 13f, dim).apply { setPadding(0, dp(10), 0, 0) }
        c1.addView(statusText)
        pageMain.addView(c1)

        val rd = btn("تحديث العنوان الحالي", btnDark, txt)
        pageMain.addView(rd)

        pageMain.addView(label("تطوير: المهندس وائل الحذيفي", 13f, dim).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        })

        sv.setOnClickListener { saveCurrent() }
        go.setOnClickListener {
            applyMac(ifaceInput.text.toString().trim(), macInput.text.toString().trim())
        }
        rd.setOnClickListener { readCurrent() }
    }

    private fun buildSaved() {
        pageSaved.addView(label("العناوين المحفوظة", 16f, txt, true).apply { setPadding(0, 0, 0, dp(10)) })
        savedList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pageSaved.addView(savedList)
    }

    private fun buildLog() {
        pageLog.addView(label("سجل العمليات", 16f, txt, true).apply { setPadding(0, 0, 0, dp(6)) })
        val clear = btn("مسح السجل", bad, Color.WHITE)
        clear.setOnClickListener {
            confirm("مسح كل السجل؟") { save("log", JSONArray()); refreshLog() }
        }
        pageLog.addView(clear)
        logList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        pageLog.addView(logList)
    }

    private fun showTab(i: Int) {
        scrolls.forEachIndexed { k, s -> s.visibility = if (k == i) View.VISIBLE else View.GONE }
        tabs.forEachIndexed { k, t ->
            val on = k == i
            t.background = box(if (on) accent else cardBg, 12)
            t.setTextColor(if (on) bg else dim)
            t.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
        }
        if (i == 1) refreshSaved()
        if (i == 2) refreshLog()
    }

    private fun refreshSaved() {
        savedList.removeAllViews()
        val arr = load("saved")
        if (arr.length() == 0) {
            savedList.addView(label("لا توجد عناوين محفوظة بعد.\nاكتب عنواناً في صفحة «تغيير» ثم اضغط «حفظ في القائمة».", 13f, dim))
            return
        }
        for (k in 0 until arr.length()) {
            val o = arr.getJSONObject(k)
            val m = o.getString("m")
            val n = o.optString("n", "")
            val c = card()
            c.addView(label(m, 18f, accent, true).apply { textDirection = View.TEXT_DIRECTION_LTR })
            c.addView(label(if (n.isEmpty()) "بدون ملاحظة" else n, 13f, dim).apply { setPadding(0, dp(4), 0, 0) })
            val use = smallBtn("تطبيق", accent)
            val fill = smallBtn("إدخال", btnDark, txt)
            val cp = smallBtn("نسخ", btnDark, txt)
            val del = smallBtn("حذف", bad, Color.WHITE)
            use.setOnClickListener {
                showTab(0)
                applyMac(ifaceInput.text.toString().trim(), m)
            }
            fill.setOnClickListener { macInput.setText(m); showTab(0) }
            cp.setOnClickListener { copyMac(m) }
            del.setOnClickListener {
                confirm("حذف هذا العنوان؟") { removeAt("saved", k); refreshSaved() }
            }
            c.addView(row(use, fill, cp, del))
            savedList.addView(c)
        }
    }

    private fun refreshLog() {
        logList.removeAllViews()
        val arr = load("log")
        if (arr.length() == 0) {
            logList.addView(label("السجل فارغ.", 13f, dim))
            return
        }
        for (k in 0 until arr.length()) {
            val o = arr.getJSONObject(k)
            val ok = o.optBoolean("ok")
            val c = card()
            c.addView(label(o.optString("t"), 12f, dim))
            c.addView(label(o.optString("m"), 17f, txt, true).apply {
                textDirection = View.TEXT_DIRECTION_LTR
                setPadding(0, dp(4), 0, 0)
            })
            c.addView(label((if (ok) "✔ نجح" else "✖ فشل") + " • " + o.optString("i"), 13f, if (ok) good else bad)
                .apply { setPadding(0, dp(4), 0, 0) })
            if (!ok) c.addView(label(o.optString("msg"), 12f, dim).apply { setPadding(0, dp(4), 0, 0) })
            val mac = o.optString("m")
            val cp = smallBtn("نسخ العنوان", btnDark, txt)
            cp.setOnClickListener { copyMac(mac) }
            c.addView(row(cp))
            logList.addView(c)
        }
    }

    // ---------- العمليات ----------

    private fun setStatus(msg: String, color: Int) {
        statusText.text = msg
        statusText.setTextColor(color)
    }

    private fun valid(i: String, m: String): Boolean {
        val err = when {
            !ifRe.matches(i) -> "اسم الواجهة غير صالح"
            !macRe.matches(m) -> "صيغة MAC غير صحيحة"
            ((m.substring(0, 2).toInt(16)) and 1) == 1 -> "الخانة الأولى يجب أن تكون زوجية (02 أو 06 أو 0A أو 0E)"
            else -> null
        }
        if (err != null) { setStatus(err, bad); return false }
        return true
    }

    private fun applyMac(i: String, m: String) {
        if (!valid(i, m)) return
        setStatus("جاري التنفيذ...", dim)
        thread {
            val out = runAsRoot(
                "ip link set $i down",
                "ip link set $i address $m",
                "ip link set $i up",
                "cat /sys/class/net/$i/address"
            )
            val last = lastLine(out)
            val ok = last.equals(m, ignoreCase = true)
            val msg = if (ok) "تم تغيير العنوان بنجاح"
            else if (out.isBlank()) "لم يتغير العنوان. تأكد من صلاحية root"
            else "لم يتغير العنوان: " + out.take(200)
            addLog(i, m, ok, msg)
            runOnUiThread {
                setStatus(msg, if (ok) good else bad)
                if (ok) currentText.text = last
            }
        }
    }

    private fun readCurrent() {
        val i = ifaceInput.text.toString().trim()
        if (!ifRe.matches(i)) { setStatus("اسم الواجهة غير صالح", bad); return }
        currentText.text = "..."
        thread {
            val last = lastLine(runAsRoot("cat /sys/class/net/$i/address"))
            runOnUiThread {
                currentText.text = if (macRe.matches(last)) last else "تعذرت القراءة (اضغط للتحديث)"
            }
        }
    }

    private fun saveCurrent() {
        val m = macInput.text.toString().trim().lowercase(Locale.US)
        if (!macRe.matches(m)) { setStatus("اكتب عنوان MAC صحيحاً أولاً", bad); return }
        val et = EditText(this).apply { hint = "ملاحظة (مثلاً: شبكة البيت)" }
        val wrap = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(et)
        }
        AlertDialog.Builder(this)
            .setTitle("حفظ العنوان")
            .setView(wrap)
            .setPositiveButton("حفظ") { _, _ ->
                addSaved(m, et.text.toString().trim())
                Toast.makeText(this, "تم الحفظ", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun runAsRoot(vararg cmds: String): String = try {
        val p = ProcessBuilder("su").redirectErrorStream(true).start()
        p.outputStream.bufferedWriter().use { w ->
            cmds.forEach { w.write(it + "\n") }
            w.write("exit\n")
        }
        val text = p.inputStream.bufferedReader().readText()
        p.waitFor()
        text
    } catch (e: Exception) {
        "فشل: ${e.message}"
    }

    private fun copyMac(m: String) {
        val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("MAC", m))
        Toast.makeText(this, "تم النسخ", Toast.LENGTH_SHORT).show()
    }

    private fun lastLine(s: String): String =
        s.lines().map { it.trim() }.lastOrNull { it.isNotEmpty() } ?: ""

    // ---------- التخزين ----------

    private fun now(): String = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.US).format(Date())

    private fun load(key: String): JSONArray =
        try { JSONArray(prefs.getString(key, "[]")) } catch (e: Exception) { JSONArray() }

    private fun save(key: String, arr: JSONArray) {
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun addSaved(mac: String, note: String) {
        val m = mac.lowercase(Locale.US)
        val arr = load("saved")
        val out = JSONArray()
        out.put(JSONObject().put("m", m).put("n", note))
        for (k in 0 until arr.length()) {
            val o = arr.getJSONObject(k)
            if (!o.getString("m").equals(m, true)) out.put(o)
        }
        save("saved", out)
    }

    private fun removeAt(key: String, idx: Int) {
        val arr = load(key)
        arr.remove(idx)
        save(key, arr)
    }

    private fun addLog(iface: String, mac: String, ok: Boolean, msg: String) {
        val arr = load("log")
        val out = JSONArray()
        out.put(JSONObject().put("t", now()).put("i", iface).put("m", mac).put("ok", ok).put("msg", msg))
        for (k in 0 until minOf(arr.length(), 199)) out.put(arr.get(k))
        save("log", out)
    }

    // ---------- أدوات الواجهة ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun page() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(4), dp(16), dp(24))
    }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = box(cardBg, 16)
        setPadding(dp(14), dp(14), dp(14), dp(14))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(12)) }
    }

    private fun input(h: String, ltr: Boolean) = EditText(this).apply {
        hint = h
        setHintTextColor(dim)
        setTextColor(txt)
        background = box(bg, 10)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        setSingleLine()
        if (ltr) textDirection = View.TEXT_DIRECTION_LTR
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(6), 0, 0) }
    }

    private fun btn(t: String, color: Int = accent, tc: Int = bg) = Button(this).apply {
        text = t; setAllCaps(false); setTextColor(tc)
        background = box(color, 12)
        layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { setMargins(0, dp(10), 0, 0) }
    }

    private fun smallBtn(t: String, color: Int, tc: Int = bg) = Button(this).apply {
        text = t; textSize = 13f; setAllCaps(false); setTextColor(tc)
        background = box(color, 10)
        minHeight = 0; minimumHeight = 0
        layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(3), dp(10), dp(3), 0) }
    }

    private fun row(vararg v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        v.forEach { addView(it) }
    }

    private fun confirm(msg: String, onYes: () -> Unit) {
        AlertDialog.Builder(this).setMessage(msg)
            .setPositiveButton("نعم") { _, _ -> onYes() }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
