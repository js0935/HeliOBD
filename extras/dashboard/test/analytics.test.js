'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const A = require('../analytics');

const HEADER = 'time,rpm,speed,coolant,voltage,maf,fuelRate,torqueNm,fuelTrim,afr,map,timingAdvance,throttle,fuelLevel,moduleVoltage,lat,lng';

function row(time, rpm, speed, extra = '') {
  return `${time},${rpm},${speed},88,14.2,12.5,4.2,110.0,1.5,14.7,45,10.0,30,50,13.8,25.0,121.5${extra}`;
}

test('parseCsv parses header and rows', () => {
  const csv = [HEADER, row(1000, 2000, 60), row(2000, 2500, 70)].join('\n');
  const samples = A.parseCsv(csv);
  assert.equal(samples.length, 2);
  assert.equal(samples[0].time, 1000);
  assert.equal(samples[0].rpm, 2000);
  assert.equal(samples[0].speed, 60);
  assert.equal(samples[0].voltage, 14.2);
  assert.equal(samples[1].speed, 70);
});

test('parseCsv handles empty fields as null', () => {
  const fields = [1000, 2000, 60, 88, ...Array(11).fill(''), 0, 0];
  const csv = [HEADER, fields.join(',')].join('\n');
  const samples = A.parseCsv(csv);
  assert.equal(samples.length, 1);
  assert.equal(samples[0].voltage, null);
  assert.equal(samples[0].fuelRate, null);
  assert.equal(samples[0].lat, 0);
});

test('parseCsv handles CRLF and blank lines and sorts by time', () => {
  const csv = [HEADER, row(3000, 3000, 80), '', row(1000, 2000, 60), row(2000, 2500, 70)].join('\r\n');
  const samples = A.parseCsv(csv);
  assert.deepEqual(samples.map((s) => s.time), [1000, 2000, 3000]);
});

test('parseCsv returns empty for empty or invalid input', () => {
  assert.deepEqual(A.parseCsv(''), []);
  assert.deepEqual(A.parseCsv(null), []);
});

test('parseJson supports array and samplesArr wrapper', () => {
  const arr = [{ time: 1, rpm: 1000, speed: 30 }, { time: 2, rpm: 1500, speed: 40 }];
  assert.equal(A.parseJson(JSON.stringify(arr)).length, 2);
  assert.equal(A.parseJson(JSON.stringify({ samplesArr: arr })).length, 2);
  assert.equal(A.parseJson(JSON.stringify({ samplesArr: arr }))[1].speed, 40);
});

test('parseData auto-detects CSV vs JSON', () => {
  const csv = [HEADER, row(1000, 2000, 60)].join('\n');
  assert.equal(A.parseData(csv).length, 1);
  const json = JSON.stringify([{ time: 1, speed: 10 }]);
  assert.equal(A.parseData(json).length, 1);
});

test('summarize computes KPIs for known samples', () => {
  const samples = [
    { time: 0, rpm: 1000, speed: 0, coolant: 80, voltage: 14.0, fuelRate: 2.0, torqueNm: 50, afr: 14.7 },
    { time: 1000, rpm: 2000, speed: 36, coolant: 90, voltage: 14.2, fuelRate: 4.0, torqueNm: 100, afr: 14.7 },
    { time: 2000, rpm: 3000, speed: 72, coolant: 100, voltage: 14.4, fuelRate: 6.0, torqueNm: 150, afr: 14.7 },
  ];
  const k = A.summarize(samples);
  assert.equal(k.sampleCount, 3);
  assert.equal(k.durationSec, 2);
  // 36 km/h * 1s = 10m, 72 km/h * 1s = 20m -> 30m = 0.03km
  assert.ok(Math.abs(k.distanceKm - 0.03) < 1e-9);
  assert.equal(k.maxSpeed, 72);
  assert.equal(k.avgSpeed, 36);
  assert.equal(k.maxRpm, 3000);
  assert.equal(k.avgRpm, 2000);
  assert.equal(k.avgCoolant, 90);
  assert.ok(Math.abs(k.avgVoltage - 14.2) < 1e-9);
  assert.equal(k.avgFuelRate, 4);
  assert.equal(k.idleRatio, 1 / 3);
  assert.equal(k.maxTorque, 150);
  assert.ok(Math.abs(k.avgAfr - 14.7) < 1e-9);
});

test('summarize returns zeros for empty list', () => {
  const k = A.summarize([]);
  assert.equal(k.sampleCount, 0);
  assert.equal(k.distanceKm, 0);
  assert.equal(k.avgSpeed, 0);
  assert.equal(k.idleRatio, 0);
});

