# 后端 · 单词书 Memory

本文件只记录后端单词书领域中会影响后续设计的已采用决策及其依据，不作为开发日志。

## WordBook 内容模型与释义题粒度

- 日期：2026-08-06 确定关联粒度与音标归属；2026-08-09 补充书内合并释义与出题粒度
- 状态：MVP 已采用

### 纠结点与依据

- 书与内容的关联粒度曾在 Word 多对多、书/词/Sense 三元关联、Sense 多对多、
  `WordBookEntry` + `WordBookEntrySense` 四种结构中选择。
- 同一个 Word 在不同书中可能选择不同的 Sense 集合；产品要求一本书里的一个单词只有一套三阶段
  释义题，而不是每个 Sense 一套。
- 需要支持书内排序、编辑备注和稳定的用户进度关联对象；内容主要在部署前维护，读取远多于写入。
- `record`、`export` 等同一拼写在不同词性或释义下可能读音不同，因此音标不能简单归到 Word。

### 结论

```text
Word 1:N Sense
WordBook 1:N WordBookEntry N:1 Word
WordBookEntry 1:N WordBookEntrySense N:1 Sense
Sense 1:N SenseObjectKey
```

- `WordBookEntry` 表示一本书中的一个单词条目，保存 `position`、`note` 和非空的
  `learning_definition`；使用 `(word_book_id, word_id)` 唯一约束。
- `WordBookEntrySense` 保存该 Entry 明确选择的 Sense，同时作为 `learning_definition` 的标准
  Sense 来源关系。不创建 `word_book_words` 或 `word_book_senses`。
- `senses` 表的 `phonetic` 必填；真实发音文件仍通过 `SenseObjectKey` 关联。
- 一套释义题以 `word_book_entry_id` 为学习对象，三个阶段共同覆盖该 Entry 选中的全部 Sense。
- MVP 不创建静态 `WordBookQuestion`。题目在创建学习流程时从 Entry 生成，干扰项优先从同一本书
  的其他 Entry 抽取。
- API 为每道题返回正确答案和不少于 5 个候选干扰项；视觉题资源来自 Entry 所选 Sense。

### Takeaway

- Word 是否属于某本书由 `WordBookEntry` 明确表示；书收录哪些释义由 `WordBookEntrySense` 维护，
  新增 Sense 不会自动加入已有条目。
- 创建 `WordBookEntrySense` 时，业务层必须校验 Sense 与 Entry 指向同一 Word；修改关联不会自动改写
  `learning_definition`，内容维护流程必须同步校验二者。
- `Sense.definition` 是标准释义，`WordBookEntry.learning_definition` 是书内学习文案，允许粒度和措辞不同。
- 书内列表和出题直接读取 `learning_definition`，不在请求路径上动态合并 Sense 文本。
- 用户私有笔记应另建表；后续按 Word 记录进度时应引用稳定的 `word_book_entry_id`。
- 当前数据量下 JOIN 成本不是主要问题；只有题目出现独立人工内容后才考虑静态题目表。
