# HeliOBD 隱私權政策 / Privacy Policy

最後更新：2026-12-25

## 繁體中文

HeliOBD 是離線優先的 OBD-II 診斷工具。**預設情況下，App 不會收集、上傳或分享任何個人資料。**

### 儲存在裝置上的資料

以下資料只存在你的裝置（App 私有目錄或 App 專屬外部目錄），不會自動離開裝置：

- 連線設定（藍牙裝置位址、ELM327 初始化指令）
- 行程紀錄（`trip_*.json`：含 OBD 數值與 GPS 座標）
- 加油紀錄、保養紀錄、自訂 PID、閾值警示設定
- 車況報告、匯出的 CSV / JSON
- 診斷 LOG（`HeliOBD_LOGS/*.log`）

移除 App 或清除資料即會刪除這些檔案。

### 會連上網的功能（皆由你主動觸發或設定）

| 功能 | 連線對象 | 送出的內容 |
|---|---|---|
| 檢查更新 | GitHub Releases API | 無（僅下載版本資訊與 APK） |
| DTC 資料庫更新 | GitHub Releases | 無 |
| AI 診斷 | 你設定的 LLM 端點（預設 NVIDIA NIM） | 你輸入的故障碼、症狀，以及當時的即時數據摘要（轉速、車速、水溫、電壓等） |
| 備份到 WebDAV | 你設定的 WebDAV 伺服器 | 加密後的備份內容（可選擇排除授權金鑰／API Key） |
| 手動分享 LOG / 自動上傳 LOG | 你選擇的分享目標或 GitHub | LOG 內容；上傳前會以 `LogRedactor` 遮罩 VIN、座標、token、授權金鑰 |

### 權限用途

- 藍牙 / 藍牙掃描 / 附近裝置：連線 ELM327 OBD 轉接器
- 位置（Android 11 以下）：BLE 掃描的系統要求
- 網路：更新檢查、DTC 資料庫更新、AI 診斷、WebDAV 備份
- 前景服務（connectedDevice）：保持與 OBD 轉接器的連線
- 通知：連線狀態與警示

### 兒童

本 App 不面向 13 歲以下兒童，也不主動收集其資料。

### 聯絡方式

發現問題或有隱私疑問，請在 GitHub 開 Issue：<https://github.com/js0935/HeliOBD/issues>

---

## English

HeliOBD is an offline-first OBD-II diagnostic tool. **By default, the app does not collect, upload or share any personal data.**

### Data stored on your device

Stored only on the device (app-private storage or app-specific external directory) and never uploaded automatically:

- Connection settings (Bluetooth device address, ELM327 init commands)
- Trip records (`trip_*.json`, including OBD values and GPS coordinates)
- Fuel logs, maintenance records, custom PIDs, threshold alerts
- Vehicle reports, exported CSV/JSON
- Diagnostic logs (`HeliOBD_LOGS/*.log`)

Uninstalling the app or clearing app data deletes these files.

### Network features (all user-initiated or user-configured)

| Feature | Endpoint | Data sent |
|---|---|---|
| Update check | GitHub Releases API | None (downloads version info and APK only) |
| DTC database update | GitHub Releases | None |
| AI diagnosis | Your configured LLM endpoint (default: NVIDIA NIM) | The DTCs and symptoms you enter plus a live-data summary (RPM, speed, coolant, voltage…) |
| WebDAV backup | Your own WebDAV server | Encrypted backup (optionally excluding license key / API key) |
| Manual log share / automatic log upload | Your chosen target or GitHub | Log content; VIN, coordinates, tokens and license keys are redacted by `LogRedactor` before upload |

### Permissions

- Bluetooth / Bluetooth scan / Nearby devices: connect to the ELM327 adapter
- Location (Android 11 and below): required by the OS for BLE scanning
- Internet: update check, DTC database update, AI diagnosis, WebDAV backup
- Foreground service (connectedDevice): keep the OBD connection alive
- Notifications: connection state and alerts

### Children

This app is not directed to children under 13 and does not knowingly collect their data.

### Contact

Open an issue at <https://github.com/js0935/HeliOBD/issues>
