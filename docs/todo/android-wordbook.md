# TODO · Android · 单词书

已有单 Activity 导航及三个 ComposeView Fragment，当前数据采用 Retrofit 单次请求。决策依据见
`docs/memory/android-wordbook.md`。

- [ ] `P1` **接入 Room，转为离线优先**。网络响应事务性写入 Room，UI 只持续观察 Room；改动集中在 Repository。
- [ ] `P1` **音频播放与图片加载**。依赖后端对象键访问 URL 方案。
- [ ] `P2` **DataStore 保存上次打开的单词书**。只保存轻量偏好，不保存业务实体。
- [ ] `P2` **书内列表显示学习状态**。依赖后端进度摘要接口。
- [ ] `P2` **迁移到 Hilt**。使用兼容 AGP 9 的 2.59.2 或更高版本。
- [ ] `P2` **迁移到 Compose Navigation**。首版背词继续沿用现有骨架，不把迁移作为前置。
