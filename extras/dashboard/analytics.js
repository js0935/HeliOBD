/*
 * HeliOBD 數據分析核心（純 JS，瀏覽器與 Node 皆可用）。
 * 提供：CSV 解析、KPI 彙總、行程切分、油耗、互動篩選、時間分桶、降採樣、格式化。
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
  const DEFAULT_TRIP_GAP_MS = 5 * 60 * 1000;

  const COLUMNS = [
    'time', 'rpm', 'speed', 'coolant', 'voltage', 'maf', 'fuelRate', 'torqueNm',
    'fuelTrim', 'afr', 'map', 'timingAdvance', 'throttle', 'fuelLevel',
    'moduleVoltage', 'lat', 'lng',
  ];
  const TEXT_COLUMNS = ['vehicle'];

  function toNumber(raw) {
    if (raw === undefined || raw === null) return null;
    const s = String(raw).trim();
    if (s === '') return null;
    const n = Number(s);
    return Number.isFinite(n) ? n : null;
  }

  function toText(raw) {
    if (raw === undefined || raw === null) return null;
    const s = String(raw).trim();
    return s === '' ? null : s;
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
      for (const col of TEXT_COLUMNS) {
        const idx = index[col];
        row[col] = idx === undefined ? null : toText(cells[idx]);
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
      for (const col of TEXT_COLUMNS) row[col] = toText(item[col]);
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

  function distanceOf(list) {
    let km = 0;
    for (let i = 1; i < list.length; i++) {
      const dt = (list[i].time - list[i - 1].time) / 1000;
      const speed = list[i].speed;
      if (speed !== null && typeof speed === 'number' && dt > 0 && dt < 5) km += (speed / 3.6) * dt / 1000;
    }
    return km;
  }

  function fuelOf(list) {
    let liters = 0;
    for (let i = 1; i < list.length; i++) {
      const dt = (list[i].time - list[i - 1].time) / 1000;
      const rate = list[i].fuelRate;
      if (rate !== null && typeof rate === 'number' && dt > 0 && dt < 5) liters += rate * dt / 3600;
    }
    return liters;
  }

  /** 油耗：總油量（L）、里程（km）、L/100km（里程過小時回 0） */
  function fuelEconomy(samples) {
    const list = samples || [];
    const liters = fuelOf(list);
    const distanceKm = distanceOf(list);
    return {
      liters,
      distanceKm,
      lPer100km: distanceKm > 0.001 ? (liters / distanceKm) * 100 : 0,
    };
  }

  /**
   * 行程切分：
   *  - 與前一筆時間差 > gapMs（預設 5 分鐘）→ 新行程
   *  - 連續靜止（speed === 0）達 idleMs（預設 5 分鐘）後又開始移動 → 新行程
   */
  function detectTrips(samples, gapMs = DEFAULT_TRIP_GAP_MS, idleMs = DEFAULT_TRIP_GAP_MS) {
    if (!samples || samples.length === 0) return [];
    const out = [];
    let start = 0;
    let idleStart = null;
    for (let i = 1; i <= samples.length; i++) {
      if (i === samples.length) {
        out.push({
          index: out.length + 1, from: start, to: i - 1,
          startMs: samples[start].time, endMs: samples[i - 1].time, sampleCount: i - start,
        });
        break;
      }
      const s = samples[i];
      const prev = samples[i - 1];
      const gap = s.time - prev.time;
      let split = gap > gapMs;
      if (!split && idleMs > 0) {
        if (s.speed === 0) {
          if (idleStart === null) idleStart = s.time;
        } else {
          if (idleStart !== null && s.time - idleStart >= idleMs) split = true;
          idleStart = null;
        }
      }
      if (split) {
        out.push({
          index: out.length + 1, from: start, to: i - 1,
          startMs: samples[start].time, endMs: samples[i - 1].time, sampleCount: i - start,
        });
        start = i;
        idleStart = null;
      }
    }
    return out;
  }

  function tripSlice(samples, trip) {
    if (!samples || !trip) return [];
    return samples.slice(trip.from, trip.to + 1);
  }

  /** 降採樣：等距抽樣，保留首尾點（用於大檔繪圖） */
  function downsample(samples, maxPoints = 2000) {
    if (!samples || samples.length <= maxPoints) return samples || [];
    const step = samples.length / maxPoints;
    const out = [];
    for (let i = 0; i < maxPoints; i++) out.push(samples[Math.min(samples.length - 1, Math.floor(i * step))]);
    out.push(samples[samples.length - 1]);
    return out;
  }

  /** 彙總關鍵指標 */
  function summarize(samples) {
    if (!samples || samples.length === 0) {
      return {
        sampleCount: 0, durationSec: 0, distanceKm: 0, maxSpeed: 0, avgSpeed: 0,
        maxRpm: 0, avgRpm: 0, avgCoolant: 0, avgVoltage: 0, avgFuelRate: 0,
        idleRatio: 0, maxTorque: 0, avgAfr: 0, liters: 0, lPer100km: 0,
      };
    }
    const speeds = values(samples, 'speed');
    const rpms = values(samples, 'rpm');
    const coolants = values(samples, 'coolant');
    const voltages = values(samples, 'voltage');
    const fuelRates = values(samples, 'fuelRate');
    const torques = values(samples, 'torqueNm');
    const afrs = values(samples, 'afr');

    const distanceKm = distanceOf(samples);
    const liters = fuelOf(samples);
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
      liters,
      lPer100km: distanceKm > 0.001 ? (liters / distanceKm) * 100 : 0,
    };
  }

  /**
   * 互動篩選：
   *  - minSpeed / maxSpeed / minRpm / maxRpm：null 或 undefined 表示不限制
   *  - rangeSec：只保留最後 N 秒（相對最後一筆樣本時間）；<=0 表示全部
   *  - fromMs / toMs：絕對時間範圍（含端點）
   *  - vehicle：只保留指定車輛
   */
  function filterSamples(samples, opts = {}) {
    if (!samples || samples.length === 0) return [];
    const { minSpeed, maxSpeed, minRpm, maxRpm, rangeSec, fromMs, toMs, vehicle } = opts;
    let cutoff = -Infinity;
    if (typeof rangeSec === 'number' && rangeSec > 0) {
      cutoff = samples[samples.length - 1].time - rangeSec * 1000;
    }
    return samples.filter((s) => {
      if (s.time < cutoff) return false;
      if (typeof fromMs === 'number' && s.time < fromMs) return false;
      if (typeof toMs === 'number' && s.time > toMs) return false;
      if (vehicle && s.vehicle !== vehicle) return false;
      if (typeof minSpeed === 'number' && (s.speed === null || s.speed < minSpeed)) return false;
      if (typeof maxSpeed === 'number' && (s.speed === null || s.speed > maxSpeed)) return false;
      if (typeof minRpm === 'number' && (s.rpm === null || s.rpm < minRpm)) return false;
      if (typeof maxRpm === 'number' && (s.rpm === null || s.rpm > maxRpm)) return false;
      return true;
    });
  }

  /** 所有車輛名稱（去重、排序） */
  function vehiclesOf(samples) {
    const set = new Set();
    for (const s of samples || []) if (s.vehicle) set.add(s.vehicle);
    return [...set].sort();
  }

  /**
   * 時間分桶：
   *  - 時間跨度 >= 1 天 → 依 UTC 日分組
   *  - 否則平均切成最多 bucketCount 桶
   * 每桶：{ startMs, label, sampleCount, distanceKm, avgSpeed, maxSpeed, liters, lPer100km }
   */
  function buckets(samples, bucketCount = 8) {
    if (!samples || samples.length === 0) return [];
    const first = samples[0].time;
    const last = samples[samples.length - 1].time;
    const span = last - first;
    const out = [];

    const pushBucket = (startMs, label, list) => {
      const speeds = values(list, 'speed');
      const km = distanceOf(list);
      const liters = fuelOf(list);
      out.push({
        startMs,
        label,
        sampleCount: list.length,
        distanceKm: km,
        avgSpeed: mean(speeds),
        maxSpeed: speeds.length ? Math.max(...speeds) : 0,
        liters,
        lPer100km: km > 0.001 ? (liters / km) * 100 : 0,
      });
    };

    if (span >= DAY_MS) {
      const map = new Map();
      for (const s of samples) {
        const day = Math.floor(s.time / DAY_MS) * DAY_MS;
        if (!map.has(day)) map.set(day, []);
        map.get(day).push(s);
      }
      const days = [...map.keys()].sort((a, b) => a - b);
      for (const day of days) {
        const d = new Date(day);
        pushBucket(day, `${d.getUTCMonth() + 1}/${d.getUTCDate()}`, map.get(day));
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
      pushBucket(start, `${Math.floor((start - first) / 1000)}s`, list);
    }
    return out;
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
      ['liters', Number(k.liters.toFixed(3))],
      ['lPer100km', Number(k.lPer100km.toFixed(2))],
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

  /** 完整樣本 CSV（所有欄位） */
  function exportFullCsv(samples) {
    const cols = COLUMNS.concat(TEXT_COLUMNS);
    const lines = [cols.join(',')];
    for (const s of samples || []) {
      lines.push(cols.map((c) => {
        const v = s[c];
        if (v === null || v === undefined) return '';
        return String(v);
      }).join(','));
    }
    return lines.join('\n') + '\n';
  }

  function exportJsonText(samples) {
    return JSON.stringify(samples || [], null, 1);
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

  /** 一次完成「解析＋KPI＋行程切分」（供 Web Worker 與同步 fallback 共用） */
  function analyze(text, opts = {}) {
    const samples = parseData(text);
    const kpi = summarize(samples);
    const trips = detectTrips(samples, opts.tripGapMs, opts.idleMs);
    return { samples, kpi, trips };
  }

  /** 解析 App 匯出的加油紀錄：fuel_log.json（[{id,ts,odo,liters,price,full,note}]）或 CSV（ts,odo,liters,price,full） */
  function parseFuelLog(text) {
    if (typeof text !== 'string' || text.trim() === '') return [];
    const trimmed = text.trim();
    let rows = [];
    if (trimmed.startsWith('[') || trimmed.startsWith('{')) {
      const arr = JSON.parse(trimmed);
      rows = Array.isArray(arr) ? arr : [arr];
    } else {
      const lines = trimmed.split(/\r?\n/).filter((l) => l.trim() !== '');
      const header = lines[0].split(',').map((h) => h.trim().toLowerCase());
      const idx = (name) => header.indexOf(name);
      const iTs = idx('ts') >= 0 ? idx('ts') : idx('time');
      const iOdo = idx('odo') >= 0 ? idx('odo') : idx('odokm');
      const iLiters = idx('liters');
      const iPrice = idx('price') >= 0 ? idx('price') : idx('priceperl');
      const iFull = idx('full');
      for (let i = 1; i < lines.length; i++) {
        const c = lines[i].split(',');
        rows.push({
          ts: Number(c[iTs]), odo: Number(c[iOdo]), liters: Number(c[iLiters]),
          price: iPrice >= 0 ? Number(c[iPrice]) : 0,
          full: iFull >= 0 ? !/^(false|0|no)$/i.test((c[iFull] || '').trim()) : true,
        });
      }
    }
    return rows
      .map((r) => ({
        ts: Number(r.ts), odo: Number(r.odo), liters: Number(r.liters),
        price: Number(r.price) || 0, full: r.full === undefined ? true : Boolean(r.full),
        note: typeof r.note === 'string' ? r.note : '',
      }))
      .filter((r) => Number.isFinite(r.ts) && Number.isFinite(r.odo) && Number.isFinite(r.liters));
  }

  /** 滿油箱區間油耗（L/100km）：對齊 App FuelLogStore.compute 的算法 */
  function fuelEconomyFromLog(records) {
    const sorted = records.slice().sort((a, b) => (a.ts - b.ts) || (a.odo - b.odo));
    const series = [];
    let lastFullOdo = null;
    let pendingLiters = 0;
    let totalLiters = 0;
    let totalKm = 0;
    for (const r of sorted) {
      if (r.liters <= 0 || r.odo <= 0) continue;
      if (r.full) {
        if (lastFullOdo !== null) {
          pendingLiters += r.liters;
          const km = r.odo - lastFullOdo;
          if (km > 0) {
            series.push({ ts: r.ts, l100: (pendingLiters / km) * 100 });
            totalLiters += pendingLiters;
            totalKm += km;
          }
          pendingLiters = 0;
        }
        lastFullOdo = r.odo;
      } else if (lastFullOdo !== null) {
        pendingLiters += r.liters;
      }
    }
    return { series, totalLiters, totalKm, averageL100: totalKm > 0 ? (totalLiters / totalKm) * 100 : null };
  }

  return {
    DAY_MS,
    DEFAULT_TRIP_GAP_MS,
    COLUMNS,
    TEXT_COLUMNS,
    parseCsv,
    parseJson,
    parseData,
    analyze,
    parseFuelLog,
    fuelEconomyFromLog,
    summarize,
    fuelEconomy,
    detectTrips,
    tripSlice,
    downsample,
    filterSamples,
    vehiclesOf,
    buckets,
    distanceOf,
    fuelOf,
    formatDuration,
    formatNumber,
    summaryCsv,
    bucketsCsv,
    exportCsvText,
    exportFullCsv,
    exportJsonText,
  };
});
