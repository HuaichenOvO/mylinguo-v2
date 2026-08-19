# TODO

按「端 × 业务」拆成六个 section。每条只写待办，已完成的能力不重复列出；决策依据以 `docs/memory.md` 为准，未决事项也在那里维护。

- `P0` 阻塞其他工作或存在安全问题，应优先处理。
- `P1` 首版必须具备。
- `P2` 首版之后再做。
- 「依赖」指必须先完成的另一条待办，跨 section 时注明所在 section。
- `[x]` 表示已完成，保留在列表里是因为它记录了一个仍然生效的约束或取舍。

当前状态速览：后端有单词书与单词的只读查询、用户注册、登录与 Bearer 鉴权、资料修改；Android 只有单词书三个页面的单次网络原型；背单词在两端都还没有代码，只有 `docs/product/word-learning.md`、`docs/product/FSRS.md` 两份产品文档、`scripts/fsrs_simulator.py` 命令行模拟器和 `android/dev-plan-add-study-session.md` 开发计划。

---

## 1. 后端 · 用户

已有 `users` 表、注册、登录、Bearer 鉴权、`GET /api/users/me` 和资料修改的所有权校验。剩下的缺口是密码与头像的写入，以及运维层面的限流和迁移。

- [x] `P0` **登录接口** `POST /api/auth/login`。用户名 + 密码，大小写不敏感，凭据错误统一 `401` 且格式不合法也返回 `401`，用户不存在时补跑一次 Argon2 校验做时序对齐。
- [x] `P0` **鉴权与会话令牌**。选定无状态 JWT（HS256，默认 30 天），`backend/app/tokens.py` 签发与校验，`backend/app/dependencies.py` 提供 `get_current_user`。决策与吊销取舍见 `docs/memory.md`。
- [x] `P0` **给现有接口加访问控制**。`PATCH /api/users/{user_id}` 只允许本人，目标不存在也返回 `403`；另加 `GET /api/users/me` 供客户端判断登录态。
- [ ] `P1` **登出与令牌吊销**。当前是无状态 JWT，签发后无法主动失效：没有登出接口，改密码也不会让旧令牌失效，强制下线只能更换 `JWT_SECRET_KEY` 让所有人一起掉线。做这条等于把令牌改成数据库随机令牌或加黑名单，无状态前提不再成立。与下面的「修改密码」一并考虑。
- [ ] `P1` **修改头像**。`users.avatar_object_key` 字段已存在但恒为 `NULL`，没有写入接口。需要一并决定上传方式：客户端直传对象存储后回填 key，还是经后端中转。前者要加预签名 URL 接口，后者要加文件大小与 MIME 校验。参考 `sense_object_keys` 只存键不存 URL 的既有做法。
- [ ] `P1` **修改密码** `POST /api/users/{user_id}/password`。必须校验旧密码。刻意没有放进 `PATCH /api/users`：该接口的 schema 设了 `extra="forbid"`，传 `password` 会返回 `422`。注意改密码后旧令牌仍然有效，除非先做上面的吊销。
- [ ] `P1` **数据库迁移方案**。目前靠 `Base.metadata.create_all` 建表，`backend/deploy/` 下只有一个手写的 `add_word_book_entry_learning_definition.sql`。新增的 `users` 表没有对应迁移脚本，已部署环境无法升级。建议引入 Alembic 并补齐历史迁移。影响后端全部表，放在本节是因为 `users` 是最新且尚无脚本的表。
- [ ] `P1` **登录速率限制**。`POST /api/auth/login` 需要按 IP 和按账号双维度限流，否则 Argon2id 的计算成本会变成拒绝服务的放大器。进程内限流对多 worker 无效，需要外部存储。
- [ ] `P2` **`last_login_at` 等运行时状态写入 Redis**。已决定不进 `users` 表，需要确定键结构与过期策略。
- [ ] `P2` **生产环境禁止开启 `SQL_ECHO`**。该开关会把 INSERT/UPDATE 的绑定参数打到 stdout，其中包含 `password_hash`。属于部署约定，代码层面暂不强制。
- [x] `P2` **账号停用**。`users.is_active` 在登录和鉴权两处都会拒绝，返回 `403`。字段本身早已存在，这次顺带接上了读取逻辑。
- [ ] `P2` **邮箱或手机号登录**。MVP 之后再开发。届时登录接口需要从固定的 `username` 字段改为可辨识的凭据字段，注意两点：`email` 和 `phone` 都可空，未绑定的账号不能用这两种方式登录；用户名规则只允许字母、数字、`_`、`-`，与邮箱和 E.164 手机号的字符集天然不重叠，因此可以靠格式判断凭据类型而不需要客户端指定。
- [ ] `P2` **邮箱与手机号验证码**。MVP 已决定直接绑定不发验证码，等有找回密码需求时再做。找回密码依赖验证码，而验证码又依赖已绑定的联系方式，因此这条也是「忘记密码」功能的前置。

