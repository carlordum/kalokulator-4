package com.example.catatan

import android.content.Context
import android.content.SharedPreferences

/** Satu-satunya tempat penyimpanan: isi catatan, posisi kursor, dan semua pengaturan. */
object Store {
    private const val FILE = "catatan_prefs"

    private fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---------- Catatan ----------
    fun getText(c: Context): String = sp(c).getString("text", "") ?: ""

    fun getCursor(c: Context): Int {
        val t = getText(c)
        return sp(c).getInt("cursor", t.length).coerceIn(0, t.length)
    }

    fun setNote(c: Context, text: String, cursor: Int) {
        sp(c).edit()
            .putString("text", text)
            .putInt("cursor", cursor.coerceIn(0, text.length))
            .commit()
    }

    // ---------- Pengaturan ----------
    fun bgColor(c: Context): Int = sp(c).getInt("bg", 0x000000) and 0xFFFFFF
    fun setBgColor(c: Context, v: Int) { sp(c).edit().putInt("bg", v and 0xFFFFFF).commit() }

    /** 0 = pekat, 100 = tembus penuh */
    fun bgTransp(c: Context): Int = sp(c).getInt("bgTransp", 70).coerceIn(0, 100)
    fun setBgTransp(c: Context, v: Int) { sp(c).edit().putInt("bgTransp", v.coerceIn(0, 100)).commit() }

    fun textColor(c: Context): Int = sp(c).getInt("textColor", 0x9E9E9E) and 0xFFFFFF
    fun setTextColor(c: Context, v: Int) { sp(c).edit().putInt("textColor", v and 0xFFFFFF).commit() }

    fun opColor(c: Context): Int = sp(c).getInt("opColor", 0x7F93A0) and 0xFFFFFF
    fun setOpColor(c: Context, v: Int) { sp(c).edit().putInt("opColor", v and 0xFFFFFF).commit() }

    fun showNumbers(c: Context): Boolean = sp(c).getBoolean("showNumbers", true)
    fun setShowNumbers(c: Context, v: Boolean) { sp(c).edit().putBoolean("showNumbers", v).commit() }

    fun fontSize(c: Context): Int = sp(c).getInt("fontSize", 14).coerceIn(8, 30)
    fun setFontSize(c: Context, v: Int) { sp(c).edit().putInt("fontSize", v.coerceIn(8, 30)).commit() }

    /** Tinggi tombol, 5 tingkat (1 paling pendek, 5 paling tinggi) */
    fun padLevel(c: Context): Int = sp(c).getInt("padLevel", 2).coerceIn(1, 5)
    fun setPadLevel(c: Context, v: Int) { sp(c).edit().putInt("padLevel", v.coerceIn(1, 5)).commit() }

    fun padVisible(c: Context): Boolean = sp(c).getBoolean("padVisible", true)
    fun setPadVisible(c: Context, v: Boolean) { sp(c).edit().putBoolean("padVisible", v).commit() }

    /** Mengembalikan semua pengaturan ke bawaan. Isi catatan TIDAK dihapus. */
    fun resetSettings(c: Context) {
        sp(c).edit()
            .remove("bg").remove("bgTransp").remove("textColor").remove("opColor")
            .remove("showNumbers").remove("fontSize").remove("padLevel").remove("padVisible")
            .commit()
    }
}
