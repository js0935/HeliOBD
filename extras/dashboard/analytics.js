/*
 * HeliOBD 數據分析核心（純 JS，瀏覽器與 Node 皆可用）。
 * 提供：CSV 解析、KPI 彙總、互動篩選、時間分桶、格式化。
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) {
    module.exports = factory();
  } else {
    root.HelioAnalytics = factory();
  }
})(typeof self !== 'undefined' ? self : this, function () {
  'use strict';

  const DAY_MS = 86400000;

  const COLUMNS = [
    'time', 'rpm', 'speed', 'coolant', 'voltage', 'maf', 'fuelRate', 'torqueNm',
    'fuelTrim', 'afr', 'map', 'timingAdvance', 'throttle', 'fuelLevel',
    'moduleVoltage', 'lat', 'lng',
  ];

  function toNumber(raw) {
    if (raw === undefined || raw === null) return null;
    const s = String(raw).trim();
    if (s === '') return null;
    const n = Number(s);
    return Number.isFinite(n) ? n : null;
  }

  /** 解析 HeliOBD 行程 CSV（TripRecorder.toCsv 格式） */
  function parseCsv(text) {
    if (typeof text !== 'string' || text.trim() === '') return [];
    const lines = text.replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n');
    const header = lines[0].split(',').map((h) => h.trim());
    const index = {};
    header.forEach((name, i) => { index[name] = i; });
    const out = [];
    for (let i = 1; i < lines.length; i++) {
      const line = lines[i];
      if (line.trim() === '') continue;
      const cells = line.split(',');
      const row = {};
      for (const col of COLUMNS) {
        const idx = index[col];
        row[col] = idx === undefined ? null : toNumber(cells[idx]);
      }
      if (row.time === null) continue;
      out.push(row);
    }
    out.sort((a, b) => a.time - b.time);
    return out;
  }

  /** 解析 JSON 陣列（相容 HeliOBD 樣本 JSON 或純陣列） */
  function parseJson(text) {
    let data;
    try {
      data = JSON.parse(text);
    } catch {
      return [];
    }
    if (data && Array.isArray(data.samplesArr)) data = data.samplesArr;
    if (!Array.isArray(data)) return [];
    const out = [];
    for (const item of data) {
      if (!item || typeof item !== 'object') continue;
      const row = {};
      for (const col of COLUMNS) row[col] = toNumber(item[col]);
      if (row.time === null) continue;
      out.push(row);
    }
    out.sort((a, b) => a.time - b.time);
    return out;
  }

  /** 自動判別 CSV 或 JSON */
  function parseData(text) {
    const trimmed = String(text || '').trim();
    if (trimmed.startsWith('[') || trimmed.startsWith('{')) return parseJson(trimmed);
    return parseCsv(trimmed);
  }

  function values(samples, key) {
    return samples.map((s) => s[key]).filter((v) => typeof v === 'number' && Number.isFinite(v));
  }

  function mean(list) {
    if (list.length === 0) return 0;
    return list.reduce((a, b) => a + b, 0) / list.length;
  }

  /** 彙總關鍵指標 */
  function summarize(samples) {
    if (!samples || samples.length === 0) {
      return {
        sampleCount: 0, durationSec: 0, distanceKm: 0, maxSpeed: 0, avgSpeed: 0,
        maxRpm: 0, avgRpm: 0, avgCoolant: 0, avgVoltage: 0, avgFuelRate: 0,
        idleRatio: 0, maxTorque: 0, avgAfr: 0,
      };
    }
    const speeds = values(samples, 'speed');
    const rpms = values(samples, 'rpm');
    const coolants = values(samples, 'coolant');
    const voltages = values(samples, 'voltage');
    const fuelRates = values(samples, 'fuelRate');
    const torques = values(samples, 'torqueNm');
    const afrs = values(samples, 'afr');

    let distanceKm = 0;
    for (let i = 1; i < samples.length; i++) {
      const dt = (samples[i].time - samples[i - 1].time) / 1000;
      const speed = samples[i].speed;
      if (speed !== null && dt > 0 && dt < 5) {
        distanceKm += (speed / 3.6) * dt / 1000;
      }
    }
    const durationSec = samples.length > 1
      ? Math.max(0, (samples[samples.length - 1].time - samples[0].time) / 1000)
      : 0;
    const idleCount = speeds.filter((v) => v === 0).length;

    return {
      sampleCount: samples.length,
      durationSec,
      distanceKm,
      maxSpeed: speeds.length ? Math.max(...speeds) : 0,
      avgSpeed: mean(speeds),
      maxRpm: rpms.length ? Math.max(...rpms) : 0,
      avgRpm: mean(rpms),
      avgCoolant: mean(coolants),
      avgVoltage: mean(voltages),
      avgFuelRate: mean(fuelRates),
      idleRatio: speeds.length ? idleCount / speeds.length : 0,
      maxTorque: torques.length ? Math.max(...torques) : 0,
      avgAfr: mean(afrs),
    };
  }

  /**
   * 互動篩選：
   *  - minSpeed / maxSpeed / minRpm / maxRpm：null 或 undefined 表示不限制
   *  - rangeSec：只保留最後 N 秒（相對最後一筆樣本時間）；<=0 表示全部
   */
  function filterSamples(samples, opts = {}) {
    if (!samples || samples.length === 0) return [];
    const { minSpeed, maxSpeed, minRpm, maxRpm, rangeSec } = opts;
    let cutoff = -Infinity;
    if (typeof rangeSec === 'number' && rangeSec > 0) {
      cutoff = samples[samples.length - 1].time - rangeSec * 1000;
    }
    return samples.filter((s) => {
      if (s.time < cutoff) return false;
      if (typeof minSpeed === 'number' && (s.speed === null || s.speed < minSpeed)) return false;
      if (typeof maxSpeed === 'number' && (s.speed === null || s.speed > maxSpeed)) return false;
      if (typeof minRpm === 'number' && (s.rpm === null || s.rpm < minRpm)) return false;
      if (typeof maxRpm === 'number' && (s.rpm === null || s.rpm > maxRpm)) return false;
      return true;
    });
  }

  /**
   * 時間分桶：
   *  - 時間跨度 >= 1 天 → 依 UTC 日分組
   *  - 否則平均切成最多 bucketCount 桶
   * 每桶：{ startMs, label, sampleCount, distanceKm, avgSpeed, maxSpeed }
   */
  function buckets(samples, bucketCount = 8) {
    if (!samples || samples.length === 0) return [];
    const first = samples[0].time;
    const last = samples[samples.length - 1].time;
    const span = last - first;
    const out = [];

    if (span >= DAY_MS) {
      const map = new Map();
      for (const s of samples) {
        const day = Math.floor(s.time / DAY_MS) * DAY_MS;
        if (!map.has(day)) map.set(day, []);
        map.get(day).push(s);
      }
      const days = [...map.keys()].sort((a, b) => a - b);
      for (const day of days) {
        const list = map.get(day);
        const speeds = values(list, 'speed');
        const d = new Date(day);
        out.push({
          startMs: day,
          label: `${d.getUTCMonth() + 1}/${d.getUTCDate()}`,
          sampleCount: list.length,
          distanceKm: distanceOf(list),
          avgSpeed: mean(speeds),
          maxSpeed: speeds.length ? Math.max(...speeds) : 0,
        });
      }
      return out;
    }

    const n = Math.max(1, Math.min(bucketCount, samples.length));
    const bucketMs = Math.max(1, span / n);
    for (let b = 0; b < n; b++) {
      const start = first + b * bucketMs;
      const end = b === n - 1 ? last + 1 : start + bucketMs;
      const list = samples.filter((s) => s.time >= start && s.time < end);
      if (list.length === 0) continue;
      const speeds = values(list, 'speed');
      out.push({
        startMs: start,
        label: `${Math.floor((start - first) / 1000)}s`,
        sampleCount: list.length,
        distanceKm: distanceOf(list),
        avgSpeed: mean(speeds),
        maxSpeed: speeds.length ? Math.max(...speeds) : 0,
      });
    }
    return out;
  }

  function distanceOf(list) {
    let km = 0;
    for (let i = 1; i < list.length; i++) {
      const dt = (list[i].time - list[i - 1].time) / 1000;
      const speed = list[i].speed;
      if (speed !== null && dt > 0 && dt < 5) km += (speed / 3.6) * dt / 1000;
    }
    return km;
  }

  /** 匯出 KPI 摘要 CSV */
  function summaryCsv(samples) {
    const k = summarize(samples);
    const rows = [
      ['metric', 'value'],
      ['sampleCount', k.sampleCount],
      ['durationSec', k.durationSec],
      ['distanceKm', Number(k.distanceKm.toFixed(3))],
      ['maxSpeed', k.maxSpeed],
      ['avgSpeed', Number(k.avgSpeed.toFixed(2))],
      ['maxRpm', k.maxRpm],
      ['avgRpm', Number(k.avgRpm.toFixed(1))],
      ['avgCoolant', Number(k.avgCoolant.toFixed(1))],
      ['avgVoltage', Number(k.avgVoltage.toFixed(2))],
      ['avgFuelRate', Number(k.avgFuelRate.toFixed(2))],
      ['idleRatio', Number(k.idleRatio.toFixed(3))],
      ['maxTorque', k.maxTorque],
      ['avgAfr', Number(k.avgAfr.toFixed(2))],
    ];
    return rows.map((r) => r.join(',')).join('\n');
  }

  /** 匯出時間分桶 CSV */
  function bucketsCsv(buckets) {
    const rows = [['label', 'startMs', 'sampleCount', 'distanceKm', 'avgSpeed', 'maxSpeed']];
    for (const b of buckets || []) {
      rows.push([
        b.label,
        b.startMs,
        b.sampleCount,
        Number(b.distanceKm.toFixed(3)),
        Number(b.avgSpeed.toFixed(2)),
        b.maxSpeed,
      ]);
    }
    return rows.map((r) => r.join(',')).join('\n');
  }

  /** 組合摘要與分桶 CSV（供儀表板下載） */
  function exportCsvText(samples, bucketCount = 10) {
    const filtered = samples || [];
    return [
      '# HeliOBD summary',
      summaryCsv(filtered),
      '',
      '# buckets',
      bucketsCsv(buckets(filtered, bucketCount)),
      '',
    ].join('\n');
  }

  function formatDuration(totalSec) {
    const s = Math.max(0, Math.floor(totalSec || 0));
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const sec = s % 60;
    const pad = (x) => String(x).padStart(2, '0');
    return h > 0 ? `${h}:${pad(m)}:${pad(sec)}` : `${m}:${pad(sec)}`;
  }

  function formatNumber(value, digits = 1) {
    if (typeof value !== 'number' || !Number.isFinite(value)) return '—';
    return value.toFixed(digits);
  }

  return {
    DAY_MS,
    COLUMNS,
    parseCsv,
    parseJson,
    parseData,
    summarize,
    filterSamples,
    buckets,
    formatDuration,
    formatNumber,
    summaryCsv,
    bucketsCsv,
    exportCsvText,
  };
});
