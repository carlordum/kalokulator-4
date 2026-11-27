package com.example.catatan

import java.math.BigDecimal
import java.math.MathContext

/** Mesin hitung satu baris. Prioritas × ÷ sebelum + −. Persen dihitung gaya kalkulator. */
object Calc {
    private const val OPS = "+−×÷"

    /** Menyeragamkan simbol dan membuang spasi. */
    fun normalize(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw) {
            when (ch) {
                ' ', '\t', '\u00A0' -> {}
                '*', 'x', 'X' -> sb.append('×')
                '/' -> sb.append('÷')
                '-', '–', '—' -> sb.append('−')
                ',' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** true jika baris (yang sudah dinormalkan) berakhir dengan operator, artinya belum selesai diketik. */
    fun lastIsOperator(n: String): Boolean = n.isNotEmpty() && OPS.indexOf(n.last()) >= 0

    /** Hasil baris, atau null jika kosong/salah/bagi nol. */
    fun eval(raw: String): Double? {
        val s = normalize(raw)
        if (s.isEmpty()) return null
        return try {
            val p = Parser(s)
            val r = p.parseExpr()
            if (p.pos != s.length) null
            else if (r.isNaN() || r.isInfinite()) null
            else r
        } catch (e: Exception) {
            null
        }
    }

    /** Maksimal 12 digit signifikan, tanpa nol di belakang koma. */
    fun format(v: Double): String {
        if (v == 0.0) return "0"
        val bd = BigDecimal(v).round(MathContext(12)).stripTrailingZeros()
        val s = bd.toPlainString()
        return if (s == "-0") "0" else s
    }

    private class Tv(val v: Double, val pct: Boolean)

    private class Parser(private val s: String) {
        var pos = 0

        fun parseExpr(): Double {
            var left = parseTerm().v
            while (pos < s.length && (s[pos] == '+' || s[pos] == '−')) {
                val op = s[pos++]
                val right = parseTerm()
                // "110 + 10%" berarti 110 + (10% dari 110)
                val rv = if (right.pct) left * right.v else right.v
                left = if (op == '+') left + rv else left - rv
            }
            return left
        }

        private fun parseTerm(): Tv {
            val first = parseFactor()
            var v = first.v
            var pct = first.pct
            while (pos < s.length && (s[pos] == '×' || s[pos] == '÷')) {
                val op = s[pos++]
                val r = parseFactor()
                if (op == '×') {
                    v *= r.v
                } else {
                    if (r.v == 0.0) throw ArithmeticException("bagi nol")
                    v /= r.v
                }
                pct = false
            }
            return Tv(v, pct)
        }

        private fun parseFactor(): Tv {
            var neg = false
            while (pos < s.length && (s[pos] == '+' || s[pos] == '−')) {
                if (s[pos] == '−') neg = !neg
                pos++
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("angka hilang")
            val n = s.substring(start, pos).toDouble()
            var v = if (neg) -n else n
            var pct = false
            if (pos < s.length && s[pos] == '%') {
                pos++
                v /= 100.0
                pct = true
            }
            return Tv(v, pct)
        }
    }
}
