# 后端 · 背单词 Memory

本文件只记录后端背单词领域中会影响后续设计的已采用决策及其依据，不作为开发日志。

## FSRS 风格算法的 MVP 参数语义

- 日期：2026-08-09
- 状态：MVP 已采用

### 纠结点与依据

算法草案缺少部分初值与边界语义，并混用了概率形式的目标保持率和以天为单位的 Stability。MVP 先采用
简单、可执行的规则，不以机器学习、历史回放或标准 FSRS 拟合作为上线前置条件。

### 结论

- `difficulty` 初始值为 5；更新后裁剪到 `[0,10]`，再四舍五入保留一位小数。
- MVP 不显式计算 `retrievability` 或目标保持率，直接令 `review_interval_days = stability_days`。
- `review_count` 按 Entry 计数：初学或复习 Session 完成后加一次；同一 Session 内的重复出题不重复计数。
  `P=3` 视为通过，不发生 lapse。
- 新 Entry 初态为 `(difficulty, stability_days, review_count, lapse_count) = (5, 5, 0, 0)`。
- 先计算未封顶的 `raw_stability_days`；超过 180 天则标记熟记，保存值最高 181 天。恰好 180 天尚未熟记。
- 表现指标按单个 Entry 聚合。每个 Entry 都有三个基础阶段，答错产生的额外作答不再按题数归一化。
- MVP 接受人工权重、未显式使用 `R(t)` 以及早期 lapse 被后续成功逐渐稀释等取舍。

### Takeaway

- `stability_days` 同时是下一次复习间隔；熟记后不再生成 `next_review_at`。
- 熟记判断必须使用封顶前的 Stability，否则保存值封顶后无法正确判断边界。

## 用户学习进度的存放方式

- 日期：2026-08-16
- 状态：两层结构已采纳但尚未实现
- 推翻：此前“进度由该用户所有已完成 Session 现场聚合”的设想

### 纠结点与依据

- FSRS 是递推而不是普通聚合，每步都依赖旧的 difficulty、stability 与 lapse；完整还原必须按时间重放。
- “今天有哪些 Entry 到期”是高频首屏请求，不能随历史增长而每次重放。
- 正确率、总时长、连续天数等统计可以聚合，不应全部冗余成状态字段。

### 结论

- 采用状态表 + 事件日志两层：
  - `user_entry_progress`：`(user_id, word_book_entry_id)` 唯一，物化 FSRS 状态与状态桶，是调度唯一来源，
    按 `(user_id, next_review_at)` 建索引。
  - `learning_sessions` + `session_answers`：只追加事件日志，用于统计、历史曲线及算法换代后的重放重建。
- 内容表不加 `user_id`；共享内容，按用户隔离进度。
- 日志必须保存足够的原始作答信息（包括计时组成），不能只保存算法输出。

### Takeaway

- 日志是事实来源，progress 是可重建读模型；统计走聚合，调度走物化状态。
- 算法或参数变化时从答案日志重建 progress，不能把当前 progress 当成唯一历史。

## 未决事项

- Session 持久化、恢复、答案字段、幂等键与提交粒度尚未最终确认。
- 题目快照是否持久化，等待 Session 生命周期和恢复规则确定。
- FSRS 权重的数据校准与模型替换留作后续优化。
