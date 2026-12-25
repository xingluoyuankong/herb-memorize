import json, os, re

BASE = os.path.dirname(os.path.abspath(__file__))
names = {}
for line in open(os.path.join(BASE, "imgjson", "names.tsv"), encoding="utf-8"):
    i, n = line.rstrip("\n").split("\t")
    names[i] = n

BLACK = ("weibo", "zhihu", "douyin", "xiaohongshu", "bilibili", "tieba", "sohu.com/a")
GOOD = ("baike.baidu", "baijiahao", "zhongyoo", "iplant", "39.net", "a-hospital",
        "pharmnet", "yaocai", "zhongcaoyao", "dayi.org", "xywy", "jianke", "120ask",
        "baidu.com")


def pick(name, items):
    best, best_score, best_why = None, -99, ""
    for it in items:
        title = re.sub(r"<[^>]+>", "", it.get("title", "") or "")
        site = ((it.get("site") or "") + " " + (it.get("comm_purl") or "")).lower()
        try:
            w, h = int(it.get("width") or 0), int(it.get("height") or 0)
        except Exception:
            continue
        if w < 600 or h < 450:
            continue
        if any(b in site for b in BLACK):
            continue
        score = 0
        why = []
        if name in title:
            score += 4
            why.append("title")
        if any(g in site for g in GOOD):
            score += 3
            why.append("site")
        if w >= 900:
            score += 1
        if 0.6 <= w / max(1, h) <= 1.8:
            score += 1
        if score > best_score:
            best, best_score, best_why = it, score, ",".join(why)
    return best, best_score, best_why


out, log = {}, []
for i in sorted(names, key=int):
    p = os.path.join(BASE, "imgjson", "%s.json" % i)
    if not os.path.exists(p):
        log.append("MISSFILE %s %s" % (i, names[i]))
        continue
    try:
        d = json.load(open(p, encoding="utf-8"))
    except Exception as e:
        log.append("BADJSON %s %s" % (i, names[i]))
        continue
    it, sc, why = pick(names[i], d.get("list", []))
    if it and sc >= 5:
        url = it.get("img") or it.get("https") or it.get("http")
        out[i] = {"name": names[i], "url": url, "w": it.get("width"), "h": it.get("height"),
                  "site": it.get("site"), "title": re.sub(r"<[^>]+>", "", it.get("title", ""))[:50],
                  "score": sc, "why": why}
        log.append("OK %s %s score=%s %sx%s %s" % (i, names[i], sc, it.get("width"), it.get("height"), it.get("site")))
    else:
        log.append("MISS %s %s best=%s" % (i, names[i], sc))

json.dump(out, open(os.path.join(BASE, "img_manifest.json"), "w", encoding="utf-8"),
          ensure_ascii=False, indent=1)
open(os.path.join(BASE, "img_log.txt"), "w", encoding="utf-8").write("\n".join(log))
print("picked %d / %d" % (len(out), len(names)))
print("miss:", sum(1 for l in log if l.startswith("MISS")))
