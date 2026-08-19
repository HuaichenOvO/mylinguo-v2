# Project Memory

本文件记录经过讨论的业务决策及其依据，不作为普通开发日志。决策发生变化时，应保留原决策背景并补充新的结论。同一主题的多次调整合并为一条，日期栏保留首次确定与最近一次修订的时间。

## 短视频 Feed 的内容归属与分页方式

- 日期：2026-08-19
- 状态：MVP 已采用

### 纠结点与依据

- 短视频既可以直接挂到 Word，也可以沿用已有的 `SenseObjectKey`。同一个拼写可能有多个词性和
  释义，视频表达的通常是某一个具体含义，因此只关联 Word 会丢失语义归属。
- Feed 需要持续加载，但一次响应直接携带多个视频文件会拖慢首屏，也无法充分利用播放器的缓存和
  Range 请求。按 offset 翻页在内容插入或删除时还容易重复或跳项。
- MVP 尚无推荐分数、曝光日志或个性化画像，暂时不能声称已有推荐排序。

### 结论

- 不新增视频表。每个短视频继续使用一条 `SenseObjectKey`，`object_type` 固定为 `video`，MVP 的
  `mime_type` 使用 `video/mp4`；`object_key` 是相对仓库根目录 `blobs/` 的路径，例如
  `nz98f0j0c.mp4`，不能包含 `blobs/` 前缀。
- `GET /api/feed` 返回视频对象键、对应 Sense 和所属 Word，不返回服务端拼接的绝对 URL。一个
  Sense 可以有多个视频，每个视频对象是一个独立 Feed item。
- Feed 元数据按 `SenseObjectKey.id` 升序进行 keyset pagination；客户端只回传服务端给出的不透明
  `next_cursor`，不解析或自行构造游标。每页默认 10 条，范围 1～20 条。
- MP4 不内嵌进 Feed JSON，而由 `/blobs/{object_key}` 单独提供。本地阶段后端直接托管 `blobs/`；
  Android 使用启动时配置的后端基址与 `object_key` 拼接地址，避免 API 返回的 `127.0.0.1` 在
  模拟器或真机上不可达。将来切换对象存储或 CDN 时另行定义统一的媒体基址。
- MVP 使用客户端拉取而非 WebSocket/SSE 服务端推送。前端在当前页剩余约 3 条时预取下一页，并且
  同时只允许一个下一页请求；到达 `has_more=false` 后停止。

### Takeaway

- 视频属于 Sense，Word 通过 `Sense.word_id` 得到；不要把短视频复制成 Word 级字段。
- 当前顺序是可复现的内容顺序，不是个性化推荐。需要随机、去重、用户曝光或推荐排序时，应引入
  独立的 Feed 排序/曝光设计，并升级游标内容，不能在现有接口里临时使用数据库随机排序。
- Feed 游标可以跨删除继续向后读取，但不是内容快照；强一致快照不是 MVP 目标。

## WordBook 内容模型与释义题粒度

- 日期：2026-08-06 确定关联粒度与音标归属；2026-08-09 补充书内合并释义与出题粒度
- 状态：MVP 已采用

### 纠结点

- 书与内容的关联粒度需要在四种结构中选择：`WordBook` 与 `Word` 多对多、包含
  `word_book_id`/`word_id`/`sense_id` 的三元关联表、`WordBook` 与 `Sense` 多对多、
  以 `WordBookEntry` 建模书内单词再用 `WordBookEntrySense` 维护选中的 Sense。
- 音标可以挂在 Word 或 Sense：`record`、`export` 等同一拼写在不同词性/释义下读音不同。
- 同一个 Word 在不同 WordBook 中可能选择不同的 Sense 集合。若每个 Sense 各生成一套题，
  多义词就会有多套三阶段释义题；若每次出题都从 `WordBookEntrySense` 聚合 Sense 文本，
  合并逻辑又会落到高频读取路径上。还需决定是否提前创建静态 `WordBookQuestion`。

### 依据

