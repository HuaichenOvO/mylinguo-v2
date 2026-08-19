# 后端 · 瀑布流 Memory

本文件只记录后端瀑布流领域中会影响后续设计的已采用决策及其依据，不作为开发日志。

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
  将来切换对象存储或 CDN 时另行定义统一的媒体基址。
- MVP 使用客户端拉取而非 WebSocket/SSE 服务端推送。

### Takeaway

- 视频属于 Sense，Word 通过 `Sense.word_id` 得到；不要把短视频复制成 Word 级字段。
- 当前顺序是可复现的内容顺序，不是个性化推荐。需要随机、去重、用户曝光或推荐排序时，应引入
  独立的 Feed 排序/曝光设计，并升级游标内容，不能在现有接口里临时使用数据库随机排序。
- Feed 游标可以跨删除继续向后读取，但不是内容快照；强一致快照不是 MVP 目标。
