# -*- coding: utf-8 -*-
"""
内置语音包生成器：
tcm.json + verses.json -> assets/audio/<sid>/<Tts.key>.ogg (Opus 16k)
文本模板与 App Tts.buildSpeakList 完全一致；断点续跑；失败重试。
用法:
  python gen_tts.py synth   # 只合成 mp3 到 tts_raw/
  python gen_tts.py trans   # 只转码 tts_raw/*.mp3 -> assets/audio/*.ogg
"""
import asyncio
import json
import os
import re
import subprocess
import sys
import time
from concurrent.futures import ThreadPoolExecutor

import edge_tts

ROOT = r"F:\workbuddy-ai\2026-10-15-13-14-48\herbapp"
ASSETS = os.path.join(ROOT, "assets")
RAW = os.path.join(ROOT, "tts_raw")
FFMPEG = r"G:\ffmpeg\ffmpeg\ffmpeg\bin\ffmpeg.exe"
VOICE = "zh-CN-XiaoxiaoNeural"
CONCURRENCY = 6
RETRY = 3

FIELD_ORDER = ["功效", "主治", "性味", "归经", "用法", "注意", "配伍", "考点", "别名", "基原"]
RAW_LABELS = {"功效": "裸功效", "主治": "裸主治", "考点": "裸考点", "注解": "裸注解"}


def key_of(sid, iid, label):
    return re.sub(r"[^0-9A-Za-z\u4e00-\u9fa5]", "_", f"{sid}_{iid}_{label}")


def clean(t):
    t = t.replace("～", "到").replace("~", "到")
    t = re.sub(r"(\d+(?:\.\d+)?)\s*[gG](?![a-zA-Z])", r"\1克", t)
    t = re.sub(r"(\d+(?:\.\d+)?)\s*mg", r"\1毫克", t)
    t = re.sub(r"(\d+(?:\.\d+)?)\s*ml", r"\1毫升", t)
    t = t.replace("㎏", "千克").replace("kg", "千克")
    t = re.sub(r"\s+", " ", t).strip()
    return t


def build_tasks():
    tasks = []  # (sid, id, label, text)

    def add(sid, iid, title, subtitle, verse, fields):
        sub = clean(subtitle) if subtitle else ""
        tasks.append((sid, iid, "药名", f"{clean(title)}，{sub}" if sub else clean(title)))
        if verse:
            tasks.append((sid, iid, "歌诀", f"{clean(title)}歌诀。{clean(verse)}"))
        for k, v in fields.items():
            v = clean(v)
            if not v:
                continue
            if k in ("别名", "基原"):
                tasks.append((sid, iid, k, f"{clean(title)}，{k}。{v}"))
            else:
                tasks.append((sid, iid, k, f"{clean(title)}，{k}。{v}"))
            if k in RAW_LABELS:
                tasks.append((sid, iid, RAW_LABELS[k], v))

    with open(os.path.join(ASSETS, "tcm.json"), encoding="utf-8") as f:
        for it in json.load(f):
            add("tcm", it["id"], it["title"], it.get("subtitle", ""), it.get("verse", ""), it.get("fields", {}))
    with open(os.path.join(ASSETS, "verses.json"), encoding="utf-8") as f:
        for it in json.load(f):
            add("zongge", it["id"], it["title"], it.get("subtitle", ""), it.get("verse", ""), it.get("fields", {}))
    return tasks


async def synth_one(sem, sid, iid, label, text, out_mp3):
    for attempt in range(RETRY):
        try:
            async with sem:
                c = edge_tts.Communicate(text, VOICE, rate="+8%")
                await c.save(out_mp3)
            if os.path.getsize(out_mp3) > 1000:
                return True
        except Exception as e:
            if attempt == RETRY - 1:
                print(f"FAIL {out_mp3}: {e}", flush=True)
                return False
            await asyncio.sleep(2 * (attempt + 1))
    return False


async def synth_all(tasks):
    sem = asyncio.Semaphore(CONCURRENCY)
    todo = []
    for sid, iid, label, text in tasks:
        out = os.path.join(RAW, sid, key_of(sid, iid, label) + ".mp3")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        if os.path.exists(out) and os.path.getsize(out) > 1000:
            continue
        todo.append((sem, sid, iid, label, text, out))
    print(f"to synth: {len(todo)} / total {len(tasks)}", flush=True)
    t0 = time.time()
    done = 0
    fails = 0
    CHUNK = 60
    for i in range(0, len(todo), CHUNK):
        results = await asyncio.gather(*[synth_one(*t) for t in todo[i:i + CHUNK]])
        done += len(results)
        fails += sum(1 for r in results if not r)
        speed = done / max(1e-9, time.time() - t0)
        eta = (len(todo) - done) / max(1e-9, speed) / 60
        print(f"progress {done}/{len(todo)} fails={fails} speed={speed:.1f}/s eta={eta:.1f}min", flush=True)
    print(f"SYNTH DONE fails={fails}", flush=True)


def transcode_one(job):
    src, dst = job
    try:
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        r = subprocess.run(
            [FFMPEG, "-y", "-loglevel", "error", "-i", src,
             "-c:a", "libopus", "-b:a", "16k", "-ar", "24000", "-ac", "1", dst],
            capture_output=True, timeout=60)
        if r.returncode == 0 and os.path.getsize(dst) > 500:
            return True
        print(f"TRANS FAIL {src}: {r.stderr[:200]}", flush=True)
        return False
    except Exception as e:
        print(f"TRANS ERR {src}: {e}", flush=True)
        return False


def transcode_all(tasks):
    jobs = []
    for sid, iid, label, _ in tasks:
        k = key_of(sid, iid, label)
        src = os.path.join(RAW, sid, k + ".mp3")
        dst = os.path.join(ASSETS, "audio", sid, k + ".ogg")
        if not (os.path.exists(src) and os.path.getsize(src) > 1000):
            continue
        if os.path.exists(dst) and os.path.getsize(dst) > 500:
            continue
        jobs.append((src, dst))
    print(f"to transcode: {len(jobs)}", flush=True)
    ok = 0
    with ThreadPoolExecutor(max_workers=8) as ex:
        for i, r in enumerate(ex.map(transcode_one, jobs)):
            ok += 1 if r else 0
            if (i + 1) % 500 == 0:
                print(f"transcoded {i + 1}/{len(jobs)}", flush=True)
    print(f"TRANS DONE ok={ok}/{len(jobs)}", flush=True)


def report(tasks):
    miss = []
    total = 0
    for sid, iid, label, _ in tasks:
        k = key_of(sid, iid, label)
        dst = os.path.join(ASSETS, "audio", sid, k + ".ogg")
        total += 1
        if not (os.path.exists(dst) and os.path.getsize(dst) > 500):
            miss.append(k)
    size = 0
    for sid in ("tcm", "zongge"):
        d = os.path.join(ASSETS, "audio", sid)
        if os.path.isdir(d):
            for f in os.listdir(d):
                size += os.path.getsize(os.path.join(d, f))
    print(f"REPORT total={total} missing={len(miss)} audio_size={size/1024/1024:.1f}MB")
    for m in miss[:20]:
        print("  MISS", m)


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "all"
    ts = build_tasks()
    if mode in ("synth", "all"):
        asyncio.run(synth_all(ts))
    if mode in ("trans", "all"):
        transcode_all(ts)
    report(ts)