test('filterSamples filters by speed and rpm bounds', () => {
  const samples = [
    { time: 0, rpm: 800, speed: 0 },
    { time: 1000, rpm: 2000, speed: 40 },
    { time: 2000, rpm: 4000, speed: 80 },
  ];
  assert.equal(A.filterSamples(samples, {}).length, 3);
  assert.equal(A.filterSamples(samples, { minSpeed: 30 }).length, 2);
  assert.equal(A.filterSamples(samples, { maxSpeed: 50 }).length, 2);
  assert.equal(A.filterSamples(samples, { minSpeed: 30, maxSpeed: 50 }).length, 1);
  assert.equal(A.filterSamples(samples, { minRpm: 2000 }).length, 2);
  assert.equal(A.filterSamples(samples, { maxRpm: 2000 }).length, 2);
  assert.equal(A.filterSamples(samples, { minSpeed: 30, maxRpm: 3000 }).length, 1);
});

test('filterSamples filters by relative time range', () => {
  const samples = [
    { time: 0, rpm: 1000, speed: 10 },
    { time: 60000, rpm: 1000, speed: 10 },
    { time: 120000, rpm: 1000, speed: 10 },
  ];
  assert.equal(A.filterSamples(samples, { rangeSec: 60 }).length, 2);
  assert.equal(A.filterSamples(samples, { rangeSec: 0 }).length, 3);
});

test('buckets groups by day when span is at least one day', () => {
  const day = A.DAY_MS;
  const samples = [
    { time: day * 100 + 1000, speed: 36 },
    { time: day * 100 + 2000, speed: 36 },
    { time: day * 101 + 1000, speed: 72 },
  ];
  const b = A.buckets(samples);
  assert.equal(b.length, 2);
  assert.equal(b[0].sampleCount, 2);
  assert.equal(b[1].sampleCount, 1);
  assert.ok(b[0].distanceKm > 0);
  assert.equal(b[1].maxSpeed, 72);
});

test('buckets splits short spans into equal time buckets', () => {
  const samples = [];
  for (let i = 0; i < 20; i++) samples.push({ time: i * 1000, rpm: 1000, speed: 36 });
  const b = A.buckets(samples, 4);
  assert.equal(b.length, 4);
  assert.equal(b.reduce((n, x) => n + x.sampleCount, 0), 20);
  assert.equal(b[0].label, '0s');
});

test('buckets returns empty for empty input', () => {
  assert.deepEqual(A.buckets([]), []);
});

test('formatDuration formats seconds', () => {
  assert.equal(A.formatDuration(0), '0:00');
  assert.equal(A.formatDuration(59), '0:59');
  assert.equal(A.formatDuration(60), '1:00');
  assert.equal(A.formatDuration(3600), '1:00:00');
  assert.equal(A.formatDuration(3661), '1:01:01');
  assert.equal(A.formatDuration(-5), '0:00');
});

test('formatNumber handles invalid values', () => {
  assert.equal(A.formatNumber(1.234), '1.2');
  assert.equal(A.formatNumber(1.25, 2), '1.25');
  assert.equal(A.formatNumber(NaN), '—');
  assert.equal(A.formatNumber(null), '—');
});

test('summaryCsv exports KPI header and values', () => {
  const samples = [
    { time: 0, rpm: 1000, speed: 0, coolant: 80, voltage: 14.0, fuelRate: 2.0, torqueNm: 50, afr: 14.7 },
    { time: 1000, rpm: 2000, speed: 36, coolant: 90, voltage: 14.2, fuelRate: 4.0, torqueNm: 100, afr: 14.7 },
  ];
  const csv = A.summaryCsv(samples);
  const lines = csv.split('\n');
  assert.equal(lines[0], 'metric,value');
  assert.ok(csv.includes('sampleCount,2'));
  assert.ok(csv.includes('distanceKm,0.01'));
  assert.ok(csv.includes('maxSpeed,36'));
  assert.ok(csv.includes('idleRatio,0.5'));
});

test('bucketsCsv exports header and bucket rows', () => {
  const samples = [
    { time: 0, rpm: 1000, speed: 36 },
    { time: 1000, rpm: 1000, speed: 36 },
  ];
  const b = A.buckets(samples, 2);
  const csv = A.bucketsCsv(b);
  const lines = csv.split('\n');
  assert.equal(lines[0], 'label,startMs,sampleCount,distanceKm,avgSpeed,maxSpeed');
  assert.equal(lines.length, 1 + b.length);
});

