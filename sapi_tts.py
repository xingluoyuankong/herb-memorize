# -*- coding: utf-8 -*-
"""
SAPI 离线语音包合成（Microsoft Huihui Desktop，完全本地，不依赖网络）：
  python sapi_tts.py synth   # 合成 wav 到 tts_raw/<sid>/<key>.wav（多进程）
  python sapi_tts.py trans   # mp3/wav -> assets/audio/<sid>/<key>.ogg (Opus 16k)
  python sapi_tts.py report  # 检查缺失
"""
import json
import os
import re
import subprocess
import sys
import time
from concurrent.futures import ProcessPoolExecutor

ROOT = r"F:\workbuddy-ai\2026-10-15-13-14-48\herbapp"
ASSETS = os.path.join(ROOT, "assets")
RAW = os.path.join(ROOT, "tts_raw")
FFMPEG = r"G:\ffmpeg\ffmpeg\ffmpeg\bin\ffmpeg.exe"
WORKERS = 6

_sid_voice = {"tcm": "Microsoft Huihui Desktop", "zongge": "Microsoft Huihui Desktop", "fangji": "Microsoft Huihui Desktop"}


LABEL_ASCII = {
    "药名": "name", "拼音": "pinyin", "别名": "alias", "基原": "origin",
    "歌诀": "verse", "性味": "flavor", "归经": "merid", "功效": "effect",
    "主治": "indic", "用法": "usage", "注意": "caution", "配伍": "combo",
    "考点": "point", "题干": "stem", "裸功效": "raweffect", "裸主治": "rawindic",
    "裸考点": "rawpoint", "裸注解": "rawnote", "注解": "note",
}


def key_of(sid, iid, label):
    a = LABEL_ASCII.get(label)
    if a is None:
        a = re.sub(r"[^0-9A-Za-z]", "_", label)
    return f"{sid}_{iid}_{a}"


def clean(t):
    t = t.replace("～", "到").replace("~", "到")
    t = re.sub(r"(\d+(?:\.\d+)?)\s*[gG](?![a-zA-Z])", r"\1克", t)
    t = re.sub(r"(\d+(?:\.\d+)?)\s*mg", r"\1毫克", t)
    t = re.sub(r"(\d+(?:\.\d+)?)\s*ml", r"\1毫升", t)
    t = t.replace("㎏", "千克").replace("kg", "千克")
    t = re.sub(r"\s+", " ", t).strip()
    return t


RAW_LABELS = {"功效": "裸功效", "主治": "裸主治", "考点": "裸考点", "注解": "裸注解"}


def build_tasks():
    tasks = []

    def add(sid, iid, title, subtitle, verse, fields):
        sub = clean(subtitle) if subtitle else ""
        t = clean(title)
        tasks.append((sid, iid, "药名", f"{t}，{sub}" if sub else t))
        if verse:
            tasks.append((sid, iid, "歌诀", f"{t}歌诀。{clean(verse)}"))
        for k, v in fields.items():
            v = clean(v)
            if not v:
                continue
            tasks.append((sid, iid, k, f"{t}，{k}。{v}"))
            if k in RAW_LABELS:
                tasks.append((sid, iid, RAW_LABELS[k], v))

    # 遍历 catalog.json 所有启用科目（中药/方剂/总纲歌诀等通用）
    with open(os.path.join(ASSETS, "catalog.json"), encoding="utf-8") as cf:
        cat = json.load(cf)
    for sub in cat.get("subjects", []):
        if not sub.get("enabled", True):
            continue
        sid = sub["id"]
        dfile = os.path.join(ASSETS, sub["data"])
        with open(dfile, encoding="utf-8") as f:
            for it in json.load(f):
                add(sid, it["id"], it["title"], it.get("subtitle", ""),
                    it.get("verse", ""), it.get("fields", {}))
    return tasks


# ---------- SAPI 合成（进程级懒初始化） ----------

_SAPI = {}


def _get_sapi(sid):
    eng = _SAPI.get(sid)
    if eng is not None:
        return eng
    import pythoncom
    from win32com.client import Dispatch
    pythoncom.CoInitialize()
    s = Dispatch("SAPI.SpVoice")
    try:
        vlist = s.GetVoices(f"Name={_sid_voice[sid]}")
        if vlist.Count > 0:
            s.Voice = vlist.Item(0)
    except Exception:
        pass
    s.Rate = 1
    _SAPI[sid] = s
    return s


