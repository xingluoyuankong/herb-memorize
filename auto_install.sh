#!/bin/bash
# vivo 软拦截自动安装 v2：sdcard 路径触发 → 智能点击（重新安装/继续安装/确认框）→ 验证
export MSYS_NO_PATHCONV=1
ADB="/c/Users/XZXyuan/AppData/Local/Microsoft/WinGet/Packages/Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe/platform-tools/adb"
XML=/sdcard/auto_ui.xml
OLD_TIME=$("$ADB" shell "dumpsys package com.herb.memorize | grep lastUpdateTime" | tr -d '\r')
echo "old: $OLD_TIME"

"$ADB" shell "am start -a android.intent.action.VIEW -d 'file:///sdcard/Download/herb_v3.4_final.apk' -t application/vnd.android.package-archive" >/dev/null 2>&1

for i in $(seq 1 60); do
  sleep 3
  NEW_TIME=$("$ADB" shell "dumpsys package com.herb.memorize | grep lastUpdateTime" | tr -d '\r')
  if [ "$NEW_TIME" != "$OLD_TIME" ]; then
    echo "INSTALL OK: $NEW_TIME"
    exit 0
  fi
  "$ADB" shell "uiautomator dump $XML" >/dev/null 2>&1
  "$ADB" pull "$XML" /tmp/auto_ui.xml >/dev/null 2>&1
  CAND=$(python - << 'PY'
import re
s = open('/tmp/auto_ui.xml', encoding='utf-8', errors='ignore').read()
nodes = re.findall(r'<node[^>]*>', s)
best = None
for n in nodes:
    rid = re.search(r'resource-id="([^"]*)"', n)
    rid = rid.group(1) if rid else ''
    # android:id 系统弹窗按钮：button3=重新安装 优先
    if rid == 'android:id/button3':
        m = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            best = ((x1 + x2) // 2, (y1 + y2) // 2)
            break
    if 'clickable="true"' not in n:
        continue
    m = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not m:
        continue
    x1, y1, x2, y2 = map(int, m.groups())
    w = x2 - x1
    # 勾选"已了解风险"框（中部宽按钮）优先，之后下一轮点底部继续安装
    if w > 400 and 1500 < y1 < 1950:
        best = ((x1 + x2) // 2, (y1 + y2) // 2)
        break
    # vivo 安装器底部大按钮（继续安装）
    if w > 500 and y1 >= 1950:
        c = ((x1 + x2) // 2, (y1 + y2) // 2)
        if best is None:
            best = c
if best:
    print(f"{best[0]} {best[1]}")
PY
)
  if [ -n "$CAND" ]; then
    echo "[$i] tap $CAND"
    "$ADB" shell "input tap $CAND"
  fi
done
echo "TIMEOUT: $("$ADB" shell "dumpsys package com.herb.memorize | grep lastUpdateTime" | tr -d '\r')"
