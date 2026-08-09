# 背单词：选词与学习题

> 状态：产品草案

> 本文描述背单词业务中的选词、题目生成、客户端答题队列与学习状态机。复习时间计算见 [FSRS.md](./FSRS.md)。

## 1. 业务对象与约束

- 单词书中的可学习对象是 `WordBookEntry`，选词和学习进度应稳定引用 `word_book_entry_id`。
- 一个 `WordBookEntry` 可以选中多个 `Sense`，但始终只生成一套学习题；题目使用 Entry 已编辑确认的 `learning_definition`。
- `word_text` 属于 `Word`；音标 `phonetic` 属于 `Sense`。
- 音频、图片和视频等媒体资源按当前数据模型通过 `SenseObjectKey` 关联。
- `WordBookEntrySense` 保留 `learning_definition` 对应的标准 Sense 来源，不承担请求时的释义文本聚合。
- 本文中的“一个词”默认指一个 `WordBookEntry`；“一套释义题”指该 Entry 的三阶段学习流程。

## 2. 选词

### 2.1 按组选择

用户不按固定单元学习，而是在开始学习时选择本组单词数量：

- 取值范围为 5～80 个词，默认值为 15；
- 用户可以在设置中通过滑动菜单栏，以 5 个词为步长调整默认值；
- 允许用户在开始下一组前修改该组数量；
- 组大小不改变单词在书中的顺序，也不改变已经保存的学习进度。
- 一次选择不得返回重复的 `WordBookEntry`。

### 2.2 候选集

对于一个用户，一本单词书可分成三个互斥的状态桶：

- `未学`：从未完成初学流程；
- `复习中`：已经学过，正在 FSRS 风格算法中循环复习；
- `已熟记`：算法判定熟练度达到熟记条件。

具体状态条件见 [FSRS.md](./FSRS.md)。每天的“新学单词”从 `未学` 桶选取，“复习”从 `复习中` 桶选取；`已熟记` 不再参与该书的“未学”和“复习”。

系统先从目标单词书的全部 `WordBookEntry` 中筛选出符合当前活动条件的候选集，再按用户选择的数量和顺序模式取词。

### 2.3 顺序模式

顺序模式使用 `WordBookEntry.position` 排序：

- 正序：按 `position` 升序选择前 \(N\) 个候选词；
- 倒序：按 `position` 降序选择前 \(N\) 个候选词。

### 2.4 随机模式

随机模式从候选集中无放回抽取 \(N\) 个词。当候选数少于 \(N\) 时，返回全部候选词。

## 3. 释义题的组成

每套释义题包含三个阶段：

| 阶段 | 题面 | 用户选择 | 正确答案 |
| --- | --- | --- | --- |
| 初见 | 客户端从 Entry 所选 Sense 的图片或视频中随机取一个，可辅以音频 | 中文释义 | 当前 Entry 的 `learning_definition` |
| 英选中 | 英文单词，可辅以音标和音频 | 中文释义 | 当前 Entry 的 `learning_definition` |
| 中选英 | 当前 Entry 的 `learning_definition` | 英文单词 | 当前 `Word` 的文本 |

`visual_to_zh` 使用 Entry 所选 Sense 的视觉素材作为候选池。每次展示该阶段时，由客户端从候选池随机选择一个素材，不要求素材顺序稳定；没有视觉素材时由客户端使用统一的兜底展示，本文不展开兜底样式。

客户端统计答题时间时，`visual_to_zh` 阶段应从页面前台时长中扣除实际视频播放时长；音频播放时长不扣除。其他阶段不做媒体时长扣除，完整计时口径见 [FSRS.md](./FSRS.md)。

每道选择题展示一个正确答案和 5 个干扰项，共 6 个选项。API 为每道题返回正确答案和不少于 5 个候选干扰项；每次该题从循环队列头部取出时，客户端都从候选池中无放回抽取 5 个干扰项，再与正确答案混合并随机排序。候选池恰好只有 5 项时，重复出题只重新打乱顺序。

干扰项至少应满足：

- 与正确答案文本不同；
- 同一道题内去重；
- 语言和答案方向一致；
- 尽量来自同一单词书或相近难度的其他词义；
- 候选池在同一个 Session 内固定，重复展示同一道题时可以重新抽取；
- 客户端必须混排正确答案和干扰项，不能依赖固定位置识别正确答案。

## 4. Session 响应草案

下例只表达产品所需信息，不代表 API 已定稿。正式新增或修改接口时，还需同步更新 `docs/api.md`。

