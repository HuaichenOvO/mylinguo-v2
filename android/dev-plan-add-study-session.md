# Add Study Session 开发计划

- 日期：2026-08-12
- 状态：待评审
- 范围：以 Android `com.kytech.mylinguo.wordstudy` 为客户端功能边界，包含其所需的后端 API、持久化与同步契约

## 1. 目标

实现从单词书进入一次背词 Session 的完整链路：

1. 获取 Session 的 Entry、题目候选项与资源信息。
2. 准备当前答题窗口所需资源。
3. 用户答题后，按既定三阶段规则更新循环队列和 Entry 学习状态。
4. 本地事务性保存 Session 状态与待提交记录，网络可用时提交，失败后可重试。
5. 支持页面重建；是否支持进程被杀或跨设备恢复由第 3 节的设计门槛决定。

## 2. 已采用约束

以下内容来自 `docs/memory.md`，实现时视为当前约束：

- 一道学习对象是 `WordBookEntry`，不是独立 `Sense`；三个阶段共同覆盖 Entry 的 `learning_definition`。
- 题型顺序为 `visual_to_zh`、`en_to_zh`、`zh_to_en`，由 `correct_streak = 0/1/2` 表示当前阶段。
- 答错将该 Entry 的 `correct_streak` 清零并移到循环队尾；答对但未完成则进入下一阶段并移到队尾；连续答对三阶段后完成。
- Session 总 Entry 数为 5～80，默认 15，以 5 为步长；循环队列最多激活 10 个不同 Entry，完成一个再从待激活队列补一个。
- API 为每题返回正确答案和至少 5 个干扰项；客户端展示时抽取 3 个干扰项，与正确答案混排并判题。
- `visual_to_zh` 从 Entry 所选 Sense 的视觉素材中随机选择；无素材时使用客户端兜底。
- FSRS MVP 初值、更新、封顶、熟记边界及计时语义遵循 `docs/memory.md`，尤其是使用未封顶的 Stability 判断是否超过 180 天。
- Android 的目标数据链路是离线优先：网络响应事务性写入 Room，UI 持续观察 Room；DataStore 只保存轻量偏好，不保存 Session 业务实体。
- 当前客户端仍是 `WordBookActivity + Fragment + ComposeView + 手写 AppContainer`。首版 Session 沿用该运行骨架，不把 Hilt 或 Compose Navigation 迁移作为前置任务。

## 3. 开工前设计门槛

`docs/memory.md` 仍将 Session 持久化、断线恢复、作答记录和题目快照列为未决事项。修改数据库模型或新增 API 前，先确认以下契约，并将最终结论更新到 `docs/memory.md`。

### 3.1 Session 的权威来源和生命周期

需要确认：

- Session 是服务端创建并分配 `session_id`，还是客户端先本地创建、稍后同步。
- Session 的状态枚举及终止条件，例如 `created/preparing/active/completed/abandoned`。
- 同一本书是否允许多个未完成 Session；再次点击“开始背词”时是恢复、替换还是并存。
- 进程被杀后是否必须恢复；是否要求跨设备恢复。

建议：MVP 由服务端创建 Session 并返回稳定 `session_id`；客户端本地优先推进和缓存；同一本书默认只恢复最近一个未完成 Session。跨设备实时接力不纳入首版。

### 3.2 题目是否保存快照

需要确认 Session 创建后，Entry 文案、正确答案、干扰项和资源引用发生内容维护变化时，未完成 Session 是否保持原题。

建议：服务端创建 Session 时保存足以重建题目的内容版本或题目快照；客户端 Room 同步保存收到的题目数据。这样断线恢复和历史记录具有确定性。

### 3.3 作答记录和幂等性

需要确认每次作答至少保存哪些字段：

- 客户端生成的 `answer_id`（UUID，作为幂等键）。
- `session_id`、`word_book_entry_id`、题型/阶段。
- 用户答案、是否正确、作答序号。
- 题目页前台时长、实际视频播放时长、净作答时长。
- 客户端发生时间和服务端接收时间。

