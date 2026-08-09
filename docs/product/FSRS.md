# 背单词复习时间算法（FSRS 风格草案）

> 状态：产品与算法草案
> 本文将当前业务设想形式化。这里的更新公式是项目自定义的启发式规则，并不是标准 FSRS 算法的完整实现；在参数拟合和验证完成前，应称为“FSRS 风格算法”。

## 1. 目标

用户学完一个词后，记忆会随时间衰退。MVP 使用 Stability 直接决定下次复习间隔，以平衡两种成本：

- 复习过早：用户仍然熟悉，产生低收益的重复复习；
- 复习过晚：记忆已经显著衰退，需要接近重新学习的成本。

每次初学或复习结束后，算法根据当次表现更新难度、稳定性和计数器，再计算下次复习时间。

## 2. 状态与符号

对“用户—单词书条目”维护下列状态：

| 符号 | 字段建议 | 含义 |
| --- | --- | --- |
| \(D\) | `difficulty` | 难度；值越大表示越难 |
| \(S\) | `stability_days` | 稳定性，单位为天 |
| \(R(t)\) | `retrievability`（概念值） | 距上次复习 \(t\) 天时仍能回忆的概率；MVP 不显式计算 |
| \(n\) | `review_count` | 该 Entry 已完成的有效初学/复习 Session 次数 |
| \(l\) | `lapse_count` | 截至当前的遗忘次数 |
| \(P\) | `performance` | 本次学习表现，范围 \([0,5]\) |

本文沿用“一个词”的业务表述，状态绑定 `WordBookEntry`。一个 Entry 只生成一套覆盖其书内合并释义的三阶段题，因此同一个 Word 在不同词书中通过不同的 `word_book_entry_id` 分别维护状态，不按单个 Sense 拆分记忆状态。

### 2.1 MVP 复习间隔

MVP 不设置目标保持率 \(R_*\)，也不显式计算 \(R(t)\) 的衰减曲线。`stability_days` 直接表示本次更新后到下次复习的间隔天数，因此：

\[
I=S.
\]

即 `next_review_at = reviewed_at + stability_days`。将来如果需要预测任意时刻的记忆保持率，再额外选择衰减曲线和目标保持率；该扩展不属于 MVP。

## 3. 当次表现分 \(P\)

### 3.1 输入

设：

- \(e\ge 0\)：本次学习的错误次数；
- \(t\ge 0\)：该 Entry 在本次 Session 中的平均有效答题时间，单位为秒；
- \(h\ge 0\)：本次学习查看提示的次数。

三个指标都按单个 Entry 聚合，不使用整个 Session 中所有 Entry 的合计值。每个 Entry 都有三个基础阶段；答错产生的重复作答继续计入该 Entry 的错误次数、平均答题时间和提示次数。

客户端按每次作答统计题目页面处于前台的时长。页面切换和应用进入后台期间不计时；`visual_to_zh` 阶段播放视频时，从该次前台时长中扣除实际视频播放时长，最低记为 0；音频播放时长不扣除。该 Entry 的 \(t\) 是其本轮全部作答（包括答错后的重复作答）的有效时长算术平均值。

三个归一化子分数均落在 \([0,1]\)，1 表示最佳表现，0 表示最差表现。

### 3.2 错误次数分

\[
q_e(e)=\exp(-\lambda_e e),\qquad \lambda_e=0.15.
\]

代码可写作 `exp(-0.15 * error_count)`。当错误次数为 0 时，\(q_e=1\)，随后单调下降，且边际影响逐渐减小。

### 3.3 答题时间分

最大容忍平均耗时为 \(T_{\max}=18\) 秒。定义：

\[
q_t(t)=\max\!\left(0,
1-\frac{\ln(t+1)}{\ln(T_{\max}+1)}
\right).
\]

因此 \(q_t(0)=1\)，\(q_t(18)=0\)，当 \(t>18\) 时仍为 0。

### 3.4 提示次数分

最大容忍提示次数为 \(H_{\max}=8\)。定义：

\[
q_h(h)=\max\!\left(0,
1-\frac{\ln(h+1)}{\ln(H_{\max}+1)}
\right).
\]

因此 \(q_h(0)=1\)，\(q_h(8)=0\)，当 \(h>8\) 时仍为 0。

### 3.5 加权总分

