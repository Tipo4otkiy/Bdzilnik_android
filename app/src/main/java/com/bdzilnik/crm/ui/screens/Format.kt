package com.bdzilnik.crm.ui.screens

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Double.fmt(): String = if (this % 1.0 == 0.0) toLong().toString() else "%.2f".format(this)

fun currencySymbol(code: String) = if (code == "USD") "$" else "₴"

fun formatTotal(uah: Double, usd: Double): String = when {
    uah > 0 && usd > 0 -> "${uah.fmt()} ₴ + ${usd.fmt()} $"
    usd > 0 -> "${usd.fmt()} $"
    else -> "${uah.fmt()} ₴"
}

private val dateTimeFmt = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale("uk", "UA"))
fun formatDateTime(ms: Long): String = dateTimeFmt.format(Date(ms))
