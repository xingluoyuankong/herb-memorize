import json, os, sys

BASE = os.path.dirname(os.path.abspath(__file__))
imgDir = os.path.join(BASE, "assets", "herbimg")
have = set()
if os.path.isdir(imgDir):
    for n in os.listdir(imgDir):
        if n.endswith(".jpg"):
            have.add(int(n.replace(".jpg", "")))

p = os.path.join(BASE, "assets", "subjects", "tcm.json")
items = json.load(open(p, encoding="utf-8"))
n = 0
for it in items:
    if it["id"] in have:
        it["image"] = "herbimg/%d.jpg" % it["id"]
        n += 1
    else:
        it["image"] = ""

json.dump(items, open(p, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
print("images attached:", n, "/", len(items))
