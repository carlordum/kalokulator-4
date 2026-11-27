package com.example.catatan

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

/** type: 0 = angka, 1 = operator, 2 = aksi, 3 = kontrol widget */
private class KeyDef(val id: Int, val code: String, val type: Int)

private val KEYS = listOf(
    KeyDef(R.id.k_7, "7", 0), KeyDef(R.id.k_8, "8", 0), KeyDef(R.id.k_9, "9", 0),
    KeyDef(R.id.k_div, "/", 1), KeyDef(R.id.k_pct, "%", 1), KeyDef(R.id.k_bs, "BS", 2),
    KeyDef(R.id.k_4, "4", 0), KeyDef(R.id.k_5, "5", 0), KeyDef(R.id.k_6, "6", 0),
    KeyDef(R.id.k_mul, "*", 1), KeyDef(R.id.k_left, "L", 2), KeyDef(R.id.k_right, "R", 2),
    KeyDef(R.id.k_1, "1", 0), KeyDef(R.id.k_2, "2", 0), KeyDef(R.id.k_3, "3", 0),
    KeyDef(R.id.k_sub, "-", 1), KeyDef(R.id.k_clear, "C", 2),
    KeyDef(R.id.k_0, "0", 0), KeyDef(R.id.k_00, "00", 0), KeyDef(R.id.k_dot, ".", 0),
    KeyDef(R.id.k_add, "+", 1), KeyDef(R.id.k_enter, "ENTER", 2)
)

private val CTLS = listOf(
    KeyDef(R.id.c_font_dec, "FONT_DEC", 3),
    KeyDef(R.id.c_font_inc, "FONT_INC", 3),
    KeyDef(R.id.c_h_dec, "H_DEC", 3),
    KeyDef(R.id.c_h_inc, "H_INC", 3),
    KeyDef(R.id.c_toggle, "TOGGLE_PAD", 3)
)

class CatatanWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildWidget(context, appWidgetManager, id))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        appWidgetManager.updateAppWidget(appWidgetId, buildWidget(context, appWidgetManager, appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_KEY) {
            val key = intent.getStringExtra(EXTRA_KEY) ?: return
            handleKey(context, key)
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_KEY = "com.example.catatan.KEY"
        const val EXTRA_KEY = "key"

        /** Perbarui semua widget (dipanggil setelah setiap perubahan). */
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, CatatanWidget::class.java))
            for (id in ids) {
                mgr.updateAppWidget(id, buildWidget(ctx, mgr, id))
            }
        }
    }
}

private fun handleKey(ctx: Context, key: String) {
    when (key) {
        "FONT_DEC" -> Store.setFontSize(ctx, Store.fontSize(ctx) - 1)
        "FONT_INC" -> Store.setFontSize(ctx, Store.fontSize(ctx) + 1)
        "H_DEC" -> Store.setPadLevel(ctx, Store.padLevel(ctx) - 1)
        "H_INC" -> Store.setPadLevel(ctx, Store.padLevel(ctx) + 1)
        "TOGGLE_PAD" -> Store.setPadVisible(ctx, !Store.padVisible(ctx))
        else -> Editor.apply(ctx, key)
    }
}

