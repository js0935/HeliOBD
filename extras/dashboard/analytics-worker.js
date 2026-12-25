/*
 * HeliOBD 儀表板 Web Worker：
 * 把 CSV 解析、KPI 彙總、行程切分移到背景執行緒，避免 10 萬點以上檔案卡住主執行緒。
 * 訊息協定：
 *   收到 { id, text, opts? }
 *   回傳 { id, type: 'progress', pct } | { id, type: 'done', samples, kpi, trips } | { id, type: 'error', message }
 */
importScripts('analytics.js');

self.onmessage = (event) => {
  const msg = event.data || {};
  const id = msg.id;
  try {
    const A = self.HelioAnalytics;
    self.postMessage({ id, type: 'progress', pct: 10 });
    const samples = A.parseData(String(msg.text || ''));
    self.postMessage({ id, type: 'progress', pct: 60, count: samples.length });
    const kpi = A.summarize(samples);
    const trips = A.detectTrips(samples, msg.opts && msg.opts.tripGapMs, msg.opts && msg.opts.idleMs);
    self.postMessage({ id, type: 'done', samples, kpi, trips });
  } catch (err) {
    self.postMessage({ id, type: 'error', message: String((err && err.message) || err) });
  }
};