```json
{
  "session_id": "session-id",
  "words": [
    {
      "word_book_entry_id": 101,
      "word_id": 11,
      "word_text": "record",
      "learning_definition": "记录；唱片；录制",
      "source_senses": [
        {
          "sense_id": 21,
          "phonetic": "/ˈrek.ɚd/",
          "audio_url": "https://example.test/audio/21",
          "visual_url": "https://example.test/video/21"
        },
        {
          "sense_id": 22,
          "phonetic": "/rɪˈkɔːrd/",
          "audio_url": "https://example.test/audio/22",
          "visual_url": null
        }
      ],
      "questions": [
        {
          "stage": "visual_to_zh",
          "answer": "记录；唱片；录制",
          "distractor_candidates": ["问题", "决定", "机会", "要求", "发展", "经验", "结果"]
        },
        {
          "stage": "en_to_zh",
          "answer": "记录；唱片；录制",
          "distractor_candidates": ["问题", "决定", "机会", "要求", "发展", "经验", "结果"]
        },
        {
          "stage": "zh_to_en",
          "answer": "record",
          "distractor_candidates": ["question", "decide", "chance", "require", "develop", "experience", "result"]
        }
      ]
    }
  ]
}
```

MVP 由客户端判题，因此响应需要包含正确答案。正式 API 仍建议为题目和候选项提供稳定 ID，客户端通过 ID 判断选择是否正确；答案文本用于展示，不作为唯一身份。该方案不把防客户端篡改作为本文的目标。

## 5. 客户端答题队列

客户端收到 Session 后维护两层队列：

- `待激活队列`：保存本次 Session 已选中、但尚未进入循环学习的 Entry；
- `循环队列`：保存正在学习的 Entry，最多同时容纳 10 个不同的 `WordBookEntry`。

每个 Entry 同一时刻只对应一个当前阶段，阶段由它的 `correct_streak` 决定：

| `correct_streak` | 当前阶段 | 题型 |
| --- | --- | --- |
| `0` | `visual_to_zh` | 图片或视频 → 选中文 |
| `1` | `en_to_zh` | 英文单词 → 选中文 |
| `2` | `zh_to_en` | 中文释义 → 选英文 |

Session 开始时，从待激活队列取出 Entry 填充循环队列，直到达到容量上限或待激活队列为空。某个 Entry 完成三阶段学习并离开循环队列后，再从待激活队列补入一个新 Entry。

对当前题目的处理规则：

- Entry 第一次进入循环队列时，`correct_streak` 初始化为 `0`；
- 回答正确：`correct_streak += 1`。达到 `3` 时，该 Entry 完成本轮初学并离开循环队列；尚未达到 `3` 时，进入下一个阶段并放到循环队列队尾；
- 回答错误：`correct_streak` 清零，并移除该 Entry 在循环队列中的旧位置，然后把它的第一阶段题插入当前题之后第 5 个待答位置；剩余位置不足 5 个时放到队尾；
- 重新插入只改变展示顺序，不复制 Entry 或新建阶段题；跨阶段回退时复用该 Entry 已生成的 `visual_to_zh` 题目；
- 每次作答都记录耗时、是否正确和查看提示次数，供学习结果及复习算法使用。

不同 Entry 的阶段可以在循环队列中交错。例如 Entry A 可能已进入第三阶段，而 Entry B 仍停留在第一阶段；系统不要求所有词统一完成第一阶段后再进入第二阶段。

## 6. 初学状态机

每个 `WordBookEntry` 维护连续答对次数 `correct_streak`：

```text
未开始 ──出题──> 学习中
学习中 ──答对──> correct_streak + 1
学习中 ──答错──> correct_streak = 0，并将题目后移 5 位
学习中 ──连续答对 3 次──> 通过
```

“连续答对三次”表示同一个 Entry 依次通过三个学习阶段。任一阶段答错都会把 `correct_streak` 清零，因此该 Entry 再次出现时从 `visual_to_zh` 重新开始，而不是只重复答错的阶段。

为控制工作记忆负担：

- 同一时刻处于“学习中”的不同 Entry 不超过 10 个；
- Session 可以包含更多 Entry，由待激活队列分批放入循环队列；
- 每完成 10 个词展示一次阶段小结；Session 剩余不足 10 个时，在结束时展示最后一次小结；
- 小结至少展示正确率、错误次数、平均答题时间和提示次数，并为每个词生成复习计划。

## 7. 当前已明确事项
- `visual_to_zh` 由客户端从所选 Sense 的视觉素材中随机取一个；没有视觉素材时使用客户端兜底。
