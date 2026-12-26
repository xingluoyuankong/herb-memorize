package com.herb.memorize;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档持久化：
 * - 索引存 SharedPreferences（key=doc_index）
 * - 正文存 filesDir/docs/<id>.txt（首行 meta JSON，之后每行「页码\t正文」）
 * - 配音存 filesDir/voice/<id>/<段号>.mp3
 */
public class DocStore {

    private static final String ESC_NL = "\\n";
    private static final String ESC_TAB = "\\t";

    public static File docsDir(Context c) {
        File d = new File(c.getFilesDir(), "docs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** 云音色指纹：换音色后重新配音，不混用旧音色录音 */
    private static String voiceSig(Context c) {
        Store s = Store.get(c);
        String id = s.cloudBaseUrl() + "|" + s.cloudModel() + "|" + s.cloudVoice();
        return Integer.toHexString(id.hashCode());
    }

    public static File audioDir(Context c, String id) {
        File d = new File(c.getFilesDir(), "voice/" + id + "_" + voiceSig(c));
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File audioFile(Context c, String id, int idx) {
        return new File(audioDir(c, id), idx + ".mp3");
    }

    public static boolean hasAudio(Context c, String id, int idx) {
        File f = audioFile(c, id, idx);
        return f.exists() && f.length() > 800;
    }

    public static int voicedCount(Context c, String id) {
        int n = 0;
        File dir = audioDir(c, id);
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) {
            if (f.length() > 800 && f.getName().endsWith(".mp3")) n++;
        }
        return n;
    }

    public static void save(Context c, Doc d) {
        try {
            File f = new File(docsDir(c), d.id + ".txt");
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
                JSONObject meta = new JSONObject();
                meta.put("id", d.id).put("name", d.name).put("created", d.created);
                w.write(meta.toString());
                w.write("\n");
                for (int i = 0; i < d.text.size(); i++) {
                    w.write(String.valueOf(d.page.get(i)));
                    w.write("\t");
                    w.write(escape(d.text.get(i)));
                    w.write("\n");
                }
            }
            syncIndex(c, d, false);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static Doc load(Context c, String id) {
        try {
            File f = new File(docsDir(c), id + ".txt");
            if (!f.exists()) return null;
            Doc d = new Doc();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), StandardCharsets.UTF_8))) {
                String line = r.readLine();
                if (line == null) return null;
                JSONObject meta = new JSONObject(line);
                d.id = meta.optString("id", id);
                d.name = meta.optString("name", id);
                d.created = meta.optLong("created", 0);
                while ((line = r.readLine()) != null) {
                    int t = line.indexOf('\t');
                    if (t < 0) continue;
                    int p;
                    try { p = Integer.parseInt(line.substring(0, t)); } catch (Exception e) { p = 1; }
                    d.page.add(p);
                    d.text.add(unescape(line.substring(t + 1)));
                }
            }
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    public static List<Doc> listMeta(Context c) {
        List<Doc> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(Store.get(c).sp().getString("doc_index", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Doc d = new Doc();
                d.id = o.optString("id");
                d.name = o.optString("name");
                d.created = o.optLong("created", 0);
                d.count = o.optInt("count", 0);
                out.add(d);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static void syncIndex(Context c, Doc d, boolean remove) {
        try {
            JSONArray arr = new JSONArray(Store.get(c).sp().getString("doc_index", "[]"));
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (!d.id.equals(o.optString("id"))) out.put(o);
            }
            if (!remove) {
                JSONObject m = new JSONObject();
                m.put("id", d.id).put("name", d.name).put("created", d.created).put("count", d.size());
                out.put(m);
            }
            Store.get(c).sp().edit().putString("doc_index", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static void delete(Context c, String id) {
        try {
            File f = new File(docsDir(c), id + ".txt");
            if (f.exists()) f.delete();
            File voiceRoot = new File(c.getFilesDir(), "voice");
            File[] dirs = voiceRoot.listFiles();
            if (dirs != null) for (File vd : dirs) {
                if (!vd.isDirectory() || !vd.getName().startsWith(id + "_")) continue;
                File[] fs = vd.listFiles();
                if (fs != null) for (File x : fs) x.delete();
                vd.delete();
            }
            Doc tmp = new Doc();
            tmp.id = id;
            syncIndex(c, tmp, true);
        } catch (Exception ignored) {}
    }

    public static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\n", ESC_NL).replace("\t", ESC_TAB);
    }

    public static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == 'n') { b.append('\n'); i++; continue; }
                if (n == 't') { b.append('\t'); i++; continue; }
                if (n == '\\') { b.append('\\'); i++; continue; }
            }
            b.append(ch);
        }
        return b.toString();
    }
}
