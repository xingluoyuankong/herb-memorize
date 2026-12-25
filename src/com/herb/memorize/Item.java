package com.herb.memorize;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 通用学习条目（中药 / 方剂 / 穴位 …） */
public class Item {

    public final int id;
    public final String title;
    public final String subtitle;
    public final String group;
    public final String sub;
    public final String verse;
    public final String image;   // assets 内相对路径，可为空
    public final List<String> keys = new ArrayList<>();
    public final List<String> values = new ArrayList<>();

    public Item(JSONObject o, List<String> fieldOrder) {
        id = o.optInt("id");
        title = o.optString("title");
        subtitle = o.optString("subtitle");
        group = o.optString("group");
        sub = o.optString("sub");
        verse = o.optString("verse");
        image = o.optString("image");
        JSONObject f = o.optJSONObject("fields");
        if (f != null) {
            for (String k : fieldOrder) {
                String v = f.optString(k, "");
                if (v != null && v.length() > 0) {
                    keys.add(k);
                    values.add(v);
                }
            }
        }
    }

    public String field(String key) {
        int i = keys.indexOf(key);
        return i >= 0 ? values.get(i) : "";
    }
}
