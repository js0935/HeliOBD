/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.heli.obd.MainActivity
import com.heli.obd.R

/**
 * 桌面小工具：顯示最近一次即時數據（RPM／車速／水溫／電壓），點擊開啟主畫面。
 */
class HelioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    companion object {
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_helio)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_title))

            val obd = MainActivity.ObdManagerHolder.obd(context)
            val data = obd.latestLiveData
            val active = obd.isConnected() || obd.isDemoMode()
            if (!active || data == null) {
                views.setTextViewText(R.id.widget_line1, context.getString(R.string.widget_empty))
                views.setTextViewText(R.id.widget_line2, "")
            } else {
                views.setTextViewText(
                    R.id.widget_line1,
                    context.getString(
                        R.string.widget_line_data,
                        data.rpm?.toString() ?: "--",
                        data.speed?.toString() ?: "--",
                    ),
                )
                views.setTextViewText(
                    R.id.widget_line2,
                    context.getString(
                        R.string.widget_line_data2,
                        data.coolant?.toString() ?: "--",
                        data.voltage?.toString() ?: "--",
                    ),
                )
            }
            manager.updateAppWidget(widgetId, views)
        }

        /** 更新所有已放置的小工具（狀態變化時由主畫面呼叫） */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, HelioWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it) }
        }
    }
}
