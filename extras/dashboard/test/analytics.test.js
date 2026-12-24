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
