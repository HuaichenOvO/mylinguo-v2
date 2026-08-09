# API 使用说明

本文档描述当前可用 API 和命令行调用方式。MVP 暂不要求客户端传入用户信息，所有请求都视为来自同一个已登录用户。

## 启动服务

在项目根目录运行：

```bash
backend/.venv/bin/python backend/manage.py serve
```

默认地址为 `http://127.0.0.1:8000`。

- Swagger UI：<http://127.0.0.1:8000/docs>
- OpenAPI JSON：<http://127.0.0.1:8000/openapi.json>

命令行格式化 JSON 时，使用 `--no-ensure-ascii` 保持中文显示：

```bash
curl -sS http://127.0.0.1:8000/health \
  | python3 -m json.tool --no-ensure-ascii
```

## API 列表

| 方法 | 路径 | 用途 |
|---|---|---|
| `GET` | `/` | 获取服务入口信息 |
| `GET` | `/health` | 健康检查 |
| `GET` | `/api/word-books` | 获取全部单词书 |
| `GET` | `/api/word-books/{word_book_id}/words` | 获取一本单词书的全部 Entry、书内学习释义、Word 和 Sense 来源 |
| `GET` | `/api/words/{word_id}/senses` | 获取一个 Word 的全部 Sense |
| `GET` | `/api/items/{key}` | 读取早期 KeyValue 样板数据 |
| `PUT` | `/api/items/{key}` | 新增或更新早期 KeyValue 样板数据 |

## 单词书与单词接口

### 获取全部单词书

```bash
curl -sS http://127.0.0.1:8000/api/word-books \
  | python3 -m json.tool --no-ensure-ascii
```

返回结构：

```json
[
  {
    "id": 1,
    "name": "基础英语",
    "description": "用于验证基础单词和部分释义选择的样板单词书。"
  }
]
```

没有单词书时返回空数组 `[]`。

### 获取一本单词书里的全部单词

```bash
curl -sS http://127.0.0.1:8000/api/word-books/1/words \
  | python3 -m json.tool --no-ensure-ascii
```

返回结构：

```json
{
  "word_book": {
    "id": 1,
    "name": "基础英语",
    "description": "用于验证基础单词和部分释义选择的样板单词书。"
  },
  "entries": [
    {
      "entry_id": 1,
      "learning_definition": "银行；金融机构",
      "position": 1,
      "note": "本书只收录 bank 的金融释义。",
      "word": {
        "id": 1,
        "text": "bank",
        "normalized_text": "bank",
        "language_code": "en"
      },
      "senses": [
        {
          "id": 1,
          "definition": "银行；金融机构",
          "phonetic": "/bæŋk/",
          "part_of_speech": "noun",
          "example": "I need to go to the bank.",
          "position": 1,
          "object_keys": [
            {
              "id": 1,
              "object_key": "samples/audio/bank-en-us.mp3",
              "object_type": "audio",
              "mime_type": "audio/mpeg",
              "position": 1
            }
          ]
        }
      ]
    }
  ]
}
```

`learning_definition` 是该 WordBookEntry 用于书内展示和生成释义题的合并释义。`senses` 只返回其来源 Sense，不会返回 Word 的其他释义。WordBook 不存在时返回 `404`。

### 获取一个单词的全部释义

```bash
curl -sS http://127.0.0.1:8000/api/words/1/senses \
  | python3 -m json.tool --no-ensure-ascii
```

返回结构：

```json
{
  "word": {
    "id": 1,
    "text": "bank",
    "normalized_text": "bank",
    "language_code": "en"
  },
  "senses": [
    {
      "id": 1,
      "definition": "银行；金融机构",
      "phonetic": "/bæŋk/",
      "part_of_speech": "noun",
      "example": "I need to go to the bank.",
      "position": 1,
      "object_keys": [
        {
          "id": 1,
          "object_key": "samples/audio/bank-en-us.mp3",
          "object_type": "audio",
          "mime_type": "audio/mpeg",
          "position": 1
        }
      ]
    },
    {
      "id": 2,
      "definition": "河岸；河堤",
      "phonetic": "/bæŋk/",
      "part_of_speech": "noun",
      "example": "They sat on the river bank.",
      "position": 2,
      "object_keys": []
    }
  ]
}
```

此接口返回 Word 的全部 Sense，不受 WordBook 收录范围限制。Word 不存在时返回 `404`。

## KeyValue 样板接口

KeyValue 是早期脚手架，不是正式单词业务模型。

### 使用项目 CLI

```bash
# 新增或更新
backend/.venv/bin/python backend/manage.py set greeting "你好"

# 读取
backend/.venv/bin/python backend/manage.py get greeting
```

CLI 返回码：`0` 表示成功，`1` 表示服务器返回 HTTP 错误，`2` 表示无法连接服务。

### 使用 curl

```bash
curl -sS -X PUT http://127.0.0.1:8000/api/items/greeting \
  -H 'Content-Type: application/json' \
  -d '{"value":"你好"}' \
  | python3 -m json.tool --no-ensure-ascii

curl -sS http://127.0.0.1:8000/api/items/greeting \
  | python3 -m json.tool --no-ensure-ascii
```

不存在的 key 返回 `404`；`value` 为空或超过 10,000 字符时返回 `422`。

## Meta 接口

```bash
curl -sS http://127.0.0.1:8000/
curl -sS http://127.0.0.1:8000/health
```

健康检查成功时返回：

```json
{
  "status": "ok"
}
```
