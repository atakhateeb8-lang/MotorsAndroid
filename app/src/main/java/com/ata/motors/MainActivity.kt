package com.ata.motors

import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import android.app.Activity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var db: Db
    private val navy = 0xFF203D63.toInt()
    private val pale = 0xFFF3F6FA.toInt()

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
        }
        val heading = TextView(this).apply {
            text = title; textSize = 22f; setTextColor(navy); gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(18)); typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(heading)
        return root
    }
    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply { this.text = text; isAllCaps = false; textSize = 17f; setOnClickListener { action() } }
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
        val q = EditText(this).apply { hint = "اكتب اسم الزبون أو الشركة أو القدرة..."; textSize = 16f }
        content.addView(q)
        content.addView(button("بحث") { showRecords(q.text.toString()) })
        content.addView(button("عرض الكل") { showRecords("") })
        root.addView(button("رجوع") { home() })
        setContentView(root)
    }

    private fun showRecords(query: String) {
        val (root, content) = scrollPage("سجلات المحركات")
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
            card.addView(TextView(this).apply {
                text = "رقم ${r.id}  •  ${d["customer"]}"; textSize = 18f; setTextColor(navy)
            })
            card.addView(TextView(this).apply {
                text = "${d["power"]}   |   ${d["speed"]}\n${d["maker"]}"; textSize = 15f
            })
            card.addView(button("فتح / تعديل") { form(r.id) })
            card.addView(button("حذف السجل") {
                AlertDialog.Builder(this@MainActivity).setTitle("تأكيد الحذف")
                    .setMessage("هل تريد حذف سجل المحرك رقم ${r.id}؟")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("حذف") { _, _ -> db.delete(r.id); showRecords(query) }.show()
            })
            val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10)
            content.addView(card, lp)
        }
        root.addView(button("رجوع") { search() })
        setContentView(root)
    }

    private fun makeCombo(key: String, options: List<String>): EditText {
        val view = EditText(this)
        view.isFocusable = false
        view.isFocusableInTouchMode = false
        view.isCursorVisible = false
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.arrow_down_float, 0, 0, 0)
        view.setOnClickListener {
            val items = (options + "✎ كتابة قيمة أخرى...").toTypedArray()
            AlertDialog.Builder(this)
                .setTitle(db.label(key))
                .setItems(items) { _, which ->
                    if (which == options.size) {
                        val input = EditText(this)
                        input.setText(view.text.toString())
                        AlertDialog.Builder(this)
                            .setTitle(db.label(key))
                            .setView(input)
                            .setPositiveButton("موافق") { _, _ -> view.setText(input.text.toString().trim()) }
                            .setNegativeButton("إلغاء", null)
                            .show()
                    } else {
                        view.setText(options[which])
                    }
                }
                .show()
        }
        return view
    }

    private fun form(id: Long?) {
        val existing: Map<String, String> = if (id == null) emptyMap() else (db.get(id)?.values ?: emptyMap())
        val (root, content) = scrollPage(if (id == null) "إضافة محرك جديد" else "تعديل بيانات المحرك")
        val inputs = linkedMapOf<String, EditText>()
        val combos = mapOf(
            "power" to powerOptions(), "voltage" to listOf("220/380","380/660"),
            "speed" to listOf("2800 — 2 قطب","1400 — 4 قطب","900 — 6 قطب","750 — 8 قطب","600 — 10 قطب","500 — 12 قطب","428 — 14 قطب","375 — 16 قطب","333 — 18 قطب","300 — 20 قطب"),
            "ext_conn" to listOf("دلتا Δ","ستار Y","ستار دلتا Y/Δ"),
            "int_conn" to listOf("توالي","توازي","توالي توازي"),
            "connections" to (6..36 step 3).map { it.toString() },
            "step_type" to listOf("درج","عادي"),
            "step_value" to (2..31).map { "1-$it" },
            "winding" to listOf("ملف 1 مجرى عادي","ملف 1 مجرى مقسوم","ملفين في المجرى"),
            "slots" to (6..96 step 3).map { it.toString() },
            "burn_cause" to listOf("حمل زائد","قصر بين اللفات","انقطاع فاز","رطوبة","تعطل بيرين","جهد غير مناسب")
        )
        val labels = mapOf(
            "date" to "التاريخ", "time" to "الوقت", "power" to "القدرة",
            "customer" to "اسم الزبون", "voltage" to "الفولت", "function" to "وظيفة المحرك",
            "speed" to "السرعة", "maker" to "الشركة المصنعة", "ext_conn" to "التوصيل الخارجي",
            "int_conn" to "التوصيل الداخلي", "connections" to "عدد الوصلات في جميع المحرك",
            "turns" to "عدد اللفات", "net_turns" to "عدد اللفات الصافي",
            "wires" to "عدد الأسلاك", "wire_size" to "قياسات الأسلاك (افصل بينها بـ /)",
            "step_type" to "نوع الخطوة", "step_value" to "قيمة الخطوة", "winding" to "طريقة اللف",
            "sheet_len" to "طول الصاج (سم)", "sheet_dia" to "قطر الصاج (سم)",
            "slots" to "عدد المجاري", "wire_weight" to "وزن السلك (كغم)",
            "burn_cause" to "سبب الحرق", "notes" to "ملاحظات"
        )
        val keys = db.fields
        keys.forEach { key ->
            val label = TextView(this).apply {
                text = labels[key] ?: key; textSize = 15f; setTextColor(navy)
                setPadding(0, dp(8), 0, dp(3))
            }
            content.addView(label)
            val value = if (id == null && key == "date") SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                else if (id == null && key == "time") SimpleDateFormat("hh:mm a", Locale("ar")).format(Date())
                else existing[key] ?: ""
            val edit: EditText = if (combos.containsKey(key)) {
                makeCombo(key, db.options(key, combos[key]!!))
            } else {
                EditText(this).apply {
                    if (key == "notes") { minLines = 3; gravity = Gravity.TOP }
                    if (key in listOf("turns","wires","net_turns")) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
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
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        content.addView(button(if (id == null) "حفظ المحرك" else "حفظ التعديلات") {
            val vals = inputs.mapValues { it.value.text.toString().trim() }
            if (vals["customer"].isNullOrBlank()) {
                Toast.makeText(this, "الرجاء إدخال اسم الزبون", Toast.LENGTH_LONG).show()
            } else {
                db.save(vals, id)
                Toast.makeText(this, "تم حفظ البيانات", Toast.LENGTH_SHORT).show()
                showRecords("")
            }
        })
        content.addView(button("إلغاء والعودة") { home() })
        setContentView(root)
    }

    private fun powerOptions(): List<String> {
        val hp = listOf("1/4" to "0.18","1/2" to "0.37","3/4" to "0.55","1" to "0.75","1.5" to "1.1",
            "2" to "1.5","3" to "2.2","4" to "3","5" to "3.7","5.5" to "4","7.5" to "5.5",
            "10" to "7.5","12.5" to "9.2","15" to "11","20" to "15","25" to "18.5",
            "30" to "22","40" to "30","50" to "37","60" to "45","75" to "55","100" to "75",
            "125" to "90","150" to "110","175" to "132","200" to "150","225" to "168",
            "250" to "186","275" to "205","300" to "224","325" to "242","350" to "261",
            "375" to "280","400" to "298","425" to "317","450" to "336","475" to "354","500" to "373")
        return hp.map { "${it.first} HP — ${it.second} KW" }
    }
}
