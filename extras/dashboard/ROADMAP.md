# HeliOBD 數據分析儀表板 — 功能狀態與剩餘工作

> 對照 `D:\Work\HeliOBD\README.md`「數據分析儀表板」規格。更新：v6。

## 已完成

| # | 功能 | 實作 |
|---|---|---|
| A1-1 | 行程切分 + 行程數 KPI | `analytics.detectTrips()`（時間空窗 > 5 分鐘，或連續靜止 ≥ 5 分鐘後再移動）、KPI「行程數」 |
| A1-2 | 行程下拉／單趟檢視 | `#trip` 選單、`tripSlice` |
| A1-3 | 7/30/90 天與自訂日期 | `#range`、`#date-from`/`#date-to`、`filterSamples({fromMs,toMs})` |
| A1-4 | 車輛篩選 | `TEXT_COLUMNS=['vehicle']`、`vehiclesOf()`、`#vehicle`（無資料自動隱藏） |
| A1-5 | 里程／油耗／平均速度指標切換 | `#metric` 驅動長條圖 |
| A1-6 | 油耗 L/100km | `fuelEconomy()`、`summarize().lPer100km`、KPI |
| A2-1 | 行程比較 A/B | 差值表（B−A 著色）＋正規化速度疊圖 |
| A2-2 | HTML 行車報告 | KPI、行程明細、分桶表 |
| A2-3 | GPS 軌跡 | `#track-chart`（lat/lng 自動縮放，無底圖） |
| A3-1 | 拖放／多檔合併 | `main` 拖放、`multiple` 檔、合併排序 |
| A3-2 | 解析錯誤提示 | toast + 狀態列 |
| A3-3 | 表格排序／分頁 | 欄位排序、每頁 50、`aria-sort` |
| A3-4 | 大檔降採樣 | `downsample()`（折線/軌跡 2000 點） |
| A3-5 | 狀態保存 | localStorage |
| A3-6 | 深／淺色主題 | `data-theme` + 圖表配色同步 |
| A3-7 | PWA 安裝提示 | `beforeinstallprompt` |
| A3-8 | 無障礙 | canvas `role/aria-label`、`focus-visible`、`aria-live`、`aria-sort`、圖表鍵盤操作（←→ 平移、+/- 縮放、0/Home 重設） |
| A3-9 | 匯出完整樣本 CSV／JSON | `exportFullCsv()`、`exportJsonText()` |
| A3-10 | 英文語系 | `I18N` 字典、語言切換（含圖表 tooltip 文字） |
| A4-1 | 單元測試 | 29 條（analytics.js） |
| A4-2 | UI 煙霧測試進 `npm test` | `test/ui.smoke.test.js`（headless Chrome/Edge，找不到則 skip） |
| A4-3 | 儀表板 README | `README.md` |
| A4-4 | 英文語系時間戳 | 匯出 HTML 報告時間戳依所選語系（`en-US` / `zh-TW`） |
| A4-5 | >10 萬點效能 | `analytics-worker.js` Web Worker（解析／KPI／行程切分移出主執行緒，>300 KB 文字啟用、Worker 不可用時自動 fallback 同步）＋ `analytics.analyze()` 共用函式＋ 2 個測試（含 12 萬列效能） |
| A4-6 | 線上地圖底圖 | GPS 軌跡圖可勾選「顯示地圖底圖（OSM，需網路）」：`osmTilesPlugin`（Chart.js plugin，依目前縮放計算 z/x/y 並畫 tile，tile 快取、失敗靜默） |
| A4-7 | 加油紀錄油耗 | `parseFuelLog()`（App `fuel_log.json` 或 CSV）、`fuelEconomyFromLog()`（滿油箱區間 L/100km，對齊 App `FuelLogStore.compute`）＋ 2 個測試＋ UI 匯入卡片 |

## 剩餘（未完成）

| 順序 | 項目 | 說明 | 估時 |
|---|---|---|---|
| 1 | 離線地圖圖資 | 目前已支援**線上 OSM 底圖**（`#map-tiles` 勾選，需網路）；離線 MBTiles／向量圖資仍需圖資來源 | 4 h+ |
| 1 | 地圖底圖 | 目前只畫 lat/lng 折線；需離線圖資（如 MBTiles / 內嵌向量）或線上決策 | 4 h+ |
| 2 | 加油紀錄／滿油箱油耗 | README 的另一模組，需獨立資料來源（與行程 CSV 不同） | 4 h+ |

## 其他專案（D:\SDK\Pongee，先前工作，未動）
| 項目 | 狀態 |
|---|---|
| `clsAccu.Cipher` / `DoXor` 密碼混淆 | 已定位方法區塊與 `)(*&^%$#` 金鑰，未還原 |
| `msvbvm60.dll` 反編譯 | 3 次失敗，僅 635 匯出表 |
| 38 個巨型函式 | 只有 objdump 反組譯 |
