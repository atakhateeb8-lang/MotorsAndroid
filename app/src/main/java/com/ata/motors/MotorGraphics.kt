package com.ata.motors

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

abstract class SpinView(context: Context, private val seconds: Long) : View(context) {
    protected var angle = 0f
    protected val dens: Float = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var anim: ValueAnimator? = null

    protected fun d(v: Float): Float = v * dens
    protected fun col(v: Long): Int = v.toInt()

    protected fun paint(): Paint {
        p.reset()
        p.isAntiAlias = true
        return p
    }

    protected fun cyl(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, hi: Long, mid: Long, lo: Long) {
        val pp = paint()
        pp.shader = LinearGradient(
            0f, t, 0f, b,
            intArrayOf(col(lo), col(hi), col(mid), col(lo)),
            floatArrayOf(0f, 0.22f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(l, t, r, b), rad, rad, pp)
    }

    protected fun disc(c: Canvas, cx: Float, cy: Float, r: Float, hi: Long, mid: Long, lo: Long) {
        val pp = paint()
        pp.shader = RadialGradient(
            cx - r * 0.3f, cy - r * 0.3f, r * 1.5f,
            intArrayOf(col(hi), col(mid), col(lo)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, pp)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val a = ValueAnimator.ofFloat(0f, 360f)
        a.duration = seconds * 1000L
        a.repeatCount = ValueAnimator.INFINITE
        a.interpolator = LinearInterpolator()
        a.addUpdateListener {
            angle = it.animatedValue as Float
            invalidate()
        }
        a.start()
        anim = a
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        anim = null
        super.onDetachedFromWindow()
    }
}

class MotorView(context: Context) : SpinView(context, 3L) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), d(175f).toInt())
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cy = h * 0.52f
        val bodyH = h * 0.46f
        val bodyL = w * 0.20f
        val bodyR = w * 0.64f
        val bw = bodyR - bodyL
        val top = cy - bodyH / 2f
        val bot = cy + bodyH / 2f

        // shadow
        c.drawOval(RectF(w * 0.10f, bot + d(6f), w * 0.92f, bot + d(24f)), paint().apply { color = col(0x30000000) })

        // feet
        cyl(c, bodyL + d(6f), bot - d(6f), bodyL + bw * 0.28f, bot + d(12f), d(3f), 0xFF5A7392, 0xFF2F4561, 0xFF1A2636)
        cyl(c, bodyR - bw * 0.28f, bot - d(6f), bodyR - d(6f), bot + d(12f), d(3f), 0xFF5A7392, 0xFF2F4561, 0xFF1A2636)

        // fan cover
        val fl = w * 0.07f
        val fh = bodyH * 0.9f
        val fp = Path()
        fp.moveTo(bodyL, cy - fh / 2f)
        fp.cubicTo(fl + d(12f), cy - fh / 2f, fl, cy - fh / 4f, fl, cy)
        fp.cubicTo(fl, cy + fh / 4f, fl + d(12f), cy + fh / 2f, bodyL, cy + fh / 2f)
        fp.close()
        c.drawPath(fp, paint().apply {
            shader = LinearGradient(
                0f, cy - fh / 2f, 0f, cy + fh / 2f,
                intArrayOf(col(0xFF2B3A44), col(0xFF90A4AE), col(0xFF546E7A), col(0xFF263238)),
                floatArrayOf(0f, 0.25f, 0.6f, 1f), Shader.TileMode.CLAMP
            )
        })
        for (i in 1..4) {
            val x = fl + (bodyL - fl) * i / 5f
            c.drawLine(x, cy - fh * 0.28f, x, cy + fh * 0.28f, paint().apply {
                color = col(0x66000000)
                strokeWidth = d(1.6f)
            })
        }

        // body
        cyl(c, bodyL, top, bodyR, bot, d(8f), 0xFF8CC0F8, 0xFF2F73CF, 0xFF15407F)
        val ribCount = 12
        val ribGap = (bw - d(20f)) / (ribCount - 1)
        for (i in 0 until ribCount) {
            val x = bodyL + d(10f) + i * ribGap
            c.drawRect(x, top + d(3f), x + d(2.5f), bot - d(3f), paint().apply { color = col(0x4A0A2A55) })
            c.drawRect(x + d(2.5f), top + d(3f), x + d(3.6f), bot - d(3f), paint().apply { color = col(0x38FFFFFF) })
        }

        // lightning bolt
        val s = bodyH * 0.55f
        val bx = bodyL + bw * 0.08f
        val by = cy - s * 0.52f
        val bolt = Path()
        bolt.moveTo(bx + s * 0.62f, by)
        bolt.lineTo(bx, by + s * 0.58f)
        bolt.lineTo(bx + s * 0.44f, by + s * 0.58f)
        bolt.lineTo(bx + s * 0.30f, by + s * 1.05f)
        bolt.lineTo(bx + s * 0.92f, by + s * 0.42f)
        bolt.lineTo(bx + s * 0.50f, by + s * 0.42f)
        bolt.close()
        c.drawPath(bolt, paint().apply { color = col(0xFFFFD54F) })
        c.drawPath(bolt, paint().apply {
            color = col(0xFF8A6D00)
            style = Paint.Style.STROKE
            strokeWidth = d(1f)
        })

        // terminal box
        val tbL = bodyL + bw * 0.36f
        val tbR = bodyL + bw * 0.66f
        val tbT = top - d(24f)
        cyl(c, tbL, tbT, tbR, top + d(8f), d(4f), 0xFF7FA3CC, 0xFF3C5F8C, 0xFF1B3050)
        cyl(c, tbL - d(4f), tbT - d(7f), tbR + d(4f), tbT + d(4f), d(3f), 0xFFE3EAEE, 0xFF90A4AE, 0xFF455A64)
        c.drawCircle(tbL + d(4f), tbT - d(1.5f), d(2f), paint().apply { color = col(0xFF37474F) })
        c.drawCircle(tbR - d(4f), tbT - d(1.5f), d(2f), paint().apply { color = col(0xFF37474F) })
        cyl(c, tbR, tbT + d(8f), tbR + d(9f), tbT + d(17f), d(2f), 0xFFFFE082, 0xFFFFB300, 0xFF8D6E00)

        // front end bell and boss
        val ebR = bodyR + w * 0.045f
        cyl(c, bodyR - d(2f), cy - bodyH * 0.47f, ebR, cy + bodyH * 0.47f, d(4f), 0xFFA8D2FA, 0xFF3F85DD, 0xFF1D4A91)
        val bossR = ebR + w * 0.03f
        cyl(c, ebR - d(1f), cy - bodyH * 0.2f, bossR, cy + bodyH * 0.2f, d(3f), 0xFFF2F5F7, 0xFFB0BEC5, 0xFF607D8B)

        // shaft with moving stripes
        val dx = w * 0.88f
        val sh = bodyH * 0.075f
        cyl(c, bossR, cy - sh, dx, cy + sh, d(2f), 0xFFFFFFFF, 0xFFCFD8DC, 0xFF78909C)
        c.save()
        c.clipRect(bossR, cy - sh, dx, cy + sh)
        val spacing = d(9f)
        val off = angle / 360f * spacing
        var sx = bossR - spacing + off
        val stripe = paint().apply {
            color = col(0x66263238)
            strokeWidth = d(1.6f)
        }
        while (sx < dx) {
            c.drawLine(sx, cy - sh, sx + spacing * 0.5f, cy + sh, stripe)
            sx += spacing
        }
        c.restore()

        // rotating coupling disc (seen at an angle)
        val rr = bodyH * 0.5f
        val sq = 0.32f
        val ov = RectF(dx - rr * sq, cy - rr, dx + rr * sq, cy + rr)
        c.drawOval(ov, paint().apply {
            shader = LinearGradient(
                ov.left, 0f, ov.right, 0f,
                intArrayOf(col(0xFF78909C), col(0xFFF5F7F8), col(0xFF546E7A)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        })
        c.drawOval(ov, paint().apply {
            color = col(0xFF37474F)
            style = Paint.Style.STROKE
            strokeWidth = d(1.8f)
        })
        val spoke = paint().apply {
            color = col(0xFF37474F)
            strokeWidth = d(5f)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 4) {
            val a = Math.toRadians((angle + i * 90f).toDouble()).toFloat()
            c.drawLine(dx, cy, dx + rr * 0.82f * cos(a) * sq, cy + rr * 0.82f * sin(a), spoke)
        }
        for (i in 0 until 4) {
            val a = Math.toRadians((angle + 45f + i * 90f).toDouble()).toFloat()
            c.drawCircle(dx + rr * 0.66f * cos(a) * sq, cy + rr * 0.66f * sin(a), d(2f), paint().apply { color = col(0xFF263238) })
        }
        c.drawOval(RectF(dx - rr * sq * 0.4f, cy - rr * 0.2f, dx + rr * sq * 0.4f, cy + rr * 0.2f), paint().apply { color = col(0xFF1C262B) })
    }
}

