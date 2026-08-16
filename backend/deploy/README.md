# Deployment Data

此目录仅用于部署阶段准备数据库，不对最终用户提供写入接口。

样板内容维护在 `sample_data.json`。数据库表创建完成后，运行：

```bash
backend/.venv/bin/python backend/deploy/load_sample_data.py
```

加载器可以重复执行：它会按 Word 的 `(language_code, normalized_text)`、Sense 的
`(word_id, definition)`、WordBook 名称和对象存储键查找已有数据，补充缺失记录并更新
样板记录的描述、Entry 的 `learning_definition`、顺序等字段。它不会删除不在 JSON 中的数据。

`sample_data.json` 中标记 `all_words: true` 的书会为样板中的全部 Word 自动补齐 Entry；
标记 `order: "alphabetical"` 的书会按规范化单词文本排序；标记 `order: "shuffled"` 的书会使用固定置换生成可复现的乱序，因而可以安全地重复加载。

在有重要数据的数据库上运行前，应先备份并检查 `sample_data.json`。

## 已有数据库迁移

已经包含旧版 `word_book_entries` 表的 SQLite 数据库，需要先执行一次：

```bash
sqlite3 backend/data/app.db \
  < backend/deploy/add_word_book_entry_learning_definition.sql
backend/.venv/bin/python backend/deploy/load_sample_data.py
```

迁移脚本会按 Entry 选中的 Sense 顺序生成初始 `learning_definition`；随后应通过样板加载器或内容维护流程把重复、措辞不自然的自动拼接结果编辑为最终学习文案。新建数据库由 SQLAlchemy 直接创建最新结构，不需要运行此脚本。
