package com.herb.memorize;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.media.MediaPlayer;
import android.speech.tts.UtteranceProgressListener;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * 语音朗读：按「药材 × 内容点」合成语音并缓存为音频文件（filesDir/tts/*.wav），
 * 已缓存的下一次直接离线播放；支持单曲播放与队列（朗读全部）。
 * 设置：默认播放内容点集合 + 音色（voice），存 SharedPreferences。
 */
public class Tts {

    private static Tts sInstance;

    /** 「朗读全部」可选的内容点（拼音默认不播） */
    public static final String[] ALL_PARTS = {"药名", "拼音", "别名", "基原", "歌诀",
            "性味", "归经", "功效", "主治", "用法", "注意", "配伍", "考点"};
    public static final String[] DEFAULT_PARTS = {"药名", "别名", "基原", "歌诀",
            "性味", "归经", "功效", "主治", "用法", "注意", "配伍", "考点"};

    private static final String PREF = "tts_settings";
    public static final String KEY_PARTS = "parts";
    public static final String KEY_VOICE = "voice_name";
    public static final String KEY_PRESET = "preset_name";
    public static final String KEY_PACK = "prefer_pack";

    private final Context ctx;
    private final SharedPreferences pref;
    private TextToSpeech tts;
    private volatile boolean ready = false;
    private boolean booting = true;
    private boolean queuedWhileBooting = false;

    private MediaPlayer mp;
    private final List<String[]> queue = new ArrayList<>();          // [key, text]
    private final Map<String, String> synthWait = new HashMap<>();   // utteranceId -> wav路径
    private boolean queueMode = false;

    /** 音色指纹：切换音色后缓存文件名随之变化，避免旧音色缓存混淆 */
    private String voiceFingerprint = "v";

    public static synchronized Tts get(Context c) {
        if (sInstance == null) sInstance = new Tts(c.getApplicationContext());
        return sInstance;
    }

    private Tts(Context c) {
        ctx = c;
        pref = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        String id = selectedPreset() + "|" + pref.getString(KEY_VOICE, "");
        voiceFingerprint = "v" + String.valueOf(id.hashCode() & 0xffff);
        initEngine();
    }

