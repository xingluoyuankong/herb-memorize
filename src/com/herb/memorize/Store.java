package com.herb.memorize;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 数据与复习调度（支持多科目）。
 * 间隔：10分钟 / 1天 / 2天 / 4天 / 7天 / 15天 / 30天 / 60天。
 */
public class Store {

    public static final long MIN10 = 10 * 60 * 1000L;
    public static final long DAY = 24 * 60 * 60 * 1000L;
    private static final long[] INTERVAL = {MIN10, DAY, 2 * DAY, 4 * DAY, 7 * DAY, 15 * DAY, 30 * DAY, 60 * DAY};

    private static Store sInstance;

    private final Context ctx;
    private final SharedPreferences sp;
    private final List<Subject> subjects = new ArrayList<>();

    public static class Progress {
        public int lv = 0;
        public long next = 0;
        public int right = 0;
        public int wrong = 0;
        public boolean learned = false;
    }

    private Store(Context c) {
        ctx = c.getApplicationContext();
        sp = ctx.getSharedPreferences("herb_store", Context.MODE_PRIVATE);
        loadCatalog();
    }

    public static synchronized Store get(Context c) {
        if (sInstance == null) sInstance = new Store(c);
        return sInstance;
    }

    private String readAsset(String path) throws Exception {
        InputStream in = ctx.getAssets().open(path);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private void loadCatalog() {
        try {
            JSONObject cat = new JSONObject(readAsset("catalog.json"));
            JSONArray arr = cat.optJSONArray("subjects");
            if (arr == null) return;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null || !o.optBoolean("enabled", true)) continue;
                Subject s = new Subject(o);
                try {
                    s.load(new JSONArray(readAsset(s.dataFile)));
                } catch (Exception e) {
                    e.printStackTrace();
                }
                subjects.add(s);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public List<Subject> subjects() { return subjects; }

    public Subject subject(String id) {
        for (Subject s : subjects) if (s.id.equals(id)) return s;
        return subjects.isEmpty() ? null : subjects.get(0);
    }

    // ---------- 进度 ----------

    private JSONObject progressJson() {
        try {
            return new JSONObject(sp.getString("progress", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private String key(String sid, int itemId) {
        return sid + ":" + itemId;
    }

    public Progress progress(String sid, int itemId) {
        Progress p = new Progress();
        JSONObject o = progressJson().optJSONObject(key(sid, itemId));
        if (o != null) {
            p.lv = o.optInt("lv", 0);
            p.next = o.optLong("next", 0);
            p.right = o.optInt("right", 0);
            p.wrong = o.optInt("wrong", 0);
            p.learned = o.optBoolean("learned", false);
        }
        return p;
    }

    /** g: 0=不认识 1=模糊 2=认识 */
    public void grade(String sid, int itemId, int g) {
        JSONObject all = progressJson();
        try {
            String k = key(sid, itemId);
            JSONObject o = all.optJSONObject(k);
            if (o == null) o = new JSONObject();
            int lv = o.optInt("lv", 0);
            long now = System.currentTimeMillis();
            if (g == 2) {
                lv = Math.min(lv + 1, INTERVAL.length - 1);
                o.put("right", o.optInt("right", 0) + 1);
            } else if (g == 1) {
                o.put("right", o.optInt("right", 0) + 1);
            } else {
                lv = Math.max(0, lv - 1);
                o.put("wrong", o.optInt("wrong", 0) + 1);
            }
            long base = g == 1 ? Math.max(MIN10, INTERVAL[lv] / 2) : INTERVAL[lv];
            o.put("lv", lv);
            o.put("next", now + base);
            o.put("learned", true);
            all.put(k, o);
            sp.edit().putString("progress", all.toString()).apply();
            touchDay();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---------- 统计 ----------

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private String yesterday() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, -1);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    private void touchDay() {
        String t = today();
        String last = sp.getString("last_day", "");
        if (t.equals(last)) return;
        int streak = sp.getInt("streak", 0);
        if (yesterday().equals(last)) streak++;
        else streak = 1;
        sp.edit().putString("last_day", t).putInt("streak", streak)
                .putInt("today_count", 0).apply();
    }

    public void countToday() {
        touchDay();
        sp.edit().putInt("today_count", sp.getInt("today_count", 0) + 1).apply();
    }

    public int todayCount() {
        return today().equals(sp.getString("last_day", "")) ? sp.getInt("today_count", 0) : 0;
    }

    public int streak() { return sp.getInt("streak", 0); }

    // ---------- 积分（酷币式奖励） ----------

    /** 当前积分 */
    public int coins() { return sp.getInt("coins", 0); }

    private void addCoins(int n) {
        sp.edit().putInt("coins", coins() + n).apply();
    }

    /** 签到：每天一次 +10，连击 7/30/90/180/360 天额外奖励；返回本次得到的积分，-1 表示今天已签 */
    public int checkIn() {
        String t = today();
        if (t.equals(sp.getString("checkin_day", ""))) return -1;
        touchDay();
        int streak = streak();
        int reward = 10;
        if (streak >= 360) reward += 1800;
        else if (streak >= 180) reward += 900;
        else if (streak >= 90) reward += 450;
        else if (streak >= 30) reward += 150;
        else if (streak >= 7) reward += 35;
        sp.edit().putString("checkin_day", t).apply();
        addCoins(reward);
        return reward;
    }

    public boolean checkedInToday() {
        return today().equals(sp.getString("checkin_day", ""));
    }

    /** 学完一组（10 个）奖励：每天首组 +20 */
    public void rewardGroup() {
        String t = today();
        if (!t.equals(sp.getString("group_day", ""))) {
            sp.edit().putString("group_day", t).apply();
            addCoins(20);
        }
    }

    /** 完成全部复习：每天一次 +10 */
    public void rewardReviewDone() {
        String t = today();
        if (!t.equals(sp.getString("review_day", ""))) {
            sp.edit().putString("review_day", t).apply();
            addCoins(10);
        }
    }

    /** 答对奖励：每答对一题 +1（每日上限 30，防刷） */
    public void rewardCorrect() {
        String t = today();
        int n = t.equals(sp.getString("corr_day", "")) ? sp.getInt("corr_cnt", 0) : 0;
        if (n < 30) {
            sp.edit().putString("corr_day", t).putInt("corr_cnt", n + 1).apply();
            addCoins(1);
        }
    }

    private int countWhere(String sid, boolean mastered) {
        Subject s = subject(sid);
        if (s == null) return 0;
        JSONObject all = progressJson();
        int c = 0;
        for (Item it : s.items) {
            JSONObject o = all.optJSONObject(key(sid, it.id));
            if (o == null) continue;
            if (mastered ? o.optInt("lv", 0) >= 4 : o.optBoolean("learned", false)) c++;
        }
        return c;
    }

    public int learnedCount(String sid) { return countWhere(sid, false); }

    public int masteredCount(String sid) { return countWhere(sid, true); }

    public List<Item> dueNow(String sid) {
        List<Item> r = new ArrayList<>();
        Subject s = subject(sid);
        if (s == null) return r;
        long now = System.currentTimeMillis();
        JSONObject all = progressJson();
        for (Item it : s.items) {
            JSONObject o = all.optJSONObject(key(sid, it.id));
            if (o != null && o.optBoolean("learned", false) && o.optLong("next", 0) <= now) r.add(it);
        }
        return r;
    }

    public List<Item> fresh(String sid, int limit) {
        List<Item> r = new ArrayList<>();
        Subject s = subject(sid);
        if (s == null) return r;
        JSONObject all = progressJson();
        for (Item it : s.items) {
            if (!all.has(key(sid, it.id))) {
                r.add(it);
                if (r.size() >= limit) break;
            }
        }
        return r;
    }

    // ---------- 背诵显示内容（详情页显示哪些字段） ----------

    /** 可勾选的显示项（字段名 + 特殊项） */
    public static final String[] ALL_SHOW = {"歌诀", "功效", "主治", "性味", "归经",
            "用法", "注意", "配伍", "考点", "别名", "基原", "图片", "拼音"};

    /** 显示项集合；默认全部显示 */
    public java.util.Set<String> showParts() {
        java.util.Set<String> stored = sp.getStringSet("show_parts", null);
        java.util.Set<String> s = new java.util.HashSet<>();
        if (stored != null) s.addAll(stored);
        if (s.isEmpty()) for (String p : ALL_SHOW) s.add(p);
        return s;
    }

    public void setShowParts(java.util.Set<String> parts) {
        sp.edit().putStringSet("show_parts", new java.util.HashSet<>(parts)).apply();
    }

    // ---------- 测验题型设置 ----------

    /** 启用的题型集合；默认全部 */
    public java.util.Set<String> questionTypes() {
        java.util.Set<String> stored = sp.getStringSet("quiz_types", null);
        java.util.Set<String> s = new java.util.HashSet<>();
        if (stored != null) s.addAll(stored);
        if (s.isEmpty()) return QuizGen.defaultTypes();
        return s;
    }

    public void setQuestionTypes(java.util.Set<String> types) {
        sp.edit().putStringSet("quiz_types", new java.util.HashSet<>(types)).apply();
    }

    public void reset() {
        sp.edit().clear().apply();
    }

    // ---------- 云端音色配音配置（OpenAI 兼容 /v1/audio/speech） ----------

    public android.content.SharedPreferences sp() { return sp; }

    public String cloudBaseUrl() { return sp.getString("cloud_base", ""); }
    public void setCloudBaseUrl(String v) { sp.edit().putString("cloud_base", v == null ? "" : v.trim()).apply(); }

    public String cloudApiKey() { return sp.getString("cloud_key", ""); }
    public void setCloudApiKey(String v) { sp.edit().putString("cloud_key", v == null ? "" : v.trim()).apply(); }

    public String cloudModel() {
        String v = sp.getString("cloud_model", "");
        return v.length() == 0 ? "tts-union" : v;
    }
    public void setCloudModel(String v) { sp.edit().putString("cloud_model", v == null ? "" : v.trim()).apply(); }

    public String cloudVoice() { return sp.getString("cloud_voice", ""); }
    public void setCloudVoice(String v) { sp.edit().putString("cloud_voice", v == null ? "" : v).apply(); }

    // ---------- 背书文档（导入的任意文档 → 分段 → 配音） ----------

    public JSONArray docs() {
        try {
            return new JSONArray(sp.getString("docs", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public void saveDocs(JSONArray arr) {
        sp.edit().putString("docs", arr.toString()).apply();
    }
}
