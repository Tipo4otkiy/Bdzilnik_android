package com.bdzilnik.crm.data.repo

/**
 * Нормалізує український номер до 10 цифр формату 0XXXXXXXXX
 * (як _cleanPhone у веб-версії). Повертає null, якщо номер некоректний.
 */
object Phone {
    fun normalize(raw: String): String? {
        val d = raw.filter { it.isDigit() }
        val n = when {
            d.length == 12 && d.startsWith("380") -> d.substring(2)
            d.length == 11 && d.startsWith("80") -> d.substring(1)
            d.length == 10 && d.startsWith("0") -> d
            d.length == 9 -> "0$d"
            else -> return null
        }
        return n
    }
}
