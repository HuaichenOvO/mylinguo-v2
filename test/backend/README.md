# Backend Tests

此目录存放 MyLinguo 后端的 pytest 功能测试，目标是验证当前 FastAPI、SQLAlchemy、SQLite 和部署数据加载器能够协同工作，并确保主要 API 的响应契约稳定。

## 安装与运行

在项目根目录安装生产及测试依赖：

```bash
backend/.venv/bin/python -m pip install \
  -r backend/requirements.txt \
  -r backend/requirements-dev.txt
```

运行全部后端测试：

```bash
backend/.venv/bin/python -m pytest
```

运行单个文件或单个用例：

```bash
backend/.venv/bin/python -m pytest test/backend/test_words_api.py
backend/.venv/bin/python -m pytest \
  test/backend/test_words_api.py::test_word_senses_returns_all_senses_in_order
```

显示更详细输出：

```bash
backend/.venv/bin/python -m pytest -vv
```

## 数据库隔离

- `conftest.py` 在系统临时目录创建独立 SQLite 数据库。
- `DATABASE_URL` 在导入后端应用前指向测试数据库。
- 每个测试开始前都会重建全部表，测试之间不共享业务数据。
- 测试会话结束后删除临时目录和数据库。
- 测试不得读取、修改或删除 `backend/data/app.db`。
- 需要业务数据的测试应使用 fixture 或在当前测试中显式创建，不依赖执行顺序。

## 当前覆盖范围

- FastAPI 根接口、健康检查、Swagger 和 OpenAPI 可用性。
- API 路径和关键响应字段，例如必填的 `Sense.phonetic`。
- WordBook 列表、书内 Entry、书内选中 Sense 和排序规则。
- Word 的全部 Sense、音标及对象存储键响应格式。
- KeyValue 样板接口的创建、读取、更新和错误返回。
- SQLAlchemy 数据库读写、Word 自然键唯一约束和 SQLite 外键级联。
- 部署样板数据加载器的写入结果、幂等性及接口可查询性。
- 典型的 `200`、`404` 和 `422` 状态码。

## 暂不覆盖的边界

- 压力测试、性能基准、并发和缓存命中率。
- PostgreSQL 等 SQLite 以外的数据库实现。
- CDN、对象存储及音频/图片文件是否真实存在。
- 用户认证、多用户数据隔离和权限控制。
- Android 客户端、真实网络和完整部署环境的端到端测试。
- 尚未实现的写入型单词业务 API。

## 文件结构

```text
test/backend/
├── README.md
├── conftest.py                 # 公共 fixture、临时数据库和样板业务对象
├── test_meta_api.py            # 服务入口、健康检查和 OpenAPI
├── test_word_books_api.py      # WordBook 相关查询及响应契约
├── test_words_api.py           # Word/Sense 查询及响应契约
├── test_key_value_api.py       # KeyValue 样板接口
├── test_database.py            # ORM、数据库约束和级联规则
├── test_deploy_loader.py       # 部署数据加载器
└── test_test_conventions.py    # 测试文件格式约定
```

## 测试文件格式与要求

1. 文件名使用 `test_*.py`，测试函数使用 `test_*`。
2. 每个 Python 文件顶部必须有简短的中文模块 docstring，说明该文件的测试职责；`conftest.py` 也不例外。
3. 测试函数和 fixture 应添加参数及返回值类型标注。
4. 公共 fixture 放在 `conftest.py`；只服务于单个文件的数据可以保留在该文件中。
5. 当前未引入 `pytest-asyncio`，异步数据库场景通过 `asyncio.run()` 执行。若改变此规则，需同步更新测试依赖和本文档。
6. API 测试至少验证 HTTP 状态码和关键响应内容；涉及稳定契约时，应使用 Pydantic Schema 校验完整格式。
7. 正常路径应同时覆盖必要的异常路径，例如资源不存在和参数校验失败。
8. 测试必须可独立、可重复运行，不依赖测试顺序、正式数据库或外部网络。
9. 修改 API、Model、数据库约束或部署数据加载器时，应同步增加或更新对应测试。

`test_test_conventions.py` 会自动检查本目录所有 Python 文件是否包含中文模块 docstring。
