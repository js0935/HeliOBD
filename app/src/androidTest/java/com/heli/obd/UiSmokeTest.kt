package com.heli.obd

import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.heli.obd.ui.AiDiagnoseActivity
import com.heli.obd.ui.ChartActivity
import com.heli.obd.ui.DtcActivity
import com.heli.obd.ui.FuelLogActivity
import com.heli.obd.ui.ObdMonitorActivity
import com.heli.obd.ui.RealtimeChartActivity
import com.heli.obd.ui.SettingsActivity
import com.heli.obd.ui.UdsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 基本 UI 冒煙測試（需模擬器／實機執行：gradlew connectedDebugAndroidTest）。
 * 以 ActivityScenario.onActivity 直接檢查畫面元件，不依賴視窗焦點。
 */
@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @Test
    fun udsActivityShowsInputsAndButtons() {
        ActivityScenario.launch(UdsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<View>(R.id.uds_did_input))
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_uds_read).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_uds_write).visibility)
            }
        }
    }

    @Test
    fun fuelLogActivityShowsSummaryAndAddButton() {
        ActivityScenario.launch(FuelLogActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.fuel_log_summary).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_fuel_log_add).visibility)
            }
        }
    }

    @Test
    fun settingsActivityShowsDynamicColorSwitch() {
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<View>(R.id.settings_dynamic_color))
                assertNotNull(activity.findViewById<View>(R.id.btn_save))
            }
        }
    }

    @Test
    fun obdMonitorActivityLaunchesWithoutCrash() {
        ActivityScenario.launch(ObdMonitorActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<View>(R.id.extended_container))
                assertNotNull(activity.findViewById<View>(R.id.btn_toggle_mode))
            }
        }
    }

    @Test
    fun chartActivityShowsSelectButtonAndChart() {
        ActivityScenario.launch(ChartActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_chart_select).visibility)
                assertNotNull(activity.findViewById<View>(R.id.chart_view))
            }
        }
    }

    @Test
    fun realtimeChartActivityShowsControls() {
        ActivityScenario.launch(RealtimeChartActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_chart_pause).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_chart_record).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_chart_share).visibility)
            }
        }
    }

    @Test
    fun aiDiagnoseActivityShowsInputsAndActions() {
        ActivityScenario.launch(AiDiagnoseActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity.findViewById<View>(R.id.symptom_grid))
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_diagnose).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_llm_diagnose).visibility)
            }
        }
    }

    @Test
    fun dtcActivityShowsTabsAndButtons() {
        ActivityScenario.launch(DtcActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_read_dtc).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.btn_clear_dtc).visibility)
                assertNotNull(activity.findViewById<View>(R.id.tab_stored))
            }
        }
    }
}
