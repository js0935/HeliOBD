/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.analytics

import com.heli.obd.trip.TripRecorder

/**
 * 行程樣本分析（純 JVM，可單元測試）。
 * 目前提供停留點偵測：連續車速為 0 且持續時間達門檻即視為一次停留。
 */
object TripAnalyzer {

    data class Stop(
        val startMs: Long,
        val endMs: Long,
        val durationSec: Int,
        val lat: Double,
        val lng: Double,
    )

    /**
     * 偵測停留點（依時間排序後回傳）。
     * @param samples 行程樣本（time 為 epoch ms、speed 為 km/h）
     * @param minDurationSec 最短停留秒數（預設 30 秒）
     */
    fun detectStops(
        samples: List<TripRecorder.Sample>,
        minDurationSec: Int = 30,
    ): List<Stop> {
        if (samples.isEmpty()) return emptyList()
        val sorted = samples.sortedBy { it.time }
        val stops = mutableListOf<Stop>()
        var startIdx = -1
        for (i in sorted.indices) {
            val stopped = sorted[i].speed == 0
            if (stopped) {
                if (startIdx < 0) startIdx = i
            } else if (startIdx >= 0) {
                addIfLongEnough(sorted, startIdx, i - 1, minDurationSec, stops)
                startIdx = -1
            }
        }
        if (startIdx >= 0) {
            addIfLongEnough(sorted, startIdx, sorted.lastIndex, minDurationSec, stops)
        }
        return stops
    }

    private fun addIfLongEnough(
        samples: List<TripRecorder.Sample>,
        from: Int,
        to: Int,
        minDurationSec: Int,
        out: MutableList<Stop>,
    ) {
        val startMs = samples[from].time
        val endMs = samples[to].time
        val durationSec = ((endMs - startMs) / 1000).toInt()
        if (durationSec >= minDurationSec) {
            out.add(
                Stop(
                    startMs = startMs,
                    endMs = endMs,
                    durationSec = durationSec,
                    lat = samples[from].lat,
                    lng = samples[from].lng,
                )
            )
        }
    }
}
