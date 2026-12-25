package com.herb.memorize;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 测验题型定义与出题器（单选 + 多选）。
 * 干扰项优先取同组条目（近似功效更易混淆，提升记忆强度）。
 */
public final class QuizGen {

    /** 题型表：id / 显示名 / 是否多选("1"=是) */
    public static final String[][] TYPES = {
            {"t2e",  "给药物 → 选功效",           "0"},
            {"e2t",  "给功效 → 选药物",           "0"},
            {"t2i",  "给药物 → 选主治",           "0"},
            {"i2t",  "给主治 → 选药物",           "0"},
            {"k2t",  "给考点/特殊作用 → 选药物",   "0"},
            {"t2em", "给药物 → 选功效（多选）",    "1"},
            {"t2im", "给药物 → 选主治（多选）",    "1"},
    };

    /** 默认全开 */
    public static Set<String> defaultTypes() {
        Set<String> s = new HashSet<>();
        for (String[] t : TYPES) s.add(t[0]);
        return s;
    }

    public static String typeName(String id) {
        for (String[] t : TYPES) if (t[0].equals(id)) return t[1];
        return id;
    }

    public static boolean isMulti(String id) {
        for (String[] t : TYPES) if (t[0].equals(id)) return t[2].equals("1");
        return false;
    }

    /** 题型依赖的字段（e2t 在无功效的科目回退为「注解」，兼容总纲歌诀科目） */
    private static String fieldOf(Subject s, String type) {
        if (type.equals("t2e") || type.equals("t2em")) return "功效";
        if (type.equals("t2i") || type.equals("t2im")) return "主治";
        if (type.equals("k2t")) return "考点";
        if (type.equals("e2t")) return hasField(s, "功效") ? "功效" : "注解";
        return "功效";
    }

    /** 该科目里确实有该字段数据的题型才返回 */
    private static boolean hasField(Subject s, String field) {
        for (Item it : s.items) if (it.field(field).length() > 0) return true;
        return false;
    }

    /** 该科目可用且用户启用的题型 id 列表 */
    public static List<String> availableTypes(Subject s, Set<String> enabled) {
        List<String> out = new ArrayList<>();
        for (String[] t : TYPES) {
            String id = t[0];
            if (enabled != null && !enabled.contains(id)) continue;
            if (hasField(s, fieldOf(s, id))) out.add(id);
        }
        if (out.isEmpty()) {                       // 全被关掉时兜底
            if (hasField(s, "功效")) out.add("e2t");
            else if (hasField(s, "考点")) out.add("k2t");
        }
        return out;
    }

    // ---------- 题目结构 ----------

    public static class Q {
        public String type;
        public String chip;                        // 题型徽标文字
        public String stem;                        // 题干
        public String note;                        // 附加提示（多选说明）
        public String audio;                       // 题干朗读文本
        public String rawLabel;                    // 题干对应的内置语音包标签（裸功效/裸主治/裸考点/裸注解），null=无
        public final List<String> options = new ArrayList<>();
        public final Set<Integer> correct = new HashSet<>();
        public boolean multi;
        public Item target;
    }

    /** 生成一道题；字段缺失/拆项不足时返回 null（调用方换题型重试） */
    public static Q make(Subject subject, Item target, String type, Random rnd) {
        if (target == null || subject == null || subject.items.size() < 4) return null;
        if (type.equals("t2e"))  return nameToField(subject, target, "功效", "选出对应的功效", false, rnd);
        if (type.equals("t2i"))  return nameToField(subject, target, "主治", "选出对应的主治", false, rnd);
        if (type.equals("t2em")) return nameToField(subject, target, "功效", "选出对应的功效", true, rnd);
        if (type.equals("t2im")) return nameToField(subject, target, "主治", "选出对应的主治", true, rnd);
        if (type.equals("e2t")) {
            String f = hasField(subject, "功效") ? "功效" : "注解";
            return fieldToName(subject, target, f,
                    f.equals("功效") ? "这是哪个药的功效？" : "根据注解选出对应的歌诀", "e2t", rnd);
        }
        if (type.equals("i2t"))  return fieldToName(subject, target, "主治", "这是哪个药的主治？", "i2t", rnd);
        if (type.equals("k2t"))  return fieldToName(subject, target, "考点", "根据考点 · 特殊作用选药", "k2t", rnd);
        return null;
    }