- 预计约 30 本 WordBook、15,000 个 Word；约 20% 的 Word 有多个 Sense，其余基本一词一义。
- 读取远多于写入；内容主要在部署前维护。
- 一本 WordBook 可能只收录某个 Word 的部分 Sense，需要手动维护。
- 需要支持书内单词排序、单词级笔记，并为用户进度提供稳定的关联对象。
- 产品希望一本书中的一个单词始终只有一套三阶段释义题，而不是每个 Sense 一套；
  因此合并后的学习释义属于 `WordBookEntry`，不属于全局 `Word`。
- 三阶段题面和答案都可以从 `Word.text`、`WordBookEntry.learning_definition` 及关联资源
  按规则生成，静态题目表尚未承载独立的人工内容。

### 结论

```text
Word 1:N Sense
WordBook 1:N WordBookEntry N:1 Word
WordBookEntry 1:N WordBookEntrySense N:1 Sense
Sense 1:N SenseObjectKey
```

- `WordBookEntry` 表示一本书中的一个单词条目，保存书内排序（`position`）、书籍编辑层面的
  备注（`note`）和非空 `learning_definition`（该书对这个单词采用的、已合并编辑好的学习释义）。
  使用 `(word_book_id, word_id)` 唯一约束，避免一本书重复创建同一 Word 的条目。
- `WordBookEntrySense` 保存该条目明确选择的 Sense，同时作为 `learning_definition` 的标准
  Sense 来源关系。
- 不创建单独的 `word_book_words` 或 `word_book_senses` 表；`SenseObjectKey` 继续关联 `Sense`。
- `senses` 表增加必填 `phonetic` 字段，不在 `words` 表保存音标。
- 一套释义题以 `word_book_entry_id` 为学习对象，三个阶段共同覆盖该 Entry 选中的全部 Sense。
- MVP 不创建静态 `WordBookQuestion`。题目在创建学习流程时从 Entry 生成，干扰项优先从同一本书
  的其他 Entry 抽取。
- API 为每道题返回正确答案和不少于 5 个候选干扰项；客户端每次展示时抽取 3 个干扰项，与正确答案
  混排并负责判题。
- `visual_to_zh` 由客户端从 Entry 所选 Sense 的视觉素材中随机取一个；无素材时使用客户端兜底。

### Takeaway

- Word 是否属于某本书，由对应的 `WordBookEntry` 明确表示，不从 Sense 反向推导；
  一本书收录哪些释义由 `WordBookEntrySense` 明确维护，新增 Sense 不会自动加入已有条目。
- 创建 `WordBookEntrySense` 时，业务层必须校验该 Sense 的 `word_id` 与 Entry 的 `word_id` 一致；
  新增或修改该关联不会自动改写 `learning_definition`，内容维护流程必须同步校验二者。
- `Sense.definition` 是标准释义内容，`WordBookEntry.learning_definition` 是面向某本书的学习文案，
  两者允许粒度和措辞不同。同一个 Word 在两本书里有两个不同 Entry，可以拥有不同的
  `learning_definition`，但每个 Entry 仍只生成一套三阶段题。
- 书内列表和出题直接读取 `WordBookEntry.learning_definition`，不需要在请求路径上合并多个
  Sense 的文本。用户私有笔记应在未来单独建表。
- 每条 Sense 都必须提供音标，同一 Word 的多个 Sense 可以重复或使用不同音标；音标是文本属性，
  真实发音文件仍通过 `SenseObjectKey` 关联，Sense API 必须返回 `phonetic`。
- 后续按 Word 记录用户进度时，进度表应引用稳定的 `word_book_entry_id`。
- 当前数据量下这些 JOIN 成本不是主要问题，可针对高频读取增加缓存。
- 将来只有在题目出现人工题面、人工干扰项、禁用阶段或版本审核等独立内容后，才考虑静态题目表。

## Android 客户端数据链路与当前原型

- 日期：2026-08-06 确定链路与缓存边界；2026-08-10 在基线 `ab73282` 上校正构建链实测值；2026-08-19 收敛为单 Activity 导航、调整首页入口并将最低版本降至 API 24
- 状态：离线优先方向为 MVP 已采用；Fragment 单次网络请求为阶段性实现

### 纠结点与依据