建议：每次点击生成不可变作答记录；本地 Outbox 和服务端对 `answer_id` 建唯一约束，重复提交返回成功语义，避免重试造成重复计数。

### 3.4 提交粒度

需要确认按题提交、批量提交或 Session 结束时提交。

建议：用户答题时立即本地事务提交；网络同步按小批次执行，Session 完成时主动 flush。界面推进不等待网络，服务端接口接受幂等批量提交。

## 4. 目标架构与目录

产品关系是“从单词书发起背词”，代码边界是独立的 `wordstudy` 功能。单词书只传递稳定标识，不持有 Session 队列和作答状态。

```text
wordbook UI
    └── startStudy(wordBookId)
            ↓
wordstudy/ui
    └── WordStudyViewModel + WordStudyUiState
            ↓
wordstudy/domain
    ├── StudySessionEngine
    └── Use Cases
            ↓
wordstudy/data
    ├── StudySessionRepository
    ├── remote/StudySessionRemoteDataSource
    └── local/StudySessionLocalDataSource + Room DAO
```

建议目录：

```text
app/src/main/java/com/kytech/mylinguo/wordstudy/
├── data/
│   ├── StudySessionRepository.kt
│   ├── model/
│   ├── local/
│   └── remote/
├── domain/
│   ├── model/
│   ├── StudySessionEngine.kt
│   └── usecase/
└── ui/
    ├── WordStudyFragment.kt
    ├── WordStudyScreen.kt
    ├── WordStudyUiState.kt
    └── WordStudyViewModel.kt
```

职责约束：

- `StudySessionEngine` 是纯 Kotlin 状态转换器：旧状态 + 答题动作 → 新状态及领域效果；不得依赖 Android、Retrofit、Room 或时钟全局变量。
- Use Case 表示一次业务动作，例如创建/恢复 Session、提交答案、完成 Session；负责协调 Engine 和 Repository。
- Repository 决定远程、本地、缓存和同步策略，并向 Domain 暴露稳定接口。
- Data Source 只处理一种来源：Remote 处理 HTTP DTO，Local 处理 Room Entity/DAO。
- ViewModel 串行处理 UI 事件并暴露 `StateFlow<WordStudyUiState>`；Composable 只渲染状态和发送事件。

## 5. 核心模型与事件

Domain 模型先保持与 Retrofit DTO、Room Entity 分离，避免 API 或表结构渗透到队列算法。

建议核心模型：

```text
StudySession
├── id
├── wordBookId
├── status
├── pendingEntryIds
├── activeEntries (最多 10)
├── completedEntryIds
├── currentEntryId
└── revision

StudyEntryState
├── entryId
├── correctStreak
├── questionContent/snapshot
├── accumulatedTiming
└── schedulingSnapshot

AnswerRecord
├── answerId
├── sessionId / entryId / stage
├── selectedAnswer / isCorrect
├── duration fields
└── syncStatus
```

UI 事件至少包括：

- `StartOrResume(wordBookId, requestedSize)`
- `ResourceReady` / `ResourceFailed`
- `SelectAnswer(optionId)`
- `Continue`
- `RetryLoad`
- `RetrySync`
- `LeaveSession`

ViewModel 必须防止重复点击导致同一道题推进两次。建议单线程/串行消费事件，并以 `answer_id` 和本地事务作为第二层保护。

## 6. 分阶段实施

### 阶段 0：确认契约并补齐文档

任务：

- 评审第 3 节四项设计门槛。
- 将确认后的 Session 生命周期、恢复、快照、作答记录和提交策略写入 `docs/memory.md`。
- 设计后端表关系和 API 请求/响应、错误码、幂等行为。
- 若修改 `backend/app/models.py`，同步更新 `docs/db-models.md`。
- 若修改 API 路径、参数、响应或状态码，同步更新 `docs/api.md`。
- 新增后端测试前阅读 `test/backend/README.md`，并为每个测试 Python 文件添加中文模块 docstring。

