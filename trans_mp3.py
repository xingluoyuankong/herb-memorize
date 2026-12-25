# -*- coding: utf-8 -*-
"""wav -> mp3 24k（Android 全版本兼容格式）；并清理旧 ogg。"""
import os
import re
import subprocess
from concurrent.futures import ProcessPoolExecutor

ROOT = r"F:\workbuddy-ai\2026-10-15-13-14-48\herbapp"
ASSETS = os.path.join(ROOT, "assets")
RAW = os.path.join(ROOT, "tts_raw")
FFMPEG = r"G:\ffmpeg\ffmpeg\ffmpeg\bin\ffmpeg.exe"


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
        print(f"FAIL {os.path.basename(src)}: {r.stderr[:150]}", flush=True)
        return 0
    except Exception as e:
        print(f"ERR {src}: {e}", flush=True)
        return 0


def main():
    jobs = []
    for sid in ("tcm", "zongge"):
        d = os.path.join(RAW, sid)
        if not os.path.isdir(d):
            continue
        for fn in os.listdir(d):
            if not fn.endswith(".wav"):
                continue
            key = fn[:-4]
            dst = os.path.join(ASSETS, "audio", sid, key + ".mp3")
            if os.path.exists(dst) and os.path.getsize(dst) > 500:
                continue
            jobs.append((os.path.join(d, fn), dst))
    print(f"to transcode mp3: {len(jobs)}", flush=True)
    ok = 0
    with ProcessPoolExecutor(max_workers=8) as ex:
        for i, r in enumerate(ex.map(transcode_one, jobs, chunksize=16)):
            ok += r
            if (i + 1) % 1000 == 0:
                print(f"done {i + 1}/{len(jobs)}", flush=True)
    print(f"MP3 TRANS DONE ok={ok}/{len(jobs)}", flush=True)

    # 清理旧 ogg
    removed = 0
    for sid in ("tcm", "zongge"):
        d = os.path.join(ASSETS, "audio", sid)
        if not os.path.isdir(d):
            continue
        for fn in os.listdir(d):
            if fn.endswith(".ogg"):
                os.remove(os.path.join(d, fn))
                removed += 1
    print(f"removed ogg: {removed}", flush=True)

    # 汇总
    total = 0
    size = 0
    for sid in ("tcm", "zongge"):
        d = os.path.join(ASSETS, "audio", sid)
        if os.path.isdir(d):
            fs = os.listdir(d)
            total += len(fs)
            size += sum(os.path.getsize(os.path.join(d, f)) for f in fs)
    print(f"TOTAL mp3={total} size={size / 1024 / 1024:.1f}MB", flush=True)


if __name__ == "__main__":
    main()