客户端计划使用 Hilt、Compose Navigation、Retrofit、OkHttp、Room 和 DataStore。需要避免把同一份
数据同时维护为互不一致的网络状态和本地状态，也不能把 WordBook 选中的 Sense 与 Word 的全部 Sense
混为一谈。同时，单词书主链路需要先有可运行的 Fragment UI，并避免 Compose 重组、Fragment View
重建或屏幕旋转导致相同 HTTP 请求被重复发送。完整 Room/Hilt 离线链路仍是 MVP 目标，但不纳入本次
简单网络原型的实现范围。最初由独立 `WordBookActivity` 手写 Fragment 事务和返回栈；随着首页与
单词书链路整合，需要在不合并 Screen 或 ViewModel 的前提下移除 Activity 中的业务导航样板代码。

### 结论

- 目标形态是离线优先的单向数据流：Retrofit/OkHttp 获取数据后事务性写入 Room，界面只持续观察
  Room。主链路为“单词书列表 → 书内 Entry → Word 全部 Sense”。DataStore 只保存上次打开的单词书
  等轻量用户偏好，不保存业务实体。
- 当前原型：应用只保留 `MainActivity`，由 `NavHostFragment` 和 XML Navigation Graph 承载首页及
  三个 ComposeView Fragment。导航图声明目的地、参数与返回关系；Fragment 通过 `NavController`
  和 Safe Args 导航，Activity 不再实现单词书业务导航或手写 Fragment 事务。
- 首页内容区只展示首页文案；自适应导航栏依次为“首页”“探索”“背单词”“我的”，其中“探索”
  和“我的”当前为空入口，“背单词”点击后先进入单词书列表选择学习范围。真正的
  `WordStudyFragment` 仍按背词开发计划从具体单词书内容页启动，不能把当前单词书浏览页误认为
  已经实现的学习 Session。
- 每个页面的 ViewModel 在首次创建时执行一次 Retrofit `suspend` GET，只返回一份结果，不做轮询、
  长连接或分页流；只有用户点击“重试”才再次发起请求。
- Retrofit 使用 Gson converter，并通过 Repository 隔离网络层。原型直接把单次网络结果映射为
  loading/content/empty/error；后续接 Room 时只改 Repository 写入缓存，Screen、ViewModel 与导航图
  的职责边界不变。

### Takeaway

- 书内页面展示 `WordBookEntry.learning_definition`，并只把该 Entry 明确选择的 Sense 作为来源数据；
  单词详情页展示 Word 的全部 Sense。
- Room 是客户端业务数据的单一可观察来源，网络失败时可继续展示已有缓存；DataStore 不替代 Room，
  也不保存成组单词或释义。当前直接网络读取是阶段性实现，不推翻这一方向。
- Fragment 的 View 可以销毁和重建，但同一 Fragment 实例的 ViewModel 会保留请求结果。
- 首页、单词书列表、书内列表和详情均为同一导航图中的 Fragment 目的地；系统返回、顶栏返回、
  配置变更后的目的地恢复均以 `NavController` 返回栈为准，不再维护第二套 Activity 导航接口。
- 顶层“背单词”入口负责把用户带到单词书选择链路；在真正的背词 Fragment 落地前，不新增空壳
  Session 页面，也不把该入口的业务跳转上移到 `MainActivity`。
- 空列表、连接失败、超时、非 2xx、404、5xx、JSON/字段异常均必须落入明确兜底状态。
- 构建链实测值（跑通 `assembleDebug` 后校正）：AGP 9.1.1、Gradle 9.3.1、Compose BOM 2025.12.00、
  Retrofit 3.0.0、Gson 2.14.0；compileSdk 37.1、minSdk 24、targetSdk 37，`sourceCompatibility`
  与 `targetCompatibility` 均为 Java 11。
- 最低支持 Android 7.0（API 24），以覆盖现有 Android 11（API 30）和 Android 13（API 33）设备；
  targetSdk 继续跟随 37。API 24～25 使用普通矢量启动图标，API 26 起使用自适应图标。
- Gradle daemon 的 JVM 由 `android/gradle/gradle-daemon-jvm.properties` 固定为 Java 21
  （`toolchainVersion=21`），并经 settings 中的 foojay-resolver 自动获取；launcher JVM 跟随
  `JAVA_HOME` 且不要求 21，实测 JDK 11 与 JDK 21 都能完成构建。因此构建脚本和评测套件都不需要
  显式导出 `JAVA_HOME`。
