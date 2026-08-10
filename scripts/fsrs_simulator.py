#!/usr/bin/env python3
"""交互式模拟一次 FSRS 风格状态更新，不读写项目数据库。"""

import math
from decimal import Decimal, ROUND_HALF_UP


def format_number(value: float) -> str:
    return f"{value:.6f}".rstrip("0").rstrip(".")


def round_one_decimal(value: float) -> float:
    return float(
        Decimal(str(value)).quantize(Decimal("0.1"), rounding=ROUND_HALF_UP)
    )


def split_input_fields(raw_value: str) -> list[str]:
    """按空格、英文逗号或中文逗号拆分一组输入。"""

    return raw_value.replace(",", " ").replace("，", " ").split()


def prompt_old_state() -> tuple[float, float, int, int]:
    """一次读取并校验旧状态 D、S、n、l。"""

    while True:
        try:
            fields = split_input_fields(
                input("旧状态 D S n l（空格分隔）：").strip()
            )
            if len(fields) != 4:
                raise ValueError
            difficulty = float(fields[0])
            stability = float(fields[1])
            review_count = int(fields[2])
            lapse_count = int(fields[3])
        except ValueError:
            print("输入无效：请依次输入数字 D S n l，例如 5 30 10 2")
            continue

        valid = (
            math.isfinite(difficulty)
            and 0 <= difficulty <= 10
            and math.isfinite(stability)
            and 1 <= stability <= 181
            and review_count >= 0
            and 0 <= lapse_count <= review_count
        )
        if valid:
            return difficulty, stability, review_count, lapse_count

        print(
            "输入无效：D 需为 0～10，S 需为 1～181，"
            "n 需为非负整数，l 需满足 0 ≤ l ≤ n"
        )


def prompt_observation() -> tuple[int, float, int]:
    """一次读取并校验错误次数、答题时间和提示次数。"""

    while True:
        try:
            fields = split_input_fields(
                input("本次观测 e t h（错误次数 答题时间秒 hint次数）：").strip()
            )
            if len(fields) != 3:
                raise ValueError
            error_count = int(fields[0])
            avg_answer_seconds = float(fields[1])
            hint_count = int(fields[2])
        except ValueError:
            print("输入无效：请依次输入 e t h，例如 1 5.5 0")
            continue

        valid = (
            error_count >= 0
            and math.isfinite(avg_answer_seconds)
            and avg_answer_seconds >= 0
            and hint_count >= 0
        )
        if valid:
            return error_count, avg_answer_seconds, hint_count

        print("输入无效：e 和 h 需为非负整数，t 需为有限的非负数字")


def main() -> int:
    print("FSRS 风格算法模拟器")
    print("请输入给定旧状态和本次观测。")

    try:
        difficulty, stability, review_count, lapse_count = prompt_old_state()
        error_count, avg_answer_seconds, hint_count = prompt_observation()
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