## 2. 后端 · 单词书

当前已有三个只读查询接口和 `backend/deploy/load_sample_data.py` 样板数据加载器。

- [ ] `P1` **`object_key` 到访问 URL 的生成**。接口目前原样返回对象存储键，客户端无法直接播放音频或加载图片。需要决定是后端返回完整 URL、返回预签名 URL，还是下发 CDN 前缀由客户端拼接。Android 的音频与图片能力依赖此项。
- [ ] `P2` **写入型内容维护 API**。创建和编辑 WordBook、WordBookEntry、Sense 目前只能靠加载器脚本。内容主要在部署前维护，读远多于写，所以优先级不高。
- [ ] `P2` **`WordBookEntrySense` 的一致性校验统一入口**。`Sense.word_id == WordBookEntry.word_id` 目前由业务层负责（见 `docs/db-models.md`），但没有统一的写入入口来保证，加载器和未来的写入 API 各写一遍容易漏。
- [ ] `P2` **`learning_definition` 与 Sense 来源的同步检查工具**。新增或修改 `WordBookEntrySense` 不会自动改写合并释义，内容维护流程需要一个能列出「Sense 变了但合并释义没更新」的校验命令。
- [ ] `P2` **按用户返回书内进度摘要**。书内列表页需要显示每个 Entry 处于未学/复习中/已熟记哪个桶。依赖 section 3 的 `user_entry_progress` 表和 section 1 的鉴权。

## 3. 后端 · 背单词

完全没有实现。`docs/memory.md` 已定下选词规则、三阶段状态机和 FSRS 参数语义，`scripts/fsrs_simulator.py` 是可移植的参考实现。

- [ ] `P0` **确认四项 Session 契约并更新 `docs/memory.md`**。`android/dev-plan-add-study-session.md` 第 3 节已列出：Session 的权威来源与生命周期、题目是否保存快照、作答记录字段与幂等键、提交粒度。这四项是本 section 其余所有工作的前置。
- [ ] `P1` **`user_entry_progress` 表**。`(user_id, word_book_entry_id)` 唯一，物化 `difficulty`、`stability_days`、`review_count`、`lapse_count`、`next_review_at` 和状态桶，按 `(user_id, next_review_at)` 建索引。它是复习调度的唯一来源。依赖：section 1 的 `users` 表（已完成）。
- [ ] `P1` **`learning_sessions` + `session_answers` 表**。只追加的事件日志。必须记录足够重建 FSRS 输入的原始信息，含题目页前台时长、视频播放时长和净作答时长，否则换算法后无法重放重建。依赖：上面的契约确认。
- [ ] `P1` **FSRS 引擎移植到后端**。把 `scripts/fsrs_simulator.py` 的评分与更新逻辑做成可单测的纯函数模块。注意熟记判断必须使用未封顶的 `raw_stability_days`，保存值封顶 181 天。
- [ ] `P1` **创建 Session 接口**。按 `docs/product/word-learning.md` 的选词规则返回 Entry、正确答案和不少于 5 个干扰项，干扰项优先取自同一本书的其他 Entry。
- [ ] `P1` **提交作答接口**。以客户端生成的 `answer_id` 作为幂等键，重复提交必须返回同一结果。
- [ ] `P1` **Session 结算接口**。按 Entry 聚合表现指标，调用 FSRS 引擎更新 `user_entry_progress`，`review_count` 每个 Session 只加一次。
- [ ] `P1` **待复习查询接口**。`WHERE user_id = ? AND next_review_at <= now()`，是 App 首屏请求，必须走索引而不是重放日志。
- [ ] `P2` **重放重建命令**。从 `session_answers` 重建全部 `user_entry_progress`，用于 FSRS 参数调整后的数据迁移。
- [ ] `P2` **FSRS 权重的数据校准**。MVP 接受人工权重，等有真实数据后再优化。

## 4. Android · 用户

完全没有实现，目前没有任何账号相关的界面或存储。