- AGP 9 内置 Kotlin 支持，工程未引入 `org.jetbrains.kotlin.android`，只显式启用
  `org.jetbrains.kotlin.plugin.compose` 2.2.10。
- Navigation 2.9.8 已进入依赖并用于当前 Fragment 导航；Hilt、Room、DataStore 和 OkHttp 仍属于
  MVP 目标而非现状。选型时注意 Hilt 2.57.x 与 AGP 9 的 DSL 不兼容，需 2.59.2 及以上。

## 初学组大小与循环队列

- 日期：2026-08-09
- 状态：产品草案已采用

### 纠结点与依据

一次 Session 可以选择较多 Entry，但若全部同时进入答题循环，会增加工作记忆负担。三阶段题还需要
明确是整组统一推进，还是每个 Entry 独立推进，以及答错后恢复到哪个阶段。

### 结论

- 单组数量范围为 5～80，默认值为 15；设置页通过滑动菜单以 5 个词为步长调整默认值。
- 客户端维护待激活队列和循环队列；循环队列最多同时激活 10 个不同的 `WordBookEntry`，完成一个后
  再补入一个。
- 每个 Entry 独立维护 `correct_streak`：`0`、`1`、`2` 分别对应 `visual_to_zh`、`en_to_zh`、
  `zh_to_en`，不同 Entry 的阶段可以交错。
- 任一阶段答错都会将该 Entry 的 `correct_streak` 清零，并在后移后从第一阶段重新开始；连续答对
  三个阶段后通过。答对但尚未通过的 Entry 进入下一阶段并放到循环队列队尾。
- 一本书中的 Entry 分为 `未学`、`复习中`、`已熟记` 三个互斥状态桶；`已熟记` 不再进入该书的
  “未学”或“复习”。

### Takeaway

- 队列容量按激活的 Entry 数计算，不按 Session 总词数或预生成题目总数计算。
- `correct_streak` 同时承担连续正确计数和当前阶段索引；答错不是只重复当前阶段。

## FSRS 风格算法的 MVP 参数语义

- 日期：2026-08-09
- 状态：MVP 已采用

### 纠结点与依据

复习算法草案仍缺少部分初值和边界语义，并混用了概率形式的目标保持率与以天为单位的 Stability。
MVP 希望先采用简单、可执行的规则，暂不以机器学习、历史数据回放或标准 FSRS 拟合为上线前置条件。

### 结论

- `difficulty` 初始值统一为 5；每次更新后裁剪到 \([0,10]\)，再四舍五入保留一位小数。将来可以为
  不同单词设置不同初值。
- MVP 不显式计算 `retrievability` 或目标保持率，直接使用 `review_interval_days = stability_days`。
- `review_count` 按 Entry 计数：初学或复习 Session 完成后增加一次；同一 Session 内因答错重复
  出题不会重复计数。\(P=3\) 视为通过，不发生 lapse。
- 新 Entry 的初始状态为 `(difficulty, stability_days, review_count, lapse_count) = (5, 5, 0, 0)`。
- 先计算未经上限裁剪的 `raw_stability_days`；若其超过 180 天则标记为熟记，实际保存值最高 181 天。
  恰好 180 天时尚未熟记。
- 表现指标按单个 Entry 聚合。每个 Entry 都有三个基础阶段，答错产生的额外作答是表现差异，不额外
  按题数归一化。
- 答题时间由客户端统计题目页前台时长；页面切换和后台时间不计，`visual_to_zh` 扣除实际视频播放
  时长，音频播放时长不扣除。
- MVP 接受人工权重、未显式使用 \(R(t)\) 以及早期 lapse 随后续成功逐渐稀释等算法取舍。

### Takeaway

- `stability_days` 同时是下一次复习间隔；熟记后不再生成 `next_review_at`。
- 熟记判断必须使用封顶前的原始 Stability（是否超过 180 天），否则保存值封顶到 181 天后就无法再
  满足该条件。

## 用户账号与进度的存放方式

- 日期：2026-08-16
- 状态：`users` 表、注册、登录、鉴权与资料修改已实现；进度两层结构已采纳但尚未实现
- 推翻：此前「当前默认所有请求属于同一个已登录用户，暂不建用户校验」的假设

