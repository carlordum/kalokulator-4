package com.example.catatan

import android.content.Context

/** Menjalankan satu penekanan tombol terhadap catatan yang tersimpan. */
object Editor {
    private const val OPS = "+−×÷"

    private fun isOpGroup(s: String): Boolean =
        s.length == 3 && s[0] == ' ' && s[2] == ' ' && OPS.indexOf(s[1]) >= 0

    private fun endsWithOpGroup(t: String, cur: Int): Boolean =
        cur >= 3 && isOpGroup(t.substring(cur - 3, cur))

    private fun startsWithOpGroup(t: String, cur: Int): Boolean =
        cur + 3 <= t.length && isOpGroup(t.substring(cur, cur + 3))

    fun apply(ctx: Context, key: String) {
        var text = Store.getText(ctx)
        var cur = Store.getCursor(ctx)

        fun insert(s: String) {
            text = text.substring(0, cur) + s + text.substring(cur)
            cur += s.length
        }

        when (key) {
            "ENTER" -> insert("\n")
            "%" -> insert("%")
            "+" -> insert(" + ")
            "*" -> insert(" × ")
            "/" -> insert(" ÷ ")
            "-" -> {
                // minus di awal baris atau sesudah operator = tanda negatif
                if (cur == 0 || text[cur - 1] == '\n' || endsWithOpGroup(text, cur)) insert("−")
                else insert(" − ")
            }
            "." -> {
                var i = cur
                while (i > 0 && (text[i - 1].isDigit() || text[i - 1] == '.')) i--
                val sudahAdaTitik = text.substring(i, cur).contains('.')
                if (!sudahAdaTitik) {
                    val sebelumnyaAngka = cur > 0 && text[cur - 1].isDigit()
                    insert(if (sebelumnyaAngka) "." else "0.")
                }
            }
            "BS" -> {
                if (cur > 0) {
                    val n = if (endsWithOpGroup(text, cur)) 3 else 1
                    text = text.removeRange(cur - n, cur)
                    cur -= n
                }
            }
            "C" -> {
                // hapus isi baris yang sedang diedit
                val ls = if (cur == 0) 0 else text.lastIndexOf('\n', cur - 1) + 1
                val idx = text.indexOf('\n', cur)
                val le = if (idx < 0) text.length else idx
                text = text.removeRange(ls, le)
                cur = ls
            }
            "L" -> {
                if (cur > 0) cur -= if (endsWithOpGroup(text, cur)) 3 else 1
            }
            "R" -> {
                if (cur < text.length) cur += if (startsWithOpGroup(text, cur)) 3 else 1
            }
            else -> {
                if (key.startsWith("GOTO:")) {
                    // sentuh di daftar: pindahkan kursor ke posisi tertentu
                    val p = key.substring(5).toIntOrNull()
                    if (p != null) cur = p.coerceIn(0, text.length)
                } else if (key.isNotEmpty() && key.all { it.isDigit() }) {
                    insert(key)
                }
            }
        }

        Store.setNote(ctx, text, cur)
    }
}
