#!/usr/bin/env python3
"""交互式模拟一次 FSRS 风格状态更新，不读写项目数据库。"""

import math
from decimal import Decimal, ROUND_HALF_UP
from typing import Callable, TypeVar


Number = TypeVar("Number", int, float)


def format_number(value: float) -> str:
    return f"{value:.6f}".rstrip("0").rstrip(".")


def round_one_decimal(value: float) -> float:
    return float(
        Decimal(str(value)).quantize(Decimal("0.1"), rounding=ROUND_HALF_UP)
    )


def prompt_number(
    prompt: str,
    parser: Callable[[str], Number],
    validator: Callable[[Number], bool],
    error_message: str,
) -> Number:
    while True:
        try:
            value = parser(input(prompt).strip())
        except ValueError:
            print(f"输入无效：{error_message}")
            continue
        if validator(value):
            return value
        print(f"输入无效：{error_message}")


def main() -> int:
    print("FSRS 风格算法模拟器")
    print("请输入给定旧状态和本次观测。")

    try:
        difficulty = prompt_number(
            "旧 D（0～10）：",
            float,
            lambda value: 0 <= value <= 10,
            "D 必须是 0～10 的数字",
        )
        stability = prompt_number(
            "旧 S（1～181 天）：",
            float,
            lambda value: 1 <= value <= 181,
            "S 必须是 1～181 的数字",
        )
        review_count = prompt_number(
            "旧 n（review_count）：",
            int,
            lambda value: value >= 0,
            "n 必须是非负整数",
        )
        lapse_count = prompt_number(
            "旧 l（lapse_count）：",
            int,
            lambda value: 0 <= value <= review_count,
            "l 必须是整数并满足 0 ≤ l ≤ n",
        )
        error_count = prompt_number(
            "本次错误次数 e：",
            int,
            lambda value: value >= 0,
            "e 必须是非负整数",
        )
        avg_answer_seconds = prompt_number(
            "本次平均答题时间 t（秒）：",
            float,
            lambda value: value >= 0 and math.isfinite(value),
            "t 必须是有限的非负数字",
        )
        hint_count = prompt_number(
            "本次提示次数 h：",
            int,
            lambda value: value >= 0,
            "h 必须是非负整数",
        )
    except (EOFError, KeyboardInterrupt):
        print("\n输入已取消。")
        return 2

    error_score = math.exp(-0.15 * error_count)
    time_score = max(0.0, 1 - math.log(avg_answer_seconds + 1) / math.log(19))
    hint_score = max(0.0, 1 - math.log(hint_count + 1) / math.log(9))
    performance = 5 * (
        0.75 * error_score + 0.15 * time_score + 0.10 * hint_score
    )
    lapsed = performance < 3

    new_review_count = review_count + 1
    new_lapse_count = lapse_count + int(lapsed)
    lapse_rate = new_lapse_count / new_review_count

    raw_difficulty = difficulty + 0.3 * (3 - performance)
    clipped_difficulty = min(10.0, max(0.0, raw_difficulty))
    new_difficulty = round_one_decimal(clipped_difficulty)

    steps = [
        (
            "q_e = exp(-0.15 × e) = exp(-0.15 × "
            f"{error_count}) = {format_number(error_score)}"
        ),
        (
            "q_t = max(0, 1 - ln(t + 1) / ln(19)) = max(0, 1 - ln("
            f"{format_number(avg_answer_seconds)} + 1) / ln(19)) = "
            f"{format_number(time_score)}"
        ),
        (
            "q_h = max(0, 1 - ln(h + 1) / ln(9)) = max(0, 1 - ln("
            f"{hint_count} + 1) / ln(9)) = {format_number(hint_score)}"
        ),
        (
            "P = 5 × (0.75 × q_e + 0.15 × q_t + 0.10 × q_h) = "
            f"5 × (0.75 × {format_number(error_score)} + "
            f"0.15 × {format_number(time_score)} + "
            f"0.10 × {format_number(hint_score)}) = {format_number(performance)}"
        ),
        f"L = 1[P < 3] = 1[{format_number(performance)} < 3] = {int(lapsed)}",
        f"n' = n + 1 = {review_count} + 1 = {new_review_count}",
        f"l' = l + L = {lapse_count} + {int(lapsed)} = {new_lapse_count}",
        (
            "D_raw = D + 0.3 × (3 - P) = "
            f"{format_number(difficulty)} + 0.3 × "
            f"(3 - {format_number(performance)}) = {format_number(raw_difficulty)}"
        ),
        (
            "D' = round(clip(D_raw, 0, 10), 1) = "
            f"round({format_number(clipped_difficulty)}, 1) = "
            f"{format_number(new_difficulty)}"
        ),
        (
            "ρ = l' / n' = "
            f"{new_lapse_count} / {new_review_count} = {format_number(lapse_rate)}"
        ),
    ]

    if performance < 1.5:
        raw_stability = 1.0
        steps.append(f"P = {format_number(performance)} < 1.5，所以 S_raw = 1 天")
    elif not lapsed:
        raw_stability = stability * (
            1 + 0.6 * performance - 0.1 * new_difficulty
        ) / (1 + lapse_rate)
        raw_stability = max(1.0, raw_stability)
        steps.append(
            "S_raw = max(1, S × (1 + 0.6 × P - 0.1 × D') / (1 + ρ)) = "
            f"max(1, {format_number(stability)} × "
            f"(1 + 0.6 × {format_number(performance)} - "
            f"0.1 × {format_number(new_difficulty)}) / "
            f"(1 + {format_number(lapse_rate)})) = {format_number(raw_stability)}"
        )
    else:
        raw_stability = (
            stability
            * (2 * performance / 9)
            * (0.5 / (0.5 + lapse_rate))
        )
        raw_stability = max(1.0, raw_stability)
        steps.append(
            "S_raw = max(1, S × (2 × P / 9) × 0.5 / (0.5 + ρ)) = "
            f"max(1, {format_number(stability)} × "
            f"(2 × {format_number(performance)} / 9) × 0.5 / "
            f"(0.5 + {format_number(lapse_rate)})) = {format_number(raw_stability)}"
        )

    mastered = raw_stability > 180
    new_stability = min(181.0, raw_stability)
    steps.extend(
        [
            (
                "mastered = S_raw > 180 = "
                f"{format_number(raw_stability)} > 180 = {str(mastered).lower()}"
            ),
            (
                "S' = min(181, S_raw) = min(181, "
                f"{format_number(raw_stability)}) = {format_number(new_stability)}"
            ),
        ]
    )

    print("\n计算过程：")
    for index, step in enumerate(steps, start=1):
        print(f"{index}. {step}")

    print("\n结果：")
    print(f"P = {performance:.6f}")
    print(f"D' = {new_difficulty:.1f}")
    print(f"S' = {new_stability:.6f} 天")
    print(f"n' = {new_review_count}")
    print(f"l' = {new_lapse_count}")
    print(f"lapsed = {str(lapsed).lower()}")
    print(f"mastered = {str(mastered).lower()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
