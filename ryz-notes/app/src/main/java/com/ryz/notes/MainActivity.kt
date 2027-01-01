package com.ryz.notes

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.view.*
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.*

data class Note(var id: Long, var name: String, var kind: String, var folder: String,
                var pages: Int, var pattern: String, var color: Int, var added: Int, var time: Long)

class MainActivity : Activity() {
    private val blue = 0xFF0A84FF.toInt()
    private var dark = true
    private var folder = ""
    private val notes = mutableListOf<Note>()
    private val folders = mutableListOf<String>()
    private lateinit var root: FrameLayout

    private fun bg() = if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    private fun panel() = if (dark) 0xFF1C1C1E.toInt() else 0xFFF2F2F7.toInt()
    private fun fg() = if (dark) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
    private fun muted() = if (dark) 0xFF98989F.toInt() else 0xFF6B6B70.toInt()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(c: Int, r: Int): android.graphics.drawable.GradientDrawable {
        val d = android.graphics.drawable.GradientDrawable(); d.setColor(c); d.cornerRadius = dp(r).toFloat(); return d
    }
    private fun tv(t: String, size: Float, color: Int = fg(), bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s); load()
        root = FrameLayout(this); setContentView(root); home()
    }

    private fun store() = File(filesDir, "data.json")
    private fun save() {
        val o = JSONObject(); o.put("folders", JSONArray(folders))
        val a = JSONArray()
        for (n in notes) a.put(JSONObject().put("id", n.id).put("name", n.name).put("kind", n.kind)
            .put("folder", n.folder).put("pages", n.pages).put("pattern", n.pattern)
            .put("color", n.color).put("added", n.added).put("time", n.time))
        o.put("notes", a); store().writeText(o.toString())
    }
    private fun load() {
        try {
            val o = JSONObject(store().readText())
            val f = o.optJSONArray("folders"); if (f != null) for (i in 0 until f.length()) folders.add(f.getString(i))
            val a = o.optJSONArray("notes"); if (a != null) for (i in 0 until a.length()) {
                val n = a.getJSONObject(i)
                notes.add(Note(n.getLong("id"), n.getString("name"), n.getString("kind"), n.optString("folder"),
                    n.getInt("pages"), n.optString("pattern", "Blank"), n.optInt("color", -1),
                    n.optInt("added", 0), n.optLong("time")))
            }
        } catch (e: Exception) { }
    }

    private fun home() {
        root.removeAllViews()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setBackgroundColor(bg()) }
        // Sidebar
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(panel()); setPadding(dp(16), dp(20), dp(16), dp(16))
        }
        side.addView(tv("Ryz Notes", 22f, fg(), true))
        side.addView(tv("${notes.size} notes", 13f, muted()))
        fun item(label: String, count: Int, act: () -> Unit) {
            val t = tv("$label    $count", 16f); t.setPadding(dp(10), dp(12), dp(10), dp(12))
            t.setOnClickListener { act() }; side.addView(t)
        }
        item("All Notes", notes.count { it.folder.isEmpty() }) { folder = ""; home() }
        item("Imported", notes.count { it.kind == "pdf" && it.folder.isEmpty() }) { folder = ""; home() }
        item("Recent", notes.count { it.folder.isEmpty() }) { folder = ""; home() }
        side.addView(tv("FOLDERS", 12f, muted(), true).apply { setPadding(dp(10), dp(18), 0, dp(6)) })
        for (f in folders) item(f, notes.count { it.folder == f }) { folder = f; home() }
        val nf = tv("+  New Folder", 16f, blue); nf.setPadding(dp(10), dp(12), 0, 0)
        nf.setOnClickListener { newFolder() }; side.addView(nf)
        val theme = tv(if (dark) "White theme" else "Dark theme", 15f, blue)
        theme.setPadding(dp(10), dp(20), 0, 0); theme.setOnClickListener { dark = !dark; home() }; side.addView(theme)
        row.addView(side, LinearLayout.LayoutParams(dp(230), -1))

        // Main
        val main = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(20), dp(24), dp(16)) }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(tv(if (folder.isEmpty()) "All Notes" else folder, 30f, fg(), true),
            LinearLayout.LayoutParams(0, -2, 1f))
        val nb = tv("New Note", 15f, Color.WHITE, true).apply {
            background = round(blue, 22); setPadding(dp(18), dp(10), dp(18), dp(10)); setOnClickListener { newPage() } }
        val ib = tv("Import PDF", 15f, blue, true).apply {
            background = round(panel(), 22); setPadding(dp(18), dp(10), dp(18), dp(10)); setOnClickListener { importPdf() } }
        head.addView(nb); head.addView(Space(this), LinearLayout.LayoutParams(dp(10), 1)); head.addView(ib)
        main.addView(head)
        main.addView(tv("Your notes and imported PDFs, organized by date.", 14f, muted()).apply { setPadding(0, dp(6), 0, dp(14)) })

        val scroll = ScrollView(this)
        val grid = GridLayout(this).apply { columnCount = 4 }
        val shown = notes.filter { it.folder == folder }.sortedByDescending { it.time }
        if (folder.isEmpty()) for (f in folders) grid.addView(folderCard(f))
        for (n in shown) grid.addView(noteCard(n))
        if (shown.isEmpty() && folders.isEmpty())
            main.addView(tv("No notes yet\nCreate a page or import a PDF to get started.", 16f, muted())
                .apply { gravity = Gravity.CENTER; setPadding(0, dp(60), 0, 0) })
        scroll.addView(grid); main.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        row.addView(main, LinearLayout.LayoutParams(0, -1, 1f))
        root.addView(row, FrameLayout.LayoutParams(-1, -1))

        val fab = tv("+", 34f, Color.WHITE).apply {
            gravity = Gravity.CENTER; background = round(blue, 40)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setItems(arrayOf("New Page", "Import PDF", "New Folder")) { _, w ->
                    when (w) { 0 -> newPage(); 1 -> importPdf(); else -> newFolder() }
                }.show()
            }
        }
        val lp = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.BOTTOM or Gravity.END)
        lp.setMargins(0, 0, dp(24), dp(24)); root.addView(fab, lp)
    }

    private fun cardBox(): LinearLayout {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        l.layoutParams = GridLayout.LayoutParams().apply { width = dp(170); setMargins(dp(6), dp(6), dp(6), dp(6)) }
        return l
    }
    private fun folderCard(f: String): View {
        val l = cardBox()
        val img = tv("▰", 64f, blue).apply { gravity = Gravity.CENTER; background = round(panel(), 14); height = dp(150) }
        l.addView(img); l.addView(tv(f, 15f, fg(), true))
        l.addView(tv("${notes.count { it.folder == f }} notes", 12f, muted()))
        l.setOnClickListener { folder = f; home() }; return l
    }
    private fun noteCard(n: Note): View {
        val l = cardBox()
        val img = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = round(Color.WHITE, 12) }
        img.layoutParams = LinearLayout.LayoutParams(-1, dp(210))
        thumb(n)?.let { img.setImageBitmap(it) }
        if (n.kind == "note") img.setImageBitmap(patternBitmap(n.pattern, n.color, 340, 440))
        l.addView(img)
        val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        titleRow.addView(tv(n.name, 14f, fg(), true).apply { maxLines = 1 },
            LinearLayout.LayoutParams(0, -2, 1f))
        val dots = tv("⋮", 20f, muted()); dots.setPadding(dp(10), 0, dp(4), 0)
        dots.setOnClickListener { noteMenu(n) }; titleRow.addView(dots); l.addView(titleRow)
        l.addView(tv("${if (n.kind == "pdf") "PDF" else n.pattern} · ${n.pages + n.added} pages", 12f, muted()))
        l.setOnClickListener { openNote(n) }; return l
    }
    private fun noteMenu(n: Note) {
        val opts = mutableListOf("Open", "Move to folder", "Rename", "Delete")
        AlertDialog.Builder(this).setTitle(n.name).setItems(opts.toTypedArray()) { _, w ->
            when (w) {
                0 -> openNote(n)
                1 -> {
                    val dest = listOf("Home") + folders
                    AlertDialog.Builder(this).setItems(dest.toTypedArray()) { _, d ->
                        n.folder = if (d == 0) "" else folders[d - 1]; save(); home()
                    }.show()
                }
                2 -> {
                    val e = EditText(this); e.setText(n.name)
                    AlertDialog.Builder(this).setView(e).setPositiveButton("Save") { _, _ ->
                        n.name = e.text.toString(); save(); home() }.show()
                }
                else -> { notes.remove(n); File(filesDir, "${n.id}.pdf").delete(); save(); home() }
            }
        }.show()
    }
    private fun newFolder() {
        val e = EditText(this); e.hint = "Folder name"
        AlertDialog.Builder(this).setTitle("New Folder").setView(e)
            .setPositiveButton("Create") { _, _ ->
                val name = e.text.toString().trim()
                if (name.isNotEmpty() && name !in folders) { folders.add(name); save(); home() }
            }.setNegativeButton("Cancel", null).show()
    }

    private val patterns = listOf("Blank", "Lined", "Grid", "Dot", "Cornell Lined", "Cornell Grid",
        "McKinsey", "Sidebar", "Two-Column 1", "Two-Column 2", "Three-Column", "Staff")
    private val paperColors = listOf("White" to Color.WHITE, "Black" to 0xFF111111.toInt(),
        "Yellow" to 0xFFFFF3B0.toInt(), "Cream" to 0xFFFFF8E7.toInt(), "Pink" to 0xFFFFE3EC.toInt(),
        "Blue" to 0xFFE3F0FF.toInt(), "Green" to 0xFFE4F5E4.toInt(), "Lavender" to 0xFFECE6FF.toInt(),
        "Gray" to 0xFFEEEEEE.toInt())

    private fun newPage() {
        AlertDialog.Builder(this).setTitle("New Page — Pattern").setItems(patterns.toTypedArray()) { _, p ->
            AlertDialog.Builder(this).setTitle("Paper color")
                .setItems(paperColors.map { it.first }.toTypedArray()) { _, c ->
                    val n = Note(System.currentTimeMillis(), "Note ${notes.size + 1}", "note", folder,
                        1, patterns[p], paperColors[c].second, 0, System.currentTimeMillis())
                    notes.add(n); save(); openNote(n)
                }.show()
        }.show()
    }

    private fun importPdf() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "application/pdf"; addCategory(Intent.CATEGORY_OPENABLE) }
        startActivityForResult(i, 7)
    }
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != 7 || res != RESULT_OK) return
        val uri = data?.data ?: return
        var name = "Imported.pdf"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) { val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (i >= 0) name = c.getString(i) }
        }
        val id = System.currentTimeMillis(); val dest = File(filesDir, "$id.pdf")
        contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { input.copyTo(it) } }
        var pages = 1
        try {
            ParcelFileDescriptor.open(dest, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { pages = it.pageCount } }
        } catch (e: Exception) { }
        val n = Note(id, name, "pdf", folder, pages, "Blank", Color.WHITE, 0, System.currentTimeMillis())
        notes.add(n); save(); openNote(n)
    }

    private fun thumb(n: Note): Bitmap? {
        if (n.kind != "pdf") return null
        return try {
            ParcelFileDescriptor.open(File(filesDir, "${n.id}.pdf"), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r ->
                    r.openPage(0).use { p ->
                        val b = Bitmap.createBitmap(340, (340f * p.height / p.width).toInt().coerceIn(200, 480), Bitmap.Config.ARGB_8888)
                        b.eraseColor(Color.WHITE); p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); b
                    }
                }
            }
        } catch (e: Exception) { null }
    }

    fun patternBitmap(pattern: String, color: Int, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(color)
        val line = Paint().apply { this.color = if (color == 0xFF111111.toInt()) 0xFF444444.toInt() else 0xFFB9C6D8.toInt(); strokeWidth = 1.5f }
        val step = h / 28f
        when (pattern) {
            "Lined", "Cornell Lined" -> { var y = step * 2; while (y < h) { c.drawLine(0f, y, w.toFloat(), y, line); y += step } }
            "Grid", "Cornell Grid" -> {
                var y = step; while (y < h) { c.drawLine(0f, y, w.toFloat(), y, line); y += step }
                var x = step; while (x < w) { c.drawLine(x, 0f, x, h.toFloat(), line); x += step } }
            "Dot" -> { val d = Paint().apply { this.color = line.color }
                var y = step; while (y < h) { var x = step; while (x < w) { c.drawCircle(x, y, 2.5f, d); x += step }; y += step } }
            "Staff" -> { var base = step * 2; while (base < h) { for (i in 0..4) c.drawLine(0f, base + i * 7f, w.toFloat(), base + i * 7f, line); base += step * 3 } }
        }
        when (pattern) {
            "Cornell Lined", "Cornell Grid", "Sidebar" -> c.drawLine(w * 0.28f, 0f, w * 0.28f, h.toFloat(),
                Paint().apply { color = 0xFFFF6B6B.toInt(); strokeWidth = 2f })
            "McKinsey" -> { c.drawRect(0f, 0f, w.toFloat(), h * 0.12f, Paint().apply { color = blue })
                var y = h * 0.18f; while (y < h) { c.drawLine(0f, y, w.toFloat(), y, line); y += step } }
            "Two-Column 1", "Two-Column 2" -> c.drawLine(w / 2f, 0f, w / 2f, h.toFloat(), line)
            "Three-Column" -> { c.drawLine(w / 3f, 0f, w / 3f, h.toFloat(), line); c.drawLine(2 * w / 3f, 0f, 2 * w / 3f, h.toFloat(), line) }
        }
        return b
    }

    private fun openNote(n: Note) {
        root.removeAllViews()
        val viewer = PageViewer(this, n) { save() }
        root.addView(viewer, FrameLayout.LayoutParams(-1, -1))
        fun circle(label: String, top: Int, act: () -> Unit) {
            val b = tv(label, 20f, blue, true).apply {
                gravity = Gravity.CENTER; background = round(panel(), 30); setOnClickListener { act() } }
            val lp = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START)
            lp.setMargins(dp(16), dp(top), 0, 0); root.addView(b, lp)
        }
        circle("<", 16) { home() }
        circle("☰", 74) { viewer.settings() }
    }
}
