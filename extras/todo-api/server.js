'use strict';

const http = require('node:http');
const { TodoStore } = require('./store');
const { validateCreate, validateUpdate } = require('./validation');

const MAX_BODY_BYTES = 1024 * 1024; // 1 MiB

const OPENAPI_SPEC = {
  openapi: '3.0.3',
  info: {
    title: 'Todo REST API',
    version: '1.1.0',
    description: 'CRUD todo API with validation, filtering, pagination and optional JSON persistence.',
  },
  paths: {
    '/health': { get: { summary: 'Health check', responses: { 200: { description: 'ok' } } } },
    '/todos': {
      get: {
        summary: 'List todos',
        parameters: [
          { name: 'completed', in: 'query', schema: { type: 'boolean' } },
          { name: 'q', in: 'query', schema: { type: 'string' } },
          { name: 'limit', in: 'query', schema: { type: 'integer', minimum: 0 } },
          { name: 'offset', in: 'query', schema: { type: 'integer', minimum: 0 } },
        ],
        responses: { 200: { description: 'Todo list' }, 400: { description: 'Invalid query' } },
      },
      post: {
        summary: 'Create todo',
        requestBody: { required: true, content: { 'application/json': { schema: { $ref: '#/components/schemas/TodoInput' } } } },
        responses: { 201: { description: 'Created' }, 400: { description: 'Validation failed' } },
      },
    },
    '/todos/{id}': {
      get: { summary: 'Get todo', responses: { 200: { description: 'Todo' }, 404: { description: 'Not found' } } },
      put: { summary: 'Replace todo', responses: { 200: { description: 'Updated' }, 400: { description: 'Validation failed' }, 404: { description: 'Not found' } } },
      patch: { summary: 'Partially update todo', responses: { 200: { description: 'Updated' }, 400: { description: 'Validation failed' }, 404: { description: 'Not found' } } },
      delete: { summary: 'Delete todo', responses: { 204: { description: 'Deleted' }, 404: { description: 'Not found' } } },
    },
  },
  components: {
    schemas: {
      TodoInput: {
        type: 'object',
        required: ['title'],
        properties: {
          title: { type: 'string', minLength: 1, maxLength: 200 },
          description: { type: 'string', maxLength: 1000 },
          completed: { type: 'boolean' },
        },
      },
      Todo: {
        type: 'object',
        properties: {
          id: { type: 'integer' },
          title: { type: 'string' },
          description: { type: 'string' },
          completed: { type: 'boolean' },
          createdAt: { type: 'integer' },
          updatedAt: { type: 'integer' },
        },
      },
    },
  },
};

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
  });
  res.end(body);
}

function sendNoContent(res) {
  res.writeHead(204);
  res.end();
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) {
        reject(Object.assign(new Error('payload too large'), { status: 413 }));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      if (chunks.length === 0) {
        resolve(undefined);
        return;
      }
      const raw = Buffer.concat(chunks).toString('utf8');
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(Object.assign(new Error('invalid JSON body'), { status: 400 }));
      }
    });
    req.on('error', (err) => reject(err));
  });
}

function parseId(segment) {
  if (!/^\d+$/.test(segment)) return null;
  const id = Number(segment);
  return Number.isSafeInteger(id) && id > 0 ? id : null;
}

/**
 * 建立 Todo REST API 伺服器（不直接 listen，方便測試）。
 */
