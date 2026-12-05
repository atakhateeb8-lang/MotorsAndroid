package com.ata.motors

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var db: Db
    private val navy = 0xFF203D63.toInt()
    private val pale = 0xFFF3F6FA.toInt()
    private var printView: WebView? = null

    private val order = listOf(
        "date", "time", "power", "customer", "voltage", "function", "speed", "maker",
        "ext_conn", "int_conn", "connections", "turns", "wires", "net_turns", "wire_size",
        "step_type", "step_value", "winding", "sheet_len", "sheet_dia", "slots",
        "wire_weight", "burn_cause", "notes"
    )

    private val labelMap = mapOf(
        "date" to "التاريخ", "time" to "الوقت", "power" to "القدرة (HP / KW)",
        "customer" to "اسم الزبون", "voltage" to "الفولت", "function" to "وظيفة المحرك",
        "speed" to "السرعة", "maker" to "الشركة المصنعة", "ext_conn" to "التوصيل الخارجي",
        "int_conn" to "التوصيل الداخلي", "connections" to "عدد الوصلات في جميع المحرك",
        "turns" to "عدد اللفات", "net_turns" to "عدد اللفات الصافي",
        "wires" to "عدد الأسلاك", "wire_size" to "قياسات الأسلاك",
        "step_type" to "نوع الخطوة", "step_value" to "قيمة الخطوة", "winding" to "طريقة اللف",
        "sheet_len" to "طول الصاج (CM)", "sheet_dia" to "قطر الصاج (CM)",
        "slots" to "عدد المجاري", "wire_weight" to "وزن السلك (KG)",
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
            setPadding(0, dp(12), 0, dp(14)); typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(heading)
        return root
    }

    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply { this.text = text; isAllCaps = false; textSize = 17f; setOnClickListener { action() } }

    private fun newBar(): LinearLayout {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.layoutDirection = View.LAYOUT_DIRECTION_RTL
        return bar
    }

    private fun addBarButton(bar: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.textSize = 15f
        b.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(0, dp(48), 1f)
        lp.setMargins(dp(3), 0, dp(3), 0)
        bar.addView(b, lp)
    }

    private fun home() {
        val root = base("تسجيل بيانات المحركات الكهربائية")
        val info = TextView(this).apply {
            text = "إدارة سجلات المحركات"; textSize = 17f; gravity = Gravity.CENTER
            setTextColor(navy); setPadding(0, dp(20), 0, dp(28))
        }
        root.addView(info)
        root.addView(button("＋ إضافة محرك") { form(null) })
        root.addView(button("⌕ البحث في السجلات") { search() })
        root.addView(button("عرض جميع السجلات") { showRecords("") })
        setContentView(root)
    }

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
        addBarButton(bar, "رجوع") { home() }
        root.addView(bar, 0)
        val q = EditText(this).apply { hint = "اكتب اسم الزبون أو الشركة أو القدرة..."; textSize = 16f }
        content.addView(q)
        content.addView(button("بحث") { showRecords(q.text.toString()) })
        content.addView(button("عرض الكل") { showRecords("") })
        setContentView(root)
    }

    private fun showRecords(query: String) {
        val (root, content) = scrollPage("سجلات المحركات")
        val topBar = newBar()
        addBarButton(topBar, "رجوع") { search() }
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
            addBarButton(row, "فتح / تعديل") { form(r.id) }
            addBarButton(row, "طباعة") { printHtml(recordHtml(r.values)) }
            addBarButton(row, "حذف") {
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
        val css = "body{font-family:sans-serif;font-size:15px;padding:12px}" +
            "h2{text-align:center;color:#203D63}" +
            "table{width:100%;border-collapse:collapse}" +
            "td{border:1px solid #888;padding:6px 8px}" +
            "td.k{background:#EEF2F7;width:38%;font-weight:bold}"
        return "<html dir='rtl' lang='ar'><head><meta charset='UTF-8'><style>" + css +
            "</style></head><body><h2>سجل محرك كهربائي</h2><table>" + rows.toString() + "</table></body></html>"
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
        val existing: Map<String, String> = if (id == null) emptyMap() else (db.get(id)?.values ?: emptyMap())
        val (root, content) = scrollPage(if (id == null) "إضافة محرك جديد" else "تعديل بيانات المحرك")
        val inputs = linkedMapOf<String, EditText>()
        val wireFields = mutableListOf<EditText>()
        val wireBox = LinearLayout(this)
        wireBox.orientation = LinearLayout.VERTICAL
        wireBox.layoutDirection = View.LAYOUT_DIRECTION_RTL
        var pendingWires: List<String> = (existing["wire_size"] ?: "").split(" / ").map { it.trim() }.filter { it.isNotEmpty() }

        val combos = mapOf(
            "power" to powerOptions(),
            "voltage" to listOf("220/380", "380/660"),
            "function" to listOf(
                "مضخة ماء خارجية", "مضخة ماء غاطس", "محرك ونش بدون بريك",
                "محرك ونش مع بريك دي سي", "محرك ونش مع بريك اي سي 3 فاز",
                "محرك منجل كبير", "محرك منجل صغير"
            ),
            "maker" to listOf("ألماني", "تركي", "صيني", "إيطالي", "إسرائيلي", "سويدي", "هندي"),
            "speed" to listOf("2800 — 2 قطب", "1400 — 4 قطب", "900 — 6 قطب", "750 — 8 قطب", "600 — 10 قطب", "500 — 12 قطب", "428 — 14 قطب", "375 — 16 قطب", "333 — 18 قطب", "300 — 20 قطب"),
            "ext_conn" to listOf("دلتا Δ", "ستار Y", "ستار دلتا Y/Δ"),
            "int_conn" to listOf("توالي", "توازي", "توالي توازي"),
            "connections" to (6..36 step 3).map { it.toString() },
            "step_type" to listOf("درج", "عادي"),
            "step_value" to (2..31).map { "1-$it" },
            "winding" to listOf("ملف 1 مجرى عادي", "ملف 1 مجرى مقسوم", "ملفين في المجرى"),
            "slots" to (6..96 step 3).map { it.toString() },
            "burn_cause" to listOf("حمل زائد", "قصر بين اللفات", "انقطاع فاز", "رطوبة", "تعطل بيرين", "جهد غير مناسب")
        )

        fun rebuildWires(count: Int) {
            val old: List<String> = if (wireFields.isNotEmpty()) wireFields.map { it.text.toString() } else pendingWires
            pendingWires = emptyList()
            wireBox.removeAllViews()
            wireFields.clear()
            val n = if (count < 0) 0 else if (count > 60) 60 else count
            val opts = db.options("wire_size", wireDefaults())
            var row: LinearLayout? = null
            for (i in 0 until n) {
                if (i % 3 == 0) {
                    val r = LinearLayout(this)
                    r.orientation = LinearLayout.HORIZONTAL
                    r.layoutDirection = View.LAYOUT_DIRECTION_RTL
                    wireBox.addView(r, LinearLayout.LayoutParams(-1, -2))
                    row = r
                }
                val f = makeCombo("wire_size", opts, "قياس السلك رقم ${i + 1}")
                f.hint = "${i + 1}"
                f.setText(if (i < old.size) old[i] else "")
                f.textSize = 15f
                f.layoutDirection = View.LAYOUT_DIRECTION_RTL
                val lp = LinearLayout.LayoutParams(0, dp(50), 1f)
                lp.setMargins(dp(3), dp(3), dp(3), dp(3))
                row?.addView(f, lp)
                wireFields.add(f)
            }
            val rem = n % 3
            if (rem != 0) {
                for (j in 0 until (3 - rem)) {
                    val sp = View(this)
                    val lp2 = LinearLayout.LayoutParams(0, dp(50), 1f)
                    lp2.setMargins(dp(3), dp(3), dp(3), dp(3))
                    row?.addView(sp, lp2)
                }
            }
        }

        order.forEach { key ->
            val label = TextView(this).apply {
                text = lbl(key); textSize = 15f; setTextColor(navy)
                setPadding(0, dp(8), 0, dp(3))
            }
            content.addView(label)
            if (key == "wire_size") {
                content.addView(wireBox, LinearLayout.LayoutParams(-1, -2))
                return@forEach
            }
            val value = if (id == null && key == "date") SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                else if (id == null && key == "time") SimpleDateFormat("hh:mm a", Locale("ar")).format(Date())
                else existing[key] ?: ""
            val edit: EditText = if (key == "customer") {
                makeCombo("customer", customerNames(), lbl("customer"), true)
            } else if (combos.containsKey(key)) {
                makeCombo(key, db.options(key, combos[key]!!))
            } else {
                EditText(this).apply {
                    if (key == "notes") { minLines = 3; gravity = Gravity.TOP }
                    if (key in listOf("turns", "wires", "net_turns")) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                }
            }
            edit.setText(value)
            edit.textSize = 16f
            edit.layoutDirection = View.LAYOUT_DIRECTION_RTL
            content.addView(edit, LinearLayout.LayoutParams(-1, dp(if (key == "notes") 110 else 50)))
            inputs[key] = edit
        }

        val turns = inputs["turns"]!!
        val wires = inputs["wires"]!!
        val net = inputs["net_turns"]!!
        turns.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val t = s?.toString()?.toDoubleOrNull()
                val w = wires.text.toString().toDoubleOrNull()
                if (t != null && w != null && w > 0) {
                    val result = t / w
                    net.setText(if (result % 1.0 == 0.0) result.toInt().toString() else String.format(Locale.US, "%.2f", result))
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        wires.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val t = turns.text.toString().toDoubleOrNull()
                val w = s?.toString()?.toDoubleOrNull()
                if (t != null && w != null && w > 0) {
                    val result = t / w
                    net.setText(if (result % 1.0 == 0.0) result.toInt().toString() else String.format(Locale.US, "%.2f", result))
                } else if (s.isNullOrBlank()) net.setText("")
                rebuildWires(s?.toString()?.trim()?.toIntOrNull() ?: 0)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        rebuildWires(wires.text.toString().trim().toIntOrNull() ?: pendingWires.size)

        fun collect(): Map<String, String> {
            val vals = HashMap<String, String>()
            for ((k, v) in inputs) vals[k] = v.text.toString().trim()
            vals["wire_size"] = wireFields.map { it.text.toString().trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
            return vals
        }

        fun doSave() {
            val vals = collect()
            if (vals["customer"].isNullOrBlank()) {
                Toast.makeText(this, "الرجاء إدخال اسم الزبون", Toast.LENGTH_LONG).show()
                return
            }
            db.save(vals, id)
            for (k in listOf("maker", "function")) {
                val v = vals[k] ?: ""
                if (v.isNotEmpty()) {
                    val cv = ContentValues()
                    cv.put("field", k)
                    cv.put("value", v)
                    db.writableDatabase.insertWithOnConflict("options", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            Toast.makeText(this, "تم حفظ البيانات", Toast.LENGTH_SHORT).show()
            showRecords("")
        }

        val bar = newBar()
        addBarButton(bar, "رجوع") { home() }
        addBarButton(bar, "طباعة") { printHtml(recordHtml(collect())) }
        addBarButton(bar, "حفظ") { doSave() }
        root.addView(bar, 0)
        setContentView(root)
    }

    private fun powerOptions(): List<String> {
        val hp = listOf("1/4" to "0.18", "1/2" to "0.37", "3/4" to "0.55", "1" to "0.75", "1.5" to "1.1",
            "2" to "1.5", "3" to "2.2", "4" to "3", "5" to "3.7", "5.5" to "4", "7.5" to "5.5",
            "10" to "7.5", "12.5" to "9.2", "15" to "11", "20" to "15", "25" to "18.5",
            "30" to "22", "40" to "30", "50" to "37", "60" to "45", "75" to "55", "100" to "75",
            "125" to "90", "150" to "110", "175" to "132", "200" to "150", "225" to "168",
            "250" to "186", "275" to "205", "300" to "224", "325" to "242", "350" to "261",
            "375" to "280", "400" to "298", "425" to "317", "450" to "336", "475" to "354", "500" to "373")
        return hp.map { "${it.first} HP — ${it.second} KW" }
    }
}
