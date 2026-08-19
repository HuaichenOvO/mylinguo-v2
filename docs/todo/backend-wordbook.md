# TODO · 后端 · 单词书

决策依据见 `docs/memory/backend-wordbook.md`。当前已有三个只读查询接口和样板数据加载器。

- [ ] `P1` **`object_key` 到访问 URL 的生成**。决定完整 URL、预签名 URL 或客户端使用 CDN 前缀拼接。
- [ ] `P2` **写入型内容维护 API**。创建和编辑 WordBook、WordBookEntry、Sense 目前只能靠加载器脚本。
- [ ] `P2` **`WordBookEntrySense` 一致性校验统一入口**。统一保证 Sense 与 Entry 指向同一 Word。
- [ ] `P2` **`learning_definition` 与 Sense 来源同步检查工具**。列出来源变化但合并释义未更新的 Entry。
- [ ] `P2` **按用户返回书内进度摘要**。依赖 `docs/todo/backend-word-study.md` 的 progress 表及用户鉴权。
