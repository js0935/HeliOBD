'use strict';

const fs = require('node:fs');
const path = require('node:path');

/**
 * Todo 儲存體（記憶體 + 可選 JSON 檔持久化）。
 * - filePath 未提供時純記憶體（單元測試 / 臨時使用）
 * - 提供 filePath 時每次異動寫入 JSON，建構時自動載入
 */
class TodoStore {
  constructor({ now = () => Date.now(), filePath = null } = {}) {
    this.now = now;
    this.filePath = filePath;
    this.items = new Map();
    this.nextId = 1;
    if (this.filePath) this._load();
  }

  _load() {
    try {
      if (!fs.existsSync(this.filePath)) return;
      const raw = fs.readFileSync(this.filePath, 'utf8');
      if (raw.trim() === '') return;
      const data = JSON.parse(raw);
      const todos = Array.isArray(data) ? data : data.todos;
      if (!Array.isArray(todos)) return;
      let maxId = 0;
      for (const t of todos) {
        if (!t || typeof t !== 'object' || typeof t.id !== 'number') continue;
        this.items.set(t.id, {
          id: t.id,
          title: String(t.title ?? ''),
          description: String(t.description ?? ''),
          completed: Boolean(t.completed),
          createdAt: Number(t.createdAt) || 0,
          updatedAt: Number(t.updatedAt) || 0,
        });
        if (t.id > maxId) maxId = t.id;
      }
      this.nextId = maxId + 1;
    } catch {
      // 損壞的檔案視為空資料，避免服務無法啟動
      this.items.clear();
      this.nextId = 1;
    }
  }

  _persist() {
    if (!this.filePath) return;
    try {
      fs.mkdirSync(path.dirname(this.filePath), { recursive: true });
      const payload = JSON.stringify({ todos: [...this.items.values()] });
      const tmp = `${this.filePath}.tmp`;
      fs.writeFileSync(tmp, payload, 'utf8');
      fs.renameSync(tmp, this.filePath);
    } catch {
      // 寫入失敗不影響記憶體操作
    }
  }

  list({ completed, q } = {}) {
    let list = [...this.items.values()];
    if (completed === true || completed === false) {
      list = list.filter((t) => t.completed === completed);
    }
    if (typeof q === 'string' && q.trim().length > 0) {
      const needle = q.trim().toLowerCase();
      list = list.filter(
        (t) =>
          t.title.toLowerCase().includes(needle) ||
          t.description.toLowerCase().includes(needle),
      );
    }
    return list.sort((a, b) => a.id - b.id);
  }

  get(id) {
    return this.items.get(id) ?? null;
  }

  create({ title, description = '', completed = false }) {
    const ts = this.now();
    const todo = {
      id: this.nextId++,
      title,
      description,
      completed,
      createdAt: ts,
      updatedAt: ts,
    };
    this.items.set(todo.id, todo);
    this._persist();
    return todo;
  }

  update(id, patch) {
    const current = this.items.get(id);
    if (!current) return null;
    const updated = {
      ...current,
      ...patch,
      id: current.id,
      createdAt: current.createdAt,
      updatedAt: this.now(),
    };
    this.items.set(id, updated);
    this._persist();
    return updated;
  }

  remove(id) {
    const removed = this.items.delete(id);
    if (removed) this._persist();
    return removed;
  }

  clear() {
    this.items.clear();
    this.nextId = 1;
    this._persist();
  }
}

module.exports = { TodoStore };
