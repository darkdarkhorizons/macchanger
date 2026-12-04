package com.example.macchanger

import android.app.Activity
import android.os.Bundle
import android.widget.*
import kotlin.concurrent.thread

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val iface = EditText(this).apply { hint = "الواجهة"; setText("wlan0") }
        val mac = EditText(this).apply { hint = "العنوان مثال: 02:11:22:33:44:55" }
        val btn = Button(this).apply { text = "تغيير العنوان" }
        val out = TextView(this)
        val credit = TextView(this).apply {
            text = "تطوير: المهندس وائل الحذيفي"
            textSize = 14f
            gravity = android.view.Gravity.CENTER
            setPadding(0, pad * 2, 0, 0)
        }

        root.addView(iface)
        root.addView(mac)
        root.addView(btn)
        root.addView(out)
        root.addView(credit)
        setContentView(ScrollView(this).apply { addView(root) })

        btn.setOnClickListener {
            val i = iface.text.toString().trim()
            val m = mac.text.toString().trim()

            if (!Regex("^[A-Za-z0-9_.-]+$").matches(i)) {
                out.text = "اسم الواجهة غير صالح"; return@setOnClickListener
            }
            if (!Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$").matches(m)) {
                out.text = "صيغة MAC غير صحيحة"; return@setOnClickListener
            }
            if (m.substring(0, 2).toInt(16) and 1 == 1) {
                out.text = "الخانة الأولى يجب أن تكون زوجية (مثل 02 أو 06 أو 0A)"; return@setOnClickListener
            }

            out.text = "جاري التنفيذ..."
            thread {
                val result = runAsRoot(
                    "ip link set $i down",
                    "ip link set $i address $m",
                    "ip link set $i up",
                    "ip link show $i"
                )
                runOnUiThread { out.text = result }
            }
        }
    }

    private fun runAsRoot(vararg cmds: String): String = try {
        val p = ProcessBuilder("su").redirectErrorStream(true).start()
        p.outputStream.bufferedWriter().use { w ->
            cmds.forEach { w.write(it + "\n") }
            w.write("exit\n")
        }
        val text = p.inputStream.bufferedReader().readText()
        p.waitFor()
        if (text.isBlank()) "تم" else text
    } catch (e: Exception) {
        "فشل: ${e.message}\nتأكد أن الجهاز عليه صلاحية root"
    }
}
