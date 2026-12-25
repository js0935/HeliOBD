# Changelog

本專案所有重要變更記錄於此。版本號對應 `app/build.gradle.kts` 的 `versionName`，GitHub Release 的 tag 為 `vX.Y.Z`、資產固定命名 `HeliOBD.apk`（App 內「檢查更新」依此比對）。
完整歷史（v0.3.4 以前）見 [README.md](README.md#版本歷史)。

## [0.7.1] - 2026-12-25

### Added
- `:automotive` 模組（Android Auto Car App Library 1.8.0 骨架）：`CarAppService`／`Session`／`Screen`（MessageTemplate）、`automotive_app_desc.xml`

### Fixed
- `gradle.properties` 記憶體調整（`-Xmx1536m -XX:MaxMetaspaceSize=768m`），修正 CI Release job `OutOfMemoryError: Metaspace`
- Release workflow 改為 `:app:assembleRelease`

## [0.7.0] - 2026-12-25

### Added
- `:wear` 模組（Wear OS standalone App）：顯示手機推送的即時數據（RPM／車速／水溫／電壓）
- 手機端 `wear/WearSync`：以 Wearable Data Layer 每 2 秒最多推送一次 `/heliobd/live`
- `com.google.android.gms:play-services-wearable:19.0.0`

## [0.6.5] - 2026-12-25

### Changed
- `ObdDecoder`：UDS 負回應代碼（NRC）說明改雙語表，依系統語系回傳中文或英文
- `LicenseValidator`：授權驗證錯誤訊息改為中英雙語（`t(zh, en)`）

### Tests
- `ObdDecoderTest` 固定 zh 語系並新增英文 NRC 測試

## [0.6.4] - 2026-12-25

### Changed
- `EcuNameHelper`：ECU 模組名稱依系統語系輸出（英文語系顯示 Engine / Transmission / Airbag…）
- `UdsHelper`：NRC 說明與 UDS 讀寫訊息依系統語系輸出（英文語系顯示英文）

### Tests
- `EcuNameHelperTest`、`UdsHelperTest` 固定測試語系（zh_TW）並新增英文語系測試

## [0.6.3] - 2026-12-25

### Added
- Baseline Profile：`app/src/main/baseline-prof.txt`（啟動／主畫面熱路徑類別）
- `androidx.profileinstaller:profileinstaller:1.4.1`（API 28–30 套用 profile）
- Release APK 產出 `assets/dexopt/baseline.prof` / `.profm`

### Notes
- `androidx.baselineprofile` 1.5.0 產生器在 Kotlin 2.0.21 + Gradle 8.11 下會使
  `compileNonMinifiedReleaseKotlin` 失敗（`scriptSources$kotlin_gradle_plugin_common`），故先以人工 profile 上線

## [0.6.2] - 2026-12-25

### Added
- 服務重置畫面（`ServiceResetActivity`）：UDS RoutineControl 0x31 Start/Stop/RequestResults，自訂常式 ID／選項記錄，二次確認
- 致動器測試畫面（`ActuatorTestActivity`）：OBD Mode 08 雙向控制，內建 EVAP 洩漏測試（TID 01/02）＋自訂 TID／資料
- `ServiceCommandBuilder`（純 JVM 指令組裝）＋ 11 個單元測試
- 模擬模式支援 Mode 08 與 UDS 0x31 正向回應

### Changed
- 主畫面功能入口 38 → 40；四語系（zh／en／ja／zh-rCN）字串同步

## [0.6.1] - 2026-12-25

### Added
- 日文（`values-ja`）與簡體中文（`values-zh-rCN`）翻譯
- detekt 靜態分析（`config/detekt/detekt.yml`、基線 `config/detekt/baseline.xml`、CI `Detekt` step）
- CI `instrumented` job（android-emulator-runner API 30）＋ UiSmokeTest 4→8 個（Chart／RealtimeChart／AiDiagnose／Dtc）
- `core/Res.kt`：純 JVM 層字串解析器（有 Context 用字串資源，單元測試退回英文）
- `docs/privacy-policy.md`、`docs/store/listing-zh-TW.md`

### Changed
- **電瓶電壓錶上限 16V → 30V**（`ObdMonitorActivity`、精簡模式、`DataReplayActivity`、`TripActivity` 行程曲線）
- 電壓紅線與健康檢查／警示門檻依量測值自動判斷 12V 或 24V 系統（>18V 視為 24V）
- `PidEvaluator`、`LlmClient`、`ReportEngine`、`WebDavClient` 的 45 則訊息改由字串資源提供（zh/en 皆補）

## [0.6.0] - 2026-12-25

### Added
- `LICENSE`（MIT）
- 桌面長按捷徑（App Shortcuts）：即時數據、故障碼、AI 診斷、數據曲線
- 圖表無障礙描述（TalkBack 會朗讀目前繪製的訊號清單／即時曲線圖）
- 英文字串補齊（DTC 資料庫更新結果、ECU 離線、LOG 分享錯誤、圖表描述、捷徑名稱）

### Changed
- `DtcUpdater`、`ObdManager`、`SettingsActivity`、`LogUploader` 的使用者可見訊息改由 `strings.xml` 提供（原本硬編碼中文）
- 「最多只能選 N 項」改用 `<plurals>`，消除 Lint `PluralsCandidate` 警告

### Fixed
- `AlertDialog` 清單文字在淺色主題下白底白字（`android:textColorAlertDialogListItem` 未設定）
- 「選擇訊號」對話框重新設計（色點＋名稱＋目前數值＋勾選框，可捲動，最多 6 項）

## [0.5.9] - 2026-12-25

### Changed
- 「選擇訊號」對話框改為自訂圓角卡片（`dialog_select_signals.xml` / `item_signal_option.xml` / `bg_dialog.xml`）
- 新增 `Theme.HeliOBD.Dialog.Sheet` 與 `Theme.HeliOBD.Dialog` 的文字色屬性

## [0.5.8] - 2026-12-25

### Fixed
- 圖表擠在一起：`ChartView`（即時曲線）、`TripChartView`（行程回顧）改為每序列自動縮放＋分軌
- `DataChartView`（歷史數據圖）改為每系列獨立軌道
- 圖表文字改以 dp 縮放（原本寫死 px）

## [0.5.7] - 2026-12-25

### Fixed
- 「檢查更新」無法更新：補回原 release 簽章金鑰並設為 GitHub secrets，CI 於 `v*` tag 自動簽章發佈 Release

## [0.5.6] - 2026-12-25

### Fixed
- 日夜色票語意反置（`values/` 改為日間淺色、`values-night/` 改為夜間深色）
- Material 3 色票屬性對應青橘品牌色，按鈕洋紅底色（移除 `buttonBarButtonStyle`、加 `backgroundTint="@null"`）

## [0.5.5] - 2026-12-25

### Fixed
- Material 3 主題下 `<Button>` 文字消失（34 個 layout 改用 `AppCompatButton`）

## [0.5.4] - 2026-12-25

### Changed
- 預設 LLM 模型改為 `z-ai/glm-5.3-flash`
- 更新檢查相容舊版（`pickApkUrl()` 優先 `HeliOBD.apk`，fallback 任一 `.apk`）
