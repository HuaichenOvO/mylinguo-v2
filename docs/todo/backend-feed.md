# TODO · 后端 · 瀑布流

决策依据见 `docs/memory/backend-feed.md`。

- [x] `P1` **短视频 Feed 查询接口**。`GET /api/feed` 已按 `SenseObjectKey.id` 使用不透明游标分页，并返回 Sense 与 Word 摘要。
- [x] `P1` **本地 MP4 文件服务**。媒体与 Feed JSON 分离，通过 `/blobs/{object_key}` 提供。
- [ ] `P2` **对象存储/CDN 媒体基址方案**。替换本地 `blobs/` 托管时保持对象键语义稳定。
- [ ] `P2` **推荐与曝光模型**。需要个性化、随机、去重或曝光统计时，先设计排序/曝光数据及新版游标，不能直接使用数据库随机排序。
