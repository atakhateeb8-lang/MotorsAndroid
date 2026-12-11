package com.ata.motors

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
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
    private var dimBmp: Bitmap? = null
    private val reqExport = 101
    private val reqImport = 102
    private val reqCamera = 103
    private val reqGallery = 104
    private var cameraName: String? = null
    private var onPhotosAdded: ((List<String>) -> Unit)? = null

    private val order = listOf(
        "customer", "date", "time", "power", "amps", "voltage", "function", "speed", "maker",
        "ext_conn", "int_conn", "connections", "turns", "wires", "net_turns", "wire_size",
        "wire_area", "step_type", "step_value", "winding", "sheet_len", "sheet_dia", "slots",
        "wire_weight", "wire_pct", "wire_total", "burn_cause", "notes"
    )

    private val labelMap = mapOf(
        "date" to "التاريخ", "time" to "الوقت", "power" to "القدرة (HP / KW)",
        "amps" to "الأمبير (A)",
        "customer" to "اسم الزبون", "voltage" to "الفولت", "function" to "وظيفة المحرك",
        "speed" to "السرعة", "maker" to "الشركة المصنعة", "ext_conn" to "التوصيل الخارجي",
        "int_conn" to "التوصيل الداخلي", "connections" to "عدد الوصلات في جميع المحرك",
        "turns" to "عدد اللفات", "net_turns" to "عدد اللفات الصافي",
        "wires" to "عدد الأسلاك", "wire_size" to "قياسات الأسلاك",
        "wire_area" to "مساحة المقطع الكلية (mm²)",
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

    // ---------- helpers: names, amps, wire area ----------

    private fun custKey(s: String): String = s.trim().lowercase()

    private fun parseNum(s: String): Double? {
        val m = Regex("[0-9]+(?:[.,][0-9]+)?").find(s) ?: return null
        return m.value.replace(',', '.').toDoubleOrNull()
    }

    private fun parseKw(s: String): Double? {
        val t = s.trim()
        if (t.isEmpty()) return null
        val kw = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*KW", RegexOption.IGNORE_CASE).find(t)
        if (kw != null) return kw.groupValues[1].replace(',', '.').toDoubleOrNull()
        val hp = Regex("([0-9]+(?:[.,][0-9]+)?(?:/[0-9]+)?)\\s*HP", RegexOption.IGNORE_CASE).find(t)
        if (hp != null) {
            val g = hp.groupValues[1].replace(',', '.')
            var v: Double? = null
            if (g.contains("/")) {
                val p = g.split("/")
                val a = p[0].toDoubleOrNull()
                val b = p[1].toDoubleOrNull()
                if (a != null && b != null && b != 0.0) v = a / b
            } else {
                v = g.toDoubleOrNull()
            }
            return if (v != null) v * 0.746 else null
        }
        return null
    }

    private fun calcAmps(kw: Double): Double {
        val pe: Pair<Double, Double> = when {
            kw < 1.0 -> Pair(0.75, 0.72)
            kw < 3.0 -> Pair(0.80, 0.80)
            kw < 7.6 -> Pair(0.85, 0.88)
            kw < 22.0 -> Pair(0.86, 0.90)
            else -> Pair(0.88, 0.92)
        }
        return kw * 1000.0 / (Math.sqrt(3.0) * 380.0 * pe.first * pe.second)
    }

    private fun wireArea(list: List<String>): Double {
        var total = 0.0
        for (s in list) {
            val d = parseNum(s)
            if (d != null) total += Math.PI * d * d / 4.0
        }
        return total
    }

    private fun makeReadOnly(): EditText {
        val e = EditText(this)
        e.isFocusable = false
        e.isFocusableInTouchMode = false
        e.isCursorVisible = false
        e.setTextColor(navy)
        e.typeface = Typeface.DEFAULT_BOLD
        return e
    }

    private fun deletePhotosOf(v: Map<String, String>) {
        PhotoUtil.deleteFiles(this, PhotoUtil.parse(v["photos"]))
    }

    // ---------- dimensions picture ----------

    private fun getDimBitmap(): Bitmap? {
        if (dimBmp != null) return dimBmp
        val names = listOf("motor_dimensions.jpg", "motor_dimensions.jpeg", "motor_dimensions.png", "motor_dimensions.webp")
        for (n in names) {
            try {
                val bounds = BitmapFactory.Options()
                bounds.inJustDecodeBounds = true
                assets.open(n).use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 2600 || bounds.outHeight / sample > 2600) sample *= 2
                val opts = BitmapFactory.Options()
                opts.inSampleSize = sample
                val bmp = assets.open(n).use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp != null) {
                    dimBmp = bmp
                    return bmp
                }
            } catch (e: Exception) {
            }
        }
        return null
    }

    private fun showImageViewer() {
        val bmp = getDimBitmap() ?: return
        val dlg = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val frame = FrameLayout(this)
        frame.setBackgroundColor(0xFF000000.toInt())
        val zoom = ZoomImageView(this)
        zoom.setImageBitmap(bmp)
        frame.addView(zoom, FrameLayout.LayoutParams(-1, -1))
        val hint = TextView(this)
        hint.text = "اقرص بإصبعين أو اضغط مرتين للتكبير"
        hint.setTextColor(0xFFFFFFFF.toInt())
        hint.textSize = 13f
        hint.gravity = Gravity.CENTER
        hint.setPadding(0, 0, 0, dp(24))
        frame.addView(hint, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        val close = Button(this)
        close.text = "✕ إغلاق"
        close.isAllCaps = false
        close.textSize = 15f
        styleButton(close, 2)
        close.setOnClickListener { dlg.dismiss() }
        val lp = FrameLayout.LayoutParams(dp(110), dp(48), Gravity.TOP or Gravity.END)
        lp.setMargins(dp(12), dp(36), dp(12), 0)
        frame.addView(close, lp)
        dlg.setContentView(frame)
        dlg.show()
    }

    // ---------- motor photos ----------

    private fun showPhotoViewer(names: List<String>, start: Int) {
        if (names.isEmpty()) return
        val dlg = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val frame = FrameLayout(this)
        frame.setBackgroundColor(0xFF000000.toInt())
        val holder = FrameLayout(this)
        frame.addView(holder, FrameLayout.LayoutParams(-1, -1))
        val counter = TextView(this)
        counter.setTextColor(0xFFFFFFFF.toInt())
        counter.textSize = 16f
        counter.gravity = Gravity.CENTER
        counter.setPadding(0, 0, 0, dp(24))
        frame.addView(counter, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        val cur = intArrayOf(if (start >= 0 && start < names.size) start else 0)

        fun show(i: Int) {
            cur[0] = i
            holder.removeAllViews()
            val bmp = PhotoUtil.thumb(this, names[i], 1800)
            if (bmp != null) {
                val z = ZoomImageView(this)
                z.setImageBitmap(bmp)
                holder.addView(z, FrameLayout.LayoutParams(-1, -1))
            }
            counter.text = "${i + 1} / ${names.size}"
        }
        show(cur[0])

        if (names.size > 1) {
            val prev = Button(this)
            prev.text = "‹"
            prev.textSize = 26f
            styleButton(prev, 0)
            prev.setOnClickListener { show((cur[0] - 1 + names.size) % names.size) }
            val lpP = FrameLayout.LayoutParams(dp(52), dp(64), Gravity.LEFT or Gravity.CENTER_VERTICAL)
            lpP.setMargins(dp(6), 0, 0, 0)
            frame.addView(prev, lpP)
            val next = Button(this)
            next.text = "›"
            next.textSize = 26f
            styleButton(next, 0)
            next.setOnClickListener { show((cur[0] + 1) % names.size) }
            val lpN = FrameLayout.LayoutParams(dp(52), dp(64), Gravity.RIGHT or Gravity.CENTER_VERTICAL)
            lpN.setMargins(0, 0, dp(6), 0)
            frame.addView(next, lpN)
        }

        val close = Button(this)
        close.text = "✕ إغلاق"
        close.isAllCaps = false
        close.textSize = 15f
        styleButton(close, 2)
        close.setOnClickListener { dlg.dismiss() }
        val lp = FrameLayout.LayoutParams(dp(110), dp(48), Gravity.TOP or Gravity.END)
        lp.setMargins(dp(12), dp(36), dp(12), 0)
        frame.addView(close, lp)
        dlg.setContentView(frame)
        dlg.show()
    }

    private fun startCamera() {
        val name = PhotoUtil.newName()
        try {
            val uri = PhotoUtil.uriFor(name)
            val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            i.putExtra(MediaStore.EXTRA_OUTPUT, uri)
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            i.clipData = ClipData.newRawUri("photo", uri)
            cameraName = name
            startActivityForResult(i, reqCamera)
        } catch (e: Exception) {
            cameraName = null
            Toast.makeText(this, "تعذر فتح الكاميرا", Toast.LENGTH_LONG).show()
        }
    }

    private fun startGallery() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "image/*"
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        try {
            startActivityForResult(i, reqGallery)
        } catch (e: Exception) {
            Toast.makeText(this, "تعذر فتح المعرض", Toast.LENGTH_LONG).show()
        }
    }

    // ---------- home ----------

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

        val total = db.all("").size
        val box = TextView(this)
        box.text = "عدد المحركات المسجلة: $total"
        box.textSize = 15f
        box.gravity = Gravity.CENTER
        box.setTextColor(navy)
        box.typeface = Typeface.DEFAULT_BOLD
        box.setPadding(dp(14), dp(8), dp(14), dp(8))
        val boxBg = GradientDrawable()
        boxBg.setColor(0xFFFFFFFF.toInt())
        boxBg.cornerRadius = dp(10).toFloat()
        boxBg.setStroke(dp(1), 0xFFB8C7DB.toInt())
        box.background = boxBg
        val boxLp = LinearLayout.LayoutParams(-2, -2)
        boxLp.gravity = Gravity.CENTER_HORIZONTAL
        boxLp.setMargins(0, dp(4), 0, dp(8))
        content.addView(box, boxLp)

        content.addView(button("＋ إضافة محرك", 1) { form(null, null) })
        content.addView(button("⌕ البحث في السجلات", 0) { search() })
        content.addView(button("عرض جميع السجلات", 0) { showRecords("") })
        content.addView(button("تصدير نسخة احتياطية (Excel)", 3) { startExport() })
        content.addView(button("استيراد سجلات من ملف", 0) { startImport() })

        val dimTitle = TextView(this)
        dimTitle.text = "أبعاد المحركات (اضغط على الصورة للتكبير)"
        dimTitle.textSize = 19f
        dimTitle.gravity = Gravity.CENTER
        dimTitle.setTextColor(navy)
        dimTitle.typeface = Typeface.DEFAULT_BOLD
        dimTitle.setPadding(0, dp(20), 0, dp(10))
        content.addView(dimTitle, LinearLayout.LayoutParams(-1, -2))

        val bmp = getDimBitmap()
        if (bmp != null) {
            val iv = ImageView(this)
            iv.adjustViewBounds = true
            iv.maxHeight = dp(380)
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            iv.setBackgroundColor(0xFFFFFFFF.toInt())
            iv.setImageBitmap(bmp)
            iv.setOnClickListener { showImageViewer() }
            content.addView(iv, LinearLayout.LayoutParams(-1, -2))
        } else {
            val ph = TextView(this)
            ph.text = "ستظهر صورة أبعاد المحركات هنا بعد إضافتها"
            ph.textSize = 15f
            ph.gravity = Gravity.CENTER
            ph.setPadding(0, dp(20), 0, dp(20))
            content.addView(ph, LinearLayout.LayoutParams(-1, -2))
        }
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

        if (requestCode == reqCamera) {
            val nm = cameraName
            cameraName = null
            if (nm == null) return
            val f = PhotoUtil.file(this, nm)
            if (resultCode == RESULT_OK && f.exists() && f.length() > 0L && PhotoUtil.normalize(f, 1600)) {
                onPhotosAdded?.invoke(listOf(nm))
            } else {
                f.delete()
                if (resultCode == RESULT_OK) Toast.makeText(this, "لم تُحفظ الصورة", Toast.LENGTH_LONG).show()
            }
            return
        }

        if (requestCode == reqGallery) {
            if (resultCode != RESULT_OK || data == null) return
            val uris = ArrayList<Uri>()
            val cd = data.clipData
            if (cd != null) {
                for (i in 0 until cd.itemCount) uris.add(cd.getItemAt(i).uri)
            } else {
                val u = data.data
                if (u != null) uris.add(u)
            }
            if (uris.isEmpty()) return
            Toast.makeText(this, "جارٍ معالجة الصور...", Toast.LENGTH_SHORT).show()
            Thread {
                val names = ArrayList<String>()
                for (u in uris) {
                    val n = PhotoUtil.importUri(this, u)
                    if (n != null) names.add(n)
                }
                runOnUiThread {
                    if (names.isEmpty()) {
                        Toast.makeText(this, "تعذر قراءة الصور", Toast.LENGTH_LONG).show()
                    } else {
                        onPhotosAdded?.invoke(names)
                    }
                }
            }.start()
            return
        }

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
        val (root, content) = scrollPage("سجلات الزبائن")
        val topBar = newBar()
        addBarButton(topBar, "رجوع", 0) { search() }
        root.addView(topBar, 0)

        val everyone = HashMap<String, MutableList<MotorRecord>>()
        for (r in db.all("")) {
            val k = custKey(r.values["customer"] ?: "")
            everyone.getOrPut(k) { ArrayList() }.add(r)
        }
        val groups = LinkedHashMap<String, MutableList<MotorRecord>>()
        for (r in db.all(query)) {
            val k = custKey(r.values["customer"] ?: "")
            groups.getOrPut(k) { ArrayList() }.add(r)
        }
        if (groups.isEmpty()) {
            content.addView(TextView(this).apply { text = "لا توجد سجلات مطابقة"; textSize = 17f; gravity = Gravity.CENTER })
        }
        var n = 0
        for ((k, list) in groups) {
            n++
            val name = (list[0].values["customer"] ?: "").trim()
            val all: MutableList<MotorRecord> = everyone[k] ?: ArrayList<MotorRecord>()
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            val title = TextView(this)
            title.text = "$n. $name"
            title.textSize = 18f
            title.setTextColor(navy)
            title.typeface = Typeface.DEFAULT_BOLD
            title.setPadding(0, dp(6), 0, dp(2))
            title.setOnClickListener { customerPage(name, query) }
            card.addView(title)
            val sub = TextView(this)
            sub.text = "عدد المحركات: ${all.size}"
            sub.textSize = 14f
            sub.setPadding(0, 0, 0, dp(6))
            card.addView(sub)
            val row = newBar()
            addBarButton(row, "فتح", 0) { customerPage(name, query) }
            addBarButton(row, "＋ محرك", 1) { form(null, name) }
            addBarButton(row, "حذف", 2) {
                AlertDialog.Builder(this@MainActivity).setTitle("تأكيد الحذف")
                    .setMessage("سيتم حذف الزبون $name وجميع محركاته (${all.size}).\nهل تريد المتابعة؟")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("حذف") { _, _ ->
                        for (x in all) {
                            deletePhotosOf(x.values)
                            db.delete(x.id)
                        }
                        showRecords(query)
                    }.show()
            }
            card.addView(row)
            val lp = LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(10)
            content.addView(card, lp)
        }
        setContentView(root)
    }

    private fun customerPage(name: String, backQuery: String) {
        val key = custKey(name)
        val (root, content) = scrollPage(name)
        val topBar = newBar()
        addBarButton(topBar, "رجوع", 0) { showRecords(backQuery) }
        addBarButton(topBar, "＋ محرك", 1) { form(null, name) }
        root.addView(topBar, 0)

        val motors = db.all("").filter { custKey(it.values["customer"] ?: "") == key }.sortedBy { it.id }
        val count = TextView(this)
        count.text = "عدد المحركات: ${motors.size}"
        count.textSize = 16f
        count.gravity = Gravity.CENTER
        count.setPadding(0, 0, 0, dp(8))
        content.addView(count)
        if (motors.isEmpty()) {
            content.addView(TextView(this).apply { text = "لا توجد محركات"; textSize = 17f; gravity = Gravity.CENTER })
        }
        motors.forEachIndexed { idx, r ->
            val d = r.values
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            val t = TextView(this)
            val fn = (d["function"] ?: "").trim()
            t.text = if (fn.isNotEmpty()) "محرك ${idx + 1} ($fn)" else "محرك ${idx + 1}"
            t.textSize = 18f
            t.setTextColor(navy)
            t.typeface = Typeface.DEFAULT_BOLD
            t.setPadding(0, dp(6), 0, dp(2))
            t.setOnClickListener { form(r.id, null) }
            card.addView(t)
            val ampText = if ((d["amps"] ?: "").isNotBlank()) (d["amps"] ?: "") + " A" else ""
            val pc = PhotoUtil.parse(d["photos"]).size
            val photoText = if (pc > 0) "📷 $pc" else ""
            val info = listOf(d["date"] ?: "", d["power"] ?: "", ampText, photoText).filter { it.isNotBlank() }.joinToString("   |   ")
            val s = TextView(this)
            s.text = info
            s.textSize = 14f
            s.setPadding(0, 0, 0, dp(6))
            card.addView(s)
            val row = newBar()
            addBarButton(row, "فتح / تعديل", 0) { form(r.id, null) }
            addBarButton(row, "طباعة", 3) { printHtml(recordHtml(r.values)) }
            addBarButton(row, "حذف", 2) {
                AlertDialog.Builder(this@MainActivity).setTitle("تأكيد الحذف")
                    .setMessage("هل تريد حذف محرك ${idx + 1} للزبون $name؟")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("حذف") { _, _ ->
                        deletePhotosOf(r.values)
                        db.delete(r.id)
                        if (motors.size <= 1) showRecords(backQuery) else customerPage(name, backQuery)
                    }.show()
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
        val imgs = StringBuilder()
        for (n in PhotoUtil.parse(values["photos"])) {
            val b64 = PhotoUtil.base64(this, n, 900)
            if (b64 != null) {
                imgs.append("<img class='ph' src='data:image/jpeg;base64,").append(b64).append("'>")
            }
        }
        val photosHtml = if (imgs.isNotEmpty()) "<h3>صور المحرك</h3><div>" + imgs.toString() + "</div>" else ""
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val css = "body{font-family:sans-serif;font-size:15px;padding:12px}" +
            "h2{text-align:center;color:#203D63}" +
            "h3{color:#203D63}" +
            ".hdr{direction:ltr;text-align:center;font-weight:bold;color:#203D63;border-bottom:2px solid #203D63;padding-bottom:6px;margin-bottom:6px}" +
            ".dt{text-align:center;font-size:12px;color:#555}" +
            ".ph{width:48%;margin:1%;border:1px solid #888}" +
            "table{width:100%;border-collapse:collapse}" +
            "td{border:1px solid #888;padding:6px 8px}" +
            "td.k{background:#EEF2F7;width:38%;font-weight:bold}"
        return "<html dir='rtl' lang='ar'><head><meta charset='UTF-8'><style>" + css +
            "</style></head><body>" +
            "<div class='hdr'>Ata Al-Khateeb &nbsp;|&nbsp; 0598-158-638 &nbsp;|&nbsp; WhatsApp: +972 598-158-638</div>" +
            "<div class='dt'>تاريخ الطباعة: " + today + "</div>" +
            "<h2>سجل محرك كهربائي</h2><table>" + rows.toString() + "</table>" + photosHtml + "</body></html>"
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

    private fun form(id: Long?, preset: String?) {
        val existing: Map<String, String> = if (id == null) emptyMap() else (db.get(id)?.values ?: emptyMap())
        val (root, content) = scrollPage(if (id == null) "إضافة محرك جديد" else "تعديل بيانات المحرك")
        val inputs = linkedMapOf<String, EditText>()
        val wireFields = mutableListOf<EditText>()
        val wireBox = LinearLayout(this)
        wireBox.orientation = LinearLayout.VERTICAL
        wireBox.layoutDirection = View.LAYOUT_DIRECTION_RTL
        var pendingWires: List<String> = (existing["wire_size"] ?: "").split(" / ").map { it.trim() }.filter { it.isNotEmpty() }
        var areaEdit: EditText? = null

        val photoNames = ArrayList<String>(PhotoUtil.parse(existing["photos"]))
        val addedNames = ArrayList<String>()
        val removedNames = ArrayList<String>()
        val photoStrip = LinearLayout(this)
        photoStrip.orientation = LinearLayout.HORIZONTAL
        photoStrip.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val photoInfo = TextView(this)
        photoInfo.textSize = 13f
        photoInfo.setPadding(0, 0, 0, dp(4))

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
            "connections" to (3..36 step 3).map { it.toString() },
            "step_type" to listOf("درج", "عادي"),
            "step_value" to (2..31).map { "1-$it" },
            "winding" to listOf("ملف 1 مجرى عادي", "ملف 1 مجرى مقسوم", "ملفين في المجرى"),
            "slots" to (6..96 step 3).map { it.toString() },
            "burn_cause" to listOf("حمل زائد", "قصر بين اللفات", "انقطاع فاز", "رطوبة", "تعطل بيرين", "جهد غير مناسب")
        )

        fun updateArea() {
            val e = areaEdit ?: return
            val a = wireArea(wireFields.map { it.text.toString() })
            e.setText(if (a > 0.0) String.format(Locale.US, "%.2f", a) else "")
        }

        fun rebuildWires(cnt: Int) {
            val old: List<String> = if (wireFields.isNotEmpty()) wireFields.map { it.text.toString() } else pendingWires
            pendingWires = emptyList()
            wireBox.removeAllViews()
            wireFields.clear()
            val n = if (cnt < 0) 0 else if (cnt > 60) 60 else cnt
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
                f.textSize = 15f
                f.layoutDirection = View.LAYOUT_DIRECTION_RTL
                f.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { updateArea() }
                    override fun afterTextChanged(s: Editable?) {}
                })
                f.setText(if (i < old.size) old[i] else "")
                row?.addView(f, cellLp())
                wireFields.add(f)
            }
            val rem = n % 3
            if (rem != 0) {
                for (j in 0 until (3 - rem)) {
                    row?.addView(View(this), cellLp())
                }
            }
            updateArea()
        }

        fun rebuildPhotos() {
            photoStrip.removeAllViews()
            photoInfo.text = if (photoNames.isEmpty()) "لا توجد صور بعد" else "عدد الصور: ${photoNames.size}"
            for (idx in photoNames.indices) {
                val nm = photoNames[idx]
                val cell = FrameLayout(this)
                val iv = ImageView(this)
                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                iv.setBackgroundColor(0xFFDDE3EC.toInt())
                val tb = PhotoUtil.thumb(this, nm, 300)
                if (tb != null) iv.setImageBitmap(tb)
                iv.setOnClickListener { showPhotoViewer(ArrayList<String>(photoNames), idx) }
                cell.addView(iv, FrameLayout.LayoutParams(dp(96), dp(96)))
                val x = TextView(this)
                x.text = "✕"
                x.setTextColor(0xFFFFFFFF.toInt())
                x.textSize = 14f
                x.gravity = Gravity.CENTER
                x.setBackgroundColor(0xCCCB2D2D.toInt())
                x.setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("حذف الصورة")
                        .setMessage("هل تريد حذف هذه الصورة؟")
                        .setNegativeButton("إلغاء", null)
                        .setPositiveButton("حذف") { _, _ ->
                            photoNames.remove(nm)
                            removedNames.add(nm)
                            rebuildPhotos()
                        }.show()
                }
                cell.addView(x, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP or Gravity.RIGHT))
                val lp = LinearLayout.LayoutParams(dp(96), dp(96))
                lp.setMargins(dp(4), dp(4), dp(4), dp(4))
                photoStrip.addView(cell, lp)
            }
        }

        val onAdd: (List<String>) -> Unit = { names ->
            for (n in names) {
                photoNames.add(n)
                addedNames.add(n)
            }
            rebuildPhotos()
        }

        fun labelView(t: String, size: Float, side: Int): TextView {
            val tv = TextView(this)
            tv.text = t
            tv.textSize = size
            tv.setTextColor(navy)
            tv.setPadding(dp(side), dp(8), dp(side), dp(3))
            return tv
        }

        fun makeField(key: String): EditText {
            val value: String = if (id == null && key == "date") SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                else if (id == null && key == "time") timeFmt().format(Date())
                else if (id == null && key == "customer" && preset != null) (preset ?: "")
                else existing[key] ?: ""
            val edit: EditText = if (key == "date") {
                makeDateField()
            } else if (key == "time") {
                makeTimeField()
            } else if (key == "amps" || key == "wire_area") {
                val ro = makeReadOnly()
                if (key == "wire_area") areaEdit = ro
                ro
            } else if (key == "customer") {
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
            inputs[key] = edit
            return edit
        }

        fun addSingle(key: String) {
            content.addView(labelView(lbl(key), 15f, 0))
            val edit = makeField(key)
            content.addView(edit, LinearLayout.LayoutParams(-1, dp(if (key == "notes") 110 else 50)))
        }

        fun addPair(k1: String, k2: String) {
            val head = LinearLayout(this)
            head.orientation = LinearLayout.HORIZONTAL
            head.layoutDirection = View.LAYOUT_DIRECTION_RTL
            head.addView(labelView(lbl(k1), 14f, 3), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(labelView(lbl(k2), 14f, 3), LinearLayout.LayoutParams(0, -2, 1f))
            content.addView(head, LinearLayout.LayoutParams(-1, -2))
            val prow = LinearLayout(this)
            prow.orientation = LinearLayout.HORIZONTAL
            prow.layoutDirection = View.LAYOUT_DIRECTION_RTL
            prow.addView(makeField(k1), cellLp())
            prow.addView(makeField(k2), cellLp())
            content.addView(prow, LinearLayout.LayoutParams(-1, -2))
        }

        for (key in order) {
            if (key == "time" || key == "amps" || key == "wire_pct" || key == "wire_total") continue

            if (key == "date") {
                addPair("date", "time")
                continue
            }
            if (key == "power") {
                addPair("power", "amps")
                continue
            }

            if (key == "wire_weight") {
                val head = LinearLayout(this)
                head.orientation = LinearLayout.HORIZONTAL
                head.layoutDirection = View.LAYOUT_DIRECTION_RTL
                for (t in listOf(lbl("wire_weight"), lbl("wire_pct"), lbl("wire_total"))) {
                    val tv = TextView(this)
                    tv.text = t
                    tv.textSize = 13f
                    tv.setTextColor(navy)
                    tv.setPadding(dp(3), dp(8), dp(3), dp(3))
                    head.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
                }
                content.addView(head)

                val wEdit = EditText(this)
                wEdit.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                wEdit.setText(existing["wire_weight"] ?: "")
                wEdit.textSize = 16f
                wEdit.layoutDirection = View.LAYOUT_DIRECTION_RTL

                val pctOptions = (5..20).map { "$it%" }
                val pEdit = makeCombo("wire_pct", pctOptions, lbl("wire_pct"))
                pEdit.setText(existing["wire_pct"] ?: "")
                pEdit.textSize = 16f
                pEdit.layoutDirection = View.LAYOUT_DIRECTION_RTL

                val tEdit = EditText(this)
                tEdit.isFocusable = false
                tEdit.isFocusableInTouchMode = false
                tEdit.isCursorVisible = false
                tEdit.setText(existing["wire_total"] ?: "")
                tEdit.textSize = 16f
                tEdit.layoutDirection = View.LAYOUT_DIRECTION_RTL

                fun updateTotal() {
                    val w = wEdit.text.toString().trim().toDoubleOrNull()
                    val p = pEdit.text.toString().replace("%", "").trim().toDoubleOrNull()
                    if (w != null && p != null) {
                        val r = Math.round(w * (1 + p / 100.0) * 100.0) / 100.0
                        tEdit.setText(if (r % 1.0 == 0.0) r.toInt().toString() else String.format(Locale.US, "%.2f", r))
                    } else {
                        tEdit.setText("")
                    }
                }
                val tw = object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { updateTotal() }
                    override fun afterTextChanged(s: Editable?) {}
                }
                wEdit.addTextChangedListener(tw)
                pEdit.addTextChangedListener(tw)

                val wRow = LinearLayout(this)
                wRow.orientation = LinearLayout.HORIZONTAL
                wRow.layoutDirection = View.LAYOUT_DIRECTION_RTL
                wRow.addView(wEdit, cellLp())
                wRow.addView(pEdit, cellLp())
                wRow.addView(tEdit, cellLp())
                content.addView(wRow, LinearLayout.LayoutParams(-1, -2))

                inputs["wire_weight"] = wEdit
                inputs["wire_pct"] = pEdit
                inputs["wire_total"] = tEdit
                continue
            }

            if (key == "wire_size") {
                content.addView(labelView(lbl(key), 15f, 0))
                content.addView(wireBox, LinearLayout.LayoutParams(-1, -2))
                continue
            }

            addSingle(key)
        }

        // ---- photos section ----
        content.addView(labelView("صور المحرك", 15f, 0))
        content.addView(photoInfo, LinearLayout.LayoutParams(-1, -2))
        val hs = HorizontalScrollView(this)
        hs.layoutDirection = View.LAYOUT_DIRECTION_RTL
        hs.addView(photoStrip)
        content.addView(hs, LinearLayout.LayoutParams(-1, -2))
        val photoBar = newBar()
        addBarButton(photoBar, "📷 التقاط صورة", 1) {
            onPhotosAdded = onAdd
            startCamera()
        }
        addBarButton(photoBar, "🖼 من المعرض", 0) {
            onPhotosAdded = onAdd
            startGallery()
        }
        content.addView(photoBar, LinearLayout.LayoutParams(-1, -2))
        content.addView(View(this), LinearLayout.LayoutParams(-1, dp(16)))
        rebuildPhotos()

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

        val powerEdit = inputs["power"]!!
        val ampsEdit = inputs["amps"]!!
        fun updateAmps() {
            val kw = parseKw(powerEdit.text.toString())
            ampsEdit.setText(if (kw != null && kw > 0.0) String.format(Locale.US, "%.1f", calcAmps(kw)) else "")
        }
        powerEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { updateAmps() }
            override fun afterTextChanged(s: Editable?) {}
        })
        updateAmps()

        rebuildWires(wires.text.toString().trim().toIntOrNull() ?: pendingWires.size)

        fun collect(): HashMap<String, String> {
            val vals = HashMap<String, String>()
            for ((k, v) in inputs) vals[k] = v.text.toString().trim()
            vals["wire_size"] = wireFields.map { it.text.toString().trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
            vals["photos"] = PhotoUtil.join(photoNames)
            return vals
        }

        fun doSave() {
            val vals = collect()
            val typed = (vals["customer"] ?: "").trim()
            if (typed.isEmpty()) {
                Toast.makeText(this, "الرجاء إدخال اسم الزبون", Toast.LENGTH_LONG).show()
                return
            }
            val canon = customerNames().firstOrNull { custKey(it) == custKey(typed) }
            val finalName = canon ?: typed
            vals["customer"] = finalName
            db.save(vals, id)
            PhotoUtil.deleteFiles(this, removedNames.filter { !photoNames.contains(it) })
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
            customerPage(finalName, "")
        }

        val bar = newBar()
        addBarButton(bar, "رجوع", 0) {
            PhotoUtil.deleteFiles(this, addedNames)
            if (preset != null) customerPage(preset, "")
            else if (id != null) customerPage((existing["customer"] ?: "").trim(), "")
            else home()
        }
        addBarButton(bar, "طباعة", 3) { printHtml(recordHtml(collect())) }
        addBarButton(bar, "حفظ", 1) { doSave() }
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