### 纠结点

需要引入基础用户表，并决定用户进度怎么存。最初的设想是不建进度表，把进度定义为「该用户所有已完成 user-session 的聚合查询」。

### 依据

- 内容（WordBook、Word、Sense）由项目统一维护，对所有用户相同，不需要按用户隔离；只有账号和学习进度按用户区分。
- FSRS 是递推而不是聚合：`new_state = f(old_state, 本次表现)`，`difficulty`、`stability_days`、`lapse_count` 每一步都依赖上一步。要从作答记录还原，必须按时间顺序重放该用户该 Entry 的完整历史，不是一次聚合查询能得到的。
- 「今天有哪些 Entry 到期」是 App 打开时的首屏请求。若靠重放得出，成本随使用时长单调增长；若有物化状态，它只是一次 `WHERE next_review_at <= now()` 的索引扫描。
- 熟记判断使用封顶前的 `raw_stability_days`，该原始值不落库，重放时必须完整重算整条链才能复现。
- 正确率、总时长、连续天数这类统计确实是纯聚合，不该冗余成字段。

### 结论

- 新增 `users` 表：`username`（唯一登录标识，大小写不敏感）、`password_hash`、可选 `email` 和 `phone`、`avatar_object_key`、`is_active`。字段细节见 `docs/db-models.md`。
- 密码使用 Argon2id 哈希，随机盐由 PHC 字符串自带。客户端通过 TLS 提交明文，服务端哈希后比对；客户端自行哈希会让该哈希等价于密码。
- 登录标识只用 `username`，MVP 只提供「用户名 + 密码」一种登录方式，邮箱与手机号登录留到 MVP 之后。`email` 和 `phone` 只是可选的联系方式，唯一约束只为避免两个账号绑定同一个联系方式，MVP 阶段直接绑定、不发验证码。
- 不保存 `last_login_at`：这类高频写入的运行时状态用 Redis 等外部存储记录。
- 头像字段存对象存储键而不是完整 URL，与 `SenseObjectKey` 一致；当前恒为 `NULL`，不提供修改接口。
- 进度采用状态表 + 事件日志两层，不采用纯聚合方案：
  - `user_entry_progress`：`(user_id, word_book_entry_id)` 唯一，物化 FSRS 状态与状态桶，是调度的唯一来源，按 `(user_id, next_review_at)` 建索引。
  - `learning_sessions` + `session_answers`：只追加的事件日志，用于统计、历史曲线，以及算法换代时重放重建 progress。

### Takeaway

- 内容表不加 `user_id`；跨用户共享的是内容，隔离的是进度。
- 进度既不是纯聚合也不是纯冗余：日志是事实来源，`user_entry_progress` 是它的可重建读模型。统计类指标走聚合，调度类状态走物化表。
- 换 FSRS 参数或算法时，重放 `session_answers` 即可重建全部 `user_entry_progress`，因此日志必须记录足够的原始作答信息（含答题时长），不能只记结果。

## 登录方式与令牌载体

- 日期：2026-08-17
- 状态：MVP 已采用并已实现

### 纠结点

登录令牌用什么载体：无状态 JWT、数据库里的不透明随机令牌，还是 Redis 会话。

### 依据

- 项目当前只有 FastAPI + SQLAlchemy 异步栈，没有 Redis，引入新基础设施对 MVP 偏重。
- 数据库随机令牌不需要新依赖（`secrets` 是标准库），且天然支持吊销；代价是新增一张表，而项目还没有迁移方案，`users` 表本身也仍缺迁移脚本。
- JWT 不需要新表，但需要管理签名密钥，且无法主动失效单个令牌。
- 当前用量很小，两种方案的性能差异都不构成选择理由。

### 结论

