package com.example.mistareas

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Funciones para mostrar fechas, horas y duraciones en español. */
object Format {

    private val locale: Locale = Locale.forLanguageTag("es-PE")

    /** 90 -> "1 h 30 min" */
    fun minutes(total: Int): String {
        if (total <= 0) return "0 min"
        val h = total / 60
        val m = total % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    /** 3725 -> "01:02:05" */
    fun clock(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return String.format(locale, "%02d:%02d:%02d", h, m, s)
    }

    /** Fecha relativa para la lista: "Hoy, 15:30", "Mañana, 09:00", "lun 22 dic, 10:00". */
    fun due(date: Date): String {
        val ms = date.time
        val hour = time(date)
        return when {
            DateUtils.isToday(ms) -> "Hoy, $hour"
            DateUtils.isToday(ms - DateUtils.DAY_IN_MILLIS) -> "Mañana, $hour"
            DateUtils.isToday(ms + DateUtils.DAY_IN_MILLIS) -> "Ayer, $hour"
            else -> dateTime(date)
        }
    }

    /** "lun 22 dic, 10:00" */
    fun dateTime(date: Date): String =
        SimpleDateFormat("EEE d MMM, HH:mm", locale).format(date)

    /** "lun 22 dic 2026" */
    fun shortDate(date: Date): String =
        SimpleDateFormat("EEE d MMM yyyy", locale).format(date)

    /** "15:30" */
    fun time(date: Date): String =
        SimpleDateFormat("HH:mm", locale).format(date)
}
