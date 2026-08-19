# 后端 · 背单词开发计划

- 日期：2026-08-20（从原跨端 Add Study Session 计划拆出）
- 状态：待评审；开工前契约尚未确认
- 对应 TODO：`docs/todo/backend-word-study.md`
- 决策约束：`docs/memory/backend-word-study.md`、`docs/memory/backend-wordbook.md`

## 1. 开工门槛

先确认 Session 的权威来源与生命周期、题目快照、作答记录字段与 `answer_id` 幂等语义、提交粒度。
确认后分别更新 Memory、`docs/db-models.md` 与 `docs/api.md`，再修改模型或 API。

## 2. 目标模型与能力

- 按确认结果建立 Session、Session Entry/快照、Answer、Progress 等必要模型，不提前加入未确认字段。
- `user_entry_progress` 是复习调度读模型；答案日志保留足够重放 FSRS 的原始输入。
- FSRS 更新实现为可单测纯函数，严格保留未封顶 Stability 的熟记边界。
- 创建 Session 时按 `WordBookEntry` 生成题目数据，校验 5～80 的数量范围，返回至少 5 个有效干扰项。
- 提供创建/恢复、读取、幂等批量提交和完成 Session 所需接口。
- 服务端校验 Entry 归属、题型及答案与 Session 快照的一致性。

## 3. 实施阶段

1. 确认领域词汇、状态图、表关系、API 示例和错误/冲突语义。
2. 实现 FSRS 纯函数及边界单测。
3. 实现模型与迁移，同步 `docs/db-models.md`。
4. 实现创建/恢复和读取接口，同步 `docs/api.md`。
5. 实现答案幂等提交、Session 结算及 progress 更新。
6. 实现待复习查询和 `(user_id, next_review_at)` 索引验证。
7. 补齐样例数据、重放命令、端到端契约测试和部署检查。

## 4. 最低测试范围

- 模型约束、数量边界、书或 Entry 不存在、干扰项不足。
- 创建与恢复 Session、题目快照稳定性、非法状态转换。
- 重复 `answer_id`、批量部分失败或事务回滚、重复完成请求。
- 同一 Session 的 `review_count` 只增加一次。
- Stability 恰好 180 天与超过 180 天的熟记边界。
- 待复习查询使用物化状态和索引，不在请求中重放日志。

新增后端测试前必须阅读 `test/backend/README.md`，并为每个测试 Python 文件添加中文模块 docstring。

## 5. 完成定义

- OpenAPI 契约足以让 Android 独立实现 DTO 与同步逻辑。
- 重复请求不会重复计分；失败重试不会丢失已接收答案。
- 事件日志可重放生成同样的 progress；调度查询不依赖重放。
- 模型、API、Memory、数据库文档和实现保持同步。
