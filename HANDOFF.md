# 背中药 App · 任务接续文档（HANDOFF）

> 用途：在新会话/新工具中恢复全部上下文。把本文件直接发给助手并说「继续这个项目」即可。

## 一、项目是什么

「记一记」——中药/方剂背诵记忆 Android App（仿"不背单词"四步学习流）。
纯 Java 无 Gradle 构建：javac → d8 → aapt2 → zipalign → apksigner。
目标设备：Android 10+（minSdk 29），无网络依赖（语音全离线）。

**三个科目（catalog.json 注册）**：
| id | 名称 | 数据 | 规模 |
|----|------|------|------|
| tcm | 中药学 | tcm.json | 380 味药 |
| zongge | 总纲歌诀 | verses.json | 4 首（十八反/十九畏/妊娠禁忌/六陈） |
| fangji | 方剂学 | fangji.json | 80 首（16 章节） |

每条数据结构：{id, title, subtitle(拼音), group, sub, verse(歌诀), image, fields{功效/主治/组成/配伍/考点/...}}

## 二、文件位置（全部绝对路径）

### App 工程（核心）
- 工程根：`F:\workbuddy-ai\2026-10-15-13-14-48\herbapp\`
- 源码（18 个 Java，包名 com.herb.memorize）：`herbapp\src\com\herb\memorize\`
  - `MainActivity.java` 首页（今日任务+科目列表）
  - `SubjectActivity.java` 科目页（学习/复习/歌诀/测验/全库/随身听/统计入口）
  - `StudyActivity.java` 四步学习流（出题→反馈→详情→自评），**接 QuizGen 多题型**
  - `QuizGen.java` 出题器：7 种题型（t2e/e2t/t2i/i2t/k2t 单选 + t2em/t2im 多选），干扰项优先同组
  - `QuizActivity.java` 10 题计分测验
  - `DetailActivity.java` 统一详情页（按"背诵显示内容"过滤字段）
  - `VerseActivity.java` 歌诀页（点卡片进详情，🔊 朗读）
  - `LibraryActivity.java` 全库搜索/分组
  - `ImageActivity.java` 图片查看（用 ZoomImageView 双指缩放）
  - `ZoomImageView.java` 可缩放 ImageView（捏合 1~5x/双击/拖动）
  - `SettingsActivity.java` 设置（朗读内容点/背诵显示内容/测验题型/音色/内置语音包开关/签到积分）
  - `ListenActivity.java` 随身听（后台音频轮播）
  - `StatsActivity.java` 学习统计
  - `Tts.java` 语音引擎：**内置语音包优先（packAsset→playAsset）→ 回退系统 TTS**；LABEL_ASCII 中文标签→ASCII 文件名映射
  - `Store.java` 数据/进度/积分/间隔复习（SharedPreferences）+ 显示字段/题型设置
  - `Subject.java` `Item.java` 数据模型
  - `Ui.java` 样式工具（宣纸底/赭石青绿主题）
- 数据资产：`herbapp\assets\`
  - `catalog.json` 科目注册表（新增科目就改这里）
  - `tcm.json` / `fangji.json` / `verses.json` 条目数据
  - `audio\<sid>\<key>.mp3` 语音包 6523 条 112.7MB（key 格式 `<sid>_<id>_<asciiLabel>`）
  - `himg_<id>.jpg` 380 张药材图
- Manifest：`herbapp\AndroidManifest.xml`（versionCode=3 versionName=3.0，新功能记得递增）

### 构建链
- `herbapp\build.sh` 六步构建脚本（Git Bash 运行）：
  1. javac --release 8
  2. d8（`..\hal\d8.jar`，用 build-tools 的 d8 会 NPE）
  3. aapt2 compile
  4. aapt2 link（**不带 -A assets**）
  5. **`$PYTHON pack_assets.py build/withdex.apk assets`**（关键：assets 以 STORED 写入）+ zipalign
  6. apksigner 签名（debug.keystore，pass:android）
- 产物：`herbapp\herb.apk`（v3.4 = 142MB，148839934 字节，2026-11-05 02:50 构建）

### 语音包生成链
- `herbapp\sapi_tts.py` **主脚本**：SAPI COM（Microsoft Huihui）多进程合成 + ffmpeg 转 MP3 24k/16kHz + 断点续跑
  - 自动遍历 catalog.json 所有 enabled 科目
  - 文本模板与 App `Tts.buildSpeakList` 完全一致；含裸功效/裸主治/裸考点/裸注解（测验题干朗读）
  - 用法：`python sapi_tts.py synth|trans|report|all`
- 语音源文件（wav/mp3）：`herbapp\tts_raw\<sid>\`（**勿删，增量重生成靠它**）

### 工具链（绝对路径，写死在脚本里）
- Android SDK：`F:\workbuddy-ai\2026-10-15-13-14-48\sdk\bt\android-14\`（aapt2/zipalign/apksigner）+ `sdk\plat\android-11\android.jar`
- d8：`F:\workbuddy-ai\2026-10-15-13-14-48\hal\d8.jar`
- JDK21：`C:\Program Files\Java\jdk-21.0.11`
- ffmpeg：`G:\ffmpeg\ffmpeg\ffmpeg\bin\ffmpeg.exe`
- Python（**必须用这个**，含 edge_tts/pywin32）：`G:\Anaconda3\python.exe`
  （WorkBuddy 自带 python 的 pip 已损坏，别用）
- adb：`C:\Users\XZXyuan\AppData\Local\Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe`
- 手机（vivo，序列号 000002b68e525fce）：USB 已授权，`pm install`/`input tap` 在安装确认页被 vivo 安全守护屏蔽

### 记忆文件
- `F:\workbuddy-ai\2026-10-15-13-14-48\.workbuddy-ai\memory\2026-10-30.md`（五项功能优化）
- `...2026-11-04.md`（内置语音包 v1）
- `...2026-11-05.md`（STORED 根因+方剂科目+图片缩放）

## 三、血泪坑（新会话必读，全是实跑踩出来的）

1. **assets 必须无压缩（STORED）打包**：`jar uf` 默认 Deflate，Android `openFd()` 对压缩 asset 直接抛异常 → 全部无声。这就是"没声音"的最终根因。已由 `pack_assets.py` 解决，构建链勿改回 jar。
2. **assets 文件名必须纯 ASCII**：aapt2 Windows 版把中文文件名/子目录打成反斜杠路径，AssetManager 读不到。语音 key 全 ASCII：药名→name、歌诀→verse、功效→effect、主治→indic、考点→point、注解→note、裸X→rawX、别名→alias、基原→origin、性味→flavor、归经→merid、用法→usage、注意→caution、配伍→combo（完整映射在 `Tts.LABEL_ASCII` 和 `sapi_tts.py`，两处必须同步）。
3. **aapt2 link 不要加 -A assets**：assets 由 pack_assets.py 注入。
4. **vivo 安装确认页屏蔽 adb input tap**（勾选"已了解风险"+继续安装都点不动，pm session commit 返回 User rejected）——必须用户手动点。adb 只能：am start 拉起安装页（APK 必须放 /sdcard/，放 /data/local/tmp 拉不起来）+ 轮询 `dumpsys package com.herb.memorize | grep lastUpdateTime` 判断装没装。
5. **本会话环境 adb 长命令（>5s）被 SIGTERM 杀**：拆成 install-create → install-write → install-commit 三步或后台跑。
6. **语音合成文本模板必须与 App 端一致**：`title，label。value`；药名 `title，拼音`；歌诀 `title歌诀。verse`。改模板要同步改 sapi_tts.py 的 add() 和 Tts.buildSpeakList()。
7. MP3 规格 24kbps/16kHz/mono（libmp3lame）；语速 +8%（sapi_tts 里 rate 参数在 SAPI 是 Rate=1）。

## 四、v3.5 新增（2026-12-26）

- **云音色配音**：`CloudTts.java`（OpenAI 兼容 `POST /v1/audio/speech`，`GET /v1/audio/voices` 拉音色）。设置页「云音色配音」卡：服务地址（/v1）、API 密钥、模型（默认 `tts-union`）、音色 ID，支持拉取/选择音色；`Tts.playCore` 里云音色优先（本地有录音直接播），缓存文件名带服务/模型/音色指纹，换音色自动失效。
- **背书文档配音**：首页「📄 背书 · 导入文档配音」→ `DocActivity`。导入 txt/md/docx/pdf/epub（`DocParser`，PDF 用 pdfbox-android 2.0.27.0，资源在 `assets/com/tom_roush/...`，jar 在 `libs/`），按段落切分带页码；支持整篇 / 按页 / 按段范围 / 逐段勾选；`配音所选` 逐段调云端合成存 `filesDir/voice/<docId>_<音色指纹>/`；`播放所选` 连续播放本地 mp3；`导出配音` 写到 `Download/记一记配音/<文档名>/`（逐段 0001.mp3 + 全文合集.mp3）；也支持「✎ 手动输入一段文字配音」。
- **构建**：`build.sh` 已改为 Linux 工具链（`ANDROID_JAR` / `R8_JAR` / `BUILD_TOOLS` 可覆盖），本机需 `openjdk-17-jdk-headless aapt zipalign apksigner zip`。产物 `herb.apk` v3.5，154MB（比 v3.4 +5.4MB，主要是 PDFBox）。
- **注意**：阿里云/本机 git 直连 push 偶尔 TLS 断（GnuTLS -110），可 `git bundle` 后经 VPS 推送；apk 用 `gh release create v3.5 herb.apk`。

## 五、v3.4 及之前状态（截至 2026-11-13 00:28）

- **手机装的是 v3.3**（2026-11-05 01:22，Deflate 压缩版 → 无声的那版）
- **v3.4（STORED 修复版）已构建、已推送**：
  - 手机：`/sdcard/Download/herb_v3.4_final.apk`
  - 电脑：`herbapp\herb.apk`
  - **尚未安装**（用户没点 vivo 确认框）
- 待装机验证清单：① 点 🔊 出声（STORED 修复）② 首页出现方剂学科目 ③ 图片双指缩放 ④ 歌诀页卡片跳详情 ⑤ 多选题交互
- 功能债（可选优化）：
  - 方剂可扩到 200+（教材完整目录）；组方"裸值"测验题型目前只覆盖功效/主治/考点/注解
  - 随身听（ListenActivity）只读药名+歌诀+功效，可接 buildSpeakList 全字段
  - 统计页/积分体系已有，可加每日目标提醒
  - 方剂语音包音色可换（改 sapi_tts.py VOICE 后删 assets/audio/fangji 重跑）

## 六、常用操作速查

```bash
# 重建 APK（改了代码/数据后）
cd F:\workbuddy-ai\2026-10-15-13-14-48\herbapp && bash build.sh

# 推手机 + 拉起安装页（用户手动点确认）
adb push herb.apk /sdcard/Download/herb_v3.5.apk
adb shell am start -a android.intent.action.VIEW -d "file:///sdcard/Download/herb_v3.5.apk" -t application/vnd.android.package-archive

# 验证是否装上（对比 lastUpdateTime）
adb shell dumpsys package com.herb.memorize | grep lastUpdateTime

# 语音包增量重建（新增科目/条目后）
G:\Anaconda3\python.exe sapi_tts.py all     # 合成+转码+报告缺失
# 然后 bash build.sh 重打包

# 检查 APK 内音频压缩方式（必须全 Stored）
unzip -lv herb.apk | grep audio/ | head -5
```
