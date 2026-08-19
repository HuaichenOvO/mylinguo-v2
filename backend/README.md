# MyLinguo Backend

这是一个可直接运行的 FastAPI + SQLite + SQLAlchemy 异步样板。

## 启动

在项目根目录运行：

```bash
source backend/.venv/bin/activate
pip install -r backend/requirements.txt
scripts/start_backend.sh
```

Android debug 包可在 Android Studio 顶部运行配置中选择 `Install Debug` 安装。
该配置只执行 `:app:installDebug`，不会启动后端；后端需在项目根目录手动运行
`scripts/start_backend.sh`。

API 文档位于 <http://127.0.0.1:8000/docs>。SQLite 数据文件会自动创建在
`backend/data/app.db`。

本地开发不需要准备环境变量。`serve` 在未设置 `JWT_SECRET_KEY` 时会为本次运行
自动生成一个临时的令牌签名密钥并打印提示；由于该密钥只存在于当前进程，重启后
此前签发的访问令牌会失效，需要重新登录。想让令牌跨重启保持有效，或者部署到正式
环境时，必须自己设置一个固定值，详见 `docs/api.md` 的环境变量说明。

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

## 数据库配置

默认不需要额外配置。需要换数据库时，可在启动前设置异步 SQLAlchemy URL：

```bash
export DATABASE_URL='sqlite+aiosqlite:////absolute/path/to/app.db'
```

使用 PostgreSQL 等数据库时，还需要把对应的异步驱动加入
`requirements.txt`，例如 `asyncpg`。
