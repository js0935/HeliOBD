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

beforeEach(() => {
  store.clear();
});

async function api(method, path, body) {
  const opts = { method, headers: {} };
  if (body !== undefined) {
    opts.headers['Content-Type'] = 'application/json';
    opts.body = typeof body === 'string' ? body : JSON.stringify(body);
  }
  const res = await fetch(base + path, opts);
  const text = await res.text();
  let json;
  try {
    json = text ? JSON.parse(text) : undefined;
  } catch {
    json = undefined;
  }
  return { status: res.status, json, text, headers: res.headers };
}

test('GET /health returns ok', async () => {
  const res = await api('GET', '/health');
  assert.equal(res.status, 200);
  assert.deepEqual(res.json, { status: 'ok' });
});

test('GET /todos returns empty list initially', async () => {
  const res = await api('GET', '/todos');
  assert.equal(res.status, 200);
  assert.deepEqual(res.json, { todos: [], count: 0 });
});

test('POST /todos creates a todo with defaults', async () => {
  const res = await api('POST', '/todos', { title: 'Buy milk' });
  assert.equal(res.status, 201);
  assert.equal(res.headers.get('content-type'), 'application/json; charset=utf-8');
  const todo = res.json.todo;
  assert.equal(typeof todo.id, 'number');
  assert.equal(todo.title, 'Buy milk');
  assert.equal(todo.description, '');
  assert.equal(todo.completed, false);
  assert.equal(typeof todo.createdAt, 'number');
  assert.equal(todo.createdAt, todo.updatedAt);
});

test('POST /todos trims title and accepts all fields', async () => {
  const res = await api('POST', '/todos', {
    title: '  Ship release  ',
    description: '  with notes  ',
    completed: true,
  });
  assert.equal(res.status, 201);
  assert.equal(res.json.todo.title, 'Ship release');
  assert.equal(res.json.todo.description, 'with notes');
  assert.equal(res.json.todo.completed, true);
});

test('POST /todos rejects missing or invalid title', async () => {
  for (const body of [{}, { title: '' }, { title: '   ' }, { title: 42 }, { title: null }]) {
    const res = await api('POST', '/todos', body);
    assert.equal(res.status, 400, `expected 400 for ${JSON.stringify(body)}`);
    assert.equal(res.json.error, 'validation failed');
    assert.ok(Array.isArray(res.json.details) && res.json.details.length > 0);
  }
});

test('POST /todos rejects title longer than 200 chars', async () => {
  const res = await api('POST', '/todos', { title: 'x'.repeat(201) });
  assert.equal(res.status, 400);
  assert.match(res.json.details.join(';'), /at most 200/);
});

test('POST /todos accepts title of exactly 200 chars', async () => {
  const res = await api('POST', '/todos', { title: 'x'.repeat(200) });
  assert.equal(res.status, 201);
  assert.equal(res.json.todo.title.length, 200);
});

test('POST /todos rejects invalid description and completed', async () => {
  const tooLong = await api('POST', '/todos', { title: 'ok', description: 'y'.repeat(1001) });
  assert.equal(tooLong.status, 400);

  const badCompleted = await api('POST', '/todos', { title: 'ok', completed: 'yes' });
  assert.equal(badCompleted.status, 400);

  const badDescription = await api('POST', '/todos', { title: 'ok', description: 5 });
  assert.equal(badDescription.status, 400);
});

test('POST /todos rejects non-object JSON body', async () => {
  for (const body of [[], 'string', 5, true, null]) {
    const res = await api('POST', '/todos', body);
    assert.equal(res.status, 400, `expected 400 for ${JSON.stringify(body)}`);
  }
});

test('POST /todos rejects malformed JSON', async () => {
  const res = await api('POST', '/todos', '{not json');
  assert.equal(res.status, 400);
  assert.equal(res.json.error, 'invalid JSON body');
});

test('GET /todos/:id returns created todo', async () => {
  const created = await api('POST', '/todos', { title: 'Read docs' });
  const id = created.json.todo.id;
  const res = await api('GET', `/todos/${id}`);
  assert.equal(res.status, 200);
  assert.deepEqual(res.json.todo, created.json.todo);
});

test('GET /todos/:id returns 404 for missing todo', async () => {
  const res = await api('GET', '/todos/999');
  assert.equal(res.status, 404);
  assert.equal(res.json.error, 'todo not found');
});

