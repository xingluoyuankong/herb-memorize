# -*- coding: utf-8 -*-
"""把已生成的语音文件重命名为 ASCII key（一次性迁移脚本）。"""
import os
import re

ROOT = r"F:\workbuddy-ai\2026-10-15-13-14-48\herbapp"
MAP = {
    "药名": "name", "拼音": "pinyin", "别名": "alias", "基原": "origin",
    "歌诀": "verse", "性味": "flavor", "归经": "merid", "功效": "effect",
    "主治": "indic", "用法": "usage", "注意": "caution", "配伍": "combo",
    "考点": "point", "题干": "stem", "裸功效": "raweffect", "裸主治": "rawindic",
    "裸考点": "rawpoint", "裸注解": "rawnote", "注解": "note",
}
DIRS = [
    os.path.join(ROOT, "assets", "audio", "tcm"),
    os.path.join(ROOT, "assets", "audio", "zongge"),
    os.path.join(ROOT, "tts_raw", "tcm"),
    os.path.join(ROOT, "tts_raw", "zongge"),
]

total = renamed = 0
for d in DIRS:
    if not os.path.isdir(d):
        continue
    for fn in os.listdir(d):
        m = re.match(r"^(tcm|zongge)_(\d+)_(.+)\.(mp3|wav|ogg)$", fn)
        if not m:
            continue
        total += 1
        lbl = m.group(3)
        a = MAP.get(lbl)
        if a is None:
            print("UNKNOWN LABEL:", repr(lbl), "in", fn)
            continue
        nn = f"{m.group(1)}_{m.group(2)}_{a}.{m.group(4)}"
        if nn == fn:
            continue
        dst = os.path.join(d, nn)
        if os.path.exists(dst):
            os.remove(os.path.join(d, fn))   # 重名冲突删旧
        else:
            os.rename(os.path.join(d, fn), dst)
        renamed += 1
print(f"total={total} renamed={renamed}")