def synth_one(job):
    sid, iid, label, text, out_wav = job
    try:
        os.makedirs(os.path.dirname(out_wav), exist_ok=True)
        s = _get_sapi(sid)
        from win32com.client import Dispatch
        fstream = Dispatch("SAPI.SpFileStream")
        fstream.Open(out_wav, 3)   # 3 = SSFMCreateForWrite
        old = s.AudioOutputStream
        s.AudioOutputStream = fstream
        s.Speak(text)
        s.AudioOutputStream = old
        fstream.Close()
        if os.path.exists(out_wav) and os.path.getsize(out_wav) > 2000:
            return 1
        return 0
    except Exception as e:
        print(f"FAIL {os.path.basename(out_wav)}: {e}", flush=True)
        return 0


def sapi_all(tasks):
    todo = []
    for sid, iid, label, text in tasks:
        out = os.path.join(RAW, sid, key_of(sid, iid, label) + ".wav")
        if os.path.exists(out) and os.path.getsize(out) > 2000:
            continue
        todo.append((sid, iid, label, text, out))
    print(f"to synth(wav): {len(todo)} / total {len(tasks)}", flush=True)
    t0 = time.time()
    ok = 0
    with ProcessPoolExecutor(max_workers=WORKERS) as ex:
        for i, r in enumerate(ex.map(synth_one, todo, chunksize=8)):
            ok += r
            if (i + 1) % 300 == 0:
                speed = (i + 1) / max(1e-9, time.time() - t0)
                eta = (len(todo) - i - 1) / max(1e-9, speed) / 60
                print(f"progress {i + 1}/{len(todo)} ok={ok} speed={speed:.1f}/s eta={eta:.1f}min", flush=True)
    print(f"SAPI SYNTH DONE ok={ok}/{len(todo)} time={(time.time() - t0) / 60:.1f}min", flush=True)


# ---------- 转码 ----------

def transcode_one(job):
    src, dst = job
    try:
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        r = subprocess.run(
            [FFMPEG, "-y", "-loglevel", "error", "-i", src,
             "-c:a", "libmp3lame", "-b:a", "24k", "-ar", "16000", "-ac", "1", dst],
            capture_output=True, timeout=60)
        if r.returncode == 0 and os.path.getsize(dst) > 500:
            return 1
        print(f"TRANS FAIL {os.path.basename(src)}: {r.stderr[:200]}", flush=True)
        return 0
    except Exception as e:
        print(f"TRANS ERR {src}: {e}", flush=True)
        return 0


def transcode_all(tasks):
    jobs = []
    for sid, iid, label, _ in tasks:
        k = key_of(sid, iid, label)
        dst = os.path.join(ASSETS, "audio", sid, k + ".mp3")
        if os.path.exists(dst) and os.path.getsize(dst) > 500:
            continue
        src_mp3 = os.path.join(RAW, sid, k + ".mp3")
        src_wav = os.path.join(RAW, sid, k + ".wav")
        if os.path.exists(src_mp3) and os.path.getsize(src_mp3) > 1000:
            jobs.append((src_mp3, dst))
        elif os.path.exists(src_wav) and os.path.getsize(src_wav) > 2000:
            jobs.append((src_wav, dst))
    print(f"to transcode: {len(jobs)}", flush=True)
    ok = 0
    with ProcessPoolExecutor(max_workers=8) as ex:
        for i, r in enumerate(ex.map(transcode_one, jobs, chunksize=16)):
            ok += r
            if (i + 1) % 500 == 0:
                print(f"transcoded {i + 1}/{len(jobs)}", flush=True)
    print(f"TRANS DONE ok={ok}/{len(jobs)}", flush=True)


def report(tasks):
    miss = []
    total = 0
    for sid, iid, label, _ in tasks:
        k = key_of(sid, iid, label)
        dst = os.path.join(ASSETS, "audio", sid, k + ".mp3")
        total += 1
        if not (os.path.exists(dst) and os.path.getsize(dst) > 500):
            miss.append(k)
    size = 0
    import glob
    for d in glob.glob(os.path.join(ASSETS, "audio", "*")):
        if os.path.isdir(d):
            for f in os.listdir(d):
                size += os.path.getsize(os.path.join(d, f))
    print(f"REPORT total={total} missing={len(miss)} audio_size={size / 1024 / 1024:.1f}MB")
    for m in miss[:20]:
        print("  MISS", m)


if __name__ == "__main__":
    mode = sys.argv[1] if len(sys.argv) > 1 else "all"
    ts = build_tasks()
    if mode in ("synth", "all"):
        sapi_all(ts)
    if mode in ("trans", "all"):
        transcode_all(ts)
    report(ts)