- 采用**无状态 JWT**，HS256，默认有效期 30 天，载荷只放 `sub`（`user_id` 字符串）、`iat`、`exp`。
- 签名密钥来自 `JWT_SECRET_KEY` 环境变量，不提供默认值，长度至少 32 字符（RFC 7518 对 HMAC 密钥长度的要求）。**未配置或过短时服务启动即失败**，而不是等到首次登录返回 500。
- 登录只支持用户名 + 密码。请求体固定 `username` 和 `password`，不接受邮箱或手机号代入。
- 凭据错误统一返回 `401`，且不区分「用户不存在」与「密码错误」。用户名格式不合法也返回 `401` 而不是 `422`。
- 用户不存在时仍执行一次 Argon2 校验（对一个固定的废弃哈希），使两种失败路径的耗时接近。
- `PATCH /api/users/{user_id}` 只允许修改本人账号；目标不存在时也返回 `403`，不返回 `404`。
- 新增 `GET /api/users/me`，供客户端冷启动判断本地令牌是否仍有效。
- 停用账号（`is_active = false`）在登录和鉴权两处都拒绝，返回 `403`。

### 实现上必须保持的约束

以下几条都是安全审查中实测发现并修掉的问题，改动相关代码时不要退回原样：

- `422` 响应体必须剥掉 Pydantic 的 `input` 与 `ctx` 字段（`backend/app/error_handlers.py`）。FastAPI 默认会回显请求内容，缺字段时整个请求体都会出现在响应里，明文密码随之进入崩溃上报和网关日志。
- Argon2 必须在线程池中执行（`security.py` 的 `hash_password_async` / `verify_password_async`）。直接在 async 路由里同步调用会阻塞事件循环约 22 ms，使整个 worker 的所有请求（含 `/health`）串行排队。这不是限流能解决的问题。
- `jwt.decode` 必须带 `options={"require": ["exp", "sub"]}`。缺少 `exp` 的令牌会被视为永不过期。`sub` 只接受纯十进制数字字符串，`int()` 会接受 `" 1 "` 和 `"+1"`，导致同一账号对应多个 `sub`。
- `update_user` 的唯一性检查必须全部排在赋值之前。SQLAlchemy 默认开启 autoflush，先赋值再查询会把挂起的 UPDATE 提前刷库，冲突就在检查函数内部抛出 `IntegrityError`，绕过 `_commit` 的 409 转换而变成 500。
- `HTTPException` 必须由工厂函数每次新建，不能用模块级共享实例。`raise` 会把 traceback 挂在实例上，模块级实例意味着最近一次失败登录的明文密码在进程剩余生命周期内始终可达。

### Takeaway

- 无状态是这次选择付出的代价：**没有登出，也无法吊销单个令牌**，改密码不会让旧令牌失效。需要强制下线时只能更换 `JWT_SECRET_KEY`，代价是所有用户一起掉线。
- 令牌有效期 30 天是在「移动端不想频繁重登」和「无法吊销」之间的折中。如果后续出现踢人、改密码即失效或多设备管理需求，就应该换成数据库令牌或加黑名单，届时无状态的前提不再成立。
- 登录接口刻意不复用注册用的 `Username` 约束类型：如果格式不合法返回 `422`、凭据错误返回 `401`，攻击者就能靠状态码区分「这个用户名不可能存在」和「存在但密码错」。
- 防枚举只做到登录侧，注册侧刻意不做。`POST /api/users` 在邮箱或手机号已被占用时返回 `409` 并在 `detail` 中指明是哪个字段，因此未鉴权的调用方可以借此确认某个邮箱或手机号是否已注册。这是明确接受的取舍：本项目对安全性要求不高，而客户端需要知道具体哪个字段冲突才能给出可用的表单提示。不要为此把响应改成笼统的 `409`。
- 更换 `JWT_SECRET_KEY` 等于让所有已签发令牌立即失效，本地开发每次重新生成密钥都会导致客户端需要重新登录。

## 未决事项

- 登录限流尚未实现。Argon2id 的计算成本在不限流的情况下会成为拒绝服务的放大器；进程内限流对多 worker 无效，需要外部存储。
- 修改密码、找回密码、登出与令牌吊销都未实现。
- Session 的持久化、断线恢复和作答记录结构尚未最终确认，不在选词与答题规则中提前固化；`learning_sessions` 与 `session_answers` 的具体字段随之确定。
- 题目快照是否持久化到 Session 相关表，等 Session 生命周期和恢复规则确认后再决定。
- FSRS 权重的数据校准与模型替换留作后续优化。
