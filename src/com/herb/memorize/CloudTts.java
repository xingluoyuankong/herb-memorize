package com.herb.memorize;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 云端音色模型（OpenAI 兼容 /v1/audio/speech）：
 * 文本 → 音频文件（filesDir/voice/ 下），生成完以后听录音，不再依赖系统 TTS。
 * 只读用户自己的配置：baseUrl / apiKey / model / voice。
 */
public class CloudTts {

    private static CloudTts sInstance;
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public static class Voice {
        public String id = "";
        public String name = "";
        public String language = "";
        public String gender = "";
        public String description = "";
    }

    public interface Cb {
        void done(boolean ok, String msg);
    }

    public static synchronized CloudTts get() {
        if (sInstance == null) sInstance = new CloudTts();
        return sInstance;
    }

    public List<Voice> cachedVoices(Store store) {
        List<Voice> out = new ArrayList<>();
        String raw = store.sp().getString("cloud_voices", "");
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Voice v = new Voice();
                v.id = o.optString("id");
                v.name = o.optString("name");
                v.language = o.optString("language");
                v.gender = o.optString("gender");
                v.description = o.optString("description");
                if (v.id.length() > 0) out.add(v);
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** 拉取音色目录（OpenAI 兼容 /v1/audio/voices；失败给出提示，不崩） */
    public void fetchVoices(final Store store, final Cb cb) {
        final String base = trimSlash(store.cloudBaseUrl());
        final String key = store.cloudApiKey();
        if (base.length() == 0) {
            main.post(() -> cb.done(false, "请先填服务地址"));
            return;
        }
        pool.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(base + "/audio/voices?limit=100").openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(25000);
                conn.setRequestProperty("Accept", "application/json");
                if (key.length() > 0) conn.setRequestProperty("Authorization", "Bearer " + key);
                int code = conn.getResponseCode();
                String body = readAll(code < 400 ? conn.getInputStream() : conn.getErrorStream());
                if (code < 200 || code >= 300) {
                    final String m = "拉取音色失败(" + code + ")：" + safeErr(body);
                    main.post(() -> cb.done(false, m));
                    return;
                }
                List<Voice> list = parseVoices(body);
                if (list.isEmpty()) {
                    main.post(() -> cb.done(false, "接口返回成功但没有解析到音色"));
                    return;
                }
                JSONArray arr = new JSONArray();
                for (Voice v : list) {
                    JSONObject o = new JSONObject();
                    o.put("id", v.id);
                    o.put("name", v.name);
                    o.put("language", v.language);
                    o.put("gender", v.gender);
                    o.put("description", v.description);
                    arr.put(o);
                }
                store.sp().edit().putString("cloud_voices", arr.toString()).apply();
                main.post(() -> cb.done(true, "已获取 " + list.size() + " 个音色"));
            } catch (Exception e) {
                main.post(() -> cb.done(false, "拉取音色失败：" + e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private List<Voice> parseVoices(String body) {
        List<Voice> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(body);
            parseVoiceArray(arr, out);
            return out;
        } catch (Exception ignored) {}
        try {
            JSONObject o = new JSONObject(body);
            parseVoiceArray(o.optJSONArray("data"), out);
            if (out.isEmpty()) parseVoiceArray(o.optJSONArray("voices"), out);
        } catch (Exception ignored) {}
        return out;
    }

    private void parseVoiceArray(JSONArray arr, List<Voice> out) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Voice v = new Voice();
            v.id = o.optString("id", o.optString("voice_id", ""));
            v.name = o.optString("name", v.id);
            v.language = o.optString("language", o.optString("locale", ""));
            v.gender = o.optString("gender", "");
            v.description = o.optString("description", "");
            if (v.id.length() > 0) out.add(v);
        }
    }

    /**
     * 把一段文本合成到 out 文件（mp3 或 aac，按 response_format）。
     * 同一个 out 文件已存在且非空直接视为成功。
     */
    public void synthToFile(final Store store, final String text, final File out, final Cb cb) {
        if (out.exists() && out.length() > 800) {
            main.post(() -> cb.done(true, out.getAbsolutePath()));
            return;
        }
        final String base = trimSlash(store.cloudBaseUrl());
        final String key = store.cloudApiKey();
        final String model = store.cloudModel();
        final String voice = store.cloudVoice();
        if (base.length() == 0 || model.length() == 0 || voice.length() == 0) {
            main.post(() -> cb.done(false, "请先在设置里填好音色模型地址 / 模型 / 音色"));
            return;
        }
        pool.execute(() -> {
            HttpURLConnection conn = null;
            try {
                JSONObject req = new JSONObject();
                req.put("model", model);
                req.put("voice", voice);
                req.put("input", text);
                req.put("response_format", "mp3");
                req.put("speed", 1.0);
                byte[] payload = req.toString().getBytes(StandardCharsets.UTF_8);

                conn = (HttpURLConnection) new URL(base + "/audio/speech").openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(120000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                if (key.length() > 0) conn.setRequestProperty("Authorization", "Bearer " + key);

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload);
                }
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    final String m = "配音失败(" + code + ")：" + safeErr(readAll(conn.getErrorStream()));
                    main.post(() -> cb.done(false, m));
                    return;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                File tmp = new File(out.getAbsolutePath() + ".part");
                try (InputStream in = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    long total = 0;
                    while ((n = in.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                        total += n;
                    }
                    if (total < 800) {
                        tmp.delete();
                        main.post(() -> cb.done(false, "返回音频过小，可能接口出错"));
                        return;
                    }
                }
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) {
                    // 退路：直接拷贝
                    try (InputStream is = new java.io.FileInputStream(tmp);
                         OutputStream os = new FileOutputStream(out)) {
                        byte[] b = new byte[8192];
                        int n;
                        while ((n = is.read(b)) > 0) os.write(b, 0, n);
                    }
                    tmp.delete();
                }
                main.post(() -> cb.done(true, out.getAbsolutePath()));
            } catch (Exception e) {
                main.post(() -> cb.done(false, "配音失败：" + e.getMessage()));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static String trimSlash(String s) {
        s = s == null ? "" : s.trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static String safeErr(String body) {
        if (body == null) return "";
        body = body.trim().replaceAll("\\s+", " ");
        if (body.length() > 200) body = body.substring(0, 200) + "…";
        return body;
    }

    private static String readAll(InputStream in) {
        if (in == null) return "";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }
}
