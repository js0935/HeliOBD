/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.heli.obd.elm.ObdManager
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * 手機 → Wear OS 即時數據同步（Wearable Data Layer）。
 *
 * 每 2 秒最多送一次 `{rpm, speed, coolant, voltage, ts}` 到 `/heliobd/live`，
 * 手錶端 `com.heli.obd.wear.MainActivity` 以 DataClient 監聽顯示。
 * 沒有 Wear 裝置或 Google Play 服務時會靜默忽略，不影響 App 其他功能。
 */
object WearSync {

    private const val PATH = "/heliobd/live"
    private const val MIN_INTERVAL_MS = 2000L

    private val lastSent = AtomicLong(0)
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var attached = false

    fun attach(context: Context, obd: ObdManager) {
        if (attached) return
        attached = true
        val app = context.applicationContext
        obd.addListener(object : ObdManager.Listener {
            override fun onStateChanged(state: ObdManager.State) = Unit

            override fun onLiveData(data: ObdManager.LiveData) {
                val now = System.currentTimeMillis()
                if (now - lastSent.get() < MIN_INTERVAL_MS) return
                lastSent.set(now)
                executor.execute {
                    runCatching {
                        val request = PutDataMapRequest.create(PATH).apply {
                            dataMap.putInt("rpm", data.rpm ?: -1)
                            dataMap.putInt("speed", data.speed ?: -1)
                            dataMap.putInt("coolant", data.coolant ?: -999)
                            dataMap.putFloat("voltage", data.voltage ?: -1f)
                            dataMap.putLong("ts", now)
                        }.asPutDataRequest().setUrgent()
                        Wearable.getDataClient(app).putDataItem(request)
                    }
                }
            }
        })
    }
}
