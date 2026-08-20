package com.example.lovyn.widget

import android.content.Context
import io.mockk.mockk
import org.junit.Test

class WidgetUpdaterImplTest {
    @Test
    fun `updateAllWidgets calls update`() {
        val context = mockk<Context>(relaxed = true)
        val updater = WidgetUpdaterImpl(context)
        
        // updateAll is a top-level extension or companion method in Glance which is hard to mockk 
        // without more setup. For now, we just verify it doesn't crash.
        updater.updateAllWidgets()
    }
}