\[
P=5\left(w_eq_e+w_tq_t+w_hq_h\right),
\]

其中：

\[
w_e=0.75,\qquad w_t=0.15,\qquad w_h=0.10,
\qquad w_e+w_t+w_h=1.
\]

因为各子分数均在 \([0,1]\)，所以：

\[
0\le P\le 5.
\]

该设计对错误次数最敏感，分数前期下降快、后期下降慢。

## 4. Lapse 判定与计数器

期望表现阈值为：

\[
P_*=3.
\]

定义本次遗忘指示量：

\[
L=\mathbf{1}[P<P_*]=
\begin{cases}
1, & P<3,\\
0, & P\ge 3.
\end{cases}
\]

原始描述同时使用了“超过期望分数”和“过线”。当前已确认 \(P=3\) 为通过，即不发生 lapse。

一个 Entry 在一次 Session 中完成自己的初学或复习流程后，计为一次有效更新；同一 Entry 在同一 Session 内因答错而重复出现多道题，不会重复增加 `review_count`。初学也计入 `review_count`。更新计数器：

\[
n'=n+1,
\qquad
l'=l+L.
\]

后续公式使用更新后的 \(n'\) 和 \(l'\)，从而避免首次复习时出现除以零。

## 5. Difficulty 更新

更新公式为：

\[
D'=D+k_D(P_*-P),
\qquad k_D=0.3.
\]

例如 \(D=5\)、\(P=2\) 时：

\[
D'=5+0.3(3-2)=5.3.
\]

这个公式与“\(D\) 越大表示越难”的定义一致：表现低于期望时难度上升，表现高于期望时难度下降。

D 的初始值统一为：

\[
D_0=5.
\]

将来可以按单词设置不同的初始难度，但不属于 MVP。每次更新后先把 D 裁剪到 \([0,10]\)，再四舍五入保留一位小数：

\[
D'=\operatorname{round}\!\left(
\operatorname{clip}\!\left(D+k_D(P_*-P),0,10\right),1
\right).
\]

## 6. Stability 更新

新 Entry 在第一次有效更新前使用：

\[
S_0=5\text{ 天}.
\]

结合第 5 节的 \(D_0\)，新 Entry 的完整初始状态为 \((D,S,n,l)=(5,5,0,0)\)。

稳定性更新使用本次更新后的计数器 \(n'\)、\(l'\)。定义历史遗忘率：

\[
\rho=\frac{l'}{n'},\qquad 0\le \rho\le 1.
\]

### 6.1 未发生 lapse

当 \(P\ge 3\) 时，先计算：

