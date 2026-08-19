# TODO · 后端 · 背单词

当前尚无实现。决策依据见 `docs/memory/backend-word-study.md`，算法参考实现见 `scripts/fsrs_simulator.py`。

- [ ] `P0` **确认四项 Session 契约并更新 Memory**。确认权威来源与生命周期、题目快照、作答字段与幂等键、提交粒度。
- [ ] `P1` **`user_entry_progress` 表**。物化 FSRS 状态和状态桶，建立 `(user_id, next_review_at)` 索引。
- [ ] `P1` **`learning_sessions` + `session_answers` 表**。保存可重放的只追加事件日志和完整原始计时信息。
- [ ] `P1` **FSRS 引擎移植到后端**。实现可单测纯函数，并使用未封顶 Stability 判断是否熟记。
- [ ] `P1` **创建 Session 接口**。按选词规则返回 Entry、正确答案与至少 5 个同书优先的干扰项。
- [ ] `P1` **提交作答接口**。客户端 `answer_id` 作为幂等键，重复提交返回相同结果。
- [ ] `P1` **Session 结算接口**。按 Entry 聚合并更新 progress；每个 Session 的 `review_count` 只增加一次。
- [ ] `P1` **待复习查询接口**。按用户与 `next_review_at` 使用索引查询，不重放日志。
- [ ] `P2` **重放重建命令**。从答案日志重建全部 progress。
- [ ] `P2` **FSRS 权重的数据校准**。积累真实数据后再优化。
