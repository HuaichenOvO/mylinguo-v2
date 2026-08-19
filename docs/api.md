# API 使用说明

本文档描述当前可用 API 和命令行调用方式。

登录与鉴权已经可用：`POST /api/auth/login` 换取 Bearer 令牌，`GET /api/users/me` 和 `PATCH /api/users/{user_id}` 需要携带该令牌，且只能修改自己的账号。Feed、单词书和单词接口是公开内容，仍不要求用户身份。

尚未实现的部分：登录限流、令牌吊销与登出、修改密码、找回密码。

## 环境变量

| 变量 | 必填 | 说明 |
|---|---|---|
| `JWT_SECRET_KEY` | 部署时必填 | 令牌签名密钥，至少 32 个字符。`manage.py serve` 在未设置或过短时会为本次运行自动生成一个临时密钥；直接用 uvicorn、gunicorn 等方式启动时未设置则启动即失败。 |
| `DATABASE_URL` | 否 | 默认使用 `backend/data/app.db` 的 SQLite。 |
| `SQL_ECHO` | 否 | 设为 `1`、`true` 或 `yes` 时打印 SQL，输出包含 `password_hash` 等绑定参数，生产环境不要开启。 |

自动生成的密钥只存在于该进程的环境变量里，**每次重启都会换一个，此前签发的令牌随之失效**，客户端需要重新登录。部署环境必须自己设置一个固定值：

```bash
export JWT_SECRET_KEY="$(python3 -c 'import secrets; print(secrets.token_urlsafe(48))')"
```

## 启动服务

在项目根目录运行：

```bash
backend/.venv/bin/python backend/manage.py serve
```

默认地址为 `http://127.0.0.1:8000`。本地开发不需要准备任何环境变量：未设置 `JWT_SECRET_KEY` 时该命令会自动生成一个临时密钥并打印提示，代价是重启后需要重新登录（见下面的环境变量说明）。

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
| `POST` | `/api/auth/login` | 用户名密码登录，换取访问令牌 |
| `POST` | `/api/users` | 注册用户 |
| `GET` | `/api/users/me` | 获取当前登录用户（需令牌） |
| `PATCH` | `/api/users/{user_id}` | 修改用户名、邮箱或电话号码（需令牌，仅限本人） |
| `GET` | `/api/word-books` | 获取全部单词书 |
| `GET` | `/api/word-books/{word_book_id}/words` | 获取一本单词书的全部 Entry、书内学习释义、Word 和 Sense 来源 |
| `GET` | `/api/words/{word_id}/senses` | 获取一个 Word 的全部 Sense |
| `GET` | `/api/feed` | 按游标分页获取关联到 Sense 的短视频 Feed |

## 鉴权

`POST /api/auth/login` 之外的用户接口都需要在请求头携带令牌：

```text
Authorization: Bearer <access_token>
```

状态码语义：

- `401` 令牌缺失、格式错误、签名不符、缺少 `exp` 或 `sub` 声明、已过期。响应带 `WWW-Authenticate: Bearer` 头。
- `403` 令牌有效但无权操作，包括账号已停用和试图修改他人账号。

`422` 校验失败的响应体只包含 `type`、`loc`、`msg` 三个字段，**不回显提交的内容**，以免明文密码进入客户端崩溃上报或网关错误日志。

令牌是无状态 JWT，签发后在有效期内一直可用：**没有登出接口，也无法主动吊销单个令牌**。改密码同样不会让旧令牌失效。需要强制下线时目前只能更换 `JWT_SECRET_KEY`，代价是所有用户一起掉线。取舍原因见 `docs/memory/backend-user.md`。

### 登录

```bash
curl -sS -X POST http://127.0.0.1:8000/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username": "Alice", "password": "correct horse battery staple"}' \
  | python3 -m json.tool --no-ensure-ascii
```

MVP 只支持用户名 + 密码，请求体固定 `username` 和 `password` 两个字段，不接受用邮箱或手机号代入 `username`。用户名大小写不敏感。

成功返回 `200`：

```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "token_type": "bearer",
  "expires_in": 2592000
}
```

`expires_in` 单位为秒，默认 30 天。

凭据错误返回 `401`，且**不区分「用户不存在」和「密码错误」**——两种情况的响应体完全一致，用户名格式不合法（例如传入邮箱）也返回 `401` 而不是 `422`，避免用状态码枚举已注册的用户名。账号已停用返回 `403`。缺少字段或出现未知字段返回 `422`。

## 用户接口

响应中永远不包含 `password` 或 `password_hash`。头像 `avatar_object_key` 当前恒为 `null`，没有提供修改接口。

### 注册用户

客户端提交明文密码，服务端使用 Argon2id 哈希后只保存哈希值；客户端不得自行哈希后上传，否则该哈希就等价于密码本身。因此该接口必须部署在 HTTPS 之后。