test('GET /todos/:id returns 400 for non-numeric id', async () => {
  const res = await api('GET', '/todos/abc');
  assert.equal(res.status, 400);
  assert.equal(res.json.error, 'id must be a positive integer');
});

test('PUT /todos/:id replaces all updatable fields', async () => {
  const created = await api('POST', '/todos', { title: 'Old', description: 'd', completed: false });
  const id = created.json.todo.id;
  const res = await api('PUT', `/todos/${id}`, {
    title: 'New',
    description: 'new desc',
    completed: true,
  });
  assert.equal(res.status, 200);
  assert.equal(res.json.todo.title, 'New');
  assert.equal(res.json.todo.description, 'new desc');
  assert.equal(res.json.todo.completed, true);
  assert.equal(res.json.todo.id, id);
  assert.equal(res.json.todo.createdAt, created.json.todo.createdAt);
});

test('PUT /todos/:id requires all fields', async () => {
  const created = await api('POST', '/todos', { title: 'Old' });
  const id = created.json.todo.id;
  const res = await api('PUT', `/todos/${id}`, { title: 'Only title' });
  assert.equal(res.status, 400);
  assert.match(res.json.details.join(';'), /missing required fields/);
});

test('PATCH /todos/:id updates only provided fields', async () => {
  const created = await api('POST', '/todos', {
    title: 'Patch me',
    description: 'keep me',
    completed: false,
  });
  const id = created.json.todo.id;
  const res = await api('PATCH', `/todos/${id}`, { completed: true });
  assert.equal(res.status, 200);
  assert.equal(res.json.todo.title, 'Patch me');
  assert.equal(res.json.todo.description, 'keep me');
  assert.equal(res.json.todo.completed, true);
});

test('PATCH /todos/:id rejects empty patch and invalid values', async () => {
  const created = await api('POST', '/todos', { title: 'X' });
  const id = created.json.todo.id;
  const empty = await api('PATCH', `/todos/${id}`, {});
  assert.equal(empty.status, 400);
  const bad = await api('PATCH', `/todos/${id}`, { title: '   ' });
  assert.equal(bad.status, 400);
});

test('PATCH /todos/:id returns 404 for missing todo', async () => {
  const res = await api('PATCH', '/todos/123', { completed: true });
  assert.equal(res.status, 404);
});

test('DELETE /todos/:id returns 204 and removes todo', async () => {
  const created = await api('POST', '/todos', { title: 'Delete me' });
  const id = created.json.todo.id;
  const del = await api('DELETE', `/todos/${id}`);
  assert.equal(del.status, 204);
  assert.equal(del.text, '');
  const after = await api('GET', `/todos/${id}`);
  assert.equal(after.status, 404);
  const again = await api('DELETE', `/todos/${id}`);
  assert.equal(again.status, 404);
});

test('GET /todos filters by completed and searches q', async () => {
  await api('POST', '/todos', { title: 'alpha task', completed: true });
  await api('POST', '/todos', { title: 'beta task', description: 'alpha related', completed: false });
  await api('POST', '/todos', { title: 'gamma', completed: false });

  const done = await api('GET', '/todos?completed=true');
  assert.equal(done.status, 200);
  assert.equal(done.json.count, 1);
  assert.equal(done.json.todos[0].title, 'alpha task');

  const open = await api('GET', '/todos?completed=false');
  assert.equal(open.json.count, 2);

  const search = await api('GET', '/todos?q=ALPHA');
  assert.equal(search.json.count, 2);

  const bad = await api('GET', '/todos?completed=maybe');
  assert.equal(bad.status, 400);
});

test('unknown routes return 404 and unsupported methods return 405', async () => {
  const unknown = await api('GET', '/nope');
  assert.equal(unknown.status, 404);

  const created = await api('POST', '/todos', { title: 'X' });
  const id = created.json.todo.id;
  const res = await api('POST', `/todos/${id}`, { title: 'Y' });
  assert.equal(res.status, 405);
  assert.equal(res.headers.get('allow'), 'GET, PUT, PATCH, DELETE');
});

test('created todos are listed in id order', async () => {
  await api('POST', '/todos', { title: 'one' });
  await api('POST', '/todos', { title: 'two' });
  await api('POST', '/todos', { title: 'three' });
  const res = await api('GET', '/todos');
  assert.deepEqual(
    res.json.todos.map((t) => t.title),
    ['one', 'two', 'three'],
  );
  assert.deepEqual(
    res.json.todos.map((t) => t.id),
    [1, 2, 3],
  );
});
