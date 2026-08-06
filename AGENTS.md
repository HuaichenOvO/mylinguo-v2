# Repository Instructions

- 在规划或修改业务模型、数据库结构、API 语义前，先阅读根目录的 `memory.md`。
- 将 `memory.md` 中状态为已采用的决策视为当前约束，除非用户明确要求修改。
- 用户确认新的重要业务决策，或推翻已有决策时，简要更新 `memory.md`，记录纠结点、依据、结论和 takeaway。
- `memory.md` 只记录会影响后续设计的决策，不记录普通操作过程或流水账。
- 每次修改 `backend/app/models.py`，必须同步更新根目录的 `db-models.md`，确保表、字段、关系和约束与代码一致。
