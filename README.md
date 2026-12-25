# 记一记 · 中药/方剂背诵记忆 App

Android 离线背诵应用，纯 Java 无 Gradle 构建（javac → d8 → aapt2 → zipalign → apksigner）。

## 功能

- 三个科目：中药学（380 味）、方剂学（80 首）、总纲歌诀（十八反 / 十九畏 / 妊娠禁忌 / 六陈歌）
- 四步学习流（出题 → 反馈 → 详情 → 自评），7 种题型（含多选）
- 全离线语音包：6523 条 MP3 内置 APK，无网络依赖
- 歌诀页 / 全库检索 / 随身听 / 学习统计 / 10 题测验
- 图片双指缩放（1~5x，双击放大 / 还原）

## 目录

| 路径 | 说明 |
|---|---|
| `src/com/herb/memorize/` | Java 源码（20 个文件） |
| `assets/` | 数据与资源：`catalog.json` 科目注册、`tcm.json` / `fangji.json` / `verses.json`、`audio/` 语音包、`himg_*.jpg` 药材图 |
| `data/` | 中药学原始分组数据（380 味） |
| `res/` | 图标与 mipmap |
| `tools/` | 图片处理工具（Java） |
| `build.sh` | 六步构建脚本（Git Bash 运行） |
| `pack_assets.py` | assets 以 STORED 方式打包进 APK（关键步骤） |
| `sapi_tts.py` | 语音包生成（SAPI COM 合成 + ffmpeg 转 MP3） |
| `HANDOFF.md` | 完整项目说明与工具链路径 |

## 构建

```bash
bash build.sh
```

产物：`herb.apk`（v3.4，142 MB）。

> `.gitignore` 排除了可重建的中间产物：`build/`、`tts_raw/`（WAV 源，约 1.6G）、`imgraw*/imgjson*/imgnew*/imgcheck/bingjson/`（图片抓取中间文件）。成品 APK 通过 Release 附件分发。

## 文档

详见 [HANDOFF.md](HANDOFF.md)。