private fun keyIntent(ctx: Context, requestCode: Int, code: String): PendingIntent {
    val i = Intent(ctx, CatatanWidget::class.java)
        .setAction(CatatanWidget.ACTION_KEY)
        .putExtra(CatatanWidget.EXTRA_KEY, code)
    return PendingIntent.getBroadcast(
        ctx, requestCode, i,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

private fun buildWidget(ctx: Context, mgr: AppWidgetManager, widgetId: Int): RemoteViews {
    val rv = RemoteViews(ctx.packageName, R.layout.widget_main)
    val res = ctx.resources
    val density = res.displayMetrics.density
    val fontScale = res.configuration.fontScale
    val opaque = 0xFF000000.toInt()

    // ---- warna dan latar ----
    val rgbText = Store.textColor(ctx)
    val textColor = opaque or rgbText
    val opColor = opaque or Store.opColor(ctx)
    val dimColor = (0x99 shl 24) or rgbText
    val alpha = (100 - Store.bgTransp(ctx)) * 255 / 100
    rv.setInt(R.id.root, "setBackgroundColor", (alpha shl 24) or Store.bgColor(ctx))

    val noteSize = Store.fontSize(ctx)
    val level = Store.padLevel(ctx)
    val padVisible = Store.padVisible(ctx)
    val padDp = 2 + (level - 1) * 4
    val padPx = (padDp * density).toInt()

    // ---- tombol ----
    KEYS.forEachIndexed { i, k ->
        val color: Int
        val bgc: Int
        when (k.type) {
            0 -> { color = textColor; bgc = 0x1AFFFFFF }
            1 -> { color = opColor; bgc = 0x10FFFFFF }
            else -> { color = textColor; bgc = 0x00FFFFFF }
        }
        rv.setTextColor(k.id, color)
        rv.setInt(k.id, "setBackgroundColor", bgc)
        rv.setViewPadding(k.id, 0, padPx, 0, padPx)
        rv.setOnClickPendingIntent(k.id, keyIntent(ctx, i, k.code))
    }
    rv.setViewVisibility(R.id.pad_container, if (padVisible) View.VISIBLE else View.GONE)

    // ---- baris kontrol ----
    CTLS.forEachIndexed { i, k ->
        rv.setTextColor(k.id, textColor)
        rv.setOnClickPendingIntent(k.id, keyIntent(ctx, 100 + i, k.code))
    }
    rv.setTextColor(R.id.c_settings, textColor)
    val settingsIntent = Intent(ctx, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    rv.setOnClickPendingIntent(
        R.id.c_settings,
        PendingIntent.getActivity(
            ctx, 900, settingsIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    )

    // ---- isi catatan ----
    val text = Store.getText(ctx)
    val cursor = Store.getCursor(ctx)
    val lines = text.split("\n")

    // baris tempat kursor berada
    var cl = lines.lastIndex
    var off = 0
    for (i in lines.indices) {
        if (cursor <= off + lines[i].length) {
            cl = i
            break
        }
        off += lines[i].length + 1
    }

    // total semua baris
    var total = 0.0
    for (l in lines) {
        if (Calc.normalize(l).isEmpty()) continue
        val v = Calc.eval(l)
        if (v != null) total += v
    }

    // ---- daftar baris (bisa di-scroll jari, isi digambar oleh NoteListService) ----
    mgr.notifyAppWidgetViewDataChanged(widgetId, R.id.notes_list)
    val svc = Intent(ctx, NoteListService::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
    svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
    rv.setRemoteAdapter(R.id.notes_list, svc)

    // Template sentuhan baris. Harus mutable supaya isi per baris bisa ditempel (Android 12+).
    // Intent-nya eksplisit ke widget ini sendiri, jadi aman.
    val tplIntent = Intent(ctx, CatatanWidget::class.java).setAction(CatatanWidget.ACTION_KEY)
    val tplFlags = if (Build.VERSION.SDK_INT >= 31) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    } else {
        PendingIntent.FLAG_UPDATE_CURRENT
    }
    rv.setPendingIntentTemplate(
        R.id.notes_list,
        PendingIntent.getBroadcast(ctx, 200, tplIntent, tplFlags)
    )

    // daftar menggulir supaya baris kursor tetap terlihat
    rv.setScrollPosition(R.id.notes_list, cl)

    // ---- total ----
    rv.setTextViewText(R.id.total_value, Calc.format(total))
    rv.setTextViewTextSize(R.id.total_label, TypedValue.COMPLEX_UNIT_SP, noteSize.toFloat())
    rv.setTextViewTextSize(R.id.total_value, TypedValue.COMPLEX_UNIT_SP, noteSize.toFloat())
    rv.setTextColor(R.id.total_label, dimColor)
    rv.setTextColor(R.id.total_value, textColor)
    rv.setViewVisibility(R.id.total_label, View.VISIBLE)

    return rv
}