    private void initEngine() {
        booting = true;
        ready = false;
        tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener() {
            public void onInit(int status) {
                booting = false;
                ready = status == TextToSpeech.SUCCESS;
                if (ready) {
                    try { tts.setLanguage(Locale.SIMPLIFIED_CHINESE); } catch (Exception ignored) {}
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String u) {}
                        @Override public void onDone(String u) { handleDone(u); }
                        @Deprecated @Override public void onError(String u) { handleDone(u); }
                        @Override public void onError(String u, int code) { handleDone(u); }
                    });
                    applyVoice();
                }
                if (queuedWhileBooting) { queuedWhileBooting = false; playNext(); }
            }
        });
    }

    private void handleDone(String u) {
        String file = synthWait.remove(u);
        boolean inQueue = u.startsWith("q|");
        if (file != null) {
            File f = new File(file);
            if (f.exists() && f.length() > 1000) { playFile(f, inQueue); return; }
        }
        if (inQueue) playNext();
    }

    // ---------- 设置 ----------

    /** 用户选的默认内容点集合 */
    public Set<String> selectedParts() {
        Set<String> stored = pref.getStringSet(KEY_PARTS, null);
        Set<String> s = new HashSet<>();
        if (stored != null) s.addAll(stored);
        if (s.isEmpty()) for (String p : DEFAULT_PARTS) s.add(p);
        return s;
    }

    public void setSelectedParts(Set<String> parts) {
        // SharedPreferences 里存的是快照，需要放一份新的
        pref.edit().putStringSet(KEY_PARTS, new HashSet<>(parts)).apply();
    }

    /** 当前可用音色（中文优先） */
    public List<Voice> chineseVoices() {
        List<Voice> out = new ArrayList<>();
        if (!ready || tts == null) return out;
        try {
            Set<Voice> vs = tts.getVoices();
            if (vs == null) return out;
            for (Voice v : vs) {
                Locale loc = v.getLocale();
                String lang = loc == null ? "" : loc.getLanguage();
                boolean zh = "zh".equals(lang) || "cmn".equals(lang);
                if (zh || v.getName().toLowerCase().contains("zh")) out.add(v);
            }
        } catch (Exception ignored) {}
        return out;
    }

    // ---------- 预设音色（音调×语速，保证听得出的差异） ----------

    /** 预设音色：名称 → [pitch, speechRate] */
    public static final String[][] PRESETS = {
            {"标准女声", "1.0", "1.0"},
            {"温柔女声", "1.25", "0.92"},
            {"沉稳男声", "0.78", "0.95"},
            {"磁性低音", "0.65", "0.88"},
            {"活泼童声", "1.45", "1.08"},
            {"快嘴导览", "1.0", "1.35"},
    };

    public String selectedPreset() {
        return pref.getString(KEY_PRESET, PRESETS[0][0]);
    }

    public void selectPreset(String name) {
        pref.edit().putString(KEY_PRESET, name).apply();
        refreshFingerprint();
        applyVoice();
    }

    private float presetPitch() {
        String p = selectedPreset();
        for (String[] ps : PRESETS) if (ps[0].equals(p)) return Float.parseFloat(ps[1]);
        return 1.0f;
    }

    private float presetRate() {
        String p = selectedPreset();
        for (String[] ps : PRESETS) if (ps[0].equals(p)) return Float.parseFloat(ps[2]);
        return 1.0f;
    }

    public Voice selectedVoice() {
        String name = pref.getString(KEY_VOICE, "");
        if (name == null || name.length() == 0) return null;
        try {
            for (Voice v : tts.getVoices()) if (name.equals(v.getName())) return v;
        } catch (Exception ignored) {}
        return null;
    }

    /** 选音色：立即应用并刷新缓存指纹 */
    public void selectVoice(String voiceName) {
        pref.edit().putString(KEY_VOICE, voiceName == null ? "" : voiceName).apply();
        refreshFingerprint();
        applyVoice();
    }

    private void refreshFingerprint() {
        String id = selectedPreset() + "|" + pref.getString(KEY_VOICE, "");
        voiceFingerprint = "v" + String.valueOf(id.hashCode() & 0xffff);
    }

    private void applyVoice() {
        if (!ready || tts == null) return;
        try {
            Voice v = selectedVoice();
            if (v != null) tts.setVoice(v);
            else tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
            tts.setPitch(presetPitch());
            tts.setSpeechRate(presetRate());
        } catch (Exception ignored) {}
    }

    public boolean engineReady() { return ready && !booting; }

    // ---------- 朗读内容构建（学习/详情/全库共用） ----------

    /** 按设置的内容点顺序，构建一个条目的朗读队列 [key, text] */
    public List<String[]> buildSpeakList(String sid, Item it) {
        Set<String> parts = selectedParts();
        List<String[]> list = new ArrayList<>();
        if (parts.contains("药名"))
            list.add(new String[]{key(sid, it.id, "药名"),
                    it.title + (it.subtitle.length() > 0 ? "，" + it.subtitle : "")});
        if (parts.contains("拼音") && it.subtitle.length() > 0)
            list.add(new String[]{key(sid, it.id, "拼音"), it.subtitle});
        if (parts.contains("别名")) {
            String a = it.field("别名");
            if (a.length() > 0) list.add(new String[]{key(sid, it.id, "别名"), it.title + "，别名。" + a});
        }
        if (parts.contains("基原")) {
            String b = it.field("基原");
            if (b.length() > 0) list.add(new String[]{key(sid, it.id, "基原"), it.title + "，基原。" + b});
        }
        if (parts.contains("歌诀") && it.verse.length() > 0)
            list.add(new String[]{key(sid, it.id, "歌诀"), it.title + "歌诀。" + it.verse});
        for (int i = 0; i < it.keys.size(); i++) {
            String k = it.keys.get(i);
            if (k.equals("别名") || k.equals("基原")) continue;   // 上面已按固定顺序插入
            if (!parts.contains(k)) continue;
            list.add(new String[]{key(sid, it.id, k), it.title + "，" + k + "。" + it.values.get(i)});
        }
        return list;
    }

    // ---------- 内置离线语音包（assets/audio/<sid>/<key>.ogg，Opus） ----------

    /** 内置语音包文件索引（懒加载一次） */
    private final java.util.Set<String> packIndex = new HashSet<>();
    private boolean packScanned = false;

    /** 是否优先播放内置语音包（默认开；语音包没有的内容才用系统引擎） */
    public boolean preferPack() { return pref.getBoolean(KEY_PACK, true); }

    public void setPreferPack(boolean b) { pref.edit().putBoolean(KEY_PACK, b).apply(); }

    private void scanPack() {
        if (packScanned) return;
        packScanned = true;
        try {
            String[] dirs = ctx.getAssets().list("audio");
            if (dirs == null) return;
            for (String d : dirs) {
                String dir = "audio/" + d;
                String[] files = ctx.getAssets().list(dir);
                if (files == null) continue;
                for (String f : files) if (f.endsWith(".mp3")) packIndex.add(dir + "/" + f);
            }
        } catch (Exception ignored) {}
    }

    /** 内置语音包资源路径；包里没有返回 null */
    public String packAsset(String key) {
        if (!preferPack()) return null;
        scanPack();
        if (packIndex.isEmpty()) return null;
        String p = "audio/" + key + ".mp3";
        return packIndex.contains(p) ? p : null;
    }

    /** 播放 assets 内置音频；失败回传 false 供调用方回退系统引擎 */
    private boolean playAsset(String path, boolean inQueue) {
        if (mp != null) {
            try { mp.stop(); mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
        try {
            mp = new MediaPlayer();
            android.content.res.AssetFileDescriptor afd = ctx.getAssets().openFd(path);
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) {
                    try { m.release(); } catch (Exception ignored) {}
                    if (mp == m) mp = null;
                    if (inQueue) playNext();
                }
            });
            mp.prepare();
            mp.start();
            return true;
        } catch (Exception e) {
            if (mp != null) { try { mp.release(); } catch (Exception ignored) {} mp = null; }
            return false;
        }
    }

    /** 系统引擎是否有中文音色；没有就不浪费合成请求（避免无声卡队） */
    private boolean hasChineseVoice() {
        try {
            Set<Voice> vs = tts.getVoices();
            if (vs != null) for (Voice v : vs) {
                Locale l = v.getLocale();
                String lang = l == null ? "" : l.getLanguage();
                if ("zh".equals(lang) || "cmn".equals(lang)) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    // ---------- 播放 ----------

    /** 中文标签 → 语音包 ASCII 文件名（与 sapi_tts.py 一致；assets 中文文件名 aapt2 不支持） */
    public static final java.util.Map<String, String> LABEL_ASCII = new java.util.HashMap<>();
    static {
        LABEL_ASCII.put("药名", "name");
        LABEL_ASCII.put("拼音", "pinyin");
        LABEL_ASCII.put("别名", "alias");
        LABEL_ASCII.put("基原", "origin");
        LABEL_ASCII.put("歌诀", "verse");
        LABEL_ASCII.put("性味", "flavor");
        LABEL_ASCII.put("归经", "merid");
        LABEL_ASCII.put("功效", "effect");
        LABEL_ASCII.put("主治", "indic");
        LABEL_ASCII.put("用法", "usage");
        LABEL_ASCII.put("注意", "caution");
        LABEL_ASCII.put("配伍", "combo");
        LABEL_ASCII.put("考点", "point");
        LABEL_ASCII.put("题干", "stem");
        LABEL_ASCII.put("裸功效", "raweffect");
        LABEL_ASCII.put("裸主治", "rawindic");
        LABEL_ASCII.put("裸考点", "rawpoint");
        LABEL_ASCII.put("裸注解", "rawnote");
        LABEL_ASCII.put("注解", "note");
    }

    public static String asciiLabel(String label) {
        String a = LABEL_ASCII.get(label);
        if (a != null) return a;
        return label.replaceAll("[^0-9A-Za-z]", "_");
    }

    /** 缓存/语音包文件名安全的 key（纯 ASCII） */
    public static String key(String sid, int id, String label) {
        return (sid + "_" + id + "_" + asciiLabel(label)).replaceAll("[^0-9A-Za-z]", "_");
    }

    private String cacheName(String key) {
        return voiceFingerprint + "_" + key + ".wav";
    }

    /** 单曲：清空队列立刻播放一个内容点 */
    public void playOne(String key, String text) {
        queue.clear();
        queueMode = false;
        queue.add(new String[]{key, text});
        playNext();
    }

    /** 队列：依次播放多个内容点 */
    public void playAll(List<String[]> items) {
        queue.clear();
        queue.addAll(items);
        queueMode = true;
        playNext();
    }

    public boolean isBusy() {
        return (mp != null && mp.isPlaying()) || !queue.isEmpty() || !synthWait.isEmpty();
    }

    public void stopAll() {
        queue.clear();
        queueMode = false;
        synthWait.clear();
        if (mp != null) {
            try { mp.stop(); mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
        if (tts != null) { try { tts.stop(); } catch (Exception ignored) {} }
    }

    private void playNext() {
        if (queue.isEmpty()) { queueMode = false; return; }
        if (booting) { queuedWhileBooting = true; return; }
        if (!ready) { queue.clear(); queueMode = false; return; }
        String[] it = queue.remove(0);
        playCore(it[0], it[1], queueMode);
    }

    private void playCore(String key, String text, boolean inQueue) {
        // ① 云音色优先：已配音的直接播本地音频；没配过就现场合成后播
        if (cloudPreferred() && cloudConfigured()) {
            File cf = cloudFile(key);
            if (cf.exists() && cf.length() > 800) { playFile(cf, inQueue); return; }
            playCloudThen(key, text, inQueue);
            return;
        }

        // ② 内置语音包优先（全离线，任何手机可播）；失败回退系统引擎
        String pack = packAsset(key);
        if (pack != null && playAsset(pack, inQueue)) return;

        // ③ 系统引擎无中文音色时直接跳过，避免无声卡住队列
        if (ready && !hasChineseVoice()) {
            if (inQueue) playNext();
            return;
        }

        File dir = new File(ctx.getFilesDir(), "tts");
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, cacheName(key));
        if (f.exists() && f.length() > 1000) { playFile(f, inQueue); return; }

        String utt = (inQueue ? "q|" : "s|") + key;
        synthWait.put(utt, f.getAbsolutePath());
        int r;
        try { r = tts.synthesizeToFile(text, null, f, utt); }
        catch (Exception e) { r = TextToSpeech.ERROR; }
        if (r != TextToSpeech.SUCCESS) {
            synthWait.remove(utt);
            fallbackSpeak(text, inQueue);
        }
    }

    // ---------- 云音色（OpenAI 兼容 /v1/audio/speech） ----------

    public boolean cloudPreferred() {
        return pref.getBoolean("cloud_prefer", true);
    }

    public void setCloudPreferred(boolean b) {
        pref.edit().putBoolean("cloud_prefer", b).apply();
    }

    private boolean cloudConfigured() {
        Store s = Store.get(ctx);
        return s.cloudBaseUrl().length() > 0 && s.cloudApiKey().length() > 0
                && s.cloudVoice().length() > 0;
    }

    public File cloudDir() {
        File d = new File(ctx.getFilesDir(), "voice/tts");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** 云音色指纹：换服务/模型/音色后缓存文件名会变，避免旧音色录音混用 */
    private String cloudFingerprint() {
        Store s = Store.get(ctx);
        String id = s.cloudBaseUrl() + "|" + s.cloudModel() + "|" + s.cloudVoice();
        return "c" + Integer.toHexString(id.hashCode());
    }

    /** 列表里同级 key 的本地云配音文件 */
    public File cloudFile(String key) {
        return new File(cloudDir(),
                cloudFingerprint() + "_" + key.replaceAll("[^0-9A-Za-z_.-]", "_") + ".mp3");
    }

    private void playCloudThen(final String key, String text, final boolean inQueue) {
        final File cf = cloudFile(key);
        CloudTts.get().synthToFile(Store.get(ctx), text, cf, new CloudTts.Cb() {
            public void done(final boolean ok, String msg) {
                if (ok && cf.exists() && cf.length() > 800) {
                    playFile(cf, inQueue);
                } else {
                    // 云配音失败 → 回退内置包 / 系统引擎
                    String pack = packAsset(key);
                    if (pack != null && playAsset(pack, inQueue)) return;
                    if (inQueue) playNext();
                }
            }
        });
    }

    /** 直接播放一个本地音频文件（背书文档用） */
    public void playFileNow(File f) {
        stopAll();
        if (f != null && f.exists() && f.length() > 800) playFile(f, false);
    }

    /** 依次播放多个本地音频文件（背书选段连续播放） */
    public void playFiles(List<File> files) {
        stopAll();
        final List<File> list = new ArrayList<>();
        for (File f : files) if (f != null && f.exists() && f.length() > 800) list.add(f);
        if (list.isEmpty()) return;
        final int[] idx = {0};
        idx[0] = 1;
        playFileChain(list, idx);
    }

    private void playFileChain(final List<File> list, final int[] idx) {
        if (idx[0] > list.size()) return;
        final File f = list.get(idx[0] - 1);
        idx[0]++;
        stopPlayerOnly();
        try {
            mp = new MediaPlayer();
            mp.setDataSource(f.getAbsolutePath());
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) {
                    try { m.release(); } catch (Exception ignored) {}
                    if (mp == m) mp = null;
                    if (idx[0] <= list.size()) playFileChain(list, idx);
                }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            if (mp != null) { try { mp.release(); } catch (Exception ignored) {} mp = null; }
            if (idx[0] <= list.size()) playFileChain(list, idx);
        }
    }

    private void stopPlayerOnly() {
        if (mp != null) {
            try { mp.stop(); mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
        if (tts != null) { try { tts.stop(); } catch (Exception ignored) {} }
    }

    /** 批量把若干段文本配成音频（段号 → 文件），每段完成回调一次 */
    public void synthBatch(final Store store, final java.util.List<String> texts,
                           final java.util.List<File> outs,
                           final CloudTts.Cb onOne, final CloudTts.Cb onAll) {
        final int n = Math.min(texts.size(), outs.size());
        final int[] i = {0};
        final int[] okCount = {0};
        final int[] failCount = {0};
        // 顺序执行（用 CloudTts 内部单线程池逐条提交）
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] holder = new Runnable[1];
        holder[0] = new Runnable() {
            public void run() {
                if (i[0] >= n) {
                    if (onAll != null) onAll.done(failCount[0] == 0,
                            "完成 " + okCount[0] + "/" + n + (failCount[0] > 0 ? "，失败 " + failCount[0] : ""));
                    return;
                }
                final int idx = i[0]++;
                CloudTts.get().synthToFile(store, texts.get(idx), outs.get(idx), new CloudTts.Cb() {
                    public void done(boolean ok, String msg) {
                        if (ok) okCount[0]++; else failCount[0]++;
                        if (onOne != null) onOne.done(ok, msg);
                        h.post(holder[0]);
                    }
                });
            }
        };
        h.post(holder[0]);
    }

    private void fallbackSpeak(String text, boolean inQueue) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null,
                    (inQueue ? "q|" : "s|") + System.currentTimeMillis());
        } catch (Exception ignored) {
            if (inQueue) playNext();
        }
    }

    /** 设置页试听：不入缓存（每次直接 speak） */
    public void preview(String text) {
        if (!ready) return;
        try { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "preview"); } catch (Exception ignored) {}
    }

    private void playFile(File f, boolean inQueue) {
        if (mp != null) {
            try { mp.stop(); mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
        try {
            mp = new MediaPlayer();
            mp.setDataSource(f.getAbsolutePath());
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) {
                    try { m.release(); } catch (Exception ignored) {}
                    if (mp == m) mp = null;
                    if (inQueue) playNext();
                }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            if (mp != null) { try { mp.release(); } catch (Exception ignored) {} mp = null; }
            if (inQueue) playNext();
        }
    }
}