\[
S_{raw}=S\left(1+aP-bD'\right)\frac{1}{1+\rho},
\]

其中：

\[
a=0.6,\qquad b=0.1.
\]

为保证稳定性始终有效：

\[
S_{raw}=\max(S_{\min},S_{raw}),
\qquad S_{\min}=1\text{ 天}.
\]

### 6.2 发生 lapse

当 \(P<3\) 时：

\[
S_{raw}=\max\!\left(
S_{\min},
S\cdot\frac{2P}{9}\cdot
\frac{0.5}{0.5+\rho}
\right),
\qquad S_{\min}=1\text{ 天}.
\]

在 lapse 区间 \(0\le P<3\) 内，\(2P/9<2/3\)，且历史遗忘率会进一步缩短稳定性。

### 6.3 发生 lapse 且分数极低

这里只改变 Stability 的计算方式，Difficulty 仍使用第 5 节的统一公式。

当 \(P<1.5\) 时：

\[
S_{raw}=S_{\min}=1\text{ 天}.
\]


### 6.4 熟记阈值

先按 6.1～6.3 节计算未经上限裁剪的 \(S_{raw}\)。当：

\[
S_{raw}>180\text{ 天}
\]

时，把该 Entry 标记为“熟记”。无论是否熟记，实际保存的 \(S'\) 都按以下公式封顶为 181 天：

\[
S'=\min(181,S_{raw}).
\]

## 7. 单次更新顺序

给定旧状态 \((D,S,n,l)\) 和当次观测 \((e,t,h)\)：

1. 计算 \(q_e,q_t,q_h\)；
2. 计算表现分 \(P\)；
3. 根据 \(P<3\) 判定 \(L\)；
4. 更新 \(n'=n+1\) 与 \(l'=l+L\)；
5. 更新并裁剪 \(D'\)，四舍五入保留一位小数；
6. 根据 \(P\) 和 \(L\) 计算 \(S_{raw}\)，并保证 \(S_{raw}\ge1\) 天；
7. 若 \(S_{raw}>180\) 天，保存 \(S'=\min(181,S_{raw})\)，更新熟记标记且不再安排下次复习；
8. 否则令下次复习时间为本次完成时间加 \(S'\) 天。

伪代码如下：

```text
performance = score(error_count, avg_answer_seconds, hint_count)
lapsed = performance < 3

review_count += 1
if lapsed:
    lapse_count += 1

difficulty = round(clip(
    difficulty + 0.3 * (3 - performance),
    0,
    10
), 1)

lapse_rate = lapse_count / review_count

if performance < 1.5:
    raw_stability_days = 1
elif not lapsed:
    raw_stability_days = stability_days
    raw_stability_days *= (1 + 0.6 * performance - 0.1 * difficulty)
    raw_stability_days *= 1 / (1 + lapse_rate)
else:
    raw_stability_days = stability_days
    raw_stability_days *= (2 * performance / 9)
    raw_stability_days *= 0.5 / (0.5 + lapse_rate)

raw_stability_days = max(1, raw_stability_days)
mastered = raw_stability_days > 180
stability_days = min(181, raw_stability_days)
next_review_at = None if mastered else reviewed_at + stability_days
```

## 8. 已给出的数字与系数

| 名称 | 符号 | 数值 | 单位/范围 | 性质 |
| --- | --- | ---: | --- | --- |
| 表现分缩放系数 | — | 5 | \(P\in[0,5]\) | 已给出 |
| 错误权重 | \(w_e\) | 0.75 | 权重 | 已给出 |
| 答题时间权重 | \(w_t\) | 0.15 | 权重 | 已给出 |
| 提示权重 | \(w_h\) | 0.10 | 权重 | 已给出 |
| 错误衰减系数 | \(\lambda_e\) | 0.15 | 每次错误 | MVP 确认 |
| 平均答题时间最大容忍 | \(T_{\max}\) | 18 | 秒 | 已给出 |
| 提示最大容忍 | \(H_{\max}\) | 8 | 次 | 已给出 |
| 期望表现阈值 | \(P_*\) | 3 | 分 | 已给出 |
| 初始难度 | \(D_0\) | 5 | \([0,10]\) | MVP 确认 |
| 难度范围 | — | \([0,10]\) | 保留一位小数 | MVP 确认 |
| D 更新步长 | \(k_D\) | 0.3 | — | 已给出 |
| 成功时 P 系数 | \(a\) | 0.6 | — | 已给出 |
| 成功时 D 系数 | \(b\) | 0.1 | — | 已给出 |
| lapse 时 P 系数 | — | \(2/9\) | — | 已给出 |
| lapse 历史惩罚常数 | — | 0.5 | — | 已给出 |
| 初始稳定性 | \(S_0\) | 5 | 天 | MVP 确认 |
| 最小稳定性 | \(S_{\min}\) | 1 | 天 | 已给出 |
| 熟记阈值 | \(S_{master}\) | 180 | 天 | 已给出 |
| 稳定性保存上限 | — | 181 | 天 | MVP 确认 |
| lapse 阈值是否含等号 | — | \(P<3\) 才 lapse | — | 确认 |
| 计数器使用时点 | — | 更新后 | — | 确认 |
| 复习间隔 | \(I\) | \(S\) | 天 | MVP 确认 |
| 记忆衰减曲线 | — | MVP 不计算 | — | MVP 确认 |

## 9. MVP 取舍与后续验证

MVP 固定使用本文的人工权重和简化公式，不把历史数据回放、机器学习拟合或替换为标准 FSRS 作为上线前置条件。积累真实学习数据后，再评估保持率校准、复习量和 lapse 率，并据此决定是否调整参数或更换模型。

## 10. 命令行模拟器

在项目根目录运行以下命令，可以输入一组旧状态和当次观测，查看完整的数值代入过程与新状态：

```bash
python3 scripts/fsrs_simulator.py
```

模拟器实现当前文档中的 MVP 公式，用于人工试算和边界检查，不读写数据库。
