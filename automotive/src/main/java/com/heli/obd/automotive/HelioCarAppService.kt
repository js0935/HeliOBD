/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.automotive

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Android Auto（Car App Library）進入點。
 * 目前提供最小可編譯骨架（提示在手機上開啟 App 連線），
 * 即時數據鏡像待有 Android Auto 環境後再擴充。
 */
class HelioCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = HelioCarSession()
}

/** Car App Session：建立車機畫面 */
class HelioCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = HelioCarScreen(carContext)
}
