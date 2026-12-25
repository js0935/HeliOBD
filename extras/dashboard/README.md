# HeliOBD 數據分析儀表板（Web / PWA）

純前端、離線可用的行程數據分析儀表板。輸入 HeliOBD 匯出的 CSV 或 JSON，輸出 KPI、互動圖表與多種匯出。

## 快速開始

直接用瀏覽器開啟 `index.html`（建議以本機 HTTP 伺服器提供，Service Worker 才能註冊）：

```powershell
cd D:\Work\dashboard
python -m http.server 8080
# http://localhost:8080/index.html
```

按「載入範例資料」即可看到 3 天 × 3 趟的示範資料；或「匯入 CSV / JSON」（可多選）／直接把檔案拖進頁面。

## 功能

| 分類 | 內容 |
|---|---|
| 匯入 | CSV（`TripRecorder.toCsv` 欄位）、JSON 陣列或 `{samplesArr:[...]}`；多檔自動合併、依時間排序；支援 `vehicle` 文字欄 |
| 篩選 | 時間範圍（全部 / 60、300、600 秒 / 7、30、90 天 / 自訂起訖日期）、行程、車輛、速度上下限、轉速上下限 |
| KPI | 樣本數、行程數、時長、行駛距離、平均/最高速度、平均/最高轉速、平均水溫、平均電壓、怠速比例、平均油耗率、平均油耗 L/100km、平均空燃比 |
| 圖表 | Chart.js 4：速度/轉速雙軸折線（空窗斷線）、分桶長條（里程 / 油耗 / 平均速度可切）、速度分布直方圖、GPS 軌跡（lat/lng 自動縮放）、行程比較正規化疊圖 |
| 互動 | 滾輪縮放、拖曳平移、雙指縮放、重設縮放、圖例切換、tooltip；鍵盤：←→ 平移、+/- 縮放、0/Home 重設 |
| 行程 | 以「與前一筆間隔 > 5 分鐘」或「連續靜止 ≥ 5 分鐘後再移動」切分行程；行程下拉可只看某一趟；A/B 比較表（含差值 B−A） |
| 表格 | 點欄位標題排序、分頁（每頁 50 列）、顯示目前範圍 |
| 匯出 | 摘要 CSV（KPI + 分桶）、完整樣本 CSV、JSON、圖表 PNG（多圖合併）、HTML 行車報告（KPI + 行程 + 分桶） |
| 其他 | 深/淺色主題、繁中/英文切換、狀態保存（localStorage）、PWA 安裝提示、離線快取（`sw.js` v5） |

## 檔案結構

```
index.html            主頁面（UI + 圖表設定）
analytics.js          純 JS 分析核心（瀏覽器 / Node 皆可用）
vendor/               chart.umd.min.js (Chart.js 4.4.1)、chartjs-plugin-zoom.min.js (2.0.1)
sw.js                 Service Worker（快取 v5）
manifest.webmanifest  PWA manifest
test/analytics.test.js 28 條單元測試
ROADMAP.md            未完成功能與順序表
```

## analytics.js API

| 函式 | 說明 |
|---|---|
| `parseCsv` / `parseJson` / `parseData` | 解析，回傳依 `time` 排序的樣本陣列（缺值為 `null`，`vehicle` 為字串） |
| `summarize(samples)` | KPI 彙總（含 `liters`、`lPer100km`） |
| `fuelEconomy(samples)` | `{ liters, distanceKm, lPer100km }` |
| `detectTrips(samples, gapMs=300000)` | 行程切分，回傳 `{ index, from, to, startMs, endMs, sampleCount }[]` |
| `tripSlice(samples, trip)` | 取單趟樣本 |
| `filterSamples(samples, opts)` | `{ minSpeed, maxSpeed, minRpm, maxRpm, rangeSec, fromMs, toMs, vehicle }` |
| `vehiclesOf(samples)` | 車輛名稱清單 |
| `buckets(samples, n)` | 分桶（≥1 天依 UTC 日，否則等分），含 `distanceKm`、`avgSpeed`、`maxSpeed`、`liters`、`lPer100km` |
| `downsample(samples, maxPoints)` | 等距抽樣（保留首尾），大檔繪圖用 |
| `summaryCsv` / `bucketsCsv` / `exportCsvText` / `exportFullCsv` / `exportJsonText` | 匯出文字 |
| `formatDuration` / `formatNumber` | 格式化 |

## 測試

```powershell
cd D:\Work\dashboard
node --test          # 30 tests（29 analytics + 1 headless UI smoke）
```

UI 煙霧測試（`test/ui.smoke.test.js`）會自動尋找 Chrome/Edge，找不到就 skip；可用 `CHROME_PATH` 指定路徑。

## 已知限制

- 油耗以 `fuelRate (L/h) × dt` 積分；若來源沒有 `fuelRate` 則 L/100km 為 0。
- GPS 軌跡僅以 lat/lng 等比例繪製，沒有圖資底圖與座標投影。
- 大型檔案（>10 萬點）僅折線/軌跡做 2000 點降採樣，KPI 仍用全量計算。

## 效能

- 大檔案（約 >2 萬列 / 300 KB 文字）由 `analytics-worker.js`（Web Worker）在背景執行緒解析 CSV、計算 KPI 與行程切分，主執行緒只更新畫面；Worker 不可用時自動退回同步路徑。
- `analytics.analyze(text)` 是 Worker 與同步路徑共用的「解析＋KPI＋行程切分」函式。
