'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { TodoStore } = require('../store');

function tempFile() {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'todo-api-'));
  return path.join(dir, 'todos.json');
}

test('file-backed store persists created todos across instances', () => {
  const file = tempFile();
  const s1 = new TodoStore({ filePath: file });
  s1.create({ title: 'persisted one', description: 'd1' });
  s1.create({ title: 'persisted two', completed: true });

  const s2 = new TodoStore({ filePath: file });
  const list = s2.list();
  assert.equal(list.length, 2);
  assert.equal(list[0].title, 'persisted one');
  assert.equal(list[1].completed, true);
  // nextId continues after reload
  const third = s2.create({ title: 'third' });
  assert.equal(third.id, 3);
});

test('file-backed store persists updates and deletes', () => {
  const file = tempFile();
  const s1 = new TodoStore({ filePath: file });
  const t = s1.create({ title: 'before' });
  s1.update(t.id, { title: 'after', completed: true });

  const s2 = new TodoStore({ filePath: file });
  assert.equal(s2.get(t.id).title, 'after');
  assert.equal(s2.get(t.id).completed, true);

  s2.remove(t.id);
  const s3 = new TodoStore({ filePath: file });
  assert.equal(s3.get(t.id), null);
  assert.equal(s3.list().length, 0);
});

test('file-backed store handles missing or corrupted file', () => {
  const file = tempFile();
  assert.equal(new TodoStore({ filePath: file }).list().length, 0);

  fs.writeFileSync(file, 'not json at all', 'utf8');
  const store = new TodoStore({ filePath: file });
  assert.equal(store.list().length, 0);
  const created = store.create({ title: 'works after corruption' });
  assert.equal(created.id, 1);
});

test('file-backed store ignores invalid entries while loading', () => {
  const file = tempFile();
  fs.writeFileSync(
    file,
    JSON.stringify({ todos: [{ id: 5, title: 'ok' }, { nope: true }, null] }),
    'utf8',
  );
  const store = new TodoStore({ filePath: file });
  assert.equal(store.list().length, 1);
  assert.equal(store.list()[0].title, 'ok');
  assert.equal(store.create({ title: 'next' }).id, 6);
});

test('in-memory store does not create files', () => {
  const store = new TodoStore();
  store.create({ title: 'mem' });
  assert.equal(store.list().length, 1);
});
