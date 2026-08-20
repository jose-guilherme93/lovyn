package com.example.lovyn.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.example.lovyn.data.repository.IWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetUpdaterImpl(private val context: Context) : IWidgetUpdater {
    override fun updateAllWidgets() {
        // Glance updateAll is a suspend function, so we need a scope
        CoroutineScope(Dispatchers.IO).launch {
            try {
                LovynWidget().updateAll(context)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
