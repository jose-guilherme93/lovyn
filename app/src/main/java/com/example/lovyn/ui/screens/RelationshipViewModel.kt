package com.example.lovyn.ui.screens

import androidx.lifecycle.ViewModel
import java.util.concurrent.TimeUnit
import java.util.Calendar

class RelationshipViewModel : ViewModel() {
    fun getDaysTogether(anniversaryDate: Long): Long {
        if (anniversaryDate == 0L) return 0
        val today = System.currentTimeMillis()
        val diff = today - anniversaryDate
        return TimeUnit.MILLISECONDS.toDays(diff)
    }

    fun getTimeSinceMeeting(meetingDate: Long): String {
        if (meetingDate == 0L) return "Data não definida"
        
        val now = Calendar.getInstance()
        val met = Calendar.getInstance().apply { timeInMillis = meetingDate }
        
        var years = now.get(Calendar.YEAR) - met.get(Calendar.YEAR)
        var months = now.get(Calendar.MONTH) - met.get(Calendar.MONTH)
        var days = now.get(Calendar.DAY_OF_MONTH) - met.get(Calendar.DAY_OF_MONTH)
        
        if (days < 0) {
            months--
            val prevMonth = (now.get(Calendar.MONTH) - 1 + 12) % 12
            val calendarCopy = now.clone() as Calendar
            calendarCopy.set(Calendar.MONTH, prevMonth)
            val daysInPrevMonth = calendarCopy.getActualMaximum(Calendar.DAY_OF_MONTH)
            days += daysInPrevMonth
        }
        
        if (months < 0) {
            years--
            months += 12
        }
        
        val totalDays = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - meetingDate)
        
        return when {
            years > 0 -> "$years anos e ${totalDays % 365} dias"
            else -> "$totalDays dias"
        }
    }

    fun getNextAnniversary(anniversaryDate: Long): String {
        if (anniversaryDate == 0L) return "Defina uma data"
        val calendar = Calendar.getInstance()
        val currentYear = calendar.get(Calendar.YEAR)
        
        val anniversaryCalendar = Calendar.getInstance().apply {
            timeInMillis = anniversaryDate
        }
        
        anniversaryCalendar.set(Calendar.YEAR, currentYear)
        if (anniversaryCalendar.timeInMillis < System.currentTimeMillis()) {
            anniversaryCalendar.set(Calendar.YEAR, currentYear + 1)
        }
        
        val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
        return sdf.format(anniversaryCalendar.time)
    }
}
