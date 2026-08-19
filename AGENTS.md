# Repository Instructions

- 在规划或修改业务模型、数据库结构、API 语义前，先阅读 `docs/memory/` 下与本次工作所属端和业务领域对应的文件；跨领域改动需阅读所有相关文件。
- 将 `docs/memory/` 中状态为已采用的决策视为当前约束，除非用户明确要求修改。
- 用户确认新的重要业务决策，或推翻已有决策时，简要更新 `docs/memory/` 下对应领域文件，记录纠结点、依据、结论和 takeaway。
- `docs/memory/` 只记录会影响后续设计的决策，不记录普通操作过程或流水账。
- 每次修改 `backend/app/models.py`，必须同步更新根目录的 `docs/db-models.md`，确保表、字段、关系和约束与代码一致。
- 每次新增、删除或修改 API 路径、参数、响应结构、状态码或 CLI 调用方式，必须同步更新 `docs/api.md`。重点检查 `backend/app/main.py`、`backend/app/routers/`、`backend/app/schemas.py` 和 `backend/app/cli.py` 的相关改动。
- 新增或修改 `test/backend/` 下的后端测试前，先阅读 `test/backend/README.md`；每个测试 Python 文件（包括 `conftest.py`）顶部必须使用中文模块 docstring 简要说明文件作用。
