import json, glob, os

base = os.path.dirname(os.path.abspath(__file__))

herb_files = [f for f in sorted(glob.glob(os.path.join(base, "data", "*.json")))
              if not os.path.basename(f).startswith("verses_")]
verse_files = sorted(glob.glob(os.path.join(base, "data", "verses_*.json")))

herbs, seen, errors = [], set(), []
for f in herb_files:
    try:
        arr = json.load(open(f, encoding="utf-8"))
    except Exception as e:
        errors.append(f"{os.path.basename(f)}: {e}")
        continue
    for it in arr:
        n = it.get("name", "")
        if n in seen:
            errors.append(f"duplicate herb: {n} ({os.path.basename(f)})")
            continue
        seen.add(n)
        herbs.append(it)

verses = {}
for f in verse_files:
    try:
        verses.update(json.load(open(f, encoding="utf-8")))
    except Exception as e:
        errors.append(f"{os.path.basename(f)}: {e}")

no_verse = []
for it in herbs:
    v = it.get("verse") or verses.get(it["name"], "")
    it["verse"] = v
    if not v:
        no_verse.append(it["name"])

for i, it in enumerate(herbs, 1):
    it["id"] = i
    for k in ("alias", "sub", "source", "nature", "meridian", "effect",
              "indication", "usage", "caution", "compose", "exam", "verse"):
        it.setdefault(k, "")

out = os.path.join(base, "assets", "herbs.json")
json.dump(herbs, open(out, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))

cats = {}
for it in herbs:
    cats[it["cat"]] = cats.get(it["cat"], 0) + 1

print("herb files:", len(herb_files), " verse files:", len(verse_files))
print("herbs:", len(herbs), " categories:", len(cats))
for k, v in cats.items():
    print(f"  {k}: {v}")
print("missing verse:", len(no_verse), no_verse[:10])
print("size:", os.path.getsize(out), "bytes")
print("ERRORS:" if errors else "no errors")
for e in errors[:20]:
    print("  ", e)
