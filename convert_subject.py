import json, os

BASE = os.path.dirname(os.path.abspath(__file__))
src = json.load(open(os.path.join(BASE, "assets", "herbs.json"), encoding="utf-8"))

FIELD_ORDER = ["别名", "基原", "性味", "归经", "功效", "主治", "用法", "注意", "配伍", "考点"]
KEYMAP = {
    "alias": "别名", "source": "基原", "nature": "性味", "meridian": "归经",
    "effect": "功效", "indication": "主治", "usage": "用法", "caution": "注意",
    "compose": "配伍", "exam": "考点",
}

items = []
for h in src:
    fields = {}
    for k in FIELD_ORDER:
        fields[k] = ""
    for key, label in KEYMAP.items():
        v = h.get(key, "")
        if v:
            fields[label] = v
    items.append({
        "id": h["id"],
        "title": h["name"],
        "subtitle": h.get("pinyin", ""),
        "group": h.get("cat", ""),
        "sub": h.get("sub", ""),
        "verse": h.get("verse", ""),
        "image": h.get("image", ""),
        "fields": fields,
    })

os.makedirs(os.path.join(BASE, "assets", "subjects"), exist_ok=True)
json.dump(items, open(os.path.join(BASE, "assets", "subjects", "tcm.json"), "w", encoding="utf-8"),
          ensure_ascii=False, separators=(",", ":"))

catalog = {
    "version": 1,
    "subjects": [
        {
            "id": "tcm",
            "name": "中药学",
            "desc": "性味归经 · 功效主治 · 歌诀助记",
            "color": "#8A5A3B",
            "data": "subjects/tcm.json",
            "imageDir": "herbimg",
            "fields": FIELD_ORDER,
            "quiz": {"questionField": "功效", "answerField": "title"},
            "enabled": True
        }
    ]
}
json.dump(catalog, open(os.path.join(BASE, "assets", "catalog.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)

print("items:", len(items), "size:", os.path.getsize(os.path.join(BASE, "assets", "subjects", "tcm.json")))
