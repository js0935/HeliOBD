# Todo REST API

零外部依賴的 Node.js Todo REST API：CRUD、輸入驗證、篩選、分頁、可選 JSON 檔持久化。

## 執行

```bash
node server.js                      # 記憶體模式，http://localhost:3000
TODO_DATA_FILE=./data/todos.json node server.js   # JSON 檔持久化
docker build -t todo-api . && docker run -p 3000:3000 -v todo-data:/data todo-api
```

## 測試

```bash
node --test
```

## API

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET | `/health` | 健康檢查 `{status:"ok"}` |
| GET | `/openapi.json` | OpenAPI 3 規格 |
| GET | `/todos` | 列表；查詢參數 `completed=true\|false`、`q=`、`limit=`、`offset=` |
| POST | `/todos` | 建立；body `{title, description?, completed?}` → 201 |
| GET | `/todos/:id` | 單筆查詢 |
| PUT | `/todos/:id` | 全量更新（需 title/description/completed） |
| PATCH | `/todos/:id` | 部分更新（至少一個欄位） |
| DELETE | `/todos/:id` | 刪除 → 204 |

### 驗證規則

- `title`：必填字串，trim 後 1–200 字元
- `description`：可選字串，≤1000 字元（`null` 視為空字串）
- `completed`：可選布林值
- 非法 JSON / 非物件 body / 欄位錯誤 → 400（`{error, details}`）
- 不存在的 id → 404；不支援的方法 → 405（附 `Allow` 標頭）

### 分頁

`GET /todos?limit=2&offset=0` 會回傳 `{todos, count, total, limit, offset}`；未使用分頁參數時維持 `{todos, count}`。