test('bucketsCsv handles empty buckets', () => {
  assert.equal(A.bucketsCsv([]), 'label,startMs,sampleCount,distanceKm,avgSpeed,maxSpeed');
});

test('exportCsvText combines summary and buckets', () => {
  const samples = [
    { time: 0, rpm: 1000, speed: 36, coolant: 80, voltage: 14, fuelRate: 2, torqueNm: 50, afr: 14.7 },
    { time: 1000, rpm: 1500, speed: 50, coolant: 85, voltage: 14.1, fuelRate: 3, torqueNm: 60, afr: 14.7 },
  ];
  const text = A.exportCsvText(samples, 2);
  assert.ok(text.includes('# HeliOBD summary'));
  assert.ok(text.includes('# buckets'));
  assert.ok(text.includes('sampleCount,2'));
});

// ---------------- v2 additions ----------------

test('parseCsv keeps vehicle text column', () => {
  const csv = [HEADER + ',vehicle', row(1000, 2000, 60) + ',Civic'].join('\n');
  const s = A.parseCsv(csv);
  assert.equal(s.length, 1);
  assert.equal(s[0].vehicle, 'Civic');
  assert.equal(A.parseCsv([HEADER, row(1000, 2000, 60)].join('\n'))[0].vehicle, null);
});

test('detectTrips splits on gaps over threshold', () => {
  const t0 = 1000000;
  const samples = [
    { time: t0, speed: 10 },
    { time: t0 + 1000, speed: 20 },
    { time: t0 + 2000, speed: 30 },
    { time: t0 + 2000 + 6 * 60 * 1000, speed: 40 },
    { time: t0 + 2000 + 6 * 60 * 1000 + 1000, speed: 50 },
  ];
  const trips = A.detectTrips(samples);
  assert.equal(trips.length, 2);
  assert.equal(trips[0].from, 0);
  assert.equal(trips[0].to, 2);
  assert.equal(trips[0].sampleCount, 3);
  assert.equal(trips[1].from, 3);
  assert.equal(trips[1].to, 4);
  assert.equal(trips[1].index, 2);
  assert.equal(A.tripSlice(samples, trips[1]).length, 2);
  assert.equal(A.detectTrips([]).length, 0);
});

test('detectTrips respects custom gap', () => {
  const samples = [{ time: 0 }, { time: 61000 }, { time: 122000 }];
  assert.equal(A.detectTrips(samples).length, 1);
  assert.equal(A.detectTrips(samples, 30000).length, 3);
});

test('fuelEconomy integrates fuelRate and distance', () => {
  const samples = [
    { time: 0, speed: 36, fuelRate: 4 },
    { time: 1000, speed: 36, fuelRate: 4 },
    { time: 2000, speed: 36, fuelRate: 4 },
  ];
  const f = A.fuelEconomy(samples);
  // 36 km/h = 10 m/s -> 2s = 20m = 0.02km; 4 L/h * 2s = 4/1800 L
  assert.ok(Math.abs(f.distanceKm - 0.02) < 1e-9);
  assert.ok(Math.abs(f.liters - (4 * 2 / 3600)) < 1e-9);
  assert.ok(Math.abs(f.lPer100km - ((4 * 2 / 3600) / 0.02 * 100)) < 1e-6);
  assert.equal(A.fuelEconomy([]).lPer100km, 0);
});

test('summarize exposes liters and lPer100km', () => {
  const samples = [
    { time: 0, speed: 36, fuelRate: 4 },
    { time: 1000, speed: 36, fuelRate: 4 },
  ];
  const k = A.summarize(samples);
  assert.ok(k.liters > 0);
  assert.ok(k.lPer100km > 0);
});

test('filterSamples supports absolute date range and vehicle', () => {
  const samples = [
    { time: 1000, speed: 10, vehicle: 'A' },
    { time: 2000, speed: 20, vehicle: 'B' },
    { time: 3000, speed: 30, vehicle: 'A' },
  ];
  assert.equal(A.filterSamples(samples, { fromMs: 2000 }).length, 2);
  assert.equal(A.filterSamples(samples, { toMs: 2000 }).length, 2);
  assert.equal(A.filterSamples(samples, { fromMs: 1500, toMs: 2500 }).length, 1);
  assert.equal(A.filterSamples(samples, { vehicle: 'A' }).length, 2);
  assert.deepEqual(A.vehiclesOf(samples), ['A', 'B']);
});

test('buckets include fuel figures', () => {
  const samples = [
    { time: 0, speed: 36, fuelRate: 4 },
    { time: 1000, speed: 36, fuelRate: 4 },
  ];
  const b = A.buckets(samples, 2);
  assert.ok(b[0].liters >= 0);
  assert.ok('lPer100km' in b[0]);
});

