package com.herb.memorize;

import org.json.JSONObject;

/** 一味中药 */
public class Herb {
    public final int id;
    public final String name;       // 药名
    public final String pinyin;     // 拼音
    public final String alias;      // 别名
    public final String cat;        // 分类（章）
    public final String sub;        // 子类（节）
    public final String source;     // 基原/来源
    public final String nature;     // 性味
    public final String meridian;   // 归经
    public final String effect;     // 功效
    public final String indication; // 主治
    public final String usage;      // 用法用量
    public final String caution;    // 使用注意
    public final String compose;    // 常用配伍
    public final String exam;       // 考点提示
    public final String verse;      // 歌诀

    public Herb(JSONObject o) {
        id = o.optInt("id");
        name = o.optString("name");
        pinyin = o.optString("pinyin");
        alias = o.optString("alias");
        cat = o.optString("cat");
        sub = o.optString("sub");
        source = o.optString("source");
        nature = o.optString("nature");
        meridian = o.optString("meridian");
        effect = o.optString("effect");
        indication = o.optString("indication");
        usage = o.optString("usage");
        caution = o.optString("caution");
        compose = o.optString("compose");
        exam = o.optString("exam");
        verse = o.optString("verse");
    }
}