产出：经确认的领域词汇、状态图、表结构草案和 API 示例。

验收：队列状态、持久化状态和服务端状态之间不存在同名不同义；离线重试和重复请求的结果有明确规定。

### 阶段 1：先实现纯 Domain Engine

任务：

- 建立 `wordstudy/domain/model`，定义 Session、Entry、题型、答案和状态转换结果。
- 实现 `StudySessionEngine`：初始化待激活/循环队列、选择当前题、答对推进、答错重置、完成补位和 Session 完成判定。
- 将随机选视觉资源、抽取 3 个干扰项和选项洗牌所需的随机源作为依赖传入，测试中使用固定随机源。
- 将时间来源作为依赖传入，避免单元测试依赖系统时间。
- 实现 FSRS MVP 更新函数；保持为纯函数，并明确四舍五入与边界顺序。

测试：

- 5、10、15、80 个 Entry 的初始化及最多激活 10 个约束。
- 三次连续答对完成；任一阶段答错清零并移到队尾。
- 完成一个 Entry 后只补入一个；不同 Entry 阶段可交错。
- 同一 Session 内重复作答不重复增加 `review_count`。
- Stability 恰好 180 天与超过 180 天的熟记边界。
- 固定随机种子下视觉资源、干扰项和选项顺序可复现。

验收：Domain 单元测试不依赖 Android Instrumentation、网络或数据库。

### 阶段 2：实现后端 Session 契约

任务：

- 按阶段 0 的确认结果新增 Session、Session Entry/快照、Answer/Progress 等必要模型，避免提前加入未确认字段。
- 创建 Session 时按 `WordBookEntry` 生成题目数据，校验数量范围，并返回至少 5 个有效干扰项。
- 提供创建/恢复 Session、读取 Session、批量提交答案、完成 Session 所需接口。
- 对 `answer_id` 实现服务端幂等；批量请求允许安全重试，并逐条返回接收结果或明确采用全有全无事务。
- 在服务端校验 Entry 属于目标 WordBook、题型合法、答案对应当前 Session 快照。
- 更新部署样例数据，让至少一本书覆盖多 Sense、有/无视觉资源、足够干扰项等场景；保留用户已有的未提交改动，不覆盖其内容。

测试与文档：

- 模型约束、创建 Session、恢复、非法数量、书不存在、干扰项不足、重复 `answer_id`、批量部分失败/回滚、完成 Session。
- 同步更新 `docs/db-models.md`、`docs/api.md` 和必要的部署说明。

验收：后端契约测试通过，OpenAPI 示例足以独立实现 Android DTO。

### 阶段 3：建立 Android 离线优先数据层

任务：

- 引入 Room，并建立单一 `AppDatabase`；Schema 导出纳入版本控制。
- 建立 Remote DTO、Local Entity、Domain Model 三套边界映射。
- Remote Data Source 只封装 Session API；Local Data Source 只封装 DAO 和事务。
- Repository 实现：创建/恢复后写入 Room、持续观察本地 Session、事务性保存一次答题后的 Session 状态与 Outbox、标记同步结果。
- Room 至少保存活动 Session、Entry/题目快照、当前队列顺序、Entry 状态和待提交 Answer Outbox。
- DataStore 仅保存默认组大小等轻量设置，不保存队列或作答记录。
- 在 `AppContainer` 暴露 Repository/Database；Hilt 迁移另行实施，不阻塞该功能。

关键事务：

```text
一次答题本地提交 =
  更新 Session 队列和 Entry 状态
  + 插入不可变 AnswerRecord
  + 插入/更新 Outbox
```

三项必须在同一个 Room 事务中成功或失败，避免 UI 已进入下一题但答案丢失。

测试：

- Retrofit/MockWebServer 契约映射。
- Room DAO、事务回滚、进程重建后的恢复数据。
- Repository 的在线首次加载、缓存命中、断网继续、重复答案、同步成功和同步失败。

