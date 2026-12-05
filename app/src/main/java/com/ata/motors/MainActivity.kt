package com.ata.motors

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var db: Db
    private val navy = 0xFF203D63.toInt()
    private val pale = 0xFFF3F6FA.toInt()
    private var printView: WebView? = null
    private var nameAnim: ValueAnimator? = null
    private val reqExport = 101
    private val reqImport = 102

    private val order = listOf(
        "date", "time", "power", "customer", "voltage", "function", "speed", "maker",
        "ext_conn", "int_conn", "connections", "turns", "wires", "net_turns", "wire_size",
        "step_type", "step_value", "winding", "sheet_len", "sheet_dia", "slots",
        "wire_weight", "wire_pct", "wire_total", "burn_cause", "notes"
    )

    private val labelMap = mapOf(
        "date" to "التاريخ", "time" to "الوقت", "power" to "القدرة (HP / KW)",
        "customer" to "اسم الزبون", "voltage" to "الفولت", "function" to "وظيفة المحرك",
        "speed" to "السرعة", "maker" to "الشركة المصنعة", "ext_conn" to "التوصيل الخارجي",
        "int_conn" to "التوصيل الداخلي", "connections" to "عدد الوصلات في جميع المحرك",
        "turns" to "عدد اللفات", "net_turns" to "عدد اللفات الصافي",
        "wires" to "عدد الأسلاك", "wire_size" to "قياسات الأسلاك",
        "step_type" to "نوع الخطوة", "step_value" to "قيمة الخطوة", "winding" to "طريقة اللف",
        "sheet_len" to "طول الصاج (Cm)", "sheet_dia" to "قطر الصاج (Cm)",
        "slots" to "عدد المجاري", "wire_weight" to "وزن السلك (Kg)",
        "wire_pct" to "نسبة الزيادة", "wire_total" to "الوزن بعد الزيادة (Kg)",
        "burn_cause" to "سبب الحرق", "notes" to "ملاحظات"
    )

    private fun lbl(key: String): String = labelMap[key] ?: key

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Db(this)
        home()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun base(title: String): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(pale)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnApplyWindowInsetsListener { v, insets ->
                v.setPadding(dp(16), insets.systemWindowInsetTop + dp(12), dp(16), insets.systemWindowInsetBottom + dp(12))
                insets
            }
        }
        val heading = TextView(this).apply {
            text = title; textSize = 22f; setTextColor(navy); gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(14)); typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(heading)
        return root
    }

    private fun bevelLayer(top: Int, bottom: Int, edge: Int, pressed: Boolean): LayerDrawable {
        val r = dp(10).toFloat()
        val shadow = GradientDrawable()
        shadow.setColor(edge)
        shadow.cornerRadius = r
        val face = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom))
        face.cornerRadius = r
        face.setStroke(dp(1), edge)
        val ld = LayerDrawable(arrayOf<Drawable>(shadow, face))
        ld.setLayerInset(0, 0, dp(3), 0, 0)
        if (pressed) ld.setLayerInset(1, 0, dp(3), 0, 0) else ld.setLayerInset(1, 0, 0, 0, dp(3))
        return ld
    }

    // style: 0 = blue, 1 = green, 2 = red, 3 = orange
    private fun styleButton(b: Button, style: Int) {
        val c = when (style) {
            1 -> intArrayOf(0xFF86E086.toInt(), 0xFF2E9B2E.toInt(), 0xFF1B6B1B.toInt())
            2 -> intArrayOf(0xFFF59A8B.toInt(), 0xFFCB2D2D.toInt(), 0xFF861616.toInt())
            3 -> intArrayOf(0xFFFFD27A.toInt(), 0xFFE08A00.toInt(), 0xFF8F5300.toInt())
            else -> intArrayOf(0xFF7FB2F5.toInt(), 0xFF2F66C8.toInt(), 0xFF1A3F8F.toInt())
        }
        val sl = StateListDrawable()
        sl.addState(intArrayOf(android.R.attr.state_pressed), bevelLayer(c[1], c[2], c[2], true))
        sl.addState(intArrayOf(), bevelLayer(c[0], c[1], c[2], false))
        b.background = sl
        b.setTextColor(0xFFFFFFFF.toInt())
        b.typeface = Typeface.DEFAULT_BOLD
        b.setShadowLayer(2f, 1f, 1f, 0xAA000000.toInt())
        b.stateListAnimator = null
        b.setPadding(dp(8), dp(4), dp(8), dp(7))
    }

    private fun button(text: String, style: Int = 0, action: () -> Unit): Button {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.textSize = 17f
        styleButton(b, style)
        b.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(-1, dp(56))
        lp.setMargins(0, dp(6), 0, dp(6))
        b.layoutParams = lp
        return b
    }

    private fun newBar(): LinearLayout {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.layoutDirection = View.LAYOUT_DIRECTION_RTL
        return bar
    }

    private fun addBarButton(bar: LinearLayout, label: String, style: Int = 0, action: () -> Unit) {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.textSize = 15f
        styleButton(b, style)
        b.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(0, dp(50), 1f)
        lp.setMargins(dp(3), dp(2), dp(3), dp(2))
        bar.addView(b, lp)
    }

    private fun cellLp(): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(0, dp(50), 1f)
        lp.setMargins(dp(3), dp(3), dp(3), dp(3))
        return lp
    }

    private fun home() {
        nameAnim?.cancel()
        val (root, content) = scrollPage("تسجيل بيانات المحركات الكهربائية")

        val name = TextView(this)
        name.text = "Ata Al-Khateeb"
        name.textSize = 42f
        name.gravity = Gravity.CENTER
        name.layoutDirection = View.LAYOUT_DIRECTION_LTR
        name.typeface = Typeface.create("cursive", Typeface.BOLD)
        name.setShadowLayer(8f, 3f, 3f, 0x66000000)
        name.setPadding(0, dp(8), 0, dp(4))
        content.addView(name, LinearLayout.LayoutParams(-1, -2))

        val anim = ValueAnimator.ofArgb(
            0xFFD81B60.toInt(), 0xFF1E88E5.toInt(), 0xFF43A047.toInt(),
            0xFFF9A825.toInt(), 0xFF8E24AA.toInt()
        )
        anim.duration = 6000
        anim.repeatCount = ValueAnimator.INFINITE
        anim.repeatMode = ValueAnimator.REVERSE
        anim.addUpdateListener { name.setTextColor(it.animatedValue as Int) }
        anim.start()
        nameAnim = anim
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { anim.cancel() }
        })

        val phone = TextView(this)
        phone.text = "Phone: 0598-158-638"
        phone.textSize = 19f
        phone.gravity = Gravity.CENTER
        phone.layoutDirection = View.LAYOUT_DIRECTION_LTR
        phone.setTextColor(navy)
        phone.typeface = Typeface.DEFAULT_BOLD
        phone.setPadding(0, dp(4), 0, dp(4))
        phone.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:0598158638")))
            } catch (e: Exception) {
                Toast.makeText(this, "تعذر فتح شاشة الاتصال", Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(phone, LinearLayout.LayoutParams(-1, -2))

        val wa = TextView(this)
        wa.text = "WhatsApp: +972 598-158-638"
        wa.textSize = 19f
        wa.gravity = Gravity.CENTER
        wa.layoutDirection = View.LAYOUT_DIRECTION_LTR
        wa.setTextColor(0xFF1B8E3E.toInt())
        wa.typeface = Typeface.DEFAULT_BOLD
        wa.setPadding(0, dp(4), 0, dp(8))
        wa.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/972598158638")))
            } catch (e: Exception) {
                Toast.makeText(this, "تعذر فتح واتساب", Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(wa, LinearLayout.LayoutParams(-1, -2))

        content.addView(MotorView(this), LinearLayout.LayoutParams(-1, dp(175)))

        content.addView(button("＋ إضافة محرك", 1) { form(null) })
        content.addView(button("⌕ البحث في السجلات", 0) { search() })
        content.addView(button("عرض جميع السجلات", 0) { showRecords("") })
        content.addView(button("تصدير نسخة احتياطية (Excel)", 3) { startExport() })
        content.addView(button("استيراد سجلات من ملف", 0) { startImport() })

        val parts = TextView(this)
        parts.text = "أجزاء المحرك (محرك مفكك)"
        parts.textSize = 20f
        parts.gravity = Gravity.CENTER
        parts.setTextColor(navy)
        parts.typeface = Typeface.DEFAULT_BOLD
        parts.setPadding(0, dp(20), 0, dp(10))
        content.addView(parts, LinearLayout.LayoutParams(-1, -2))
        content.addView(ExplodedView(this), LinearLayout.LayoutParams(-1, -2))
        content.addView(View(this), LinearLayout.LayoutParams(-1, dp(16)))

        setContentView(root)
    }

    // ---------- Export / Import ----------

    private fun startExport() {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "text/csv"
        i.putExtra(Intent.EXTRA_TITLE, "motors_backup_$stamp.csv")
        try {
            startActivityForResult(i, reqExport)
        } catch (e: Exception) {
            Toast.makeText(this, "تعذر فتح شاشة الحفظ", Toast.LENGTH_LONG).show()
        }
    }

    private fun startImport() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        try {
            startActivityForResult(i, reqImport)
        } catch (e: Exception) {
            Toast.makeText(this, "تعذر فتح شاشة اختيار الملف", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        if (requestCode == reqExport) doExport(uri)
        else if (requestCode == reqImport) doImport(uri)
    }

    private fun csvCell(s: String): String {
        val t = s.replace("\r", "")
        return if (t.contains(",") || t.contains("\"") || t.contains("\n")) {
            "\"" + t.replace("\"", "\"\"") + "\""
        } else t
    }

    private fun doExport(uri: Uri) {
        try {
            val sb = StringBuilder()
            sb.append("sep=,\r\n")
            val header = ArrayList<String>()
            header.add("الرقم")
            order.forEach { header.add(lbl(it)) }
            sb.append(header.joinToString(",") { csvCell(it) }).append("\r\n")
            val recs = db.all("")
            for (r in recs) {
                val row = ArrayList<String>()
                row.add(r.id.toString())
                order.forEach { row.add(r.values[it] ?: "") }
                sb.append(row.joinToString(",") { csvCell(it) }).append("\r\n")
            }
            contentResolver.openOutputStream(uri)?.use { os ->
                os.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                os.write(sb.toString().toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(this, "تم تصدير ${recs.size} سجل", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "فشل التصدير", Toast.LENGTH_LONG).show()
        }
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cur = StringBuilder()
        var inQ = false
        var i = 0
        val n = text.length
        while (i < n) {
            val ch = text[i]
            if (inQ) {
                if (ch == '"') {
                    if (i + 1 < n && text[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQ = false
                    }
                } else {
                    cur.append(ch)
                }
            } else {
                if (ch == '"') {
                    inQ = true
                } else if (ch == ',') {
                    row.add(cur.toString())
                    cur.setLength(0)
                } else if (ch == '\r') {
                    // ignore
                } else if (ch == '\n') {
                    row.add(cur.toString())
                    cur.setLength(0)
                    rows.add(row)
                    row = ArrayList()
                } else {
                    cur.append(ch)
                }
            }
            i++
        }
        if (cur.isNotEmpty() || row.isNotEmpty()) {
            row.add(cur.toString())
            rows.add(row)
        }
        return rows
    }

    private fun dupKey(v: Map<String, String>): String =
        (v["date"] ?: "") + "|" + (v["time"] ?: "") + "|" + (v["customer"] ?: "") + "|" + (v["power"] ?: "")

    private fun doImport(uri: Uri) {
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) {
                Toast.makeText(this, "تعذر قراءة الملف", Toast.LENGTH_LONG).show()
                return
            }
            val text = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
            var rows = parseCsv(text)
            if (rows.isNotEmpty() && rows[0].isNotEmpty() && rows[0][0].trim().lowercase().startsWith("sep=")) {
                rows = rows.drop(1)
            }
            if (rows.size < 2) {
                Toast.makeText(this, "الملف فارغ أو غير صالح", Toast.LENGTH_LONG).show()
                return
            }
            val keyByLabel = HashMap<String, String>()
            order.forEach { keyByLabel[lbl(it)] = it }
            val colKeys = rows[0].map { keyByLabel[it.trim()] }
            if (colKeys.all { it == null }) {
                Toast.makeText(this, "تنسيق الملف غير معروف", Toast.LENGTH_LONG).show()
                return
            }
            val seen = HashSet<String>()
            db.all("").forEach { seen.add(dupKey(it.values)) }
            val fresh = ArrayList<Map<String, String>>()
            var skipped = 0
            for (ri in 1 until rows.size) {
                val row = rows[ri]
                val m = HashMap<String, String>()
                for (ci in row.indices) {
                    if (ci < colKeys.size) {
                        val k = colKeys[ci]
                        if (k != null) m[k] = row[ci].trim()
                    }
                }
                if ((m["customer"] ?: "").isBlank()) continue
                val dk = dupKey(m)
                if (seen.contains(dk)) {
                    skipped++
                } else {
                    seen.add(dk)
                    fresh.add(m)
                }
            }
            if (fresh.isEmpty()) {
                Toast.makeText(this, "لا توجد سجلات جديدة (المكررة: $skipped)", Toast.LENGTH_LONG).show()
                return
            }
            AlertDialog.Builder(this)
                .setTitle("استيراد سجلات")
                .setMessage("سيتم إضافة ${fresh.size} سجل جديد وتخطي $skipped سجل مكرر.\nهل تريد المتابعة؟")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("استيراد") { _, _ ->
                    for (m in fresh) db.save(m, null)
                    Toast.makeText(this, "تم استيراد ${fresh.size} سجل", Toast.LENGTH_LONG).show()
                    showRecords("")
                }
                .show()
        } catch (e: Exception) {
            Toast.makeText(this, "فشل الاستيراد", Toast.LENGTH_LONG).show()
        }
    }

    // ---------- Pages ----------

    private fun scrollPage(title: String): Pair<LinearLayout, LinearLayout> {
        val root = base(title)
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return root to content
    }

    private fun search() {
        val (root, content) = scrollPage("البحث عن محرك")
        val bar = newBar()
        addBarButton(bar, "رجوع", 0) { home() }
        root.addView(bar, 0)
        val q = EditText(this).apply { hint = "اكتب اسم الزبون أو الشركة أو القدرة..."; textSize = 16f }
        content.addView(q)
        content.addView(button("بحث", 1) { showRecords(q.text.toString()) })
        content.addView(button("عرض الكل", 0) { showRecords("") })
        setContentView(root)
    }

    private fun showRecords(query: String) {
        val (root, content) = scrollPage("سجلات المحركات")
        val topBar = newBar()
        addBarButton(topBar, "رجوع", 0) { search() }
        root.addView(topBar, 0)
        val records = db.all(query)
        if (records.isEmpty()) {
            content.addView(TextView(this).apply { text = "لا توجد سجلات مطابقة"; textSize = 17f; gravity = Gravity.CENTER })
        }
        records.forEach { r ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            val d = r.values
            val nameView = TextView(this).apply {
                text = "${r.id}. ${d["customer"] ?: ""}"; textSize = 18f; setTextColor(navy)
                setPadding(0, dp(6), 0, dp(6))
                setOnClickListener { form(r.id) }
            }
            card.addView(nameView)
            val row = newBar()
            addBarButton(row, "فتح / تعديل", 0) { form(r.id) }
            addBarButton(row, "طباعة", 3) { printHtml(recordHtml(r.values)) }
            addBarButton(row, "حذف", 2) {
                AlertDialog.Builder(this@MainActivity).setTitle("تأكيد الحذف")
                    .setMessage("هل تريد حذف سجل المحرك رقم ${r.id}؟")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("حذف") { _, _ -> db.delete(r.id); showRecords(query) }.show()
            }
            card.addView(row)
            val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10)
            content.addView(card, lp)
        }
        setContentView(root)
    }

    private fun makeCombo(key: String, options: List<String>, title: String = lbl(key), otherFirst: Boolean = false): EditText {
        val view = EditText(this)
        view.isFocusable = false
        view.isFocusableInTouchMode = false
        view.isCursorVisible = false
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.arrow_down_float, 0, 0, 0)
        view.setOnClickListener {
            val otherText = if (key == "customer") "✎ كتابة اسم جديد..." else "✎ كتابة قيمة أخرى..."
            val all: List<String> = if (otherFirst) listOf(otherText) + options else options + otherText
            AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(all.toTypedArray()) { _, which ->
                    val isOther = if (otherFirst) which == 0 else which == options.size
                    if (isOther) {
                        val input = EditText(this)
                        input.setText(view.text.toString())
                        AlertDialog.Builder(this)
                            .setTitle(title)
                            .setView(input)
                            .setPositiveButton("موافق") { _, _ -> view.setText(input.text.toString().trim()) }
                            .setNegativeButton("إلغاء", null)
                            .show()
                    } else {
                        val chosen = if (otherFirst) options[which - 1] else options[which]
                        view.setText(chosen)
                    }
                }
                .show()
        }
        return view
    }

    private fun timeFmt() = SimpleDateFormat("hh:mm a", Locale("ar"))

    private fun makeDateField(): EditText {
        val f = EditText(this)
        f.isFocusable = false
        f.isFocusableInTouchMode = false
        f.isCursorVisible = false
        f.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.ic_menu_my_calendar, 0, 0, 0)
        f.setOnClickListener {
            val cal = Calendar.getInstance()
            val parts = f.text.toString().trim().split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                val d = parts[2].toIntOrNull()
                if (y != null && m != null && d != null) cal.set(y, m - 1, d)
            }
            DatePickerDialog(this, { _, y, m, d ->
                f.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        return f
    }

    private fun makeTimeField(): EditText {
        val f = EditText(this)
        f.isFocusable = false
        f.isFocusableInTouchMode = false
        f.isCursorVisible = false
        f.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.ic_menu_recent_history, 0, 0, 0)
        f.setOnClickListener {
            val cal = Calendar.getInstance()
            try {
                val parsed = timeFmt().parse(f.text.toString().trim())
                if (parsed != null) cal.time = parsed
            } catch (e: Exception) {
            }
            TimePickerDialog(this, { _, h, m ->
                val c = Calendar.getInstance()
                c.set(Calendar.HOUR_OF_DAY, h)
                c.set(Calendar.MINUTE, m)
                f.setText(timeFmt().format(c.time))
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }
        return f
    }

    private fun customerNames(): List<String> {
        val out = ArrayList<String>()
        db.readableDatabase.rawQuery("SELECT DISTINCT customer FROM motors WHERE customer <> '' ORDER BY customer", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    private fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun recordHtml(values: Map<String, String>): String {
        val rows = StringBuilder()
        order.forEach { k ->
            val v = values[k] ?: ""
            if (v.isNotBlank()) {
                val vv = esc(v).replace("\n", "<br>")
                rows.append("<tr><td class='k'>" + esc(lbl(k)) + "</td><td>" + vv + "</td></tr>")
            }
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val css = "body{font-family:sans-serif;font-size:15px;padding:12px}" +
            "h2{text-align:center;color:#203D63}" +
            ".hdr{direction:ltr;text-align:center;font-weight:bold;color:#203D63;border-bottom:2px solid #203D63;padding-bottom:6px;margin-bottom:6px}" +
            ".dt{text-align:center;font-size:12px;color:#555}" +
            "table{width:100%;border-collapse:collapse}" +
            "td{border:1px solid #888;padding:6px 8px}" +
            "td.k{background:#EEF2F7;width:38%;font-weight:bold}"
        return "<html dir='rtl' lang='ar'><head><meta charset='UTF-8'><style>" + css +
            "</style></head><body>" +
            "<div class='hdr'>Ata Al-Khateeb &nbsp;|&nbsp; 0598-158-638 &nbsp;|&nbsp; WhatsApp: +972 598-158-638</div>" +
            "<div class='dt'>تاريخ الطباعة: " + today + "</div>" +
            "<h2>سجل محرك كهربائي</h2><table>" + rows.toString() + "</table></body></html>"
    }

    private fun printHtml(html: String) {
        val web = WebView(this)
        printView = web
        var started = false
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (started) return
                val v = view ?: return
                started = true
                val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
                pm.print("سجل محرك", v.createPrintDocumentAdapter("سجل محرك"), PrintAttributes.Builder().build())
            }
        }
        web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    private fun wireDefaults(): List<String> =
        (20..200 step 5).map { String.format(Locale.US, "%.2f", it / 100.0) }

    private fun form(id: Long?) {
        val existing: Map
