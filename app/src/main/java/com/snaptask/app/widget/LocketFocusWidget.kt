package com.snaptask.app.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class LocketFocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LocketFocusWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        SnapTaskWidgetUpdater.clearWidgetOffsets(context, appWidgetIds)
    }
}

class LocketFocusWidget : BaseFocusGlanceWidget()
