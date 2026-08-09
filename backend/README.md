# MyLinguo Backend

这是一个可直接运行的 FastAPI + SQLite + SQLAlchemy 异步样板。

## 启动

在项目根目录运行：

```bash
source backend/.venv/bin/activate
pip install -r backend/requirements.txt
python backend/manage.py serve --reload
```

API 文档位于 <http://127.0.0.1:8000/docs>。SQLite 数据文件会自动创建在
`backend/data/app.db`。

## 部署阶段加载样板数据

样板数据不是用户写接口的一部分。部署数据库时运行：

```bash
backend/.venv/bin/python backend/deploy/load_sample_data.py
```

数据内容和加载规则见 `backend/deploy/README.md`。

## 运行后端测试

测试使用独立的临时 SQLite，不会修改 `backend/data/app.db`。

```bash
backend/.venv/bin/python -m pip install \
  -r backend/requirements.txt \
  -r backend/requirements-dev.txt
backend/.venv/bin/python -m pytest
```

## CLI 调用样板接口

服务器启动后，在另一个终端运行：

```bash
backend/.venv/bin/python backend/manage.py set greeting "你好，FastAPI"
backend/.venv/bin/python backend/manage.py get greeting
```

`set` 实际调用 `PUT /api/items/{key}`，`get` 调用
`GET /api/items/{key}`。也可以直接使用 curl：

```bash
curl -X PUT http://127.0.0.1:8000/api/items/greeting \
  -H 'Content-Type: application/json' \
  -d '{"value":"你好，FastAPI"}'
curl http://127.0.0.1:8000/api/items/greeting
```

## 数据库配置

默认不需要额外配置。需要换数据库时，可在启动前设置异步 SQLAlchemy URL：

```bash
export DATABASE_URL='sqlite+aiosqlite:////absolute/path/to/app.db'
```

使用 PostgreSQL 等数据库时，还需要把对应的异步驱动加入
`requirements.txt`，例如 `asyncpg`。
