# 记一记 · 中药/方剂背诵记忆 App

Android 离线背诵应用，纯 Java 无 Gradle 构建（javac → d8 → aapt2 → zipalign → apksigner）。

> v3.5 新增：**云音色配音**（OpenAI 兼容 `/v1/audio/speech`，生成后存本地直接听录音）与 **背书文档配音**（导入任意文档 → 分段 → 选段/选页/范围 → 批量配音 → 播放/导出）。

## 功能

- 三个科目：中药学（380 味）、方剂学（80 首）、总纲歌诀（十八反 / 十九畏 / 妊娠禁忌 / 六陈歌）
- 四步学习流（出题 → 反馈 → 详情 → 自评），7 种题型（含多选）
- 全离线语音包：6523 条 MP3 内置 APK，无网络依赖
- 歌诀页 / 全库检索 / 随身听 / 学习统计 / 10 题测验
- 图片双指缩放（1~5x，双击放大 / 还原）
- 云音色配音：设置里填 服务地址（/v1）/ API 密钥 / 模型 / 音色 ID，可拉取音色目录；配一次后直接播本地录音
- 背书文档：导入 txt / md / docx / pdf / epub，自动分段（带页码）；支持整篇、按页、按段范围、逐段勾选；批量配音后连续播放；导出到手机存储 `Download/记一记配音/<文档名>/`（逐段 mp3 + 全文合集 mp3）；也支持手动输入文字生成文档

## 目录

| 路径 | 说明 |
|---|---|
| `src/com/herb/memorize/` | Java 源码（26 个文件；v3.5 新增 CloudTts / Doc / DocStore / DocParser / DocActivity） |
| `assets/` | 数据与资源：`catalog.json` 科目注册、`tcm.json` / `fangji.json` / `verses.json`、`audio/` 语音包、`himg_*.jpg` 药材图 |
| `data/` | 中药学原始分组数据（380 味） |
| `res/` | 图标与 mipmap |
| `tools/` | 图片处理工具（Java） |
| `build.sh` | 六步构建脚本（Linux 工具链；Windows 可用 Git Bash 配 ANDROID_JAR / R8_JAR / BUILD_TOOLS 环境变量） |
| `libs/pdfbox-android-2.0.27.0.jar` | PDF 文字提取（只依赖 android.*，已一并 dex 进 APK） |
| `pack_assets.py` | assets 以 STORED 方式打包进 APK（关键步骤） |
| `sapi_tts.py` | 语音包生成（SAPI COM 合成 + ffmpeg 转 MP3） |
| `HANDOFF.md` | 完整项目说明与工具链路径 |

## 构建

```bash
bash build.sh
```

产物：`herb.apk`（v3.5，148 MB）。

Linux 构建依赖（本机已装）：
```bash
apt-get install -y openjdk-17-jdk-headless aapt zipalign apksigner zip
export ANDROID_JAR=/root/android-build/android.jar R8_JAR=/root/android-build/r8-8.3.37.jar
bash build.sh
```

> `.gitignore` 排除了可重建的中间产物：`build/`、`tts_raw/`（WAV 源，约 1.6G）、`imgraw*/imgjson*/imgnew*/imgcheck/bingjson/`（图片抓取中间文件）。成品 APK 通过 Release 附件分发。

## 文档

详见 [HANDOFF.md](HANDOFF.md)。
