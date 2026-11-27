package com.example.catatan

import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** Penyedia baris untuk daftar catatan di widget (ListView). */
class NoteListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        NoteFactory(applicationContext)
}

private const val SLOTS = 16
private const val OPS_CHARS = "+−×÷"

private val SLOT_IDS = intArrayOf(
    R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5, R.id.s6, R.id.s7,
    R.id.s8, R.id.s9, R.id.s10, R.id.s11, R.id.s12, R.id.s13, R.id.s14, R.id.s15
)

/** Apakah di posisi i ada kelompok operator " + " (spasi, operator, spasi). */
private fun opAt(line: String, i: Int): Boolean =
    i + 3 <= line.length && line[i] == ' ' && line[i + 2] == ' ' && OPS_CHARS.indexOf(line[i + 1]) >= 0

/** Memecah satu baris jadi potongan [awal, akhir, jenis] (jenis 0 = angka, 1 = operator). */
private fun tokenize(line: String): ArrayList<IntArray> {
    val out = ArrayList<IntArray>()
    var i = 0
    var numStart = 0
    while (i < line.length) {
        if (opAt(line, i)) {
            if (i > numStart) out.add(intArrayOf(numStart, i, 0))
            out.add(intArrayOf(i, i + 3, 1))
            i += 3
            numStart = i
        } else {
            i++
        }
    }
    if (line.length > numStart) out.add(intArrayOf(numStart, line.length, 0))
    return out
}

private class NoteFactory(private val ctx: Context) : RemoteViewsService.RemoteViewsFactory {
    private var lines: List<String> = listOf("")
    private var results: List<String> = listOf("")
    private var starts: IntArray = intArrayOf(0)
    private var cursorLine = 0
    private var cursorCol = 0

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val text = Store.getText(ctx)
        val cursor = Store.getCursor(ctx)
        val ls = text.split("\n")
        val st = IntArray(ls.size)
        val res = ArrayList<String>(ls.size)

        var cl = ls.lastIndex
        var cc = ls[cl].length
        var off = 0
        var found = false
        for (i in ls.indices) {
            st[i] = off
            if (!found && cursor <= off + ls[i].length) {
                cl = i
                cc = cursor - off
                found = true
            }
            off += ls[i].length + 1

            val l = ls[i]
            val nl = Calc.normalize(l)
            if (nl.isEmpty()) {
                res.add("")
            } else {
                val v = Calc.eval(l)
                if (v != null) res.add(Calc.format(v))
                else if (Calc.lastIsOperator(nl)) res.add("")
                else res.add("Error")
            }
        }
        lines = ls
        results = res
        starts = st
        cursorLine = cl
        cursorCol = cc
    }

    override fun onDestroy() {}

    override fun getCount(): Int = lines.size

    override fun getViewAt(position: Int): RemoteViews {
        val row = RemoteViews(ctx.packageName, R.layout.note_row)
        if (position < 0 || position >= lines.size) return row

        val line = lines[position]
        val lineStart = starts[position]
        val lineEndPos = lineStart + line.length
        val isCursorLine = position == cursorLine

        val opaque = 0xFF000000.toInt()
        val rgbText = Store.textColor(ctx)
        val textColor = opaque or rgbText
        val opColor = opaque or Store.opColor(ctx)
        val dimColor = (0x99 shl 24) or rgbText
        val size = Store.fontSize(ctx)
        val showNum = Store.showNumbers(ctx)

        // nomor baris dan hasil
        row.setTextViewText(R.id.r_num, (position + 1).toString())
        row.setTextViewTextSize(R.id.r_num, TypedValue.COMPLEX_UNIT_SP, size * 0.8f)
        row.setTextColor(R.id.r_num, dimColor)
        row.setViewVisibility(R.id.r_num, if (showNum) View.VISIBLE else View.GONE)

        row.setTextViewText(R.id.r_res, results[position])
        row.setTextViewTextSize(R.id.r_res, TypedValue.COMPLEX_UNIT_SP, size.toFloat())
        row.setTextColor(R.id.r_res, textColor)

        row.setTextViewTextSize(R.id.r_fill, TypedValue.COMPLEX_UNIT_SP, size.toFloat())

        // potongan ekspresi; kalau lebih dari SLOTS, sisanya digabung ke potongan terakhir
        val tokens = tokenize(line)
        if (tokens.size > SLOTS) {
            val first = tokens[SLOTS - 1]
            val last = tokens[tokens.size - 1]
            val merged = intArrayOf(first[0], last[1], 0)
            while (tokens.size > SLOTS - 1) tokens.removeAt(tokens.size - 1)
            tokens.add(merged)
        }

        // potongan tempat kursor digambar (potongan pertama yang akhirnya >= kolom kursor)
        var curTok = -1
        if (isCursorLine && tokens.isNotEmpty()) {
            curTok = tokens.size - 1
            for (t in tokens.indices) {
                if (cursorCol <= tokens[t][1]) {
                    curTok = t
                    break
                }
            }
        }

        for (t in tokens.indices) {
            val tk = tokens[t]
            var s = line.substring(tk[0], tk[1])
            if (t == curTok) {
                val k = (cursorCol - tk[0]).coerceIn(0, s.length)
                s = s.substring(0, k) + "|" + s.substring(k)
            }
            val id = SLOT_IDS[t]
            row.setTextViewText(id, s)
            row.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size.toFloat())
            row.setTextColor(id, if (tk[2] == 1) opColor else textColor)
            row.setViewVisibility(id, View.VISIBLE)
            // sentuh potongan = kursor ke ujung potongan itu
            row.setOnClickFillInIntent(id, gotoIntent(lineStart + tk[1]))
        }

        // baris kosong: tampilkan kursor di potongan pertama
        if (tokens.isEmpty() && isCursorLine) {
            row.setTextViewText(SLOT_IDS[0], "|")
            row.setTextViewTextSize(SLOT_IDS[0], TypedValue.COMPLEX_UNIT_SP, size.toFloat())
            row.setTextColor(SLOT_IDS[0], textColor)
            row.setViewVisibility(SLOT_IDS[0], View.VISIBLE)
        }

        // sentuh area kosong, nomor, atau hasil = kursor ke ujung baris
        val endIntent = gotoIntent(lineEndPos)
        row.setOnClickFillInIntent(R.id.r_fill, endIntent)
        row.setOnClickFillInIntent(R.id.r_num, endIntent)
        row.setOnClickFillInIntent(R.id.r_res, endIntent)
        if (tokens.isEmpty()) row.setOnClickFillInIntent(SLOT_IDS[0], endIntent)

        return row
    }

    private fun gotoIntent(pos: Int): Intent =
        Intent().putExtra(CatatanWidget.EXTRA_KEY, "GOTO:" + pos)

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
