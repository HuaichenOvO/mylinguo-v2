# Database Models

本文档是 `backend/app/models.py` 的简要结构说明。每次修改该模型文件时，必须同步更新本文档。

## 关系

```text
WordBook 1 ── N WordBookEntry N ── 1 Word
WordBookEntry 1 ── N WordBookEntrySense N ── 1 Sense
Word 1 ── N Sense 1 ── N SenseObjectKey
```

## 静态资产

本节中的表保存由项目统一维护、供所有用户读取的词典与单词书内容

### `word_books`

- `id`：整数主键。
- `name`：书名，非空。
- `description`：可选描述。
- `created_at`、`updated_at`：创建及更新时间。
- 通过 `entries` 关联多个 `WordBookEntry`。

### `words`

- `id`：整数主键。
- `text`：原始单词文本。
- `normalized_text`：用于查重和查询的规范化文本。
- `language_code`：语言代码。
- `created_at`、`updated_at`：创建及更新时间。
- `(language_code, normalized_text)` 唯一。
- 一对多关联 `Sense`，并可出现在多个 `WordBookEntry` 中。

### `senses`

- `id`：整数主键。
- `word_id`：所属 Word，删除 Word 时级联删除。
- `definition`：释义，非空。
- `phonetic`：该 Sense 对应的音标，非空；同一 Word 的不同 Sense 可以使用不同音标。
- `part_of_speech`、`example`：可选词性及例句。
- `position`：Word 内的释义顺序。
- `created_at`、`updated_at`：创建及更新时间。
- 按 `(word_id, position)` 建立索引。

### `word_book_entries`

表示“一本书里的一个单词条目”。

它连接一个 `WordBook` 和一个 `Word`，负责回答“这本书是否收录这个单词”。同一个 Word 可以通过不同的 Entry 出现在多本 WordBook 中；每本书可为它设置不同的学习释义、顺序和书籍备注。`learning_definition` 是出题和书内展示直接使用的合并释义；其 Sense 来源范围由 `WordBookEntrySense` 维护。

- `id`：整数主键，也是未来进度表的稳定关联目标。
- `word_book_id`：所属 WordBook，级联删除。
- `word_id`：对应 Word，级联删除。
- `learning_definition`：该书为这个单词采用的合并学习释义，非空；出题时直接读取，不在请求路径上临时聚合 Sense 文本。
- `position`：书内单词顺序。
- `note`：可选的书籍编辑层面备注，不表示用户私有笔记。
- `created_at`、`updated_at`：创建及更新时间。
- `(word_book_id, word_id)` 唯一，避免书内重复单词。
- 按 `(word_book_id, position)` 建立索引。

### `word_book_entry_senses`

表示某个书内单词条目明确收录的 Sense。

它负责回答“书内合并学习释义来源于该单词的哪些标准释义”。一个 Entry 可以关联所属 Word 的一个、多个或全部 Sense；新增到 Word 的 Sense 不会自动加入已有 Entry，也不会自动改写 `WordBookEntry.learning_definition`。数据库关系上它连接 Entry 和 Sense，业务上还必须确保所选 Sense 属于该 Entry 指向的同一个 Word。

- `entry_id`：关联 `WordBookEntry`，级联删除。
- `sense_id`：关联 `Sense`，级联删除。
- `position`：该 Sense 在书内条目中的顺序。
- `created_at`：创建时间。
- `(entry_id, sense_id)` 为联合主键。
- 按 `(entry_id, position)` 建立索引。
- 写入时必须保证 `Sense.word_id == WordBookEntry.word_id`；当前由业务层负责校验。

### `sense_object_keys`

保存释义所使用的对象存储键，CDN URL 后续由 `object_key` 生成。

- `id`：整数主键。
- `sense_id`：所属 Sense，级联删除。
- `object_key`：全局唯一的对象存储键。
- `object_type`：对象类型，例如 `image` 或 `audio`。
- `mime_type`：可选 MIME 类型。
- `position`：同一 Sense 下的对象顺序。
- `created_at`：创建时间。
- 按 `(sense_id, position)` 建立索引。
