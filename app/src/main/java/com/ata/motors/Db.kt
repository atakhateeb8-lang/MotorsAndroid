package com.ata.motors

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class MotorRecord(val id: Long, val values: Map<String, String>)

class Db(context: Context) : SQLiteOpenHelper(context, "motors.db", null, 4) {
    val fields = listOf(
        "date", "time", "power", "amps", "customer", "voltage", "function", "speed", "maker",
        "ext_conn", "int_conn", "connections", "turns", "net_turns", "wires", "wire_size", "wire_area",
        "step_type", "step_value", "winding", "sheet_len", "sheet_dia", "slots",
        "wire_weight", "wire_pct", "wire_total", "burn_cause", "notes", "photos"
    )
    private val labels = mapOf(
        "date" to "التاريخ", "time" to "الوقت", "power" to "القدرة (HP / KW)",
        "amps" to "الأمبير (A)",
        "customer" to "اسم الزبون", "voltage" to "الفولت", "function" to "وظيفة المحرك",
        "speed" to "السرعة", "maker" to "الشركة المصنعة",
        "ext_conn" to "التوصيل الخارجي", "int_conn" to "التوصيل الداخلي",
        "connections" to "عدد الوصلات في جميع المحرك", "turns" to "عدد اللفات",
        "net_turns" to "عدد اللفات الصافي", "wires" to "عدد الأسلاك",
        "wire_size" to "قياس الأسلاك", "wire_area" to "مساحة المقطع الكلية (mm²)",
        "step_type" to "نوع الخطوة",
        "step_value" to "قيمة الخطوة", "winding" to "طريقة اللف",
        "sheet_len" to "طول الصاج (Cm)", "sheet_dia" to "قطر الصاج (Cm)",
        "slots" to "عدد المجاري", "wire_weight" to "وزن السلك (Kg)",
        "wire_pct" to "نسبة الزيادة", "wire_total" to "الوزن بعد الزيادة (Kg)",
        "burn_cause" to "سبب الحرق", "notes" to "ملاحظات", "photos" to "الصور"
    )
    fun label(key: String) = labels[key] ?: key

    override fun onCreate(db: SQLiteDatabase) {
        val cols = fields.joinToString(", ") { "\"$it\" TEXT" }
        db.execSQL("CREATE TABLE IF NOT EXISTS motors (id INTEGER PRIMARY KEY AUTOINCREMENT, $cols)")
        db.execSQL("CREATE TABLE IF NOT EXISTS options (id INTEGER PRIMARY KEY AUTOINCREMENT, field TEXT, value TEXT, UNIQUE(field,value))")
        db.execSQL("CREATE TABLE IF NOT EXISTS hidden_options (field TEXT, value TEXT, UNIQUE(field,value))")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        for (c in listOf("wire_pct", "wire_total", "amps", "wire_area", "photos")) {
            try {
                db.execSQL("ALTER TABLE motors ADD COLUMN \"$c\" TEXT")
            } catch (e: Exception) {
            }
        }
    }

    fun save(values: Map<String, String>, id: Long? = null) {
        val cv = ContentValues()
        fields.forEach { cv.put(it, values[it] ?: "") }
        val db = writableDatabase
        if (id == null) db.insert("motors", null, cv)
        else db.update("motors", cv, "id=?", arrayOf(id.toString()))
        val optionFields = listOf("power", "voltage", "speed", "ext_conn", "int_conn", "connections",
            "wire_size", "step_type", "step_value", "winding", "slots", "burn_cause")
        optionFields.forEach { key ->
            val vals = if (key == "wire_size") (values[key] ?: "").split(" / ") else listOf(values[key] ?: "")
            vals.map { it.trim() }.filter { it.isNotEmpty() }.forEach { v ->
                val opt = ContentValues().apply { put("field", key); put("value", v) }
                db.insertWithOnConflict("options", null, opt, SQLiteDatabase.CONFLICT_IGNORE)
                db.delete("hidden_options", "field=? AND value=?", arrayOf(key, v))
            }
        }
    }

    fun get(id: Long): MotorRecord? = readableDatabase.rawQuery(
        "SELECT * FROM motors WHERE id=?", arrayOf(id.toString())
    ).use { c ->
        if (!c.moveToFirst()) null else {
            val map = fields.associateWith { k -> c.getString(c.getColumnIndexOrThrow(k)) ?: "" }
            MotorRecord(id, map)
        }
    }

    fun all(query: String = ""): List<MotorRecord> {
        val keys = listOf("customer", "maker", "function", "date", "power", "speed", "notes")
        val where = if (query.isBlank()) "" else " WHERE " + keys.joinToString(" OR ") { "\"$it\" LIKE ?" }
        val args = if (query.isBlank()) emptyArray() else Array(keys.size) { "%$query%" }
        val out = mutableListOf<MotorRecord>()
        readableDatabase.rawQuery("SELECT * FROM motors$where ORDER BY customer, id DESC", args).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(c.getColumnIndexOrThrow("id"))
                val map = fields.associateWith { k -> c.getString(c.getColumnIndexOrThrow(k)) ?: "" }
                out.add(MotorRecord(id, map))
            }
        }
        return out
    }

    fun delete(id: Long) { writableDatabase.delete("motors", "id=?", arrayOf(id.toString())) }

    fun options(field: String, defaults: List<String>): List<String> {
        val hidden = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT value FROM hidden_options WHERE field=?", arrayOf(field)).use { c ->
            while (c.moveToNext()) hidden.add(c.getString(0))
        }
        val saved = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT value FROM options WHERE field=? ORDER BY id", arrayOf(field)).use { c ->
            while (c.moveToNext()) saved.add(c.getString(0))
        }
        return (defaults.filterNot { it in hidden } + saved.filterNot { it in hidden }).distinct()
    }
}