- [ ] `P1` **注册与登录页面**。登录页只放用户名和密码两个输入框，MVP 不做邮箱或手机号登录，输入框提示语也不应暗示可以用它们登录。注册页的邮箱和手机号是可选的联系方式。字段校验规则与后端保持一致：用户名 3～32 位且只允许字母、数字、`_`、`-`，密码 8～128 位，手机号 E.164 格式。依赖：section 1 的登录接口。
- [ ] `P1` **令牌存储**。要存的是一个 JWT 字符串和它的过期时间（登录响应的 `expires_in`，默认 30 天）。不能放进普通 SharedPreferences 或 Room，用 EncryptedSharedPreferences 或 Keystore。
- [ ] `P1` **OkHttp 拦截器附加令牌并统一处理 `401`**。当前 `WordBookApi` 直接裸调 Retrofit，没有拦截器。`401` 一律清除本地令牌并跳登录页；注意 `403` 不能同样处理 —— 它表示令牌有效但无权限（账号停用或越权），重新登录并不能解决。
- [ ] `P1` **未登录状态的启动分流**。冷启动时调 `GET /api/users/me` 验证本地令牌，`200` 进主界面，`401` 进登录页。不能只看本地过期时间，因为服务端更换 `JWT_SECRET_KEY` 会让未过期的令牌也失效。
- [ ] `P2` **资料编辑页**。对应 `PATCH /api/users/{user_id}`，注意邮箱和手机号传 `null` 是解绑、不传是不变这一语义。
- [ ] `P2` **头像选择与上传**。依赖 section 1 的头像接口，以及上传方式（直传还是中转）的决定。
- [ ] `P2` **修改密码页**。依赖 section 1 的修改密码接口。

## 5. Android · 单词书

已有唯一 `MainActivity` 的导航图承载首页和三个 ComposeView Fragment（单词书列表、书内 Entry 列表、Word 全部 Sense），首页通过自适应导航栏的“背单词”入口进入单词书列表。数据走 Retrofit 单次请求，有 loading/content/empty/error 四态和重试。

- [ ] `P1` **接入 Room，转为离线优先**。这是 `docs/memory.md` 里的既定方向，当前的直接网络读取是阶段性实现。网络响应事务性写入 Room，UI 只持续观察 Room。改动应集中在 `WordBookRepository`，UI 与 Fragment 导航结构不需要变。
- [ ] `P1` **音频播放与图片加载**。`SenseObjectKey` 目前只拿到键，无法播放。依赖：section 2 的 URL 生成方案。
- [ ] `P2` **DataStore 保存上次打开的单词书**。已定只存轻量偏好，不存业务实体。
- [ ] `P2` **书内列表显示学习状态**。每个 Entry 标出未学/复习中/已熟记。依赖：section 2 的进度摘要接口。
- [ ] `P2` **迁移到 Hilt**。当前是手写 `AppContainer` 注入缝，可用但样板代码会随 feature 增多而变多。注意 Hilt 2.57.x 与 AGP 9 的 DSL 不兼容，需 2.59.2 及以上。
- [ ] `P2` **迁移到 Compose Navigation**。当前是 Fragment + ComposeView。首版背词沿用现有骨架，不把这项作为前置任务。

## 6. Android · 背单词

完全没有实现。`android/dev-plan-add-study-session.md` 已给出 `com.kytech.mylinguo.wordstudy` 的目标架构和阶段 0～7 的实施顺序，本节按该计划的粒度归纳。

- [ ] `P1` **纯 Domain Engine**。三阶段状态机、循环队列和待激活队列，不依赖 Android 框架，可用 JVM 单测覆盖。规则见 `docs/memory.md`：答错清零 `correct_streak` 并移到队尾重新从第一阶段开始，答对未通过则进入下一阶段并移到队尾，循环队列最多同时激活 10 个 Entry。
- [ ] `P1` **Session 的 Room 持久化**。本地事务性保存 Session 状态与待提交记录。依赖：section 3 的契约确认，以及 section 5 的 Room 接入。
- [ ] `P1` **答题界面与四类题型渲染**。`visual_to_zh` 从 Entry 所选 Sense 的视觉素材中随机取一个，无素材时使用客户端兜底；每次展示抽 3 个干扰项与正确答案混排，判题在客户端完成。
- [ ] `P1` **计时语义**。统计题目页前台时长，页面切换和后台不计，`visual_to_zh` 扣除实际视频播放时长，音频播放时长不扣除。这三条直接影响 FSRS 的答题时间分。
- [ ] `P1` **资源预取**。当前答题窗口所需的音频与图片需要提前准备好，否则会在翻题时卡顿。依赖：section 5 的音频与图片能力。
- [ ] `P1` **离线提交与重试**。网络可用时提交作答记录，失败可重试，重复提交靠 `answer_id` 幂等键保证不重复计分。
- [ ] `P1` **设置页的单组数量**。范围 5～80，默认 15，滑动菜单以 5 为步长。存在 DataStore。
- [ ] `P2` **进程被杀后的恢复**。是否必须支持取决于 section 3 的 Session 生命周期契约；跨设备接力已明确不纳入首版。
- [ ] `P2` **端到端验证**。覆盖从单词书进入 Session、完成一组、结算并更新进度的完整链路。
