package com.example.catatan

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputFilter
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Layar pengaturan: dipakai saat widget dipasang dan dari ikon aplikasi. */
class SettingsActivity : Activity() {

    private lateinit var previewBox: LinearLayout
    private lateinit var previewText: TextView
    private lateinit var previewOp: TextView

    private val palette = intArrayOf(
        0x000000, 0xFFFFFF, 0x212121, 0x424242, 0x757575, 0x9E9E9E,
        0xBDBDBD, 0x7F93A0, 0xB0BEC5, 0x8D6E63, 0xA5D6A7, 0x90CAF9
    )

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun label(s: String, size: Float, bold: Boolean): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        if (bold) t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, dp(14), 0, dp(4))
        return t
    }

    private fun hex(c: Int): String = String.format("#%06X", c and 0xFFFFFF)

    private fun parseHex(s: String): Int? {
        val t = s.trim().removePrefix("#")
        if (t.length != 6) return null
        return t.toIntOrNull(16)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Jika dibuka saat widget baru dipasang, pasang widgetnya (hasil OK).
        val widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(32))

        root.addView(label("Pengaturan Catatan", 22f, true))
        root.addView(label("Pratinjau (di atas latar abu-abu)", 12f, false))

        // ---- pratinjau ----
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.rgb(119, 119, 119))
        previewBox = LinearLayout(this)
        previewBox.orientation = LinearLayout.VERTICAL
        previewBox.setPadding(dp(12), dp(10), dp(12), dp(10))
        previewText = TextView(this)
        previewText.text = "110 + 40 = 150"
        previewText.textSize = 16f
        previewOp = TextView(this)
        previewOp.text = "+   −   ×   ÷   %"
        previewOp.textSize = 16f
        previewBox.addView(previewText)
        previewBox.addView(previewOp)
        frame.addView(previewBox)
        root.addView(
            frame,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        // ---- latar ----
        addColorSection(root, "Warna latar widget", Store.bgColor(this)) {
            Store.setBgColor(this, it)
            changed()
        }

        val transLabel = label("Transparansi latar: ${Store.bgTransp(this)}%  (100% = tembus penuh)", 14f, false)
        root.addView(transLabel)
        val seek = SeekBar(this)
        seek.max = 100
        seek.progress = Store.bgTransp(this)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                Store.setBgTransp(this@SettingsActivity, p)
                transLabel.text = "Transparansi latar: $p%  (100% = tembus penuh)"
                refreshPreview()
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}

            override fun onStopTrackingTouch(sb: SeekBar?) {
                CatatanWidget.updateAll(this@SettingsActivity)
            }
        })
        root.addView(seek)

        // ---- warna teks dan operator ----
        addColorSection(root, "Warna teks", Store.textColor(this)) {
            Store.setTextColor(this, it)
            changed()
        }
        addColorSection(root, "Warna operator (+ − × ÷ %)", Store.opColor(this)) {
            Store.setOpColor(this, it)
            changed()
        }

        // ---- nomor baris ----
        val cb = CheckBox(this)
        cb.text = "Tampilkan nomor baris"
        cb.isChecked = Store.showNumbers(this)
        cb.setOnCheckedChangeListener { _, b ->
            Store.setShowNumbers(this, b)
            CatatanWidget.updateAll(this)
        }
        root.addView(label("Nomor baris", 15f, true))
        root.addView(cb)

        // ---- tombol-tombol ----
        root.addView(label("Lainnya", 15f, true))

        val btnReset = Button(this)
        btnReset.text = "Reset pengaturan (catatan tidak dihapus)"
        btnReset.setOnClickListener {
            Store.resetSettings(this)
            CatatanWidget.updateAll(this)
            recreate()
        }
        root.addView(btnReset)

        val btnClear = Button(this)
        btnClear.text = "Hapus seluruh catatan"
        btnClear.setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage("Hapus semua isi catatan? Ini tidak bisa dibatalkan.")
                .setPositiveButton("Hapus") { _, _ ->
                    Store.setNote(this, "", 0)
                    CatatanWidget.updateAll(this)
                    Toast.makeText(this, "Catatan dihapus", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Batal", null)
                .show()
        }
        root.addView(btnClear)

        val btnDone = Button(this)
        btnDone.text = "Selesai"
        btnDone.setOnClickListener { finish() }
        root.addView(btnDone)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        refreshPreview()
    }

    private fun changed() {
        refreshPreview()
        CatatanWidget.updateAll(this)
    }

    private fun refreshPreview() {
        val alpha = (100 - Store.bgTransp(this)) * 255 / 100
        previewBox.setBackgroundColor((alpha shl 24) or Store.bgColor(this))
        previewText.setTextColor(0xFF000000.toInt() or Store.textColor(this))
        previewOp.setTextColor(0xFF000000.toInt() or Store.opColor(this))
    }

    /** Deretan warna siap pakai + kolom kode hex. */
    private fun addColorSection(parent: LinearLayout, title: String, initial: Int, onPick: (Int) -> Unit) {
        parent.addView(label(title, 15f, true))

        val edit = EditText(this)
        edit.setText(hex(initial))
        edit.setSingleLine(true)
        edit.filters = arrayOf(InputFilter.LengthFilter(7))

        val swatchRow = LinearLayout(this)
        swatchRow.orientation = LinearLayout.HORIZONTAL
        for (c in palette) {
            val sw = TextView(this)
            sw.setBackgroundColor(0xFF000000.toInt() or c)
            val lp = LinearLayout.LayoutParams(dp(36), dp(36))
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            sw.layoutParams = lp
            sw.setOnClickListener {
                edit.setText(hex(c))
                onPick(c)
            }
            swatchRow.addView(sw)
        }
        val scroll = HorizontalScrollView(this)
        scroll.addView(swatchRow)
        parent.addView(scroll)

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(edit, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val ok = Button(this)
        ok.text = "Terapkan"
        ok.setOnClickListener {
            val c = parseHex(edit.text.toString())
            if (c == null) {
                Toast.makeText(this, "Kode warna harus 6 karakter, contoh #9E9E9E", Toast.LENGTH_SHORT).show()
            } else {
                onPick(c)
            }
        }
        row.addView(ok)
        parent.addView(row)
    }

    override fun onPause() {
        CatatanWidget.updateAll(this)
        super.onPause()
    }
}