test('downsample keeps bounds and reduces count', () => {
  const samples = [];
  for (let i = 0; i < 1000; i++) samples.push({ time: i * 1000, speed: i });
  const d = A.downsample(samples, 100);
  assert.ok(d.length <= 101);
  assert.equal(d[0].time, 0);
  assert.equal(d[d.length - 1].time, 999000);
  assert.equal(A.downsample(samples, 5000).length, 1000);
});

test('exportFullCsv and exportJsonText round-trip', () => {
  const samples = [{ time: 1000, speed: 60, rpm: 2000, vehicle: 'Civic' }];
  const csv = A.exportFullCsv(samples);
  const lines = csv.trim().split('\n');
  assert.ok(lines[0].startsWith('time,rpm,speed,'));
  assert.ok(lines[0].endsWith(',vehicle'));
  assert.ok(lines[1].includes('Civic'));
  const json = JSON.parse(A.exportJsonText(samples));
  assert.equal(json[0].speed, 60);
});

test('detectTrips splits after long idle then moving again', () => {
  const mk = (i, speed) => ({ time: i * 60000, speed });
  const samples = [
    mk(0, 30), mk(1, 30), mk(2, 30),
    mk(3, 0), mk(4, 0), mk(5, 0), mk(6, 0), mk(7, 0), mk(8, 0),
    mk(9, 30), mk(10, 30),
  ];
  const trips = A.detectTrips(samples);
  assert.equal(trips.length, 2);
  assert.equal(trips[0].from, 0);
  assert.equal(trips[0].to, 8);
  assert.equal(trips[1].from, 9);
  assert.equal(trips[1].to, 10);
  // idle threshold disabled -> single trip (gaps are 60s < 5 min)
  assert.equal(A.detectTrips(samples, A.DEFAULT_TRIP_GAP_MS, 0).length, 1);
});

test('analyze returns samples, kpi and trips consistently', () => {
  const csv = [HEADER, row(1000, 2000, 60), row(2000, 2500, 70), row(900000, 800, 0)].join('\n');
  const res = A.analyze(csv);
  assert.equal(res.samples.length, 3);
  assert.deepEqual(res.kpi, A.summarize(res.samples));
  assert.deepEqual(res.trips, A.detectTrips(res.samples));
});

test('analyze handles 120k rows within budget', () => {
  const lines = [HEADER];
  for (let i = 0; i < 120000; i++) {
    lines.push(row(i * 1000, 800 + (i % 4000), 30 + (i % 60)));
  }
  const csv = lines.join('\n');
  const t0 = Date.now();
  const res = A.analyze(csv);
  const ms = Date.now() - t0;
  assert.equal(res.samples.length, 120000);
  assert.equal(res.kpi.sampleCount, 120000);
  assert.ok(res.trips.length >= 1);
  assert.ok(ms < 8000, `analyze took ${ms}ms`);
});

test('parseFuelLog accepts app JSON and CSV', () => {
  const json = JSON.stringify([
    { id: 1, ts: 1000, odo: 1000, liters: 40, price: 30, full: true, note: '' },
    { id: 2, ts: 2000, odo: 1500, liters: 35, price: 31, full: true, note: '' },
  ]);
  const r1 = A.parseFuelLog(json);
  assert.equal(r1.length, 2);
  assert.equal(r1[1].odo, 1500);
  const csv = 'ts,odo,liters,price,full\n1000,1000,40,30,true\n2000,1500,35,31,true\n';
  const r2 = A.parseFuelLog(csv);
  assert.equal(r2.length, 2);
  assert.equal(r2[0].full, true);
});

test('fuelEconomyFromLog computes full-tank L/100km and carries partial fills', () => {
  const records = [
    { ts: 1, odo: 1000, liters: 40, price: 30, full: true },
    { ts: 2, odo: 1300, liters: 10, price: 30, full: false },
    { ts: 3, odo: 1500, liters: 30, price: 30, full: true },
    { ts: 4, odo: 2000, liters: 35, price: 30, full: true },
  ];
  const sum = A.fuelEconomyFromLog(records);
  assert.equal(sum.series.length, 2);
  assert.ok(Math.abs(sum.series[0].l100 - 8.0) < 1e-9); // (10+30)/500*100
  assert.ok(Math.abs(sum.series[1].l100 - 7.0) < 1e-9); // 35/500*100
  assert.equal(sum.totalKm, 1000);
  assert.ok(Math.abs(sum.averageL100 - 7.5) < 1e-9);
});
