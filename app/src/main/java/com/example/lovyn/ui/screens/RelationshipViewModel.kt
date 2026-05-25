package com.example.lovyn.ui.screens

import androidx.lifecycle.ViewModel
import java.util.concurrent.TimeUnit
import java.util.Calendar

class RelationshipViewModel : ViewModel() {
    fun getDaysTogether(anniversaryDate: Long): Long {
        val today = System.currentTimeMillis()
        val diff = today - anniversaryDate
        return TimeUnit.MILLISECONDS.toDays(diff)
    }

    fun getNextAnniversary(anniversaryDate: Long): String {
        val calendar = Calendar.getInstance()
        val currentYear = calendar.get(Calendar.YEAR)
        
        val anniversaryCalendar = Calendar.getInstance().apply {
            timeInMillis = anniversaryDate
        }
        
        anniversaryCalendar.set(Calendar.YEAR, currentYear)
        if (anniversaryCalendar.timeInMillis < System.currentTimeMillis()) {
            anniversaryCalendar.set(Calendar.YEAR, currentYear + 1)
        }
        
        return "${anniversaryCalendar.get(Calendar.DAY_OF_MONTH)}/${anniversaryCalendar.get(Calendar.MONTH) + 1}/${anniversaryCalendar.get(Calendar.YEAR)}"
    }
}
