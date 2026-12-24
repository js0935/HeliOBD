/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.pid

/**
 * 自訂 PID 內建範本庫（CSP 格式，可一鍵匯入）。
 * 皆為 OBD-II 標準 Mode 01 PID 的常用公式，供使用者作為自訂顯示或修改起點。
 */
object PidTemplates {

    val templates: List<CspCodec.CspPid> = listOf(
        CspCodec.CspPid("Battery Voltage", "01", "42", "(A*256+B)/1000", 0.0, 65.535, "V"),
        CspCodec.CspPid("Engine Load", "01", "04", "A*100/255", 0.0, 100.0, "%"),
        CspCodec.CspPid("Throttle Position", "01", "11", "A*100/255", 0.0, 100.0, "%"),
        CspCodec.CspPid("Fuel Level", "01", "2F", "A*100/255", 0.0, 100.0, "%"),
        CspCodec.CspPid("Intake Air Temp", "01", "0F", "A-40", -40.0, 215.0, "°C"),
        CspCodec.CspPid("Ambient Temp", "01", "46", "A-40", -40.0, 215.0, "°C"),
        CspCodec.CspPid("Oil Temp", "01", "5C", "A-40", -40.0, 215.0, "°C"),
        CspCodec.CspPid("Timing Advance", "01", "0E", "A/2-64", -64.0, 64.0, "°"),
        CspCodec.CspPid("Barometric Pressure", "01", "33", "A", 0.0, 255.0, "kPa"),
        CspCodec.CspPid("MAF", "01", "10", "(A*256+B)/100", 0.0, 655.35, "g/s"),
        CspCodec.CspPid("Fuel Rate", "01", "5E", "(A*256+B)/20", 0.0, 3276.75, "L/h"),
        CspCodec.CspPid("Distance Since Codes Cleared", "01", "31", "(A*256+B)", 0.0, 65535.0, "km"),
    )
}