function createServer(store = new TodoStore()) {
  const server = http.createServer(async (req, res) => {
    let url;
    try {
      url = new URL(req.url, 'http://localhost');
    } catch {
      sendJson(res, 400, { error: 'invalid URL' });
      return;
    }

    const path = url.pathname.replace(/\/+$/, '') || '/';
    const method = req.method || 'GET';

    try {
      // GET /health
      if (path === '/health' && method === 'GET') {
        sendJson(res, 200, { status: 'ok' });
        return;
      }

      // GET /openapi.json
      if (path === '/openapi.json' && method === 'GET') {
        sendJson(res, 200, OPENAPI_SPEC);
        return;
      }

      // /todos
      if (path === '/todos') {
        if (method === 'GET') {
          const completedParam = url.searchParams.get('completed');
          let completed;
          if (completedParam === 'true') completed = true;
          else if (completedParam === 'false') completed = false;
          else if (completedParam !== null) {
            sendJson(res, 400, { error: 'completed filter must be true or false' });
            return;
          }
          const limitParam = url.searchParams.get('limit');
          const offsetParam = url.searchParams.get('offset');
          let limit;
          let offset;
          if (limitParam !== null) {
            if (!/^\d+$/.test(limitParam)) {
              sendJson(res, 400, { error: 'limit must be a non-negative integer' });
              return;
            }
            limit = Number(limitParam);
          }
          if (offsetParam !== null) {
            if (!/^\d+$/.test(offsetParam)) {
              sendJson(res, 400, { error: 'offset must be a non-negative integer' });
              return;
            }
            offset = Number(offsetParam);
          }
          const q = url.searchParams.get('q') ?? undefined;
          const all = store.list({ completed, q });
          const paginated = limit !== undefined || offset !== undefined;
          const start = offset ?? 0;
          const todos = paginated
            ? all.slice(start, limit === undefined ? undefined : start + limit)
            : all;
          const payload = { todos, count: todos.length };
          if (paginated) {
            payload.total = all.length;
            payload.limit = limit ?? null;
            payload.offset = start;
          }
          sendJson(res, 200, payload);
          return;
        }
        if (method === 'POST') {
          const body = await readJsonBody(req);
          const result = validateCreate(body);
          if (!result.ok) {
            sendJson(res, 400, { error: 'validation failed', details: result.errors });
            return;
          }
          const todo = store.create(result.value);
          sendJson(res, 201, { todo });
          return;
        }
        res.setHeader('Allow', 'GET, POST');
        sendJson(res, 405, { error: 'method not allowed' });
        return;
      }

      // /todos/:id
      if (path.startsWith('/todos/')) {
        const rest = path.slice('/todos/'.length);
        if (rest.includes('/')) {
          sendJson(res, 404, { error: 'not found' });
          return;
        }
        const id = parseId(rest);
        if (id === null) {
          sendJson(res, 400, { error: 'id must be a positive integer' });
          return;
        }

        if (method === 'GET') {
          const todo = store.get(id);
          if (!todo) {
            sendJson(res, 404, { error: 'todo not found' });
            return;
          }
          sendJson(res, 200, { todo });
          return;
        }

        if (method === 'PUT' || method === 'PATCH') {
          const body = await readJsonBody(req);
          const result = validateUpdate(body, { requireAll: method === 'PUT' });
          if (!result.ok) {
            sendJson(res, 400, { error: 'validation failed', details: result.errors });
            return;
          }
          const todo = store.update(id, result.value);
          if (!todo) {
            sendJson(res, 404, { error: 'todo not found' });
            return;
          }
          sendJson(res, 200, { todo });
          return;
        }

        if (method === 'DELETE') {
          const removed = store.remove(id);
          if (!removed) {
            sendJson(res, 404, { error: 'todo not found' });
            return;
          }
          sendNoContent(res);
          return;
        }

        res.setHeader('Allow', 'GET, PUT, PATCH, DELETE');
        sendJson(res, 405, { error: 'method not allowed' });
        return;
      }

      sendJson(res, 404, { error: 'not found' });
    } catch (err) {
      const status = err && err.status ? err.status : 500;
      sendJson(res, status, { error: err && err.message ? err.message : 'internal error' });
    }
  });
  return server;
}

module.exports = { createServer };

if (require.main === module) {
  const port = Number(process.env.PORT) || 3000;
  const filePath = process.env.TODO_DATA_FILE || null;
  const server = createServer(new TodoStore({ filePath }));
  server.listen(port, () => {
    console.log(`Todo API listening on http://localhost:${port}${filePath ? ` (data: ${filePath})` : ''}`);
  });
}
