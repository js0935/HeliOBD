'use strict';

/*
 * UI 煙霧測試：用 headless Chrome/Edge 開啟 index.html，按「載入範例資料」後檢查 DOM 與 Chart.js 狀態。
 * 找不到瀏覽器時自動 skip（不讓 npm test 失敗）。
 */
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

function findChrome() {
  const cands = [
    process.env.CHROME_PATH,
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
    '/usr/bin/google-chrome',
    '/usr/bin/chromium',
    '/usr/bin/chromium-browser',
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
  ].filter(Boolean);
  for (const p of cands) {
    try { if (fs.existsSync(p)) return p; } catch (e) { /* ignore */ }
  }
  return null;
}

const chrome = findChrome();

const PROBE = [
  '<script>',
  'window.addEventListener("load", function () {',
  '  setTimeout(function () {',
  '    document.getElementById("btn-sample").click();',
  '    setTimeout(function () {',
  '      var out = { errs: window.__errs || [] };',
  '      out.status = document.getElementById("status").textContent;',
  '      out.kpi = document.querySelectorAll(".kpi").length;',
  '      out.tripOptions = document.getElementById("trip").options.length;',
  '      out.compareRows = document.querySelectorAll("#compare-table tbody tr").length;',
  '      out.pager = document.getElementById("pg-info").textContent;',
  '      out.tableRows = document.querySelectorAll("#sample-table tbody tr").length;',
  '      try {',
  '        var lc = Chart.getChart("line-chart");',
  '        var bc = Chart.getChart("bar-chart");',
  '        var hc = Chart.getChart("hist-chart");',
  '        var tc = Chart.getChart("track-chart");',
  '        var cc = Chart.getChart("compare-chart");',
  '        out.line = lc ? lc.data.datasets.map(function (d) { return d.data.length; }) : null;',
  '        out.lineNulls = lc ? lc.data.datasets[0].data.filter(function (p) { return p.y === null; }).length : null;',
  '        out.bar = bc ? bc.data.labels : null;',
  '        out.hist = hc ? hc.data.datasets[0].data.reduce(function (a, b) { return a + b; }, 0) : null;',
  '        out.track = tc ? tc.data.datasets[0].data.length : null;',
  '        out.compare = cc ? cc.data.datasets.map(function (d) { return d.data.length; }) : null;',
  '        out.zoom = !!Chart.registry.plugins.get("zoom");',
  '      } catch (e) { out.err = String(e); }',
  '      var pre = document.createElement("pre");',
  '      pre.id = "diag";',
  '      pre.textContent = JSON.stringify(out);',
  '      document.body.appendChild(pre);',
  '    }, 700);',
  '  }, 200);',
  '});',
  '<\/script>',
].join('\n');

test('UI smoke: headless browser renders dashboard with sample data', { skip: chrome ? false : 'no Chrome/Edge found' }, () => {
  const dir = path.join(__dirname, '..');
  const src = fs.readFileSync(path.join(dir, 'index.html'), 'utf8');
  let html = src.replace('<head>',
    '<head><script>window.__errs=[];window.addEventListener("error",function(e){window.__errs.push(String(e.message)+" @"+e.lineno+":"+e.colno)});<\/script>', 1);
  const idx = html.lastIndexOf('</body>');
  html = html.slice(0, idx) + PROBE + '\n' + html.slice(idx);
  const tmpFile = path.join(dir, '.ui-smoke.html');
  fs.writeFileSync(tmpFile, html, 'utf8');
  const prof = fs.mkdtempSync(path.join(os.tmpdir(), 'heliobd-prof-'));
  try {
    const url = 'file:///' + tmpFile.replace(/\\/g, '/');
    const r = spawnSync(chrome, [
      '--headless=new', '--disable-gpu', '--no-sandbox',
      '--user-data-dir=' + prof, '--virtual-time-budget=7000', '--dump-dom', url,
    ], { encoding: 'utf8', timeout: 120000 });
    const m = /<pre id="diag">([\s\S]*?)<\/pre>/.exec(r.stdout || '');
    assert.ok(m, 'diag block not found (stderr: ' + String(r.stderr || '').slice(0, 300) + ')');
    const d = JSON.parse(m[1]);
    assert.deepEqual(d.errs, []);
    assert.equal(d.kpi, 14);
    assert.equal(d.tripOptions, 4);
    assert.equal(d.compareRows, 8);
    assert.equal(d.tableRows, 50);
    assert.equal(d.hist, 540);
    assert.equal(d.track, 540);
    assert.equal(d.zoom, true);
    assert.ok(d.line[0] > 500 && d.line[1] > 500);
    assert.equal(d.lineNulls, 2);
    assert.deepEqual(d.bar, ['1/1', '1/2', '1/3']);
    assert.deepEqual(d.compare, [180, 180]);
  } finally {
    try { fs.unlinkSync(tmpFile); } catch (e) { /* ignore */ }
  }
});