验收：ViewModel 不直接依赖 Retrofit API 或 DAO；断网时已下载 Session 可继续答题。

### 阶段 4：资源准备与计时

任务：

- 定义 `StudyResourceLoader`，隔离图片/音频/视频具体库；图片可采用 Coil，音视频可采用 Media3，最终依资源类型确认。
- 只预取当前题和活动窗口中即将出现的资源，不一次性阻塞加载 80 个 Entry。
- 资源准备状态进入 UI State：`preparing/ready/degraded/error`。
- 规定资源不可用时的题型降级：`visual_to_zh` 使用既定客户端兜底，不因单个资源失败丢弃整个 Session。
- 实现前台计时器：页面进入后台或被遮挡时暂停；`visual_to_zh` 净时长扣除实际视频播放时长，音频时长不扣除。

测试：资源成功、超时、404、缓存命中、应用切后台、视频暂停/重复播放和兜底路径。

验收：首题可用后即可开始，后续预取不阻塞作答；计时逻辑有确定性单元测试。

### 阶段 5：ViewModel、UI 与导航

任务：

- 顶层自适应导航栏的“背单词”入口先进入单词书列表，供用户选择学习范围；这只是背词流程的入口，
  不等同于已经创建 Session。
- 在 `wordstudy/ui` 建立独立 `WordStudyViewModel` 和 `WordStudyUiState`。
- UI State 显式覆盖：首次加载、资源准备、答题、答案反馈、完成、可恢复错误、不可恢复错误和待同步提示。
- ViewModel 通过 Use Case 驱动 Domain Engine 和 Repository，串行处理答案事件。
- 在当前单词书内容页（现有 `WordListFragment/Screen`）增加开始/继续背词入口，只传 `wordBookId` 和必要展示文本。
- 扩展 `WordBookNavigator` 或建立更合适的顶层导航契约，打开 `WordStudyFragment`；Session 状态不放进 Fragment arguments，只传稳定 ID。
- 答题界面显示阶段、当前进度、选项、反馈和资源兜底；提交中不阻塞继续答题。
- 明确返回行为：离开未完成 Session 时自动保存，并按阶段 0 的决定提示继续或放弃。

测试：

- ViewModel 状态转换、重复点击、恢复、资源失败、提交失败不阻塞、完成状态。
- Compose UI 的三种题型、选项反馈、进度、错误/重试、可访问性语义。
- Instrumented 导航链路：单词书 → 开始/继续背词 → 作答 → 返回 → 恢复。

验收：旋转或 Fragment View 重建不会重新创建 Session、重复请求或丢失当前题。

### 阶段 6：可靠同步与完成结算

任务：

- 实现前台小批次同步；应用切后台或网络恢复时使用 WorkManager 做最终一致性补偿。
- 设置指数退避和网络约束；只发送未确认 Outbox 项。
- Session 完成时先本地落盘，再主动 flush；网络失败时显示“已保存在本机，稍后同步”。
- 服务端确认后事务性更新 Answer 同步状态和 Session revision。
- 处理服务端冲突：区分可安全接受的重复提交、过期 revision 和不可恢复的内容错误。

测试：进程退出前未同步、WorkManager 重试、同一批次重复发送、部分确认、服务端 409/422/5xx。

验收：网络抖动和进程重启不会丢答案，也不会让同一答案重复影响学习进度。

### 阶段 7：端到端验证与发布保护

任务：

- 使用真实后端样例数据跑通在线、飞行模式、恢复网络、进程重启和 Session 完成。
- 检查 5、15、80 词 Session 的首题等待时间、内存和资源缓存占用。
- 增加关键日志：Session 创建/恢复、答案本地提交、Outbox 同步、冲突和完成；日志不得包含不必要的用户答案明文或敏感信息。
- 为 Room migration、API 向后兼容和失败回滚制定检查项。
- 若风险较高，通过开发开关或灰度入口发布，不影响现有单词书浏览链路。

