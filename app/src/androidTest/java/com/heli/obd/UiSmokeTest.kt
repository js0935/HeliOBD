package com.heli.obd

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.heli.obd.ui.FuelLogActivity
import com.heli.obd.ui.UdsActivity
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 基本 UI 冒煙測試（需模擬器／實機執行：gradlew connectedDebugAndroidTest）。
 */
@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @Test
    fun udsActivityShowsInputsAndButtons() {
        ActivityScenario.launch(UdsActivity::class.java).use {
            onView(withId(R.id.uds_did_input)).check(matches(isDisplayed()))
            onView(withId(R.id.btn_uds_read)).check(matches(isDisplayed()))
            onView(withId(R.id.btn_uds_write)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun fuelLogActivityShowsSummaryAndAddButton() {
        ActivityScenario.launch(FuelLogActivity::class.java).use {
            onView(withId(R.id.fuel_log_summary)).check(matches(isDisplayed()))
            onView(withId(R.id.btn_fuel_log_add)).check(matches(isDisplayed()))
        }
    }
}
