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

- 书内页面展示 `WordBookEntry.learning_definition`，并只把该 Entry 明确选择的 Sense 作为来源数据；单词详情页展示 Word 的全部 Sense。
- Room 是客户端业务数据的单一可观察来源，网络失败时可继续展示已有缓存。
- DataStore 不替代 Room，也不保存成组单词或释义。
- Android 构建链实测值（2026-08-10 在基线 `ab73282` 上跑通 `assembleDebug` 后校正）：
  AGP 9.1.1、Gradle 9.3.1、Compose BOM 2025.12.00、Retrofit 3.0.0、Gson 2.14.0；
  compileSdk 37.1、minSdk 34、targetSdk 37，`sourceCompatibility` 与
  `targetCompatibility` 均为 Java 11。
- Gradle daemon 的 JVM 由 `android/gradle/gradle-daemon-jvm.properties` 固定为 Java 21
  （`toolchainVersion=21`），并经 settings 中的 foojay-resolver 自动获取；launcher JVM
  跟随 `JAVA_HOME` 且不要求 21，实测 JDK 11 与 JDK 21 都能完成构建。因此构建脚本和评测
  套件都不需要显式导出 `JAVA_HOME`。
- AGP 9 内置 Kotlin 支持，工程未引入 `org.jetbrains.kotlin.android`，只显式启用
  `org.jetbrains.kotlin.plugin.compose` 2.2.10。
- Hilt、Room、DataStore、OkHttp 和 Navigation 目前都还没有进入依赖，属于 MVP 目标而非
  现状；选型时注意 Hilt 2.57.x 与 AGP 9 的 DSL 不兼容，需 2.59.2 及以上。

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
- API 为每道题返回正确答案和不少于 5 个候选干扰项；客户端每次展示时抽取 3 个干扰项，与正确答案混排并负责判题。
- `visual_to_zh` 由客户端从 Entry 所选 Sense 的视觉素材中随机取一个；无素材时使用客户端兜底。
- 题目快照是否持久化到 Session 相关表，等 Session 生命周期和恢复规则确认后再决定。
- `SenseObjectKey` 继续关联 `Sense`，本次不调整。

### Takeaway

- 书内列表和出题直接读取 `WordBookEntry.learning_definition`，不需要在请求路径上合并多个 Sense 的文本。
- `Sense.definition` 是标准释义内容，`WordBookEntry.learning_definition` 是面向某本书的学习文案，两者允许粒度和措辞不同。
- 同一个 Word 在两本书里有两个不同 Entry，因此可以拥有不同的 `learning_definition`，但每个 Entry 仍只生成一套三阶段题。
- 将来只有在题目出现人工题面、人工干扰项、禁用阶段或版本审核等独立内容后，才考虑静态题目表。

## 初学组大小与循环队列

- 日期：2026-08-09
- 状态：产品草案已采用

### 纠结点与依据

一次 Session 可以选择较多 Entry，但若全部同时进入答题循环，会增加工作记忆负担。三阶段题还需要明确是整组统一推进，还是每个 Entry 独立推进，以及答错后恢复到哪个阶段。

### 结论

- 单组数量范围为 5～80，默认值为 15；设置页通过滑动菜单以 5 个词为步长调整默认值。
- 客户端维护待激活队列和循环队列；循环队列最多同时激活 10 个不同的 `WordBookEntry`，完成一个后再补入一个。
- 每个 Entry 独立维护 `correct_streak`：`0`、`1`、`2` 分别对应 `visual_to_zh`、`en_to_zh`、`zh_to_en`，不同 Entry 的阶段可以交错。
- 任一阶段答错都会将该 Entry 的 `correct_streak` 清零，并在后移后从第一阶段重新开始；连续答对三个阶段后通过。
- 答对但尚未通过的 Entry 进入下一阶段并放到循环队列队尾。
- 一本书中的 Entry 分为 `未学`、`复习中`、`已熟记` 三个互斥状态桶；`已熟记` 不再进入该书的“未学”或“复习”。

### Takeaway

- 队列容量按激活的 Entry 数计算，不按 Session 总词数或预生成题目总数计算。
- `correct_streak` 同时承担连续正确计数和当前阶段索引；答错不是只重复当前阶段。
- Session 是否持久化以及断线恢复等生命周期规则不属于选词与答题规则文档，后续在 Session 设计中单独确定。

## FSRS 风格算法的 MVP 参数语义

- 日期：2026-08-09
- 状态：MVP 已采用

### 纠结点与依据

复习算法草案仍缺少部分初值和边界语义，并混用了概率形式的目标保持率与以天为单位的 Stability。MVP 希望先采用简单、可执行的规则，暂不以机器学习、历史数据回放或标准 FSRS 拟合为上线前置条件。

### 结论

- `difficulty` 初始值统一为 5；每次更新后裁剪到 \([0,10]\)，再四舍五入保留一位小数。将来可以为不同单词设置不同初值。
- MVP 不显式计算 `retrievability` 或目标保持率，直接使用 `review_interval_days = stability_days`。
- `review_count` 按 Entry 计数：初学或复习 Session 完成后增加一次；同一 Session 内因答错重复出题不会重复计数。
- \(P=3\) 视为通过，不发生 lapse。
- 新 Entry 的初始状态为 `(difficulty, stability_days, review_count, lapse_count) = (5, 5, 0, 0)`。
- 先计算未经上限裁剪的 `raw_stability_days`；若其超过 180 天，则标记为熟记，实际保存值最高为 181 天。恰好 180 天时尚未熟记。
- 表现指标按单个 Entry 聚合。每个 Entry 都有三个基础阶段，答错产生的额外作答是表现差异，不额外按题数归一化。
- 答题时间由客户端统计题目页前台时长；页面切换和后台时间不计，`visual_to_zh` 扣除实际视频播放时长，音频播放时长不扣除。
- MVP 接受人工权重、未显式使用 \(R(t)\) 以及早期 lapse 随后续成功逐渐稀释等算法取舍，数据校准与模型替换留作后续优化。

### Takeaway

- `stability_days` 同时是下一次复习间隔；熟记后不再生成 `next_review_at`。
- 熟记判断必须使用封顶前的原始 Stability，否则保存值封顶后无法再满足“超过 180 天”。
- `stability_days` 的保存上限是 181 天，熟记判断仍使用封顶前的原始值是否超过 180 天。
