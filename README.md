# HeliOBD

[![Android CI](https://github.com/js0935/HeliOBD/actions/workflows/android.yml/badge.svg)](https://github.com/js0935/HeliOBD/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/js0935/HeliOBD?display_name=tag&sort=semver)](https://github.com/js0935/HeliOBD/releases/latest)
[![Total downloads](https://img.shields.io/github/downloads/js0935/HeliOBD/total)](https://github.com/js0935/HeliOBD/releases)
[![Latest release downloads](https://img.shields.io/github/downloads/js0935/HeliOBD/latest)](https://github.com/js0935/HeliOBD/releases/latest)
[![License](https://img.shields.io/github/license/js0935/HeliOBD)](LICENSE)

**汽機車 OBD-II 車機檢測 App**（Android 8.0+，直向介面）

HeliOBD 是一套專為汽機車維修與車主設計的 OBD-II 診斷工具，透過藍牙 ELM327 轉接器連接車輛 ECU，提供從即時數據、故障碼判讀、專業排放測試到性能量測的完整檢測功能。內建 **28,000+ 筆故障碼資料庫**（含維修建議）與**模擬模式**——即使沒有 OBD 硬體也能完整體驗全部功能。

---

## 目錄

- [功能特色](#功能特色)
- [快速開始](#快速開始)
- [使用指南](#使用指南)
- [技術架構](#技術架構)
- [技術規格](#技術規格)
- [程式品質與 Lint 治理](#程式品質與-lint-治理)
- [授權系統](#授權系統)
- [版本歷史](#版本歷史)
- [常見問題](#常見問題)
- [授權條款](#授權條款)
- [下載次數](#下載次數)
- [畫面截圖](#畫面截圖)

---

## 功能特色

主畫面共 **40 個功能入口**，分六大類（區塊標題可點擊收合，狀態自動記憶；上方搜尋列可即時篩選）：

### 即時診斷

| 功能 | 說明 |
|---|---|
| 即時數據 | 轉速、車速、水溫、電壓、長期燃油修正、環境／機油溫度等 PID 即時顯示（KWP 慢協定自動相容） |
| 主畫面概覽 | 首頁即時概覽卡：轉速／水溫／電壓／負載一目瞭然，超限紅字警示，點擊直達即時數據 |
| 故障碼 | 讀取與清除故障碼，28,000+ 筆資料庫查詢維修建議 |
| ECU 掃描 | 以 11-bit CAN header 探測掃描車上所有 ECU 模組 |
| 健康檢查 | 即時數據分析，各系統綠 / 黃 / 紅健康評分 |

### 專業檢測

| 功能 | 說明 |
|---|---|
| O2/EVAP 測試 | 氧感測器（Mode 05）與蒸發排放系統（Mode 08）測試 |
| 多階段測試 | 結構化診斷測試流程（RPM 階梯 / 燃油修正 / O2 響應） |
| 驗車準備 | 排放監測器（I/M）狀態判決 + 驅動週期引導 |
| 連線診斷 | Adapter 版本、供電電壓、通訊協定一鍵檢測 |
| 專業診斷 | VIN / 校正 ID / CVN、排放就緒、凍結幀、Mode 06 監控測試、三態故障碼對照 |
| 凍結框（多幀） | Mode 02 凍結幀快照（觸發 DTC + 關鍵感測器），可切換幀號 0–2；回應經 `normalizeMode02Response` 去除 Frame 位元組後解碼 |
| UDS 自訂 DID | Mode 22 讀取／Mode 2E 寫入自訂 DID（寫入前二次確認、NRC 中文說明、指令紀錄） |
| 閾值警示 | 水溫、轉速、電壓超限即時提醒（音效 + 震動 + 系統通知） |

### 數據分析

| 功能 | 說明 |
|---|---|
| 數據錄製 / 回放 | 錄製行車數據（JSON/CSV）並回放曲線 |
| 數據曲線 | 即時曲線圖，多參數同步顯示 |
| 數據對比 | 多筆數據對比，掌握車輛狀態趨勢 |
| 行程回顧 | 完整記錄每次旅程（GPS 軌跡、油耗估算、CSV 匯出）；自動行程偵測：連續靜止 5 分鐘自動結束本趟行程，再次移動自動開始新行程 |
| 數據分析儀表板 | 行程 KPI 彙總（行程數／總里程／總時長／平均油耗／平均與最高速度／怠速占比）、時間範圍篩選（全部／7／30／90 天／自訂日期區間）、車輛篩選、里程／油耗指標切換、每日趨勢長條圖與 CSV 匯出分享 |
| 加油紀錄 | 記錄每次加油（里程表、油量、單價、是否加滿），以滿油箱區間計算實測 L/100km 並顯示趨勢長條圖與加權平均油耗 |
| 行程比較 | 選擇 A／B 兩趟行程，並列主要指標與差值（B−A），並以疊圖顯示正規化速度曲線 |
| 行車報告 | 由數據分析儀表板一鍵產生自帶樣式的 HTML 報告（KPI、月度彙總、行程明細）並分享 |
| 車況報告 | 彙整診斷結果，一鍵分享 + AI 診斷提示詞 |
| AI 診斷 | 自訂規則引擎分析診斷數據，找出問題根源；支援語音輸入症狀／故障碼與多輪追問 |

### 性能測量

| 功能 | 說明 |
|---|---|
| 加速測試 | 0–100 / 0–60 / ¼ 英里計時，記錄最佳成績 |
| 馬力 / 扭力 | 即時功率與加速性能推算（Dyno） |
| 即時油耗 | 即時燃油率顯示 + 加油校準 |
| 油耗統計 | 動 / 靜態油耗分離與油錢計算 |
| 甩尾圓環（G 值） | 加速度計量測橫向 / 縱向 G 值，圓環軌跡繪圖 |
| 駕駛評分 | 評分騎乘風格，改善駕駛習慣 |

### 車輛管理

| 功能 | 說明 |
|---|---|
| 多車管理 | 一台裝置管理多台愛車 |
| 車廠/車型選擇 | 內建車廠/車型資料庫（數十品牌、數百款車型）快速帶入，支援手動輸入 |
| 保養提醒 | 保養里程與電池健康監控 |
| 自訂 PID | 公式引擎（A/B/C/D 變數 + 四則運算），新增車廠專用感測器；內建 12 組常用 PID 範本可一鍵匯入，支援 .csp 匯入匯出 |
| VW TP 2.0 | VAG 感測器公式表瀏覽與模擬計算 |
| 抬頭顯示 | 夜間騎乘大字顯示，安全不分心 |

### 工具與擴充

| 功能 | 說明 |
|---|---|
| 引擎聲浪 | 模擬排氣聲浪，享受騎乘樂趣 |
| 連線設定 | 自訂 ELM327 初始化指令 |
| OBD 終端機 | 手動輸入 AT / UDS 指令，即時查看回應 |
| 模擬模式 | 無硬體也能體驗全部功能 |
| 自動更新 | 主畫面更新卡片常駐顯示版本狀態；啟動與每日背景檢查 GitHub 新版，一鍵下載安裝（含「安裝未知來源」權限引導；設定頁可關閉自動檢查） |
| 斷線自動重連 | 藍牙意外斷線時自動重新連線上次裝置（最多 3 次；設定頁可關閉） |
| OBD 診斷記錄 | 連線期間的指令與回應自動寫入 log 檔（最多 50 個，超過刪最舊），排除通訊問題用；斷線時自動上傳到 GitHub Issues（設定頁可關閉） |
| WebDAV 雲端備份 | 設定頁填入 WebDAV 資料夾 URL／帳密（密碼非空時備份以該密碼加密），可「立即上傳」或勾選「行程結束後自動上傳」 |

---

## 快速開始

### 下載安裝

最新安裝檔：**`HeliOBD.apk`**（repo 根目錄，與最新 Release 同步）；亦可到 [Releases](https://github.com/js0935/HeliOBD/releases) 下載版本化安裝檔。

### 從原始碼編譯

環境需求：

- JDK 17+
- Android SDK（compileSdk 36）
- Android Studio（建議）

```
gradlew.bat assembleDebug
```

APK 輸出：`app/build/outputs/apk/debug/app-debug.apk`

正式版建置（正式簽名 + R8 混淆/資源瘦身，約縮小 60%）：

```
gradlew.bat assembleRelease
```

APK 輸出：`app/build/outputs/apk/release/app-release.apk`

> 注意：正式版使用 release keystore 簽名（`app/release.keystore`，`keystore.properties` 已納入 `.gitignore`）。**與先前 debug 簽名版的簽名不同**，由 debug 版升級到正式版時需先解除安裝。

### 憑證注入（不硬編碼於原始碼）

GitHub Token 與 LLM API Key 改由建置參數注入 `BuildConfig.GITHUB_TOKEN` / `BuildConfig.LLM_API_KEY`（預設為空，App 內設定頁仍可覆寫）：

```
gradlew.bat assembleDebug -Pheliobd.githubToken=ghp_xxx -Pheliobd.llmApiKey=nvapi-xxx
```

亦可寫入 `local.properties`（已 gitignore）：`heliobd.llmApiKey=...`、`heliobd.githubToken=...`，本機建置會自動帶入。
CI 環境可用環境變數 `HELIOBD_GITHUB_TOKEN`、`HELIOBD_LLM_API_KEY`（GitHub Actions secrets）。
未設定時：LOG 自動上傳會跳過（不影響其他功能）；AI 深度解讀會提示至設定頁輸入金鑰。

### 發佈 Release 與舊版更新相容

舊版 App 的「檢查更新」透過 GitHub `releases/latest` 取得版本與資產，**只認資產名稱 `HeliOBD.apk`**、版本取 `tag_name`（如 `v0.5.4`）。發佈時需：

1. tag 使用 `vX.Y.Z` 格式（CI `release` job 於 `v*` tag 觸發）。
2. Release 資產命名為 `HeliOBD.apk`（CI workflow 已自動改名）。
3. 以**與舊版相同的 release keystore** 簽章，否則舊版下載後會因簽章不同無法覆蓋安裝。CI 可用 secrets：`HELIOBD_KEYSTORE_BASE64`（base64 的 keystore 檔）、`HELIOBD_KEYSTORE_PASSWORD`、`HELIOBD_KEY_ALIAS`、`HELIOBD_KEY_PASSWORD` 還原簽章設定；未設定時產出未簽章 APK，僅供測試。

### 品質驗證

每次改動後建議執行完整驗證（Lint 目標維持 **0 errors**）：

```
gradlew.bat lintDebug          # Android Lint 靜態分析（文字報告）
gradlew.bat testDebugUnitTest  # 單元測試
gradlew.bat assembleDebug      # 建置除錯 APK
gradlew.bat assembleDebugAndroidTest  # 建置 instrumentation 測試 APK
gradlew.bat connectedDebugAndroidTest # 於模擬器／實機執行 UI 冒煙測試
gradlew.bat assembleRelease    # 建置正式版 APK（正式簽名 + R8）
```

lint 文字報告路徑：`app/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt`。

### 需要的硬體

- 藍牙 **ELM327** 相容 OBD-II 轉接器（藍牙 SPP 介面）
- 汽機車 OBD-II 診斷座（一般位於儀表板下方或椅座旁）

---

## 使用指南

### 連線流程

1. 將 ELM327 轉接器插入車輛 OBD-II 診斷座
2. 開啟手機藍牙並與轉接器配對
3. 開啟 App → 主畫面右上角狀態膠囊顯示連線狀態（灰 = 未連線、綠 = 已連線、橘 = 模擬模式）
4. 進入「即時數據」→ 選擇轉接器連線，即可開始讀取

### 模擬模式

無需任何硬體即可體驗全部功能：

- 主畫面 →「模擬模式」入口進入（或於連線失敗時切換）
- 模擬模式提供真實的 PID 響應與故障碼情境，適合學習 OBD-II 原理或展示功能
- 每次啟動 App 時模擬模式自動重置為關閉

### 慢協定（KWP / ISO）相容

部分廉價山寨 ELM327（如 v1.5 韌體）無法以 `ATH0` 關閉回應 header，App 會自動剝離回應中的 3-byte KWP header（依長度欄位 `0x40–0x5F`、目標／源位址與 mode echo 判斷），確保 ISO 14230-4 車款即時數據正常。連線成功後以 `ATDPN` 偵測通訊協定，ISO / KWP 慢協定自動改為 1 秒基準輪詢並加長分層週期，避免串列匯流排壅塞。

### 日夜模式

設定 → 外觀模式：**深色 / 淺色 / 跟隨系統**。深色模式為車機場景設計的高對比色票（深底青橘配色），淺色模式為日間戶外閱讀調整。

### 動態主題色（Material You）

設定 → 「動態主題色（Material You）」開關（預設關閉）：Android 12+ 開啟後由系統依桌布取色（`DynamicColors`）；關閉時維持 HeliOBD 預設青橘配色。

### 故障碼判讀

讀取故障碼後，App 會自動查詢內建資料庫（28,000+ 筆，含車廠專用碼）顯示**故障說明與維修建議**；未收錄的碼提供通用說明。資料庫離線使用，不需網路連線。

---

## 技術架構

```
app/src/main/java/com/heli/obd/
├── App.kt                  Application：LicenseManager 全域單例（含公鑰）
├── BaseActivity.kt         共用基底（主題 / 返回 / 螢幕常亮）
├── MainActivity.kt         主畫面：37 功能入口（六大類可收合）+ 即時概覽卡 + 自動更新卡片（版本狀態／下載安裝）+ ObdManager 全域單例
├── analytics/              數據分析
│   ├── AnalyticsEngine.kt  行程 KPI 彙總 / 時間範圍與車輛篩選 / 每日趨勢分桶 / 行程比較 / 疊圖正規化 / 月度彙總 / CSV 匯出（純 JVM）
│   ├── ReportEngine.kt     HTML 行車報告產生器（KPI / 月度彙總 / 行程明細；純 JVM）
│   ├── Mode06Analyzer.kt   Mode 06 監控測試區間位置與通過統計（純 JVM）
│   └── TripAnalyzer.kt     行程停留點偵測（連續車速 0 達門檻；純 JVM）
├── backup/                 設定備份
│   ├── BackupStore.kt      全資料備份 / 還原（SharedPreferences + 檔案 + trips/datalog/charts 目錄，v2；可排除敏感資料）
│   ├── BackupCrypto.kt     備份加密（PBKDF2 + AES/GCM，密碼保護信封）
│   └── WebDavClient.kt     WebDAV 雲端備份（HTTP PUT + Basic 認證，可自動上傳）
├── diag/                   診斷引擎
│   ├── DiagnosisEngine.kt  AI 診斷規則引擎
│   └── HealthCheckEngine.kt 健康檢查評分引擎（綠 / 黃 / 紅）
├── elm/                    ELM327 藍牙通訊層
│   ├── ObdManager.kt       掃描 / 連線 / AT 指令 / 協定偵測 / 分層輪詢 / 故障碼 / 模擬模式 / 斷線自動重連 / LOG 自動上傳
│   ├── ObdLog.kt           OBD 連線診斷記錄（HeliOBD 資料夾，最多 50 個 log 檔）
│   ├── LogUploader.kt      LOG 分享與自動上傳到 GitHub Issues（上傳前經 LogRedactor 遮罩敏感資料）
│   ├── LogRedactor.kt      LOG 敏感資料遮罩（VIN / 座標 / token / 授權金鑰；純 JVM）
│   ├── ObdDecoder.kt       回應解碼（RPM / 車速 / 水溫 / 電壓 / DTC / O2 / EVAP；KWP 3-byte header 剝離）
│   ├── ObdConstants.kt     PID 與 DTC 描述表（含 ECU header / Mode 05 / Mode 08）
│   ├── DtcDatabase.kt      DTC 描述資料庫查詢層（assets/dtc_codes.db；優先採用 filesDir 線上更新版）
│   ├── DtcUpdater.kt       DTC 資料庫線上更新（GitHub Release 資產下載＋SQLite 檔頭驗證）
│   ├── UdsHelper.kt        UDS 22/2E 指令組裝與回應解析（NRC 說明；純 JVM）
│   ├── DeviceReflection.kt 轉接器自我偵測
│   ├── BtPermissions.kt    藍牙權限（8–11 與 12+）
│   ├── AlertMonitor.kt     閾值警示（水溫 / 轉速 / 電壓 + 音效 / 震動 / 系統通知）
│   ├── DemoConfig.kt       模擬模式全域開關（SharedPreferences）
│   ├── ObdTransport.kt     連線抽象（Classic BT / BLE / WiFi）+ 藍牙 RFCOMM 實作
│   ├── BleTransport.kt     BLE GATT 實作（FFF0 服務 / FFF1 寫入 / FFF2 通知）
│   ├── WifiTransport.kt    WiFi ELM327 TCP socket 實作
│   ├── ObdFlow.kt          以 Kotlin Flow 包裝 ObdManager 事件串流
│   ├── ObdForegroundService.kt 連線期間前景服務（維持行程錄製，connectedDevice）
│   ├── Can11bitHelper.kt   11-bit CAN header 封裝 / 解析
│   └── EcuNameHelper.kt    ECU header → 模組名稱對照
├── leaf/                   Nissan Leaf 電池健康
│   └── LeafBatteryStore.kt SoH / AHr / Hx / GIDs 歷史與衰退估算
├── llm/                    AI 深度解讀（LLM）
│   ├── LlmClient.kt        OpenAI 相容 Chat Completions 客戶端（純 JVM）
│   ├── LlmCache.kt         診斷結果快取（files/llm_cache.json，最多 50 筆，淘汰最舊）
│   └── LlmStore.kt         API 端點 / 金鑰 / 模型設定（obd_prefs；預設金鑰由 BuildConfig 注入）
├── license/                授權套件（AndroidLicenseKit 整合）
│   ├── LicenseValidator.kt 金鑰解析 + RSA 簽章驗證（純 JVM 邏輯）
│   ├── LicenseManager.kt   授權狀態機 + 功能閘門
│   ├── LicenseStore.kt     SharedPreferences 持久化 + 時間倒退偵測
│   ├── DeviceId.kt         ANDROID_ID → SHA-256 設備碼（32 hex）
│   └── LicenseActivity.kt  授權管理畫面
├── maintenance/            保養提醒
│   └── MaintenanceStore.kt 保養里程 / 電池健康持久化
├── pid/                    自訂 PID
│   ├── PidEvaluator.kt     公式引擎（A/B/C/D 變數 + 四則運算）
│   ├── PidStore.kt         JSON 持久化（files/custom_pids.json）
│   ├── PidTemplates.kt     內建常用 PID 範本（CSP 格式）
│   └── CspCodec.kt         .csp（Torque 相容 CSV）自訂 PID 匯入 / 匯出編解碼
├── scoring/                駕駛評分
│   └── DrivingScoreEngine.kt 騎乘風格評分引擎
├── trip/                   行程記錄
│   ├── TripRecorder.kt     JSON 儲存 + GPS 軌跡 + 油耗估算 + CSV 匯出 + 車輛關聯 + 自動行程偵測（靜止 5 分鐘切分）
│   ├── FuelLogStore.kt     加油紀錄與實測油耗趨勢（files/fuel_log.json）
│   └── FuelCalibration.kt  加油校準
├── vehicles/               多車管理
│   ├── VehicleStore.kt     車輛資料持久化
│   └── VehicleBrands.kt    內建車廠/車型資料庫載入（assets/vehicle_brands.json，品牌+車型對照）
├── vwtp/                   VW TP 2.0
│   ├── VwtpProtocol.kt     感測器通訊協定封裝
│   ├── VwtpSession.kt      感測器工作階段
│   ├── VwtpFormulaEngine.kt 感測器公式引擎
│   ├── VwtpFormulaStore.kt 公式表持久化
│   └── VwtpUnitSymbols.kt  單位符號表
├── update/                 自動更新
│   ├── UpdateChecker.kt    GitHub 最新版查詢 / 版本比較 / APK 下載 / FileProvider 安裝
│   └── UpdateCheckWorker.kt 每日背景檢查（WorkManager 週期任務 + 系統通知）
└── ui/                     功能畫面
    ├── ObdMonitorActivity.kt  即時數據儀表
    ├── DtcActivity.kt         故障碼
    ├── EcuScanActivity.kt     ECU 模組掃描
    ├── HealthCheckActivity.kt 健康檢查
    ├── O2EvapActivity.kt      O2 / EVAP 測試
    ├── StageTestActivity.kt   多階段測試助理
    ├── SmogCheckActivity.kt   驗車準備（I/M 判決 + 驅動週期）
    ├── ConnectionDiagActivity.kt 連線診斷（Adapter 版本 / 電壓 / 協定）
    ├── ProDiagActivity.kt   專業診斷（VIN / 排放就緒 / 凍結幀 / Mode 06 / 故障碼對照）
    ├── DataLoggerActivity.kt 數據錄製（JSON / CSV）
    ├── DataReplayActivity.kt 數據回放（曲線圖）
    ├── ChartActivity.kt      數據曲線
    ├── RealtimeChartActivity.kt 即時曲線圖
    ├── CompareActivity.kt    數據對比
    ├── AnalyticsDashboardActivity.kt 數據分析儀表板（KPI / 時間與車輛篩選 / 趨勢圖 / CSV 匯出）
    ├── FuelLogActivity.kt    加油紀錄與油耗趨勢
    ├── TripCompareActivity.kt 行程比較（指標表＋疊圖）
    ├── VoiceSymptomParser.kt 語音輸入解析（症狀關鍵字＋故障碼；純 JVM）
    ├── HelioTileService.kt   Quick Settings 磚（連線狀態／開啟即時數據）
    ├── HelioWidgetProvider.kt 桌面小工具（RPM／車速／水溫／電壓）
    ├── UdsActivity.kt       UDS 自訂 DID 讀寫面板
    ├── TripActivity.kt       行程回顧（軌跡檢視 / CSV 分享）
    ├── FreezeFrameActivity.kt 凍結框（Mode 02 多幀快照 + 診斷建議）
    ├── VehicleInfoActivity.kt 車輛資訊（Mode 09 VIN / 校正 ID / CVN）
    ├── LeafSoHActivity.kt    Leaf 電池健康追蹤
    ├── VehicleReportActivity.kt 車況報告（分享 / AI 提示詞）
    ├── AiDiagnoseActivity.kt AI 診斷
    ├── AccelerationActivity.kt 加速測試
    ├── DynoActivity.kt       馬力 / 扭力估算
    ├── LiveFuelActivity.kt   即時油耗（含加油校準）
    ├── SkidPadActivity.kt    甩尾圓環 G 值量測
    ├── DrivingScoreActivity.kt 駕駛評分
    ├── VehiclesActivity.kt   多車管理
    ├── MaintenanceActivity.kt 保養提醒
    ├── CustomPidActivity.kt  自訂 PID
    ├── VwtpSensorsActivity.kt VW TP 2.0 感測器表
    ├── AlertsActivity.kt     閾值警示設定
    ├── HudActivity.kt        抬頭顯示
    ├── EngineSoundActivity.kt 引擎聲浪
    ├── TerminalActivity.kt   OBD 終端機（AT / UDS）
    ├── SettingsActivity.kt   設定（日夜模式 / 語音警示 / 連線 / 自動更新 / 斷線自動重連 / LOG 自動上傳 / OBD 記錄路徑）
    ├── SplashActivity.kt     啟動畫面
    ├── FeaturePlaceholderActivity.kt  占位
    ├── UnitSystem.kt         單位制換算
    └── 繪圖元件：GaugeView / MonitorTiles / ChartView / DataChartView / TripChartView / TripTrackView / SkidPadView / BarChartView / OverlayChartView
```

### 分層設計

| 層級 | 模組 | 職責 |
|---|---|---|
| **UI 層** | `ui/`、`MainActivity`、`BaseActivity` | 畫面呈現、使用者互動、測試流程引導 |
| **診斷與分析層** | `diag/`、`scoring/`、`analytics/` | AI 診斷規則、健康評分、駕駛評分、行程 KPI 與趨勢彙總邏輯 |
| **通訊層** | `elm/ObdManager` | 藍牙掃描 / 連線 / AT 指令發送 / PID 輪詢 / 模擬模式資料流 / 斷線自動重連 |
| **解碼層** | `elm/ObdDecoder`、`ObdConstants` | ELM327 回應解析、PID 公式換算、ECU header 管理 |
| **資料層** | `DtcDatabase`、`pid/`、`trip/`、`vehicles/`、`maintenance/`、`vwtp/`、`leaf/`、`backup/` | 故障碼庫 / 自訂 PID / 行程 / 車輛 / 保養 / 感測器公式 / 電池健康 / 備份還原持久化 |
| **授權層** | `license/` | RSA 離線授權驗證與功能閘門 |

---

## 技術規格

| 項目 | 值 |
|---|---|
| 最低 Android | 8.0（API 26） |
| 目標 Android | 16（API 36）；編譯 SDK 16（API 36） |
| 語言 | Kotlin（JVM 17） |
| 藍牙 | ELM327 相容轉接器（SPP） |
| 通訊 | 標準 OBD-II Mode 01/02/03/05/06/08/0A + AT 指令（OBD 終端機支援 UDS） |
| 資料庫 | SQLite（assets 打包，28,000+ 筆 DTC 定義）＋ JSON（車廠/車型對照表） |
| 依賴 | Gradle 版本目錄（`gradle/libs.versions.toml`）：core-ktx 1.17、appcompat 1.8、constraintlayout 2.2.2、lifecycle 2.11.1、core-splashscreen 1.2、work-runtime-ktx 2.12.0、material 1.14.0；AGP 8.9.3 |
| 狀態 | 0 errors / 12 warnings（版本升級提示，版本目錄下重複回報；詳見下節，皆為刻意保留） |

---

## 程式品質與 Lint 治理

專案以「Lint 0 errors、逐步歸零警告」為品質目標。Android Lint 於每次變更後透過 `gradlew.bat lintDebug` 驗證，報告輸出至 `lint-results-debug.txt` 供程式化解析。目前狀態為 **0 errors、2 warnings**：原先 110+ 個警告與 3 個 MissingTranslation 錯誤已全數處理完畢，剩餘 2 項為刻意保留（core-ktx 版本鎖定、targetSdk 35）。

### 已處理的 Lint 類別

| Lint 檢查 | 數量 | 處理方式 |
|---|---|---|
| Autofill / MissingAutofillHint | 24 | 技術性輸入框（API 端點、警報數值、授權碼、OBD 指令、raw bytes、保養里程等）加 `android:importantForAutofill="no"`，避免誤觸自動填寫 |
| Overdraw | 37 | 移除 36 個 layout 根元素重複背景（theme `windowBackground` 已繪製 `@color/bg`）；HUD 刻意黑底以 `tools:ignore` 保留 |
| PluralsCandidate | 10 | 數量詞字串改為 `<plurals>` 資源（`trip_total_count`、`score_live`、`pid_exported` 等），Kotlin 引用改為 `resources.getQuantityString(...)` |
| TypographyDashes / Fractions | 18 | 數字範圍改 en dash（`0-100` → `0–100`、`101-110` → `101–110`、`0-255` → `0–255`、`15-85` → `15–85`）；分數改 `¼`，含中英雙語系 |
| HardcodedText / SetTextI18n / DefaultLocale | 全部 | 字串外移至資源；格式化指定 `Locale` |
| UnusedResources | 32 | 清除未使用的 drawable / color / string / style |
| DiscouragedApi / LockedOrientationActivity | 全部 | 移除 36 個 Activity 的固定直向鎖定，改用可偵測轉向的相容模式 |
| DisableBaselineAlignment | 10 | 內嵌水平 `LinearLayout` 加 `android:baselineAligned="false"` |
| UseSwitchCompatOrMaterial | 4 | `Switch` 改為 AppCompat `SwitchCompat`（Kotlin 型別 + layout 標籤） |
| LabelFor | 4 | 各輸入框對應標籤加 `android:labelFor` |
| ClickableViewAccessibility | 4 | 自訂繪圖 View 補 `performClick()`；翻頁手勢轉為呼叫 `performClick`；框架元件以 `@SuppressLint` 抑制誤判 |
| ObsoleteSdkInt | 1 | 移除 minSdk 26 下必然成立的 `SDK_INT >= 26` 分支 |
| UnusedAttribute | 1 | manifest 的 `neverForLocation` 旗標（API 31+）以 `tools:ignore` 保留 |
| TextFields | 1 | `YYYYMMDD` 純數字日期欄位維持 `inputType="number"` 並註記 |
| **ButtonStyle** | **19** | 按鈕列按鈕套用 `?android:attr/buttonBarButtonStyle`；因 `android:background` 直接屬性優先，自訂扁平按鈕視覺（bg_button / bg_card + 按壓回饋）完全保留 |
| **DrawAllocation** | **5** | 繪圖 View 預先配置並重複使用：`GaugeView` 弧環 `RectF` + `SweepGradient`（`onSizeChanged` 建立）、`DataChartView` / `TripTrackView` 軌跡 `Path` 改為成員欄位 + `reset()` |
| **GradleDependency** | **4/6** | 依賴升級：core-splashscreen 1.2.0、appcompat 1.8.0、constraintlayout 2.2.2、lifecycle 2.11.0；工具鏈同步升級 AGP 8.7.3→8.9.1、Gradle 8.10.2→8.11.1、compileSdk 35→36 |
| **NestedWeights** | **4** | 巢狀權重容器改為 `ConstraintLayout` 水平 chain：obd_monitor 三小錶 / 馬力扭力 / 燃油空燃比、ai_diagnose 上輸入下結果，消除指數級測量 |
| **StaticFieldLeak** | **2** | `AlertMonitor` 改為僅持有 `applicationContext`（MainActivity 以 application context 傳入），`@SuppressLint` + 註解說明無 Activity 洩漏風險 |
| **CustomSplashScreen** | **1** | `SplashActivity` 使用 Jetpack SplashScreen API（無自訂啟動畫面繪製），`@SuppressLint` + 註解說明 |
| **HardwareIds** | **1** | `DeviceId` 以 ANDROID_ID 產生授權設備碼，屬 Android 文件允許的「高價值防詐欺」授權用途，`@SuppressLint` + 註解說明 |
| **MissingTranslation** | **3** | 補齊 `monitor_full_display`、`monitor_focus_display`、`log_auto_upload` 英文翻譯，恢復 Lint 0 errors 閘門 |
| **UseKtx** | **32** | 全面套用 AndroidX KTX：`SharedPreferences.edit {}`、`View.isVisible`、`String.toUri`、`createBitmap`、`ViewGroup.isNotEmpty` |
| **UnusedResources** | **6** | 移除已被自動上傳取代的舊 `log_*` 字串（zh / en 各 6 筆） |
| **NestedWeights** | **1** | `activity_obd_monitor.xml` 完整顯示區改為 `ConstraintLayout` 垂直 chain（權重 3:1:1:2），消除最後一個巢狀權重 |
| **OldTargetApi** | **1** | `targetSdk` 35 → 36（搭配 `compileSdk 36`） |

### 剩餘警告（2 類，評估保留）

| Lint 檢查 | 數量 | 說明 |
|---|---|---|
| AndroidGradlePluginVersion | 3 | AGP 8.9.3 有 9.5.3 大版本可升；版本目錄下重複回報 3 次，大版本工具鏈遷移（含 compileSdk 37）留待後續 |
| GradleDependency | 9 | `core-ktx 1.17.0` → `1.20.0` 需 AGP 9.1 + compileSdk 37（大版本工具鏈遷移），鎖定現行版本以保車機場域穩定（lifecycle 已升至 2.11.1、work-runtime-ktx 已升至 2.12.0）；androidTest 依賴（test core-ktx／ext.junit／espresso）之版本提示；版本目錄下重複回報 |

App 內建 RSA 離線授權（與 PC 工具 LicenseKeyGenUI 配對），可選擇性套用：

- **目前入口已解鎖**：所有功能直接開放，主畫面不再強制驗證授權。
- 授權套件（`license/`）完整保留，可隨時重新啟用功能閘門。
- 已簽發的有效授權金鑰（`OBD-...QIDAQAB`）持續有效，LicenseKeyGenUI 配對流程不變。

---

## 版本歷史

| 版本 | 內容 |
|---|---|
| v0.7.1 | Android Auto 模組骨架（versionCode 43）：新增 `:automotive` module（`com.heli.obd.automotive`，Car App Library 1.8.0）——`HelioCarAppService`（`CarAppService`）、`HelioCarSession`、`HelioCarScreen`（MessageTemplate 提示在手機上開啟 App）、`automotive_app_desc.xml`、manifest 以 `androidx.car.app.category.IOT` 註冊（DIAGNOSTICS 分類不存在，上架分類可能需再調整）；`gradle.properties` 記憶體調高（`-Xmx1536m -XX:MaxMetaspaceSize=768m`）修正 CI Release job Metaspace OOM；release workflow 改跑 `:app:assembleRelease`（避免多模組一起建置） |
| v0.7.0 | Wear OS 模組（versionCode 42）：新增 `:wear` module（`com.heli.obd.wear`，standalone Wear App），以 Wearable Data Layer 接收手機推送的 `/heliobd/live`（rpm／speed／coolant／voltage／ts）並顯示；手機端新增 `wear/WearSync`（每 2 秒最多送一次，無 Wear 裝置／Play 服務時靜默忽略）與 `play-services-wearable:19.0.0` 依賴，`App.onCreate()` 掛載；`:wear:assembleDebug` 與 `:app` 測試／lint／detekt 通過 |
| v0.6.5 | 資料表英文化收尾（versionCode 41）：`ObdDecoder` 負回應代碼（NRC）28 條改為雙語表（`NRC_MESSAGES_ZH`／`NRC_MESSAGES_EN`，`negativeResponseMessages` 依語系取得）；`LicenseValidator` 8 則授權驗證訊息改 `t(zh, en)`；`ObdDecoderTest` 固定 zh 語系並新增英文 NRC 測試。R3（ECU 名稱／NRC／授權訊息英文化）完成 |
| v0.6.4 | 資料表英文化（versionCode 40）：`EcuNameHelper`（ECU 模組名 78 條）與 `UdsHelper`（NRC 說明與讀寫訊息）改為依系統語系輸出英文（zh 語系維持中文），新增 `EN_NAMES` 對照表與 `t(zh, en)` 語系切換；`EcuNameHelperTest`、`UdsHelperTest` 固定語系並各新增 1 個英文語系測試 |
| v0.6.3 | Baseline Profile（versionCode 39）：新增 `app/src/main/baseline-prof.txt`（啟動與主畫面熱路徑類別，wildcard 規則）＋ `androidx.profileinstaller:profileinstaller:1.4.1`；release 建置已產出 `assets/dexopt/baseline.prof`（1822 bytes）與 `.profm`（307 bytes），安裝時由系統（API 31+）或 profileinstaller（API 28–30）套用。註：原本要接 `androidx.baselineprofile` 1.5.0 產生器，但該插件在 Kotlin 2.0.21／Gradle 8.11 會讓 `:app:compileNonMinifiedReleaseKotlin` 出現 `scriptSources$kotlin_gradle_plugin_common` 無法 stat 的錯誤，因此先以人工整理的 profile 上線，待工具鏈支援後再換成 macrobenchmark 產出 |
| v0.6.2 | 進階服務功能（versionCode 38）：① 新增「服務重置」（`ServiceResetActivity`）—— UDS RoutineControl（0x31）Start／Stop／RequestResults，常式 ID 與選項記錄由使用者輸入（hex），送出前二次確認；② 新增「致動器測試」（`ActuatorTestActivity`）—— OBD Mode 08 雙向控制，內建標準化 EVAP 洩漏測試（TID 01）／停止（TID 02）與自訂 TID；③ `ServiceCommandBuilder` 純 JVM 指令組裝＋11 個單元測試；④ 模擬模式支援 08／31 正向回應（無硬體可試流程）；⑤ 主畫面入口 38→40（四語系字串：zh／en／ja／zh-rCN） |
| v0.6.1 | 電壓量測支援 24V 系統＋工程品質（versionCode 37）：① 即時數據電瓶電壓錶上限由 16V 改為 **30V**，12V 與 24V 系統都能顯示；紅線依量測值自動切換（≤18V：低於 11.5V／高於 15.5V；>18V：低於 23V／高於 29V），精簡模式電壓錶、數據回放圖、行程回顧電壓曲線同步改 30V 量程；② `HealthCheckEngine` 電壓評分／規則與 `AlertMonitor` 預設低電壓門檻自動判斷 12V/24V 系統（新增 4 個測試）；③ 純 JVM 層字串 i18n（新增 `core/Res.kt`，`PidEvaluator`／`LlmClient`／`ReportEngine`／`WebDavClient` 45 條訊息改字串資源，測試改英文 fallback）；④ 新增 **detekt** 靜態分析（`config/detekt/detekt.yml`＋baseline 48 項＋CI step）；⑤ UiSmokeTest 4→8 個（Chart／RealtimeChart／AiDiagnose／Dtc），CI 新增 `instrumented` job（emulator API 30）；⑥ 新增日文 `values-ja` 與簡體中文 `values-zh-rCN` 翻譯（LLM 批次翻譯＋placeholder 驗證）；⑦ 新增 `docs/privacy-policy.md`、`docs/store/listing-zh-TW.md` |
| v0.6.0 | 工程基礎與可及性（versionCode 36）：新增 `LICENSE`（MIT）與 `CHANGELOG.md`；桌面長按捷徑（`res/xml/shortcuts.xml`：即時數據／故障碼／AI 診斷／數據曲線）；圖表加入 TalkBack 內容描述（`chart_content_desc`，ChartActivity 動態更新、即時曲線圖用固定描述）；使用者可見訊息 i18n 抽離（`DtcUpdater`、`ObdManager` ECU 離線、`SettingsActivity` LOG 分享錯誤、`LogUploader` 分享 chooser 標題）並補英文；「最多只能選 N 項」改用 `<plurals>` 消除 Lint `PluralsCandidate` 警告 |
| v0.5.9 | 「選擇訊號」對話框重新設計（versionCode 35）：原本用 `AlertDialog.setMultiChoiceItems`，在淺色主題下 `Theme.AppCompat.Dialog.Alert` 的清單文字仍是白字（`textColorAlertDialogListItem` 未設）造成白底白字、文字幾乎看不見。改為自訂圓角卡片對話框 `dialog_select_signals.xml`：每列有色點＋訊號名稱＋目前數值（依單位制換算）＋勾選框、標題下方顯示「已選 n／最多 6 項」、清單過長可捲動並限制高度、底部「全部清除／完成」按鈕；`Theme.HeliOBD.Dialog` 也補上 `textColorAlertDialogListItem`、`colorControlNormal/Activated`，其餘 AlertDialog 文字色一併修正 |
| v0.5.8 | 圖表繪製大修（versionCode 34）：① 即時曲線（`ChartView`）與行程回顧（`TripChartView`）改為「每序列依可見樣本自動縮放」（新增 `ChartScale.autoRange`），RPM 12000 上限不再把怠速、車速、AFR 等低值曲線壓在底部擠成一團，每條線各自撐滿繪圖區；② 圖例／統計改為自動換行，6 個訊號不再被寬度截斷；③ 歷史數據圖（`DataChartView`）改為每系列獨立一軌（分軌顯示），曲線不再互相重疊；④ 所有圖表文字改以 dp 縮放（原本寫死 px，高密度螢幕上小到看不清）；⑤ 新增 `ChartScaleTest` 6 個單元測試 |
| v0.5.7 | 發佈新版 Release（versionCode 33）：修復「檢查更新」無法更新（GitHub 上只有 v0.3.4，App 判定已最新）。找回原 release 簽章金鑰（SHA-256 `3e679c32…`，與 v0.3.4 相同）並設為 GitHub secrets（`HELIOBD_KEYSTORE_BASE64` / `HELIOBD_KEYSTORE_PASSWORD` / `HELIOBD_KEY_ALIAS` / `HELIOBD_KEY_PASSWORD`），CI 於 `v*` tag 自動簽章並發佈 Release（資產 `HeliOBD.apk`）；已用 v0.3.4 實機驗證：檢查更新 → 下載 → 覆蓋安裝成功升級到 v0.5.7 |
| v0.5.6 | UI 配色修正（versionCode 32）：修正日夜色票語意反置（`values/` 改為淺色日間配色、`values-night/` 改為深色夜間配色，`window_light_status_bar` 同步對調），使「深色／淺色／跟隨系統」與實際顏色一致；`Theme.HeliOBD` 補齊 Material 3 色票屬性（colorPrimary/OnPrimary/Container、colorSecondary、colorSurface/Container、colorOutline、colorControl*、colorError 等）全數對應青橘品牌色，避免 Material 元件出現預設紫色；移除 AppCompatButton 的 `?android:attr/buttonBarButtonStyle`（在 Material3 主題下造成洋紅底色）並加 `android:backgroundTint="@null"`；已於 A71 實機驗證日／夜兩套色票與按鈕文字皆正常顯示 |
| v0.5.5 | 修復 Material3 主題下按鈕文字消失（versionCode 31）：`Theme.Material3` 會把 layout 的 `<Button>` 膨脹成 MaterialButton，忽略 `android:background` 並以 `colorPrimary` 填色，導致 `textColor=@color/primary` 的按鈕（如 AI 診斷「AI 深度解讀」、從 OBD 讀取、加入…）文字與背景同色看不見；將 34 個 layout 的 `<Button>` 全部改為 `<androidx.appcompat.widget.AppCompatButton>` 以保留原本自訂背景與文字配色 |
| v0.5.4 | AI 模型與更新相容修正（versionCode 30）：預設模型改為 `z-ai/glm-5.3-flash`（NVIDIA NIM GLM-5.3-Flash，修正舊預設 `nvidia/nemotron-3-ultra-550b-a55b` 對此帳號回 HTTP 404 的問題；設定頁提示與 preset 同步更新）；`local.properties` 也可注入 `heliobd.llmApiKey`（gitignored，本機建置自動帶入）；更新檢查相容舊版（`UpdateChecker.pickApkUrl` 優先 `HeliOBD.apk`、找不到時退回任一 `.apk` 資產；CI Release job 支援從 secrets 還原 release keystore、並將資產固定命名為 `HeliOBD.apk` 供舊版更新器下載）；新增 4 個 UpdateChecker 測試（總計 398 例） |
| v0.5.3 | 修復「即時數據」閃退（versionCode 29）：`ObdMonitorActivity` 將 `extended_container` 轉型為 `LinearLayout` 導致 `ClassCastException`（v0.4.0 修 NestedWeights 時該容器已改為 `ConstraintLayout`）→ 欄位型別改為 `View`；`UiSmokeTest` 新增 `ObdMonitorActivity` 啟動冒煙測試（4 例）防止同類回歸 |
| v0.5.2 | 自主優化第十二批（versionCode 28）：Material You 動態主題色（加入 `com.google.android.material:material:1.14.0`、`Theme.HeliOBD` 父主題改為 `Theme.Material3.DayNight.NoActionBar`、`App.applyDynamicColor()` 依 `dynamic_color` 偏好於 Android 12+ 套用 `DynamicColors`、設定頁新增「動態主題色（Material You）」Switch 預設關閉並於切換時 `recreate()`）；`UiSmokeTest` 新增 SettingsActivity 冒煙測試；`gradle.properties` 調整為低記憶體環境設定（`-Xmx1280m`、`parallel=false`、Kotlin in-process）；**已於實機 Samsung SM-A715F（A71，Android 13）驗證：instrumentation 3/3 通過、MainActivity 正常啟動無崩潰** |
| v0.5.1 | 自主優化第十一批（versionCode 27）：instrumentation 測試骨架（`app/src/androidTest`＋`UiSmokeTest`：UdsActivity／FuelLogActivity 啟動與元件顯示，以 `ActivityScenario.onActivity` 檢查不依賴視窗焦點；`AndroidJUnitRunner`、androidx.test core-ktx 1.7.0／ext.junit 1.3.0／espresso 3.7.0；`assembleDebugAndroidTest` 可建置測試 APK，並已於 Android 11（API 30）模擬器實測 **2/2 通過**）；todo-api 新增 `/openapi.json`（OpenAPI 3 規格）、`Dockerfile`、`README.md`（新增 2 個測試，總計 36 例） |
| v0.5.0 | 自主優化第十批（versionCode 26）：自動行程偵測設定開關（設定頁「自動行程偵測」Switch，`trip_prefs` 持久化，預設開啟；關閉時維持連線即錄製的原始行為）；ProDiag Mode 06 新增通過／失敗統計摘要（`Mode06Analyzer.passCount/failCount` 接入 UI）；todo-api 新增分頁（`limit`／`offset`，回傳 `total/limit/offset`，無分頁參數時維持原回應格式；新增 7 個測試，總計 34 例） |
| v0.4.9 | 自主優化第九批（versionCode 25）：凍結框多幀支援（`ObdManager.readFreezeFrame(frame)` 以 `02 <PID> <frame>` 個別讀取、`ObdDecoder.normalizeMode02Response` 去除 Frame 位元組並修正 Mode 02 解碼、FreezeFrameActivity 幀號切換按鈕 0–2、模擬模式提供幀 0／1 兩組資料）；新增 6 個單元測試（Mode 02 正規化與解碼，總計 394 例） |
| v0.4.8 | 自主優化第八批（versionCode 24）：Mode 06 監控測試圖表化（`Mode06Analyzer` 計算各測試在 min–max 區間的相對位置，ProDiag 顯示 BarChartView 與通過／失敗統計）；獨立 Web 儀表板新增「匯出摘要 CSV」（KPI＋時間分桶，`summaryCsv/bucketsCsv/exportCsvText`）；新增 5 個單元測試（Mode06Analyzer，總計 388 例）＋ 4 個 dashboard 測試（總計 19 例） |
| v0.4.7 | 自主優化第七批（versionCode 23）：自動行程偵測（`TripRecorder` 連續靜止 5 分鐘自動結束並儲存行程、再次移動自動開始新行程，`shouldAutoStop/shouldAutoStart` 純函數）；WebDAV 雲端備份（`WebDavClient` PUT＋Basic 認證，設定頁 URL／帳密／自動上傳，密碼非空時以該密碼加密備份，行程結束自動上傳）；工具鏈現代化（Gradle 版本目錄 `gradle/libs.versions.toml`、AGP 8.9.3、targetSdk 36）；新增 6 個單元測試（WebDavClient 4、自動行程判定 2，總計 383 例全數通過） |
| v0.4.6 | 自主優化第六批（versionCode 22）：UDS 自訂 DID 面板（`UdsActivity`＋`UdsHelper`：22 讀取／2E 寫入、二次確認、NRC 中文說明、指令紀錄）；獨立 Web 儀表板加入 PWA（`manifest.webmanifest`＋`sw.js` 離線快取）；新增 11 個單元測試（UdsHelper 指令組裝／回應解析／NRC，總計 377 例全數通過） |
| v0.4.5 | 自主優化第五批（versionCode 21）：DTC 資料庫線上更新（`DtcUpdater` 從 GitHub Release 下載 `dtc_codes.db`、SQLite 檔頭驗證、`DtcDatabase` 優先採用更新版、設定頁按鈕）；主畫面功能搜尋列（即時篩選 37 個入口）；Quick Settings 磚（`HelioTileService`，顯示連線狀態、點擊開即時數據）；桌面小工具（`HelioWidgetProvider`，顯示 RPM／車速／水溫／電壓）；todo-api 新增 JSON 檔持久化（`TODO_DATA_FILE`，5 個持久化測試）；新增 5 個單元測試（DtcUpdater 解析與檔頭驗證，總計 366 例全數通過） |
| v0.4.4 | 自主優化第四批（versionCode 20）：AI 多輪追問（`LlmClient.chatWithHistory/buildChatBody`、對話歷史、結果卡下方追問列）；語音輸入症狀（`RECORD_AUDIO`＋SpeechRecognizer＋`VoiceSymptomParser` 中文關鍵字與 DTC 解析）；前景服務背景錄製（`ObdForegroundService`，連線啟動／斷線停止）；PID 範本庫（`PidTemplates` 12 組常用公式＋自訂 PID 頁「範本」批次匯入）；修復 CSP 批次匯入 ID 重複導致只存一筆的 bug；新增 14 個單元測試（VoiceSymptomParser／PidTemplates／對話 body，總計 361 例全數通過） |
| v0.4.3 | 自主優化第三批（versionCode 19）：行程比較（`TripCompareActivity`＋`OverlayChartView`＋`AnalyticsEngine.compare/overlaySpeed`）；HTML 行車報告（`ReportEngine`＋儀表板「匯出報告」，含月度彙總表）；行程明細顯示停留次數與時間（`TripAnalyzer` 接入 TripActivity）；LLM 串流輸出（`LlmClient.chatStream/parseSseChunk`，AI 解讀即時逐字顯示）；模型服務預設範例（NVIDIA NIM／Ollama／LM Studio／Groq，設定頁一鍵填入）；新增 16 個單元測試（比較／疊圖／月度彙總／報告／SSE 解析／預設清單，總計 347 例全數通過） |
| v0.4.2 | 自主優化第二批（versionCode 18）：備份加密（PBKDF2 + AES/GCM，密碼保護；匯出可排除授權金鑰／API Key，匯入自動偵測加密並提示密碼）；權限最小化（移除 `MANAGE_EXTERNAL_STORAGE` 與 `WRITE_EXTERNAL_STORAGE`，LOG 只讀 App 專屬目錄）；儀表板自訂日期區間（DatePicker 起訖）；加油紀錄功能（`FuelLogStore` + `FuelLogActivity`，滿油箱區間實測 L/100km 與趨勢圖）；行程停留點偵測引擎（`TripAnalyzer`）；新增 21 個單元測試（BackupCrypto／FuelLogStore／TripAnalyzer／自訂區間篩選，總計 331 例全數通過） |
| v0.4.1 | 自主優化第一批（versionCode 17）：新增 GitHub Actions CI（lint／test／debug APK／tag 發 Release）；憑證外部化（GitHub token 與 LLM key 改由 `-P` 或環境變數注入 BuildConfig，移除原始碼內嵌）；LOG 上傳前敏感資料遮罩（VIN／座標／token／授權金鑰）；行程關聯車輛（`TripSummary.vehicleId`）；儀表板新增車輛篩選與 CSV 匯出；AI 結果快取＋離線規則合併顯示；純函數抽取與 43 個新單元測試（FuelCalibration／LeafBatteryStore／MaintenanceStore／LogRedactor／LlmCache／BackupStore round-trip／TripRecorder vehicleId／AnalyticsEngine，總計 310 例全數通過） |
| v0.4.0 | 品質閘門、AI 診斷修正與數據分析儀表板（versionCode 16）：補齊 3 個 MissingTranslation（Lint 恢復 0 errors）；清除 32 個 UseKtx、6 個 UnusedResources、1 個 NestedWeights；lifecycle 2.11.1、work-runtime-ktx 2.12.0；BackupStore v2 納入 trips / datalog / charts 目錄與版本檢查；AI 診斷修正（LLM 載入提示不再被立即清除、API 金鑰輸入遮罩、401/403 金鑰失效提示、分享／複製字串資源化、LlmClient 設定驗證與回應解析抽為可測試純函數）；新增數據分析儀表板（KPI 卡、時間範圍篩選、里程／油耗切換、每日趨勢長條圖）；新增 73 個單元測試（AnalyticsEngine / BackupStore 編解碼 / DrivingScoreEngine / DiagnosisEngine / HealthCheckEngine / CspCodec / LlmClient，總計 267 例全數通過） |
| v0.3.4 | Android 16 LOG 分享修正（versionCode 15）：改用 MANAGE_EXTERNAL_STORAGE + 私有目錄；LOG 分享清除 IS_PENDING 後查詢；新增備份 / 還原、LLM 設定、Leaf SoH、車輛資訊、凍結框、BLE / WiFi 連線、CSP 匯入匯出等模組 |
| v0.3.3 | LOG 自動上傳 v0.3.3（versionCode 14）：OBD 斷線時自動將診斷 LOG 上傳到 GitHub Issues；移除手動上傳按鈕，改為設定頁開關控制（預設開啟）；GitHub Token 已內建免設定 |
| v0.3.2 | GitHub Token 內建 v0.3.2（versionCode 13）：GitHub Token 以翻轉+Base64 混淆內建於 App，上傳 LOG 免手動設定 |
| v0.3.1 | 效能優化與 Bug 修復 v0.3.1（versionCode 12）：BLE busy-wait 改用 CountDownLatch（降低 CPU/電池消耗）；TripRecorder removeAt(0) 改用 ArrayDeque O(1)；ChartView/TripChartView Path 物件重用；WifiTransport 加入 SO_TIMEOUT；移除 BaseActivity 全域 KeepScreenOn；13 個按鈕加入 BusyUi 狀態回饋；LLM API Key 遮罩顯示；LOG 分享/上傳功能 |
| v0.3.0 | NVIDIA NIM LLM 整合 v0.3.0（versionCode 11）：AI 深度解讀（LLM 診斷對話）；行程錄製自動化（ObdManager 整合）；行程回放動態曲線；LOG 分享與 GitHub 上傳；DtcActivity 讀取按鈕 loading；12 項效能優化（medium/slow PID 快取、StringBuilder、suspend fun、指數退避）；7 項 Bug 修復 |
| `30233f6` | 車廠/車型資料庫整合 v0.2.7（versionCode 9）：多車管理新增內建車廠/車型選擇器（數十品牌、數百款車型，`assets/vehicle_brands.json`，整理自參考 APK 車廠資料）；新增車型欄位（既有車輛向後相容）；lint 0/32 |
| `b2ec17f` | 修正即時數據僅顯示電壓 v0.2.6（versionCode 8）：移除關閉換行/空格的 ATL0/ATS0（會使多行 PID 回應無法解析）改為 ATL1/ATS1 明確開啟；新增 OBD 診斷記錄（連線期間指令與回應寫入 App 專屬外部儲存 HeliOBD 資料夾，最多 50 個 log 檔，超過刪最舊；設定頁顯示路徑）；lint 0/32 |
| `7023e3b` | 斷線自動重連 + 正式簽名發版 v0.2.5（versionCode 7）：藍牙意外斷線自動重連上次裝置（最多 3 次，延遲 5 秒；使用者主動斷線不觸發；設定頁開關）；首度以 release keystore 正式簽名 + R8 建置發布（APK 6.61 → 2.64 MB）；lint 0/32 |
| `48d8a8f` | 主畫面更新入口 v0.2.4（versionCode 6）：更新卡片常駐主畫面，顯示目前／最新版本；有新版可直接下載安裝，無新版可一鍵重新檢查 |
| `6afa02d` | 安裝權限修正 v0.2.3（versionCode 5）：新增 `REQUEST_INSTALL_PACKAGES` 權限；下載完成後檢查「安裝未知來源」允許，未允許時引導前往本機設定（Android 8+ 缺少權限會無聲忽略安裝） |
| `bbee300` | 外觀模式色彩修正 v0.2.2（versionCode 4）：自繪圖表（ChartView / TripChartView / DataChartView / SkidPadView）與監測 tile 的硬編碼色改為主題感知（text_secondary / accent / surface），修正淺色模式白底白字、深色模式深底深字 |
| `a437466` | 自動更新 v0.2.1（versionCode 3）：GitHub 最新版查詢、語意化版本比較、APK 下載 + FileProvider 安裝；啟動檢查彈窗、WorkManager 每日背景檢查通知、設定頁開關與立即檢查；版本比較單元測試 11 例；lint 0/32 |
| `fbd59dd` | 主畫面即時概覽卡（轉速／水溫／電壓／負載，超限紅字，點擊直達即時數據）；閾值警示新增系統通知（Android 13+ 權限請求）；ObdManager 保留最近數據快照供畫面立即顯示 |
| `7593ab7` | KWP 慢協定 ELM327 相容：自動剝離 3-byte header（山寨 v1.5 無法 `ATH0`）、`ATDPN` 協定偵測 + 慢協定降頻輪詢；新增長期燃油修正／環境溫度／機油溫度即時 PID；主畫面六大類區塊可收合；支援 PID 探測補齊 80/C0 區塊；離開即時數據畫面不再斷線；單元測試 18 例 |
| `050730b` | 清除剩餘 38 個 lint 警告：按鈕列套用 `buttonBarButtonStyle`、繪圖 View 預配置（DrawAllocation）、巢狀權重改 `ConstraintLayout` chain、`AlertMonitor` 僅持 application context、授權/啟動畫面註記；依賴與工具鏈升級（AGP 8.9.1、Gradle 8.11.1、compileSdk 36、core-ktx 1.17、appcompat 1.8、lifecycle 2.11） |
| `c090370` | 清除 lint 警告：技術輸入框停用自動填寫、數量詞改複數資源、移除根層過度繪製背景、`labelFor` 與基準對齊、`SwitchCompat`、en dash 文字修正 |
| `3c421b0` | 凍結畫面、Leaf SOH、車輛資訊、LLM 備份功能；完成 i18n 清理、移除固定方向與未用資源 |
| `6f3458e` | 專業診斷畫面：VIN、就緒狀態、凍結畫面、Mode 06、三態 DTC 比較 |
| `0e36fa6` | 主畫面升級：品牌 Hero 區、OBD 狀態膠囊、精緻入口網格 |
| `d69165e` | 設計系統現代化：扁平化按鈕 + 按壓回饋、卡片 soft shadow、晝夜色票 |
| `c835125` | 連線診斷畫面；DTC 資料庫擴充至 28,000+ 碼（含維修建議） |
| `69ad08b` | 驗車準備（I/M 判決 + 驅動週期引導）、車況報告（分享 / AI 提示詞） |
| `9bfd0ec` | ECU 掃描、O2/EVAP 測試、多階段測試、回放進階分析（縮放 / 游標 / 直方圖） |
| `d361864` | 馬力 / 扭力、即時油耗、數據錄製 / 回放、甩尾圓環、日夜模式、Mode 06 |
| `15f7bb1` | 保持螢幕常亮、設定連線控制、VW TP 2.0 感測器表 |
| `d7948d6` | APK 二進位與 README 下載章節 |
| `0984e71` | 初始版本：核心診斷功能（即時數據、故障碼、模擬模式、授權系統） |

---

## 附屬工具（extras/）

- **`extras/dashboard/`**：獨立 Web 數據分析儀表板（單頁 HTML + PWA 離線快取）：匯入 HeliOBD 行程 CSV／JSON → KPI 卡、互動篩選（時間／速度／轉速）、速度／轉速趨勢圖、時間分桶里程圖、樣本表、匯出摘要 CSV。測試：`cd extras/dashboard && node --test`
- **`extras/todo-api/`**：零外部依賴 Todo REST API（CRUD、輸入驗證、`completed`／`q` 篩選、`limit`／`offset` 分頁、JSON 檔持久化、`/openapi.json`、Dockerfile）。測試：`cd extras/todo-api && node --test`

## 常見問題

**Q：連不上 ELM327 轉接器？**

1. 確認轉接器已供電（部分車款需發動引擎或轉至 ACC）
2. 先到系統藍牙設定完成配對，再回 App 連線
3. 使用「連線診斷」功能檢測 Adapter 版本、電壓與通訊協定
4. 可在「連線設定」自訂 ELM327 初始化指令

**Q：讀不到數據？**

確認車輛年份與 OBD-II 通訊協定相容（1996 年後汽油車 / 2004 年後柴油車多數支援）；部分車系需使用特定 ECU header，可於 ECU 掃描中偵測。

**Q：模擬模式如何開啟？**

主畫面 →「模擬模式」入口，無需硬體即可體驗全部功能；每次啟動自動重置為關閉。

**Q：故障碼沒有說明？**

內建資料庫涵蓋 28,000+ 通用與車廠碼；未收錄的少數碼會顯示通用說明，可上網查詢或使用「OBD 終端機」手動查詢。

**Q：日夜模式如何切換？**

設定 → 外觀模式：深色 / 淺色 / 跟隨系統。深色模式為車機場景設計（高對比、低眩光）。

---

## 授權條款

本專案採用 [MIT License](LICENSE) 授權（Copyright (c) 2026 禾秝軟體開發團隊 (HeliSoft)）。

- 可自由使用、修改、再散布（含商業用途），需保留著作權與授權聲明。
- 軟體按「現狀」提供，不負任何明示或默示的擔保責任；使用 OBD 診斷功能（尤其清除故障碼、寫入類操作）請自行評估風險。

---

## 下載次數

![Total downloads](https://img.shields.io/github/downloads/js0935/HeliOBD/total)
![Latest release downloads](https://img.shields.io/github/downloads/js0935/HeliOBD/latest)

上方的徽章由 [shields.io](https://shields.io/) 即時統計 GitHub Releases 的下載次數（總計與最新版本）。
想自己查每個版本的下載數，用 GitHub CLI：

```bash
# 每個 Release 的 APK 下載次數（tag 與次數）
gh api repos/js0935/HeliOBD/releases --paginate \
  --jq '.[] | "\(.tag_name)\t\([.assets[].download_count] | add // 0)"'

# 總下載次數
gh api repos/js0935/HeliOBD/releases --paginate \
  --jq '[.[].assets[].download_count] | add'
```

或直接用 repo 內腳本：`bash scripts/download-stats.sh`

---

## 畫面截圖

> 由 API 35 模擬器（`heliobd35`，英文語系、淺色主題）以模擬模式擷取。

| 主畫面 | 即時數據（模擬模式） |
|---|---|
| ![主畫面](docs/screenshots/01-main.png) | ![即時數據](docs/screenshots/02-live-data.png) |

| 歷史數據圖 | 故障碼 |
|---|---|
| ![歷史數據圖](docs/screenshots/03-chart.png) | ![故障碼](docs/screenshots/04-dtc.png) |
