# Deployment Data

此目录仅用于部署阶段准备数据库，不对最终用户提供写入接口。

样板内容维护在 `sample_data.json`。数据库表创建完成后，运行：

```bash
backend/.venv/bin/python backend/deploy/load_sample_data.py
```

加载器可以重复执行：它会按 Word 的 `(language_code, normalized_text)`、Sense 的
`(word_id, definition)`、WordBook 名称和对象存储键查找已有数据，补充缺失记录并更新
样板记录的描述、顺序等字段。它不会删除不在 JSON 中的数据。

在有重要数据的数据库上运行前，应先备份并检查 `sample_data.json`。