验收：单元测试、Repository/DAO 测试、Compose 测试、导航测试和后端测试全部通过；离线恢复人工测试清单通过。

## 7. 推荐 Use Case 清单

仅为跨对象的业务动作建立 Use Case，简单读取不要机械包装：

- `StartOrResumeStudySessionUseCase`：校验组大小，创建或恢复 Session，准备首个活动窗口。
- `AnswerStudyQuestionUseCase`：调用 Engine 计算新状态，并通过 Repository 原子保存状态与 Answer Outbox。
- `CompleteStudySessionUseCase`：计算每个 Entry 的最终 FSRS 更新，标记本地完成并触发同步。
- `SyncPendingStudyAnswersUseCase`：批量发送 Outbox，处理幂等确认和冲突。

`StudySessionEngine` 不访问 Repository。Use Case 可以调用 Engine 和 Repository。这条边界是后续测试和演进的核心。

## 8. 测试分层与最低覆盖

| 层级 | 重点 | 工具 |
|---|---|---|
| Domain | 队列、阶段、FSRS、计时、确定性随机 | JUnit + coroutine test（如需要） |
| Data mapping | DTO/Entity/Domain 映射和非法字段 | JUnit |
| Remote | 路径、请求体、响应、错误码 | Retrofit + MockWebServer |
| Local | DAO、事务、恢复、Outbox | Room in-memory tests |
| Repository | 离线优先、缓存、同步与冲突 | Fakes + coroutine test |
| ViewModel | UDF 状态转换、重复事件和生命周期 | JUnit + coroutine test |
| Compose | 三题型、反馈、错误和可访问性 | Compose UI Test |
| Navigation/E2E | 入口、返回、恢复和完成 | Android instrumented tests |
| Backend | 模型、API、幂等和事务 | 现有 pytest 套件 |

测试命名应继续描述行为边界；新增关键行为可沿用项目当前 `B*` 编号方式，但先建立一份 Session 行为清单，避免编号与需求脱节。

## 9. 实施顺序与提交边界

建议按以下顺序拆分可审查提交：

1. 决策文档、状态图和 API/表结构设计。
2. Domain 模型、Engine 与纯单元测试。
3. 后端模型/API/测试及同步文档。
4. Android Room、Data Source、Repository 与数据测试。
5. 资源加载和计时组件及测试。
6. ViewModel、Compose UI 和导航。
7. Outbox/WorkManager 同步与离线恢复。
8. 端到端测试、性能检查和发布保护。

每个提交保持现有单词书浏览功能可构建、可测试；不要在同一个提交中同时迁移 Hilt、Compose Navigation 和实现 Session 主链路。

## 10. 完成定义

- 用户能从指定单词书创建或恢复 5～80 词 Session。
- 循环队列、三阶段推进、答错重置和 FSRS MVP 规则与 `docs/memory.md` 一致。
- 当前题所需资源可准备，资源失败有明确兜底，后续资源采用有界预取。
- 每次答题先原子保存到 Room，再推进界面；断网和进程重启不丢失已确认点击的答案。
- 重复网络提交不会重复更新服务端进度。
- UI 只观察 ViewModel 状态；ViewModel 不直接访问 Retrofit/DAO；Engine 不访问 Repository。
- 数据库、API 和业务决策文档与实现同步。
- 现有单词书浏览、详情和返回导航测试无回归，新增 Session 的各层测试通过。

## 11. 明确不纳入首版的事项

- 为了实现 Session 而整体迁移到 Hilt 或 Compose Navigation。
- 机器学习拟合或完整标准 FSRS 替换。
- 跨设备实时同步正在作答的当前题，除非阶段 0 明确把它提升为 MVP 需求。
- 一次性下载一本书的全部媒体资源。
- 在 Composable 或 `WordBookDetailViewModel` 中维护 Session 队列和背词算法。
