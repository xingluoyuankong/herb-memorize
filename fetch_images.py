import json, os, re, time, urllib.parse, urllib.request

BASE = os.path.dirname(os.path.abspath(__file__))
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

BLACK = ("weibo", "zhihu", "douyin", "xiaohongshu", "bilibili", "tieba", "qq.com", "sohu.com/a")
GOOD = ("baike.baidu", "baijiahao", "zhongyoo", "iplant", "39.net", "a-hospital",
        "pharmnet", "yaocai", "zhongcaoyao", "dayi.org", "xywy", "jianke", "120ask")


def api(q, n=30):
    url = ("https://image.so.com/j?q=%s&src=srp&sn=0&pn=%d"
           % (urllib.parse.quote(q), n))
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Referer": "https://image.so.com/"})
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8", "ignore"))


def pick(name, items):
    best, best_score = None, -99
    for it in items:
        title = re.sub(r"<[^>]+>", "", it.get("title", ""))
        site = (it.get("site") or "") + " " + (it.get("comm_purl") or "")
        w, h = int(it.get("width") or 0), int(it.get("height") or 0)
        if w < 600 or h < 450:
            continue
        if any(b in site for b in BLACK):
            continue
        score = 0
        if name in title:
            score += 4
        if any(g in site for g in GOOD):
            score += 3
        if w >= 900:
            score += 1
        if 0.6 <= w / max(1, h) <= 1.8:
            score += 1
        if score > best_score:
            best, best_score = it, score
    return best, best_score


def main():
    herbs = json.load(open(os.path.join(BASE, "assets", "herbs.json"), encoding="utf-8"))
    out = {}
    log = []
    for h in herbs:
        name = h["name"]
        try:
            d = api(name + " 中药材")
            it, sc = pick(name, d.get("list", []))
            if it and sc >= 4:
                out[str(h["id"])] = {
                    "name": name,
                    "url": it.get("img") or it.get("https") or it.get("http"),
                    "w": it.get("width"), "h": it.get("height"),
                    "site": it.get("site"), "title": re.sub(r"<[^>]+>", "", it.get("title", ""))[:60],
                    "score": sc,
                }
                log.append(f"OK   {name} score={sc} {it.get('width')}x{it.get('height')} {it.get('site')}")
            else:
                log.append(f"MISS {name} best={sc}")
        except Exception as e:
            log.append(f"ERR  {name} {e}")
        time.sleep(0.25)

    json.dump(out, open(os.path.join(BASE, "img_manifest.json"), "w", encoding="utf-8"),
              ensure_ascii=False, indent=1)
    open(os.path.join(BASE, "img_log.txt"), "w", encoding="utf-8").write("\n".join(log))
    print("picked:", len(out), "/", len(herbs))
    print("\n".join(log[:12]))


if __name__ == "__main__":
    main()
