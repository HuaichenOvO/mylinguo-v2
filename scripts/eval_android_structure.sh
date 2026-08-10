#!/usr/bin/env bash
# Android 分包重构的结构不变量评分器（S1-S7）。
# 判据只针对内容，不绑定文件路径，因此重构移动文件后依然有效。
# 用法：bash scripts/eval_android_structure.sh
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC="$ROOT/android/app/src"
PASS=0
FAIL=0

check() { # check <id> <描述> <0=通过>
  if [ "$3" -eq 0 ]; then
    printf 'PASS  %-3s %s\n' "$1" "$2"; PASS=$((PASS + 1))
  else
    printf 'FAIL  %-3s %s\n' "$1" "$2"; FAIL=$((FAIL + 1))
  fi
}

# S1 源码中不得出现硬编码 IP 与端口
hits=$(grep -rEl 'https?://([0-9]{1,3}\.){3}[0-9]{1,3}(:[0-9]+)?' "$SRC/main" 2>/dev/null | wc -l | tr -d ' ')
check S1 "源码无硬编码 IP/端口" "$([ "$hits" -eq 0 ] && echo 0 || echo 1)"

# S2 明文 HTTP 仅出现在 debug 源集
count_in() { # count_in <文件> <模式>；文件缺失或无匹配均记 0
  [ -f "$1" ] || { echo 0; return; }
  grep -c "$2" "$1" 2>/dev/null | head -1
}
main_clear=$(count_in "$SRC/main/AndroidManifest.xml" 'usesCleartextTraffic')
debug_clear=$(count_in "$SRC/debug/AndroidManifest.xml" 'usesCleartextTraffic')
check S2 "明文 HTTP 仅在 debug 源集声明" \
  "$([ "$main_clear" -eq 0 ] && [ "$debug_clear" -ge 1 ] && echo 0 || echo 1)"

# S3 保留 INTERNET 权限
grep -q 'android.permission.INTERNET' "$SRC/main/AndroidManifest.xml"
check S3 "保留 INTERNET 权限" $?

# S4 无脚手架模板残留
hits=$(grep -rE 'fun Greeting\(|fun GreetingPreview\(' "$SRC/main" 2>/dev/null | wc -l | tr -d ' ')
check S4 "无 Greeting/GreetingPreview 残留" "$([ "$hits" -eq 0 ] && echo 0 || echo 1)"

# S5 Preview 注解不得标注在生产 composable 上：
#    紧随 @Preview* 之后的函数必须是 private 且以 Preview 结尾
bad=$(awk '
  /^@Preview/            { pending = 1; next }
  pending && /^@/        { next }
  pending && /fun [A-Za-z0-9_]+\(/ {
      if ($0 !~ /private fun/ || $0 !~ /Preview\(/) { print FILENAME": "$0 }
      pending = 0
  }
' $(find "$SRC/main" -name '*.kt') 2>/dev/null | wc -l | tr -d ' ')
check S5 "Preview 注解只标注 private 的 *Preview 包装" "$([ "$bad" -eq 0 ] && echo 0 || echo 1)"

# S6 通用基类不得依赖具体 Activity 类型
hits=$(grep -rl 'WordBookActivity' "$SRC/main" --include='*.kt' 2>/dev/null \
       | grep -Ev 'WordBookActivity\.kt|MainActivity\.kt' | wc -l | tr -d ' ')
check S6 "通用组件不依赖具体 Activity 类型" "$([ "$hits" -eq 0 ] && echo 0 || echo 1)"

# S7 不得残留实测无效的 safeDrawingPadding
hits=$(grep -rE 'safeDrawingPadding' "$SRC/main" 2>/dev/null | wc -l | tr -d ' ')
check S7 "无冗余 safeDrawingPadding" "$([ "$hits" -eq 0 ] && echo 0 || echo 1)"

echo "----"
echo "PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ]
