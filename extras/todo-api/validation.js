'use strict';

/**
 * Todo 輸入驗證。
 *
 * 規則：
 *  - title：必填字串，去除前後空白後長度 1..200
 *  - description：可選字串，長度 <= 1000（null 視為空字串）
 *  - completed：可選布林值
 *  - 建立時可省略 description / completed；更新時至少需提供一個可更新欄位
 */

const TITLE_MAX = 200;
const DESCRIPTION_MAX = 1000;
const UPDATABLE = ['title', 'description', 'completed'];

function isPlainObject(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v);
}

function validateTitle(raw, errors) {
  if (typeof raw !== 'string') {
    errors.push('title must be a string');
    return undefined;
  }
  const title = raw.trim();
  if (title.length === 0) {
    errors.push('title must not be empty');
    return undefined;
  }
  if (title.length > TITLE_MAX) {
    errors.push(`title must be at most ${TITLE_MAX} characters`);
    return undefined;
  }
  return title;
}

function validateDescription(raw, errors) {
  if (raw === null || raw === undefined) return '';
  if (typeof raw !== 'string') {
    errors.push('description must be a string');
    return undefined;
  }
  const description = raw.trim();
  if (description.length > DESCRIPTION_MAX) {
    errors.push(`description must be at most ${DESCRIPTION_MAX} characters`);
    return undefined;
  }
  return description;
}

function validateCompleted(raw, errors) {
  if (typeof raw !== 'boolean') {
    errors.push('completed must be a boolean');
    return undefined;
  }
  return raw;
}

/** 驗證 POST /todos 的請求內容 */
function validateCreate(body) {
  const errors = [];
  if (!isPlainObject(body)) {
    return { ok: false, errors: ['request body must be a JSON object'] };
  }
  const value = {};
  value.title = validateTitle(body.title, errors);
  if (body.description !== undefined) {
    value.description = validateDescription(body.description, errors);
  } else {
    value.description = '';
  }
  if (body.completed !== undefined) {
    value.completed = validateCompleted(body.completed, errors);
  } else {
    value.completed = false;
  }
  if (errors.length > 0) return { ok: false, errors };
  return { ok: true, value };
}

/** 驗證 PUT / PATCH /todos/:id 的請求內容 */
function validateUpdate(body, { requireAll = false } = {}) {
  const errors = [];
  if (!isPlainObject(body)) {
    return { ok: false, errors: ['request body must be a JSON object'] };
  }
  const keys = Object.keys(body).filter((k) => UPDATABLE.includes(k));
  if (keys.length === 0) {
    return { ok: false, errors: ['at least one of title, description, completed is required'] };
  }
  if (requireAll) {
    const missing = UPDATABLE.filter((k) => !(k in body));
    if (missing.length > 0) {
      return { ok: false, errors: [`missing required fields: ${missing.join(', ')}`] };
    }
  }
  const value = {};
  if ('title' in body) value.title = validateTitle(body.title, errors);
  if ('description' in body) value.description = validateDescription(body.description, errors);
  if ('completed' in body) value.completed = validateCompleted(body.completed, errors);
  if (errors.length > 0) return { ok: false, errors };
  return { ok: true, value };
}

module.exports = {
  TITLE_MAX,
  DESCRIPTION_MAX,
  validateCreate,
  validateUpdate,
};
