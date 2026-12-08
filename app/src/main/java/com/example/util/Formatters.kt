package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Formatters {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val wholeOrTwoDecLocal = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat = DecimalFormat("#,##0.##", symbols)
    }
    private val fixedTwoDecLocal = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat = DecimalFormat("#,##0.00", symbols)
    }
    private val dateTimeFormatLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM/yyyy, HH:mm:ss", Locale.US)
    }
    private val dateOnlyFormatLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.US)
    }
    private val shortDayFormatLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMM", Locale.US)
    }

    fun filterDecimalInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        var seenDot = false
        for (ch in raw) {
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '.' && !seenDot -> {
                    seenDot = true
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    fun currency(amount: Double, symbol: String): String {
        val absVal = abs(amount)
        val formatted = if (absVal % 1.0 == 0.0 && absVal >= 1.0) {
            wholeOrTwoDecLocal.get()!!.format(absVal)
        } else if (absVal == 0.0) {
            "0"
        } else {
            fixedTwoDecLocal.get()!!.format(absVal)
        }
        val prefix = if (amount < -0.005) "-" else ""
        return if (symbol.length > 1) "$prefix$symbol $formatted" else "$prefix$symbol$formatted"
    }

    fun qty(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            wholeOrTwoDecLocal.get()!!.format(value)
        }
    }

    fun percent(value: Double): String {
        return "${fixedTwoDecLocal.get()!!.format(value)}%"
    }

    fun dateTime(epochMillis: Long): String = dateTimeFormatLocal.get()!!.format(Date(epochMillis))

    fun dateOnly(epochMillis: Long): String = dateOnlyFormatLocal.get()!!.format(Date(epochMillis))

    fun shortDay(epochMillis: Long): String = shortDayFormatLocal.get()!!.format(Date(epochMillis))

    fun utcDatePickerMillisToLocalStartOfDay(
        utcMillis: Long,
        localTz: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance(localTz).apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun utcDatePickerMillisToLocalEndOfDay(
        utcMillis: Long,
        localTz: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance(localTz).apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return localCal.timeInMillis
    }

    fun localMillisToUtcDatePickerMillis(
        localMillis: Long,
        localTz: TimeZone = TimeZone.getDefault()
    ): Long {
        val localCal = Calendar.getInstance(localTz).apply {
            timeInMillis = localMillis
        }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, localCal.get(Calendar.YEAR))
            set(Calendar.MONTH, localCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }
}
