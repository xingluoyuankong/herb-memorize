# -*- coding: utf-8 -*-
"""把 assets 以 STORED(不压缩) 方式写入 APK，替换掉 Deflate 压缩的 assets。
Android AssetManager.openFd() 只能读未压缩的 asset，压缩了会直接抛异常导致无声。"""
import os
import sys
import zipfile


def main():
    apk = sys.argv[1]          # build/withdex.apk
    asset_dir = sys.argv[2]    # assets (相对当前目录)
    out = apk + ".tmp"

    src = zipfile.ZipFile(apk, "r")
    dst = zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED)

    # 1) 原样保留非 assets 条目
    for item in src.infolist():
        if item.filename.startswith("assets/"):
            continue
        dst.writestr(item, src.read(item.filename))

    # 2) assets 全部 STORED
    n = 0
    for root, _, files in os.walk(asset_dir):
        for f in files:
            p = os.path.join(root, f)
            arc = os.path.relpath(p, ".").replace("\\", "/")
            dst.write(p, arc, compress_type=zipfile.ZIP_STORED)
            n += 1
    src.close()
    dst.close()
    os.replace(out, apk)
    print(f"pack_assets: {n} files stored into {apk}")


if __name__ == "__main__":
    main()
