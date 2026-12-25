/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.wear

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Wear OS 端：接收手機透過 Wearable Data Layer 推送的即時數據（`/heliobd/live`）並顯示。
 * 資料格式：rpm / speed / coolant / voltage / ts（由手機 `com.heli.obd.wear.WearSync` 寫入）。
 */
class MainActivity : Activity(), DataClient.OnDataChangedListener {

    private lateinit var statusView: TextView
    private lateinit var rpmView: TextView
    private lateinit var speedView: TextView
    private lateinit var coolantView: TextView
    private lateinit var voltageView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wear_main)
        statusView = findViewById(R.id.wear_status)
        rpmView = findViewById(R.id.wear_rpm)
        speedView = findViewById(R.id.wear_speed)
        coolantView = findViewById(R.id.wear_coolant)
        voltageView = findViewById(R.id.wear_voltage)
    }

    override fun onResume() {
        super.onResume()
        runCatching { Wearable.getDataClient(this).addListener(this) }
    }

    override fun onPause() {
        runCatching { Wearable.getDataClient(this).removeListener(this) }
        super.onPause()
    }

    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            val item = event.dataItem
            if (item.uri?.path != PATH) continue
            val map = runCatching { DataMapItem.fromDataItem(item).dataMap }.getOrNull() ?: continue
            runOnUiThread { render(map) }
        }
    }

    private fun render(map: DataMap) {
        val rpm = map.getInt("rpm", -1)
        val speed = map.getInt("speed", -1)
        val coolant = map.getInt("coolant", -999)
        val voltage = map.getFloat("voltage", -1f)
        val ts = map.getLong("ts", 0L)

        val time = if (ts > 0) SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ts)) else "--:--:--"
        statusView.text = getString(R.string.wear_connected, time)
        rpmView.text = if (rpm >= 0) getString(R.string.wear_rpm, rpm) else getString(R.string.wear_placeholder)
        speedView.text = if (speed >= 0) getString(R.string.wear_speed, speed) else getString(R.string.wear_placeholder)
        coolantView.text =
            if (coolant > -900) getString(R.string.wear_coolant, coolant) else getString(R.string.wear_placeholder)
        voltageView.text =
            if (voltage > 0f) getString(R.string.wear_voltage, voltage) else getString(R.string.wear_placeholder)
    }

    private companion object {
        const val PATH = "/heliobd/live"
    }
}
