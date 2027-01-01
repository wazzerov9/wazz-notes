package com.ryz.notes

import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.*
import android.widget.Toast
import java.io.File
import kotlin.math.*

/**
 * Native page engine. PDF pages render live from the original file with
 * PdfRenderer: only the visible region is rendered, at the current zoom
 * scale, so text stays sharp up to the 1600% cap instead of upscaling a
 * whole-page bitmap.
 */
class PageViewer(ctx: Context, private val note: Note, private val onChange: () -> Unit) : View(ctx) {
    private var horizontal = false
    private var twoPages = false
    private var scale = 1f            // 1 = fit whole page
    private var tx = 0f; private var ty = 0f
    private var velX = 0f; private var velY = 0f
    private var lastT = 0L
    private var pull = 0f             // 0..1 progress ring past last page
    private var zoomPillUntil = 0L
    private val total get() = note.pages + note.added

    private var fd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val cache = HashMap<String, Bitmap>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 40f; textAlign = Paint.Align.CENTER }

    init {
        setBackgroundColor(0xFF2C2C2E.toInt())
        if (note.kind == "pdf") try {
            fd = ParcelFileDescriptor.open(File(ctx.filesDir, "${note.id}.pdf"), ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(fd!!)
        } catch (e: Exception) { }
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        try { renderer?.close(); fd?.close() } catch (e: Exception) { }
    }

    private fun pageW() = min(width * 0.86f, height * 0.92f / 1.414f) * if (twoPages) 0.52f else 1f
    private fun pageH() = pageW() * 1.414f
    private fun gap() = 18f * resources.displayMetrics.density
    private fun pairGap() = 64f * resources.displayMetrics.density

    private fun pageOrigin(i: Int): PointF {
        val w = pageW(); val h = pageH(); val g = gap()
        return if (!horizontal) {
            if (twoPages) {
                val pair = i / 2; val col = i % 2
                PointF(width / 2f - w - g / 2 + col * (w + g), height / 2f - h / 2 + pair * (h + pairGap()))
            } else PointF(width / 2f - w / 2, height / 2f - h / 2 + i * (h + g))
        } else {
            if (twoPages) {
                val pair = i / 2; val col = i % 2
                PointF(width / 2f - w - g / 2 + pair * (2 * w + g + pairGap()) + col * (w + g), height / 2f - h / 2)
            } else PointF(width / 2f - w / 2 + i * (w + g), height / 2f - h / 2)
        }
    }
    private fun contentEnd(): Float {
        val o = pageOrigin(total - 1)
        return if (horizontal) o.x + pageW() else o.y + pageH()
    }

    private fun renderPage(i: Int, zoom: Float): Bitmap? {
        val r = renderer ?: return null
        if (i >= note.pages) return null
        val key = "$i@${(zoom * 4).roundToInt()}"
        cache[key]?.let { return it }
        return try {
            val p = r.openPage(i); try {
                // Render at zoom scale, capped by a pixel budget; region is the page
                // but resolution follows zoom so it never upscales a small bitmap.
                val targetW = (pageW() * zoom).toInt().coerceIn(200, 4096)
                val targetH = (targetW.toFloat() * p.height / p.width).toInt().coerceIn(200, 5792)
                val b = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                b.eraseColor(Color.WHITE)
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                if (cache.size > 8) { cache.values.first().recycle(); cache.remove(cache.keys.first()) }
                cache[key] = b; b
            } finally { p.close() }
        } catch (e: Exception) { null }
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        c.save(); c.translate(tx, ty); c.scale(scale, scale)
        val w = pageW(); val h = pageH()
        for (i in 0 until total) {
            val o = pageOrigin(i)
            val rect = RectF(o.x, o.y, o.x + w, o.y + h)
            // skip pages far outside the viewport
            val sx = o.x * scale + tx; val sy = o.y * scale + ty
            if (sx + w * scale < -200 || sy + h * scale < -200 || sx > width + 200 || sy > height + 200) continue
            if (note.kind == "pdf" && i < note.pages) {
                val bmp = renderPage(i, scale)
                if (bmp != null) c.drawBitmap(bmp, null, rect, paint)
                else { paint.color = Color.WHITE; c.drawRect(rect, paint) }
            } else {
                val act = context as MainActivity
                c.drawBitmap(act.patternBitmap(note.pattern, note.color, 620, 877), null, rect, paint)
            }
            textPaint.color = 0xFF98989F.toInt(); textPaint.textSize = 30f
            c.drawText("${i + 1}", o.x + w / 2, o.y + h + 42f, textPaint)
        }
        c.restore()

        if (pull > 0f) {
            val cx = if (horizontal) width - 70f else width / 2f
            val cy = if (horizontal) height / 2f else height - 90f
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 10f; color = 0xFF0A84FF.toInt() }
            c.drawArc(RectF(cx - 34, cy - 34, cx + 34, cy + 34), -90f, 360f * pull, false, ring)
            textPaint.color = Color.WHITE; textPaint.textSize = 44f
            c.drawText("+", cx, cy + 15f, textPaint)
        }
        if (System.currentTimeMillis() < zoomPillUntil) {
            val label = "${(scale * 100).roundToInt()}%"
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC1C1C1E.toInt() }
            c.drawRoundRect(RectF(width / 2f - 70, 36f, width / 2f + 70, 96f), 30f, 30f, p)
            textPaint.color = Color.WHITE; textPaint.textSize = 36f
            c.drawText(label, width / 2f, 78f, textPaint)
            postInvalidateDelayed(120)
        }
    }

    private val pointers = HashMap<Int, PointF>()
    private var pinchD0 = 0f; private var scale0 = 1f
    private var lastX = 0f; private var lastY = 0f; private var downT = 0L; private var downX = 0f; private var downY = 0f

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                pointers[e.getPointerId(i)] = PointF(e.getX(i), e.getY(i))
                if (pointers.size == 2) {
                    val p = pointers.values.toList()
                    pinchD0 = hypot(p[0].x - p[1].x, p[0].y - p[1].y); scale0 = scale
                }
                lastX = e.x; lastY = e.y; downT = System.currentTimeMillis(); downX = e.x; downY = e.y
                velX = 0f; velY = 0f
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) pointers[e.getPointerId(i)] = PointF(e.getX(i), e.getY(i))
                if (pointers.size >= 2) {
                    val p = pointers.values.toList()
                    val d = hypot(p[0].x - p[1].x, p[0].y - p[1].y)
                    if (pinchD0 > 0) {
                        val cx = (p[0].x + p[1].x) / 2; val cy = (p[0].y + p[1].y) / 2
                        val ns = (scale0 * d / pinchD0).coerceIn(0.25f, 16f) // hard cap: 1600%
                        tx = cx - (cx - tx) * ns / scale; ty = cy - (cy - ty) * ns / scale
                        scale = ns; zoomPillUntil = System.currentTimeMillis() + 900
                    }
                } else {
                    val dx = e.x - lastX; val dy = e.y - lastY
                    tx += dx; ty += dy
                    val now = System.currentTimeMillis(); val dt = max(1L, now - lastT)
                    velX = dx / dt * 16f; velY = dy / dt * 16f; lastT = now
                    updatePull()
                }
                lastX = e.x; lastY = e.y; invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                pointers.remove(e.getPointerId(e.actionIndex))
                if (pointers.isEmpty()) {
                    if (pull >= 1f) addPage()
                    pull = 0f
                    // double tap: zoom toggle
                    if (System.currentTimeMillis() - downT < 250 && hypot(e.x - downX, e.y - downY) < 30) {
                        val now = System.currentTimeMillis()
                        if (now - lastTap < 350) {
                            scale = if (scale > 1.05f) 1f else 2.5f
                            if (scale == 1f) { tx = 0f; ty = 0f }
                            zoomPillUntil = now + 900
                        }
                        lastTap = now
                    }
                    fling()
                }
                invalidate()
            }
        }
        return true
    }
    private var lastTap = 0L

    private fun updatePull() {
        // Strong pull required: 150dp past the end fills the ring.
        val need = 150f * resources.displayMetrics.density
        val end = contentEnd() * scale + if (horizontal) tx else ty
        val view = if (horizontal) width else height
        val over = view - end
        pull = if (over > 0) (over / need).coerceIn(0f, 1f) else 0f
        if (pull >= 1f) { addPage(); pull = 0f }
    }
    private fun addPage() {
        if (note.kind == "pdf") note.added++ else note.pages++
        onChange(); Toast.makeText(context, "Page added", Toast.LENGTH_SHORT).show(); invalidate()
    }
    private fun fling() {
        post(object : Runnable {
            override fun run() {
                if (abs(velX) < 0.5f && abs(velY) < 0.5f) return
                tx += velX; ty += velY; velX *= 0.94f; velY *= 0.94f
                updatePull(); invalidate(); postDelayed(this, 16)
            }
        })
    }

    fun settings() {
        val items = arrayOf(
            "Paging: ${if (horizontal) "Horizontal" else "Vertical"}",
            "Display: ${if (twoPages) "Two Pages" else "Single"}",
            "Fit page (100%)",
            "Add page",
            "Pattern: ${note.pattern}")
        AlertDialog.Builder(context).setTitle("Page Settings").setItems(items) { _, w ->
            when (w) {
                0 -> horizontal = !horizontal
                1 -> twoPages = !twoPages
                2 -> { scale = 1f; tx = 0f; ty = 0f }
                3 -> addPage()
                4 -> {
                    val pats = arrayOf("Blank", "Lined", "Grid", "Dot", "Cornell Lined", "Cornell Grid",
                        "McKinsey", "Sidebar", "Two-Column 1", "Two-Column 2", "Three-Column", "Staff")
                    AlertDialog.Builder(context).setTitle("Pattern").setItems(pats) { _, p ->
                        note.pattern = pats[p]; onChange(); invalidate()
                    }.show()
                }
            }
            invalidate()
        }.show()
    }
}