    // ---------- 单选：给内容选药物 ----------

    private static Q fieldToName(Subject s, Item target, String field, String chip,
                                 String type, Random rnd) {
        String val = target.field(field);
        if (val.length() == 0) return null;

        Q q = new Q();
        q.type = type;
        q.chip = chip;
        q.multi = false;
        q.target = target;
        q.stem = val;
        q.note = "";
        q.audio = val;
        q.rawLabel = rawLabelOf(field);

        List<String> others = new ArrayList<>();
        int guard = 0;
        while (others.size() < 3 && guard++ < 600) {
            Item cand = s.items.get(rnd.nextInt(s.items.size()));
            if (cand.id == target.id) continue;
            if (!cand.group.equals(target.group) && guard < 400) continue;   // 优先同组
            if (others.contains(cand.title)) continue;
            others.add(cand.title);
        }
        q.options.addAll(others);
        q.options.add(target.title);
        Collections.shuffle(q.options, rnd);
        q.correct.add(q.options.indexOf(target.title));
        return q;
    }

    // ---------- 单选/多选：给药物选内容 ----------

    private static Q nameToField(Subject s, Item target, String field, String chip,
                                 boolean multi, Random rnd) {
        String val = target.field(field);
        if (val.length() == 0) return null;

        Q q = new Q();
        q.type = field.equals("主治") ? (multi ? "t2im" : "t2i") : (multi ? "t2em" : "t2e");
        q.chip = chip;
        q.multi = multi;
        q.target = target;
        q.stem = target.title;
        q.audio = target.title;
        q.rawLabel = null;                         // 药名题干用「药名」音频

        if (!multi) {
            q.note = "";
            List<String> others = new ArrayList<>();
            int guard = 0;
            while (others.size() < 3 && guard++ < 600) {
                Item cand = s.items.get(rnd.nextInt(s.items.size()));
                if (cand.id == target.id) continue;
                String fv = cand.field(field);
                if (fv.length() == 0) continue;
                if (!cand.group.equals(target.group) && guard < 400) continue;
                if (others.contains(fv)) continue;
                others.add(fv);
            }
            q.options.addAll(others);
            q.options.add(val);
            Collections.shuffle(q.options, rnd);
            q.correct.add(q.options.indexOf(val));
            return q;
        }

        // 多选：内容按分隔符拆项，正确项 + 干扰项混排
        List<String> correctItems = splitField(val, field);
        if (correctItems.size() < 2) return null;

        List<String> distract = new ArrayList<>();
        int need = Math.max(2, 6 - correctItems.size());
        int guard = 0;
        while (distract.size() < need && guard++ < 1500) {
            Item cand = s.items.get(rnd.nextInt(s.items.size()));
            if (cand.id == target.id) continue;
            if (!cand.group.equals(target.group) && guard < 900) continue;
            for (String piece : splitField(cand.field(field), field)) {
                if (distract.size() >= need) break;
                if (correctItems.contains(piece) || distract.contains(piece)) continue;
                distract.add(piece);
            }
        }
        if (distract.size() < 2) return null;

        q.options.addAll(correctItems);
        q.options.addAll(distract);
        Collections.shuffle(q.options, rnd);
        for (int i = 0; i < q.options.size(); i++)
            if (correctItems.contains(q.options.get(i))) q.correct.add(i);
        q.note = "多选 · 共 " + correctItems.size() + " 项，选全才算对";
        return q;
    }

    /** 题干裸值在语音包里的标签（与 gen_tts.py 生成的文件名一致） */
    private static String rawLabelOf(String field) {
        if (field.equals("功效")) return "裸功效";
        if (field.equals("主治")) return "裸主治";
        if (field.equals("考点")) return "裸考点";
        if (field.equals("注解")) return "裸注解";
        return null;
    }

    /** 功效按逗号拆、主治按分号拆 */
    private static List<String> splitField(String v, String field) {        List<String> out = new ArrayList<>();
        if (v == null || v.length() == 0) return out;
        String sep = field.equals("主治") ? "[；;]" : "[，,、]";
        for (String p : v.split(sep)) {
            p = p.trim();
            if (p.length() > 0) out.add(p);
        }
        return out;
    }
}