```bash
curl -sS -X POST http://127.0.0.1:8000/api/users \
  -H 'Content-Type: application/json' \
  -d '{
    "username": "Alice",
    "password": "correct horse battery staple",
    "email": "Alice@Example.com",
    "phone": "+8613800138000"
  }' | python3 -m json.tool --no-ensure-ascii
```

请求字段：

| 字段 | 必填 | 规则 |
|---|---|---|
| `username` | 是 | 3～32 位，只允许字母、数字、`_` 和 `-`；首尾空格会被去除；大小写不敏感唯一 |
| `password` | 是 | 8～128 位明文，不做字符集限制 |
| `email` | 否 | 合法邮箱，写入前统一转小写；唯一 |
| `phone` | 否 | E.164 格式，例如 `+8613800138000`；唯一 |

成功返回 `201`：

```json
{
  "id": 1,
  "username": "Alice",
  "email": "alice@example.com",
  "phone": "+8613800138000",
  "avatar_object_key": null,
  "is_active": true
}
```

用户名、邮箱或电话号码已被占用时返回 `409`，`detail` 中包含冲突字段名（`username`、`email` 或 `phone`），客户端可据此直接提示用户换一个。字段格式不合法或缺少必填字段时返回 `422`。

### 获取当前登录用户

```bash
curl -sS http://127.0.0.1:8000/api/users/me \
  -H "Authorization: Bearer $TOKEN" \
  | python3 -m json.tool --no-ensure-ascii
```

返回与注册接口相同的用户结构，供客户端冷启动时判断本地令牌是否仍然有效。

### 修改用户名、邮箱或电话号码

只更新请求体中出现的字段：未出现的字段保持不变，显式传 `null` 表示解除该项绑定。`username` 不允许传 `null`。MVP 阶段邮箱和电话直接绑定，不发送验证码。只能修改自己的账号。

```bash
curl -sS -X PATCH http://127.0.0.1:8000/api/users/1 \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"username": "Alicia", "email": null}' \
  | python3 -m json.tool --no-ensure-ascii
```

成功返回 `200` 和与注册接口相同的用户结构。

`user_id` 不是当前登录用户时返回 `403`，**目标用户不存在时同样返回 `403` 而不是 `404`**，避免用状态码探测哪些 `user_id` 已被注册。目标值已被其他账号占用时返回 `409`（改回账号自己当前的值不算冲突）；字段格式不合法，或请求体中出现 `password`、`avatar_object_key` 等本接口不接受的字段时返回 `422`。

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

## 短视频 Feed

视频文件放在项目根目录的 `blobs/` 下；数据库中的 `SenseObjectKey.object_key` 保存相对该目录的
路径，不包含 `blobs/` 前缀。例如文件 `blobs/nz98f0j0c.mp4` 对应：

```text
object_key = nz98f0j0c.mp4
object_type = video
mime_type = video/mp4
```

视频关联的是具体 `Sense`，再通过 Sense 得到所属 `Word`。一个 Sense 可以有多个视频，每个视频是
一个 Feed item。MP4 文件不会被塞进 Feed JSON；响应只返回用于定位媒体文件的 `object_key`。

首次请求：

```bash
curl -sS 'http://127.0.0.1:8000/api/feed?limit=10' \
  | python3 -m json.tool --no-ensure-ascii
```

成功返回 `200`：

```json
{
  "items": [
    {
      "id": 21,
      "object_key": "nz98f0j0c.mp4",
      "mime_type": "video/mp4",
      "word": {
        "id": 7,
        "text": "bank",
        "normalized_text": "bank",
        "language_code": "en"
      },
      "sense": {
        "id": 11,
        "definition": "银行；金融机构",
        "phonetic": "/bæŋk/",
        "part_of_speech": "noun",
        "example": "I need to go to the bank."
      }
    }
  ],
  "next_cursor": "djE6MjE",
  "has_more": true
}
```

继续请求时原样回传 `next_cursor`：

```bash
curl -sS 'http://127.0.0.1:8000/api/feed?limit=10&cursor=djE6MjE' \
  | python3 -m json.tool --no-ensure-ascii
```

- `limit` 默认 10，允许 1～20；超出范围返回 `422`。
- `cursor` 是不透明游标，客户端不得解析或自行构造；无效时返回 `400`。
- `has_more=true` 时 `next_cursor` 非空；`has_more=false` 表示当前已经到末尾，此时
  `next_cursor=null`。
- 当前按视频对象 ID 稳定升序读取，属于可复现的 MVP 内容流，不代表推荐排序。
- API 不返回绝对 `video_url`；媒体地址的解析不属于本接口契约。

前端建议首屏请求 10 条，只立即加载当前视频，并预加载下一条视频文件；滑到当前批次剩余约 3 条时，
携带 `next_cursor` 请求下一页并追加到列表。同一时刻只发一个下一页请求，失败时保留当前内容并允许
重试。这个场景不需要 WebSocket 或 SSE：它们不会降低 MP4 流量，反而会增加断线恢复与去重复杂度。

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
