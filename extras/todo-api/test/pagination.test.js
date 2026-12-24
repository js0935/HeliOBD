'use strict';

const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const { createServer } = require('../server');
const { TodoStore } = require('../store');

let store;
let server;
let base;

before(async () => {
  store = new TodoStore();
  server = createServer(store);
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
  await new Promise((resolve) => server.close(resolve));
});

beforeEach(async () => {
  store.clear();
  for (const title of ['one', 'two', 'three', 'four']) {
    const res = await fetch(`${base}/todos`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title }),
    });
    assert.equal(res.status, 201);
  }
});

test('GET /todos without pagination keeps original shape', async () => {
  const res = await fetch(`${base}/todos`);
  const json = await res.json();
  assert.equal(res.status, 200);
  assert.deepEqual(Object.keys(json).sort(), ['count', 'todos']);
  assert.equal(json.count, 4);
});

test('GET /todos?limit=2 returns first page with total', async () => {
  const res = await fetch(`${base}/todos?limit=2`);
  const json = await res.json();
  assert.equal(res.status, 200);
  assert.equal(json.count, 2);
  assert.equal(json.total, 4);
  assert.equal(json.limit, 2);
  assert.equal(json.offset, 0);
  assert.deepEqual(json.todos.map((t) => t.title), ['one', 'two']);
});

test('GET /todos?offset=2&limit=2 returns second page', async () => {
  const res = await fetch(`${base}/todos?offset=2&limit=2`);
  const json = await res.json();
  assert.equal(json.count, 2);
  assert.equal(json.total, 4);
  assert.equal(json.offset, 2);
  assert.deepEqual(json.todos.map((t) => t.title), ['three', 'four']);
});

test('GET /todos?offset only returns tail', async () => {
  const res = await fetch(`${base}/todos?offset=3`);
  const json = await res.json();
  assert.equal(json.count, 1);
  assert.equal(json.total, 4);
  assert.equal(json.limit, null);
  assert.deepEqual(json.todos.map((t) => t.title), ['four']);
});

test('GET /todos pagination beyond end returns empty page with total', async () => {
  const res = await fetch(`${base}/todos?offset=10&limit=5`);
  const json = await res.json();
  assert.equal(json.count, 0);
  assert.equal(json.total, 4);
  assert.deepEqual(json.todos, []);
});

test('GET /todos rejects invalid limit or offset', async () => {
  for (const qs of ['limit=-1', 'limit=abc', 'limit=1.5', 'offset=-2', 'offset=x']) {
    const res = await fetch(`${base}/todos?${qs}`);
    assert.equal(res.status, 400, `expected 400 for ${qs}`);
  }
});

test('pagination composes with completed and q filters', async () => {
  // Mark 'two' completed
  const list = await (await fetch(`${base}/todos`)).json();
  const id = list.todos.find((t) => t.title === 'two').id;
  await fetch(`${base}/todos/${id}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ completed: true }),
  });

  const completed = await (await fetch(`${base}/todos?completed=true&limit=1`)).json();
  assert.equal(completed.total, 1);
  assert.equal(completed.todos[0].title, 'two');

  const search = await (await fetch(`${base}/todos?q=o&limit=2`)).json();
  // titles containing 'o': one, two, four
  assert.equal(search.total, 3);
  assert.equal(search.count, 2);
});
