# Android · 单词书 Memory

本文件只记录 Android 单词书领域中会影响后续设计的已采用决策及其依据，不作为开发日志。

## 客户端数据链路与当前原型

- 日期：2026-08-06 确定链路与缓存边界；2026-08-10 校正构建链；2026-08-19 收敛导航并降低最低版本
- 状态：离线优先方向为 MVP 已采用；Fragment 单次网络请求为阶段性实现

### 纠结点与依据

需要避免把同一份数据维护为互不一致的网络状态和本地状态，也不能把 WordBook 选中的 Sense 与 Word
的全部 Sense 混为一谈。当前先保留可运行的 Fragment 网络原型，同时为后续 Room/Hilt 离线链路保留边界。

### 结论

- 目标是离线优先的单向数据流：Retrofit/OkHttp 获取数据后事务性写入 Room，界面只观察 Room。
  主链路为“单词书列表 → 书内 Entry → Word 全部 Sense”。DataStore 只保存轻量偏好。
- 当前应用只保留 `MainActivity`，由 `NavHostFragment` 和 XML Navigation Graph 承载首页及三个
  ComposeView Fragment。Fragment 通过 `NavController` 和 Safe Args 导航。
- 首页自适应导航栏依次为“首页”“探索”“背单词”“我的”；“背单词”先进入单词书列表选择范围。
  真正的学习 Session 仍从具体单词书内容页启动。
- 每个页面的 ViewModel 首次创建时执行一次 Retrofit `suspend` GET；只有用户点“重试”才重新请求。
- Retrofit 使用 Gson converter，并通过 Repository 隔离网络层。当前直接映射为
  loading/content/empty/error；接入 Room 时保持 Screen、ViewModel 和导航图的职责边界。

### Takeaway

- 书内页面展示 `WordBookEntry.learning_definition` 及该 Entry 选择的 Sense；详情页展示 Word 的全部 Sense。
- Room 是客户端业务数据的单一可观察来源；DataStore 不替代 Room。直接网络读取只是阶段性实现。
- Fragment View 重建时，同一 Fragment 实例的 ViewModel 保留请求结果；返回栈以 `NavController` 为准。
- 空列表、连接失败、超时、非 2xx、404、5xx、JSON/字段异常都必须有明确兜底状态。
