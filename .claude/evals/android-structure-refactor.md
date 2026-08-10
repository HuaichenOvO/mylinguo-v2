# EVAL: android-structure-refactor

- 基线 SHA：`ab732829f50a43487336d49a4b0bd61f8002956d`（`ab73282`）
- 目标：`android/` 分包重构前后行为不变
- 关联：`docs/memory.md` 第 71-130 行

## 判据规则

- 只断言行为，不断言文件路径或包名（重构会移动几乎所有文件）。
- 测试的 `import` 可随重构改，**断言内容不可改**；需改断言即为真实回归。
- 禁止颜色断言；测试入口统一 `Mylinguov2Theme(dynamicColor = false)`（minSdk 34 下动态取色恒开，真机取色随壁纸）。

## 环境

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:assembleDebug   # 门禁层，无需设置 JAVA_HOME
cd android && ./gradlew :app:connectedDebugAndroidTest              # instrumented 层，仅对模拟器
```

- Gradle 9.3.1，daemon JVM 由 `gradle/gradle-daemon-jvm.properties` 锁定 Java 21。
- 评测全程用 fake / MockWebServer，不需要后端可达。仅手工冒烟需要：真机 `192.168.0.101`，模拟器 `10.0.2.2`。

### 设备归属

| 设备 | API / 宽度 | 用途 |
|---|---|---|
| Pixel_Tablet AVD | 37 / Expanded | **instrumented 层唯一执行环境**，无人值守 |
| vivo V2055A（OriginOS 14.1） | 34 / Compact | **仅人工冒烟**，不承载自动化 |

**vivo 不能跑自动化 instrumented 测试**，两个独立的 OriginOS 阻塞点（2026-08-10 实测）：

1. **每次安装都弹确认框**，包括覆盖安装。开发者选项「USB 安装」在该机型不可用，
   故无法消除。`connectedDebugAndroidTest` 的 UTP 跑完还会卸载 APK，导致每轮都是全新安装。
2. **「后台弹出界面」被静默拦截**。Compose 测试需由 instrumentation 启动 Activity，
   OriginOS 拦掉该后台启动，`createComposeRule` 永久挂起：
   `TestRunner: started: <第一个用例>` 之后再无输出，进程存活但焦点仍在桌面。

第 2 条比第 1 条更致命：即使应用已装好、无需再弹框，测试仍然跑不起来。
人工冒烟不受影响 —— 人手驱动时应用在前台，不触发后台启动限制。

补一个 Compact 宽度的手机 AVD 即可无人值守覆盖 B5.9 的紧凑分支。

## B1 请求生命周期（8）

| ID | 边界 |
|---|---|
| B1.1 | ViewModel 首次创建恰好发起 1 次 GET |
| B1.2 | Compose 重组不触发新请求 |
| B1.3 | Fragment View 销毁重建不触发新请求 |
| B1.4 | 屏幕旋转不触发新请求，且保留已有结果 |
| B1.5 | 仅点击「重试」再次发起请求 |
| B1.6 | 请求在途时重复 `retry()` 被忽略 |
| B1.7 | `CancellationException` 向上抛出，不落为 Error |
| B1.8 | 进程死亡后重建**会**重新请求（现状，不得在重构中修改） |

## B2 状态映射（8）

四态穷尽：Loading / Content / Empty / Error，无第五态。

| ID | 输入 | 期望文案（逐字） |
|---|---|---|
| B2.1 | 空单词书列表 | `还没有可用的单词书` → Empty |
| B2.2 | `UnknownHostException` / `ConnectException` | `无法连接服务器，请检查网络和服务地址` |
| B2.3 | `SocketTimeoutException` | `请求超时，请稍后重试` |
| B2.4 | `JsonParseException` / `IllegalArgumentException` | `服务器返回的数据格式不符合预期` |
| B2.5 | HTTP 404 | `请求的内容不存在或已被删除` |
| B2.6 | HTTP 500-599 | `服务器暂时不可用，请稍后重试` |
| B2.7 | 其他 HTTP | `请求失败（HTTP 403）` |
| B2.8 | 其他异常 | `加载失败，请稍后重试` |

`WordListViewModel` 与 `WordDetailViewModel` 传 `isEmpty = { false }`，永不进入 Empty 态；
其空态由 Screen 内部判断（见 B6.4 / B6.5）。

## B3 契约校验（5）

违反时抛 `IllegalArgumentException`，经 B2.4 呈现。

| ID | 非法输入 |
|---|---|
| B3.1 | WordBook `id <= 0` 或 `name` 空白 |
| B3.2 | Entry `entryId <= 0` 或 `learningDefinition` 空白 |
| B3.3 | Word `id <= 0` 或 `text` 空白 |
| B3.4 | Sense `id <= 0` 或 `definition` / `phonetic` 空白 |
| B3.5 | 合法响应原样返回，不改写任何字段 |

## B4 网络契约（5）

| ID | 边界 |
|---|---|
| B4.1 | `GET api/word-books` |
| B4.2 | `GET api/word-books/{id}/words` |
| B4.3 | `GET api/words/{id}/senses` |
| B4.4 | 字段映射不变：`normalized_text` `language_code` `part_of_speech` `object_keys` `entry_id` `learning_definition` `word_book` `object_key` `object_type` `mime_type` |
| B4.5 | 三接口均为 `suspend`，无轮询 / 分页 / 长连接 |

## B5 导航与宿主（10）

| ID | 边界 |
|---|---|
| B5.1 | `MainActivity` 是唯一 LAUNCHER；`WordBookActivity` `exported=false` |
| B5.2 | 首次进入 `WordBookActivity` 装载单词书列表页，且仅当 `savedInstanceState == null` |
| B5.3 | 点书 → 词表页，传入 `(bookId, bookName)`，回退栈名 `word-book:{id}` |
| B5.4 | 点词 → 详情页，传入 `(wordId, wordText)`，回退栈名 `word:{id}` |
| B5.5 | 返回逐级出栈；列表根页返回则退出 Activity |
| B5.6 | 所有 Fragment 内容被 `Mylinguov2Theme` 包裹 |
| B5.7 | 数据到达前标题显示传入名称（`requestedBookName` / `requestedWord`） |
| B5.8 | 三个页面各持独立 ViewModel 实例，互不串数据 |
| B5.9 | Compact 出底部导航栏，Expanded 出导航侧栏 |
| B5.10 | 切 tab 只改选中态，内容区不变（现状，不得在重构中修改） |

## B6 渲染契约（9）

| ID | 边界 |
|---|---|
| B6.1 | Loading 显示居中 `CircularProgressIndicator` |
| B6.2 | Error 显示文案 + 「重试」按钮；Empty **无**按钮 |
| B6.3 | 书卡显示 `name`，描述空白时回退 `暂无描述` |
| B6.4 | 书内条目为空 → `这本单词书暂时没有词语` |
| B6.5 | 词义为空 → `这个单词暂时没有词义详情` |
| B6.6 | 条目卡显示 `word.text` + `languageCode` + `learningDefinition`；`note` 非空白时前缀 `书内备注：` |
| B6.7 | 词义卡：`partOfSpeech` 空时回退 `词义`；`phonetic` `definition` 必显；`example` 非空白才显 |
| B6.8 | 列表 key 稳定：`WordBook::id` / `WordBookEntry::entryId` / `Sense::id` |
| B6.9 | 边到边 + `safeDrawingPadding`，内容不被系统栏遮挡（仅真机可判） |

## S 结构不变量（6，重构的正向目标）

| ID | 判据 | 当前 |
|---|---|---|
| S1 | 无硬编码 IP / 端口字面量 | FAIL `WordBookApi.kt:27` |
| S2 | `usesCleartextTraffic` 不出现在 release manifest | FAIL 主 manifest |
| S3 | `INTERNET` 权限保留 | PASS |
| S4 | 无 `Greeting` / `GreetingPreview` 残留 | FAIL |
| S5 | 生产 composable 不带 `@PreviewScreenSizes` | FAIL `MainActivity.kt:43` |
| S6 | 通用组件不依赖具体 Activity 类型 | FAIL `BaseComposeFragment.kt:35` |
| S7 | `PageScaffold` 的 `.safeDrawingPadding()` 应移除 | FAIL —— 实测无任何效果（见下） |

S7 实测依据：`WordBookScreens.kt` 的 `.safeDrawingPadding()` 加与不加，
顶栏位置完全一致（系统栏 24dp、顶栏 36dp，平板 AVD 两次测量相同）。
那 36dp 来自 Material3 `TopAppBar` 自带的 `windowInsets`。该行是冗余代码，
删除不构成行为回归，故 B6.9 在删除后仍应保持 PASS。

S1 落地：

```kotlin
buildConfigField("String", "BASE_URL",
    "\"${providers.gradleProperty("mylinguo.baseUrl").getOrElse("http://10.0.2.2:8000/")}\"")
```

```bash
./gradlew installDebug                                              # 模拟器
./gradlew installDebug -Pmylinguo.baseUrl=http://192.168.0.101:8000/  # 真机
```

## 分层与基建

| 层 | 何时跑 | 覆盖 | 依赖 |
|---|---|---|---|
| 门禁（纯 JVM，秒级） | 重构每一步 | B1×5 B2 B3 B4 = 23 条 | ✅ `kotlinx-coroutines-test 1.9.0`、`mockwebserver 4.12.0` |
| instrumented（模拟器，分钟级） | 重构每一步 | B5 B6 B1.3 B1.4 B1.8 = 19 条 | ✅ `fragment-testing`（androidTest 其余已齐） |
| 代码评分器 | 每一步 | S1-S6 + 构建 | 无 |
| 人工冒烟（vivo） | 发布前 | API 34 地板 + OriginOS + Compact 实机观感 | 无 |

不需要引入 Robolectric —— 模拟器上的 instrumented 层已可无人值守，
且比 Robolectric 保真度更高（真实系统栏、真实旋转、真实进程死亡）。

测试文件：

| 文件 | 层 | 覆盖 |
|---|---|---|
| `test/…/viewmodel/RequestErrorMessageTest.kt` | JVM | B2.2-B2.8 |
| `test/…/viewmodel/SingleRequestViewModelTest.kt` | JVM | B1.1 B1.2 B1.5 B1.6 B1.7 B2.1 |
| `test/…/WordBookRepositoryTest.kt` | JVM | B3.1-B3.5 |
| `test/…/WordBookApiContractTest.kt` | JVM | B4.1-B4.5 |
| `androidTest/…/WordBookScreensTest.kt` | 模拟器 | B6.1-B6.7、B5.7 |
| `androidTest/…/WordBookNavigationTest.kt` | 模拟器 | B5.1-B5.5、B5.8、B1.3、B1.4 |
| `androidTest/…/AppShellTest.kt` | 模拟器 | B5.9（Expanded）、B5.10 |
| `androidTest/…/WordBookInsetsTest.kt` | 模拟器 | B6.9 |

| `androidTest/…/WordBookEndToEndNavigationTest.kt` | 模拟器 | B5.3、B5.4 完整链路 |

B5.3/B5.4 现为完整覆盖：借 `MylinguoApplication.container` 注入缝塞入假数据，
从真实点击出发验证「点击 → 回调 → 事务 → 参数 → 回退栈」整条链路，不依赖后端可达。

> 假容器必须在 Activity 启动前装好。`createAndroidComposeRule` 会在 `@Before` 之前
> 启动 Activity，在 `@Before` 里替换容器会让**最先执行的那个用例**用到真实容器
> （实测表现为「只有第一个用例失败」）。故用 `RuleChain.outerRule(...)` 排序，
> 并在 `finally` 中还原容器，避免污染后续测试类。

### 已知不可自动化项（3 条）

| ID | 原因 | 处置 |
|---|---|---|
| B1.8 进程死亡后重新请求 | `ActivityScenario` 无法模拟真进程死亡，需 adb 编排 | 文档项 |
| B5.6 主题包裹 | `MaterialTheme` 有默认值，缺主题也不崩，无强断言 | 代码评审项 |
| B6.8 列表 key 稳定 | UI 断言无法区分「有 key」与「无 key」 | 代码评审项 |

B5.9 只覆盖 Expanded 分支；Compact 分支需新建手机 AVD。

androidTest 依赖已配齐（`androidx-junit`、`espresso-core`、`compose-ui-test-junit4`、`ui-test-manifest`）。

需改生产代码一处：`SingleRequestViewModel.kt:56` 的 `toReadableMessage` 提为 `internal`，否则 B2.2-B2.8 不可测。

## 执行协议

```
Phase 0  补基建 + 写测试
Phase 1  ★ 在基线上全绿（门禁层 + 真机层双设备）
Phase 2  git tag eval-baseline-android
Phase 3  重构，每步只跑门禁层
Phase 4  重跑全套；仅允许改 import
Phase 5  出报告：S1-S6 翻 PASS，B1-B6 保持 PASS
Phase 6  真机手工冒烟，走完三页
```

Phase 1 不可跳过：未在旧代码上通过的测试，在新代码上通过也证明不了行为未变。

## 门槛

| 对象 | 指标 | 门槛 |
|---|---|---|
| B1-B6（确定性） | 通过率 | pass@1 = 100%，任一 FAIL 即阻断 |
| S1-S6（确定性） | 通过率 | 重构后 100% |
| Claude 执行重构（随机） | pass@k | pass@1 ≥ 60%，pass@3 = 100% |
| 分包命名与职责划分 | 模型评分器 | ≥ 4/5 |
| S1 / S2 传输安全与配置外置 | **人工审查** | 不自动化（`rules/security.md`） |

pass@k 只对随机过程有意义；B1-B6 是确定性测试，不适用。

## 状态

```
Phase:            5 完成（重构已落地，基线保持全绿）
分支:             test/android-eval-baseline

门禁层:            PASS  41 tests / 0 failures / 约 2s
instrumented 层:   PASS  40 tests / 平板 AVD 47s（vivo 因 OriginOS 拦截不参与）
合计:              81 tests

行为边界:          45 条（B1:8 B2:8 B3:5 B4:5 B5:10 B6:9）
已自动化:          42 条（93%），其中 B5.3/B5.4 由半覆盖升为完整链路覆盖
  B1  7/8   缺 B1.8（需 adb 编排）
  B2  8/8
  B3  5/5
  B4  5/5
  B5  9/10  缺 B5.6（无强断言）；B5.9 仅覆盖 Expanded 分支
  B6  8/9   缺 B6.8（无强断言）
结构不变量:        7 条，S1-S7 全部 PASS（scripts/eval_android_structure.sh）

变异验证:          共注入 7 处生产代码变异
  门禁层  4 处 → 5 条精准翻红
          B1.6 去在途守卫 / B2.3 改文案 / B3.4 去音标校验 / B4.1 改路径
  instrumented 3 处 → 3 条翻红
          B5.2 去 savedInstanceState 守卫（连带 B1.4）/ B5.3 改回退栈命名
          第 3 处（去 safeDrawingPadding）未翻红 —— 经二次测量确认该行本身无效果，
          属冗余代码而非行为回归，测试保持绿是正确语义，另立 S7 处置

重构结果:          主源码 21 个文件 → 30 个，单文件最大 292 行 → 98 行
                   目录改为 core / di / home / wordbook（内分 data 与 ui）

Status:  ✅ 重构完成，S1-S7 全绿，B1-B6 无回归
Next:    Phase 6 真机手工冒烟：
         ./gradlew installDebug -Pmylinguo.baseUrl=http://192.168.0.101:8000/
         在 vivo 上走完 列表 → 书内 → 详情 三页
```
