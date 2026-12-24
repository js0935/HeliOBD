'use strict';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { createServer } = require('../server');

let server;
let base;

before(async () => {
  server = createServer();
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
  await new Promise((resolve) => server.close(resolve));
});

test('GET /openapi.json returns OpenAPI 3 spec', async () => {
  const res = await fetch(`${base}/openapi.json`);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.ok(json.openapi.startsWith('3.0'));
  assert.equal(json.info.title, 'Todo REST API');
  assert.ok(json.paths['/todos']);
  assert.ok(json.paths['/todos/{id}']);
  assert.ok(json.components.schemas.TodoInput);
  assert.deepEqual(json.components.schemas.TodoInput.required, ['title']);
});

test('POST /openapi.json is not allowed', async () => {
  const res = await fetch(`${base}/openapi.json`, { method: 'POST' });
  assert.equal(res.status, 404);
});