class ExplodedView(context: Context) : SpinView(context, 6L) {
    private val names = listOf(
        "علبة الكهرباء", "غطاء الفراشة", "فراشة الهواء", "الغطاء الخلفي",
        "البيرنج", "العضو الثابت", "العضو الدوار", "الغطاء الأمامي"
    )
    private val descs = listOf(
        "توصيل أسلاك التغذية", "يحمي المروحة", "تبرّد المحرك", "يثبّت البيرنج الخلفي",
        "يسند العمود", "الملفات النحاسية", "يدور مع العمود", "يحمل البيرنج الأمامي"
    )

    private fun rowH(): Float = d(88f)
    private fun gap(): Float = d(8f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), ((rowH() + gap()) * names.size).toInt())
    }

    private fun drawFit(c: Canvas, text: String, x: Float, y: Float, size: Float, maxW: Float, color: Long, bold: Boolean) {
        val pp = paint()
        pp.color = col(color)
        pp.textAlign = Paint.Align.RIGHT
        pp.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        var sz = size
        pp.textSize = sz
        while (pp.measureText(text) > maxW && sz > d(8f)) {
            sz -= d(0.5f)
            pp.textSize = sz
        }
        c.drawText(text, x, y, pp)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        for (i in names.indices) {
            val t = i * (rowH() + gap())
            val card = RectF(d(2f), t, w - d(2f), t + rowH())
            c.drawRoundRect(card, d(12f), d(12f), paint().apply { color = col(0xFFFFFFFF) })
            c.drawRoundRect(card, d(12f), d(12f), paint().apply {
                color = col(0xFFD5DDE8)
                style = Paint.Style.STROKE
                strokeWidth = d(1f)
            })
            val cx = w * 0.25f
            val cy = t + rowH() / 2f
            drawPart(c, i, cx, cy, rowH() * 0.34f)
            val right = w - d(14f)
            val maxW = w * 0.46f
            drawFit(c, names[i], right, cy - d(3f), d(16f), maxW, 0xFF203D63, true)
            drawFit(c, descs[i], right, cy + d(18f), d(12.5f), maxW, 0xFF607D8B, false)
        }
    }

    private fun drawPart(c: Canvas, i: Int, cx: Float, cy: Float, s: Float) {
        when (i) {
            0 -> {
                cyl(c, cx - s, cy - s * 0.35f, cx + s, cy + s * 0.8f, d(4f), 0xFF7FA3CC, 0xFF3C5F8C, 0xFF1B3050)
                cyl(c, cx - s * 1.15f, cy - s * 0.75f, cx + s * 1.15f, cy - s * 0.3f, d(3f), 0xFFE3EAEE, 0xFF90A4AE, 0xFF455A64)
                for (k in -1..1) {
                    c.drawCircle(cx + k * s * 0.55f, cy + s * 0.25f, d(5f), paint().apply { color = col(0xFFFFB300) })
                    c.drawCircle(cx + k * s * 0.55f, cy + s * 0.25f, d(2f), paint().apply { color = col(0xFF37474F) })
                }
                cyl(c, cx + s, cy + s * 0.05f, cx + s * 1.4f, cy + s * 0.45f, d(2f), 0xFFFFE082, 0xFFFFB300, 0xFF8D6E00)
            }
            1 -> {
                val l = cx - s * 1.1f
                val r = cx + s * 0.9f
                val pth = Path()
                pth.moveTo(r, cy - s)
                pth.cubicTo(l + s * 0.6f, cy - s, l, cy - s * 0.5f, l, cy)
                pth.cubicTo(l, cy + s * 0.5f, l + s * 0.6f, cy + s, r, cy + s)
                pth.close()
                c.drawPath(pth, paint().apply {
                    shader = LinearGradient(
                        0f, cy - s, 0f, cy + s,
                        intArrayOf(col(0xFF2B3A44), col(0xFF90A4AE), col(0xFF546E7A), col(0xFF263238)),
                        floatArrayOf(0f, 0.25f, 0.6f, 1f), Shader.TileMode.CLAMP
                    )
                })
                val slot = paint().apply {
                    color = col(0x66000000)
                    strokeWidth = d(2f)
                }
                for (k in 0 until 5) {
                    val x = l + s * 0.45f + k * s * 0.32f
                    c.drawLine(x, cy - s * 0.6f, x, cy + s * 0.6f, slot)
                }
            }
            2 -> {
                c.drawCircle(cx, cy, s, paint().apply {
                    color = col(0xFFB0BEC5)
                    style = Paint.Style.STROKE
                    strokeWidth = d(1f)
                })
                for (k in 0 until 7) {
                    c.save()
                    c.rotate(angle * 2f + k * 360f / 7f, cx, cy)
                    val blade = RectF(cx - s * 0.17f, cy - s * 0.95f, cx + s * 0.17f, cy - s * 0.2f)
                    c.drawOval(blade, paint().apply {
                        shader = LinearGradient(
                            blade.left, 0f, blade.right, 0f,
                            intArrayOf(col(0xFF90A4AE), col(0xFF37474F)), null, Shader.TileMode.CLAMP
                        )
                    })
                    c.restore()
                }
                c.drawCircle(cx, cy, s * 0.26f, paint().apply { color = col(0xFF263238) })
                c.drawCircle(cx, cy, s * 0.1f, paint().apply { color = col(0xFFCFD8DC) })
            }
            3, 7 -> {
                disc(c, cx, cy, s, 0xFF9CCBF8, 0xFF3F85DD, 0xFF1D4A91)
                for (k in 0 until 4) {
                    val a = Math.toRadians(45.0 + k * 90.0).toFloat()
                    c.drawCircle(cx + s * 0.82f * cos(a), cy + s * 0.82f * sin(a), d(3f), paint().apply { color = col(0xFF0F2A52) })
                }
                val bore = if (i == 3) 0.42f else 0.5f
                c.drawCircle(cx, cy, s * (bore + 0.1f), paint().apply { color = col(0xFF90A4AE) })
                c.drawCircle(cx, cy, s * bore, paint().apply { color = col(0xFF263238) })
                if (i == 7) c.drawCircle(cx, cy, s * 0.2f, paint().apply { color = col(0xFFCFD8DC) })
            }
            4 -> {
                disc(c, cx, cy, s, 0xFFFFFFFF, 0xFFB0BEC5, 0xFF607D8B)
                c.drawCircle(cx, cy, s * 0.94f, paint().apply { color = col(0xFF455A64) })
                for (k in 0 until 8) {
                    val a = Math.toRadians((angle * 0.5f + k * 45f).toDouble()).toFloat()
                    val bx = cx + s * 0.78f * cos(a)
                    val by = cy + s * 0.78f * sin(a)
                    c.drawCircle(bx, by, s * 0.15f, paint().apply { color = col(0xFFECEFF1) })
                    c.drawCircle(bx, by, s * 0.15f, paint().apply {
                        color = col(0xFF263238)
                        style = Paint.Style.STROKE
                        strokeWidth = d(0.8f)
                    })
                }
                disc(c, cx, cy, s * 0.58f, 0xFFFFFFFF, 0xFFCFD8DC, 0xFF78909C)
                c.drawCircle(cx, cy, s * 0.4f, paint().apply { color = col(0xFFFFFFFF) })
            }
            5 -> {
                disc(c, cx, cy, s, 0xFFCFD8DC, 0xFF90A4AE, 0xFF546E7A)
                c.drawCircle(cx, cy, s * 0.8f, paint().apply { color = col(0xFFC8782D) })
                val tooth = paint().apply {
                    color = col(0xFF5D3A1A)
                    strokeWidth = d(2f)
                }
                for (k in 0 until 24) {
                    val a = Math.toRadians(k * 15.0).toFloat()
                    c.drawLine(
                        cx + s * 0.52f * cos(a), cy + s * 0.52f * sin(a),
                        cx + s * 0.8f * cos(a), cy + s * 0.8f * sin(a), tooth
                    )
                }
                c.drawCircle(cx, cy, s * 0.52f, paint().apply { color = col(0xFFFFFFFF) })
                c.drawCircle(cx, cy, s * 0.52f, paint().apply {
                    color = col(0xFF5D3A1A)
                    style = Paint.Style.STROKE
                    strokeWidth = d(1f)
                })
            }
            6 -> {
                cyl(c, cx - s * 1.5f, cy - s * 0.1f, cx + s * 1.5f, cy + s * 0.1f, d(2f), 0xFFFFFFFF, 0xFFCFD8DC, 0xFF78909C)
                val cl = cx - s * 0.8f
                val cr = cx + s * 0.8f
                cyl(c, cl, cy - s * 0.68f, cr, cy + s * 0.68f, d(3f), 0xFFB0BEC5, 0xFF78909C, 0xFF37474F)
                c.save()
                c.clipRect(cl, cy - s * 0.68f, cr, cy + s * 0.68f)
                val bar = paint().apply {
                    color = col(0x66212B31)
                    strokeWidth = d(2f)
                }
                val sp = s * 0.32f
                var x = cl - sp + angle / 360f * sp
                while (x < cr) {
                    c.drawLine(x, cy - s * 0.68f, x + sp * 0.6f, cy + s * 0.68f, bar)
                    x += sp
                }
                c.restore()
                cyl(c, cl - d(3f), cy - s * 0.55f, cl + d(5f), cy + s * 0.55f, d(2f), 0xFFFFD0A0, 0xFFC8782D, 0xFF6A3E12)
                cyl(c, cr - d(5f), cy - s * 0.55f, cr + d(3f), cy + s * 0.55f, d(2f), 0xFFFFD0A0, 0xFFC8782D, 0xFF6A3E12)
            }
        }
    }
}
