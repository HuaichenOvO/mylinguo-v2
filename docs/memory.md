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

## 音标归属

- 日期：2026-08-06
- 状态：MVP 已采用

### 纠结点与依据

音标可以放在 Word 或 Sense；但 `record`、`export` 等同一拼写在不同词性/释义下可能读音不同。

### 结论

在 `senses` 表增加必填 `phonetic` 字段，不在 `words` 表保存音标。

### Takeaway

- 每条 Sense 都必须明确提供音标；同一 Word 的多个 Sense 可以重复或使用不同音标。
- 音标是文本属性，真实发音文件仍通过 `SenseObjectKey` 关联。
- Sense API 必须返回 `phonetic`。

## Android 客户端主链路与缓存边界

- 日期：2026-08-06
- 状态：MVP 已采用

### 纠结点与依据

客户端计划使用 Hilt、Compose Navigation、Retrofit、OkHttp、Room 和
DataStore。需要避免把同一份数据同时维护为互不一致的网络状态和本地状态，也不能把
WordBook 选中的 Sense 与 Word 的全部 Sense 混为一谈。

### 结论

Android MVP 采用离线优先的单向数据流：Retrofit/OkHttp 获取数据后事务性写入
Room，界面只持续观察 Room。主链路为“单词书列表 → 书内 Entry → Word 全部
Sense”。DataStore 只保存上次打开的单词书等轻量用户偏好，不保存业务实体。

### Takeaway

- 书内页面只展示 `WordBookEntry` 明确选择的 Sense；单词详情页展示 Word 的全部 Sense。
- Room 是客户端业务数据的单一可观察来源，网络失败时可继续展示已有缓存。
- DataStore 不替代 Room，也不保存成组单词或释义。
- Android 构建链采用 AGP 9.1.1、Gradle 9.3.1、Hilt 2.59.2 和 JDK 21；
  Hilt 2.57.x 与 AGP 9 的 DSL 不兼容。客户端以 SDK 36.1 编译、targetSdk 36，
  并输出 Java 17 兼容字节码。

## Android 单词书 Fragment 原型的请求生命周期

- 日期：2026-08-06
- 状态：阶段性已采用

### 纠结点与依据

单词书主链路需要先快速完成可运行的 Fragment UI，同时避免 Compose 重组、
Fragment View 重建或屏幕旋转导致相同 HTTP 请求被重复发送。完整 Room/Hilt
离线链路仍是 MVP 目标，但不纳入本次简单网络原型的实现范围。

### 结论

- Kotlin 目录使用合法包名 `wordbook/`，由独立 `WordBookActivity` 承载三个
  ComposeView Fragment；MainActivity 负责提供入口。
- 三个页面分别对应单词书列表、书内 Entry 列表和 Word 全部 Sense。
- 每个页面的 ViewModel 在首次创建时执行一次 Retrofit `suspend` GET；请求只返回
  一份结果，不做轮询、长连接或分页流。只有用户点击“重试”才再次发起请求。
- Retrofit 使用 Gson converter，并通过 Repository 隔离网络层。当前原型直接将
  单次网络结果映射为 loading/content/empty/error；后续接 Room 时由 Repository
  改为写入缓存，UI 与 Fragment 导航结构无需改变。

### Takeaway

- Fragment 的 View 可以销毁和重建，但同一 Fragment 实例的 ViewModel 会保留请求结果。
- 空列表、连接失败、超时、非 2xx、404、5xx、JSON/字段异常均必须落入明确兜底状态。
- 当前直接网络读取是阶段性实现，不推翻 Room 作为最终客户端业务数据来源的既定方向。

## 书内合并释义与释义题粒度

- 日期：2026-08-09
- 状态：MVP 已采用

### 纠结点

同一个 Word 在不同 WordBook 中可能选择不同的 Sense 集合。若每个 Sense 分别生成一套题，会让一个多义词产生多套三阶段释义题；若每次出题都从 `WordBookEntrySense` 聚合 Sense 文本，又会把内容合并逻辑放进高频读取路径。还需要决定是否提前创建静态 `WordBookQuestion`。

### 依据

- 产品希望一本书中的一个单词始终只有一套三阶段释义题，而不是每个 Sense 一套。
- 不同词书可为同一个 Word 选择不同的 Sense 集合，所以合并后的学习释义属于 `WordBookEntry`，不属于全局 `Word`。
- `WordBookEntrySense` 仍能保留书内学习释义对应哪些标准 Sense，并继续支持 Sense 级音频、图片等资源。
- 三阶段题面和答案目前都可以从 `Word.text`、`WordBookEntry.learning_definition` 及关联资源按规则生成；静态题目表尚未承载独立的人工内容。
- Session 的持久化、断线恢复和作答记录结构仍未最终确认，不应在本次改动中提前固化。

### 结论

- 在 `WordBookEntry` 增加非空 `learning_definition`，保存该书对这个单词采用的、已经合并编辑好的学习释义。
- 一套释义题以 `word_book_entry_id` 为学习对象，三个阶段共同覆盖该 Entry 选中的全部 Sense。
- 保留 `WordBookEntrySense` 作为 `learning_definition` 的标准 Sense 来源关系；新增或修改关联不会自动改写合并释义，内容维护流程必须同步校验二者。
- MVP 不创建静态 `WordBookQuestion`。题目在创建学习流程时从 Entry 生成，干扰项优先从同一本书的其他 Entry 抽取。
- 题目快照是否持久化到 Session 相关表，等 Session 生命周期和恢复规则确认后再决定。
- `SenseObjectKey` 继续关联 `Sense`，本次不调整。

### Takeaway

- 书内列表和出题直接读取 `WordBookEntry.learning_definition`，不需要在请求路径上合并多个 Sense 的文本。
- `Sense.definition` 是标准释义内容，`WordBookEntry.learning_definition` 是面向某本书的学习文案，两者允许粒度和措辞不同。
- 同一个 Word 在两本书里有两个不同 Entry，因此可以拥有不同的 `learning_definition`，但每个 Entry 仍只生成一套三阶段题。
- 将来只有在题目出现人工题面、人工干扰项、禁用阶段或版本审核等独立内容后，才考虑静态题目表。
