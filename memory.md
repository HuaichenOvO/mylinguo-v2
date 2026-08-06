# Project Memory

本文件记录经过讨论的业务决策及其依据，不作为普通开发日志。决策发生变化时，应保留原决策背景并补充新的结论。

## WordBook 的内容关联粒度

- 日期：2026-08-06
- 状态：MVP 已采用

### 纠结点

需要在以下结构中选择：

1. `WordBook` 与 `Word` 多对多，通过 `Word.senses` 查询释义。
2. 使用同时包含 `word_book_id`、`word_id`、`sense_id` 的三元关联表。
3. `WordBook` 与 `Sense` 多对多，通过 `Sense.word_id` 聚合 Word。
4. 将书内单词建模为 `WordBookEntry`，再用 `WordBookEntrySense` 维护该条目选中的 Sense。

### 业务与数据依据

- 当前默认所有请求属于同一个已登录用户，暂不建用户校验。
- 预计约 30 本 WordBook、15,000 个 Word。
- 约 20% 的 Word 有多个 Sense，其余基本是一词一义。
- 读取远多于写入；内容主要在部署前维护。
- 一本 WordBook 可能只收录某个 Word 的部分 Sense，并且需要手动维护。
- 后续需要支持书内单词排序、单词级笔记，并为用户进度提供稳定的关联对象。

### 结论

MVP 采用：

```text
Word 1:N Sense
WordBook 1:N WordBookEntry N:1 Word
WordBookEntry 1:N WordBookEntrySense N:1 Sense
Sense 1:N SenseObjectKey
```

`WordBookEntry` 表示一本书中的一个单词条目，保存书内排序和书籍编辑层面的单词备注；`WordBookEntrySense` 保存该条目明确选择的 Sense。使用 `(word_book_id, word_id)` 唯一约束，避免一本书重复创建同一 Word 的条目。

不创建单独的 `word_book_words` 或 `word_book_senses` 表。后续用户进度可以稳定引用 `word_book_entry_id`。

### Takeaway

- Word 是否属于某本书，由对应的 `WordBookEntry` 明确表示，不再从 Sense 反向推导。
- 一本书收录哪些释义，由 `WordBookEntrySense` 明确维护；新增 Sense 不会自动加入已有条目。
- `WordBookEntry.position` 和 `note` 分别承载书内排序及书籍编辑层面的备注；用户私有笔记应在未来单独建表。
- 创建 `WordBookEntrySense` 时，业务层必须校验该 Sense 的 `word_id` 与 Entry 的 `word_id` 一致。
- 后续按 Word 记录用户进度时，进度表应引用稳定的 `word_book_entry_id`。
- 当前数据量下这些 JOIN 成本不是主要问题，可针对高频读取增加缓存。
