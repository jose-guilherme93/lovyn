package com.example.lovyn.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    fun dateGroupLabel(timestamp: Long, now: LocalDate = LocalDate.now()): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        return when {
            date == now -> "Hoje"
            date == now.minusDays(1) -> "Ontem"
            date.isAfter(now.minusDays(7)) -> {
                val label = date.format(DateTimeFormatter.ofPattern("EEEE", Locale("pt", "BR")))
                label.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("pt", "BR")) else it.toString() }
            }
            else -> date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        }
    }
}
