package com.ata.motors

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object PhotoUtil {
    const val AUTHORITY = "com.ata.motors.photos"

    fun dir(ctx: Context): File {
        val d = File(ctx.filesDir, "photos")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun file(ctx: Context, name: String): File = File(dir(ctx), name)

    fun newName(): String = "p_" + System.currentTimeMillis() + "_" + (Math.random() * 100000).toInt() + ".jpg"

    fun uriFor(name: String): Uri = Uri.parse("content://" + AUTHORITY + "/" + name)

    fun parse(s: String?): List<String> = (s ?: "").split("|").map { it.trim() }.filter { it.isNotEmpty() }

    fun join(list: List<String>): String = list.joinToString("|")

    fun decode(f: File, maxDim: Int): Bitmap? {
        try {
            val b = BitmapFactory.Options()
            b.inJustDecodeBounds = true
            BitmapFactory.decodeFile(f.absolutePath, b)
            if (b.outWidth <= 0 || b.outHeight <= 0) return null
            var s = 1
            while (Math.max(b.outWidth, b.outHeight) / (s * 2) >= maxDim) s *= 2
            val o = BitmapFactory.Options()
            o.inSampleSize = s
            var bmp: Bitmap = BitmapFactory.decodeFile(f.absolutePath, o) ?: return null
            val big = Math.max(bmp.width, bmp.height)
            if (big > maxDim) {
                val k = maxDim.toFloat() / big
                val nw = Math.max(1, (bmp.width * k).toInt())
                val nh = Math.max(1, (bmp.height * k).toInt())
                bmp = Bitmap.createScaledBitmap(bmp, nw, nh, true)
            }
            return bmp
        } catch (e: Exception) {
            return null
        } catch (e: OutOfMemoryError) {
            return null
        }
    }

    fun normalize(f: File, maxDim: Int): Boolean {
        try {
            var deg = 0
            try {
                val ex = ExifInterface(f.absolutePath)
                val o = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                if (o == ExifInterface.ORIENTATION_ROTATE_90) deg = 90
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) deg = 180
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) deg = 270
            } catch (e: Exception) {
            }
            var bmp: Bitmap = decode(f, maxDim) ?: return false
            if (deg != 0) {
                val m = Matrix()
                m.postRotate(deg.toFloat())
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            return true
        } catch (e: Exception) {
            return false
        } catch (e: OutOfMemoryError) {
            return false
        }
    }

    fun importUri(ctx: Context, uri: Uri): String? {
        try {
            val name = newName()
            val f = file(ctx, name)
            val ins = ctx.contentResolver.openInputStream(uri) ?: return null
            ins.use { i -> FileOutputStream(f).use { o -> i.copyTo(o) } }
            if (!normalize(f, 1600)) {
                f.delete()
                return null
            }
            return name
        } catch (e: Exception) {
            return null
        }
    }

    fun thumb(ctx: Context, name: String, maxDim: Int): Bitmap? = decode(file(ctx, name), maxDim)

    fun base64(ctx: Context, name: String, maxDim: Int): String? {
        val bmp = decode(file(ctx, name), maxDim) ?: return null
        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 80, bos)
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    fun deleteFiles(ctx: Context, names: List<String>) {
        for (n in names) {
            try {
                file(ctx, n).delete()
            } catch (e: Exception) {
            }
        }
    }
}
