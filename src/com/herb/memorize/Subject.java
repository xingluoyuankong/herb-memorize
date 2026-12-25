package com.herb.memorize;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 一个科目（中药学 / 方剂学 / 针灸学 …） */
public class Subject {

    public final String id;
    public final String name;
    public final String desc;
    public final String color;
    public final String dataFile;
    public final String imageDir;
    public final List<String> fieldOrder = new ArrayList<>();
    public final String quizQuestion;
    public final String quizAnswer;
    public final List<Item> items = new ArrayList<>();
    public final List<String> groups = new ArrayList<>();

    public Subject(JSONObject o) {
        id = o.optString("id");
        name = o.optString("name");
        desc = o.optString("desc");
        color = o.optString("color", "#8A5A3B");
        dataFile = o.optString("data");
        imageDir = o.optString("imageDir", "");
        JSONArray fa = o.optJSONArray("fields");
        if (fa != null) {
            for (int i = 0; i < fa.length(); i++) fieldOrder.add(fa.optString(i));
        }
        JSONObject q = o.optJSONObject("quiz");
        quizQuestion = q != null ? q.optString("questionField", "") : "";
        quizAnswer = q != null ? q.optString("answerField", "") : "";
    }

    public void load(JSONArray arr) {
        items.clear();
        groups.clear();
        for (int i = 0; i < arr.length(); i++) {
            Item it = new Item(arr.optJSONObject(i), fieldOrder);
            items.add(it);
            if (!groups.contains(it.group)) groups.add(it.group);
        }
    }

    public List<Item> byGroup(String g) {
        List<Item> r = new ArrayList<>();
        for (Item it : items) if (it.group.equals(g)) r.add(it);
        return r;
    }

    public Item byId(int id) {
        for (Item it : items) if (it.id == id) return it;
        return null;
    }

    public int colorInt() {
        try {
            return (int) Long.parseLong(color.replace("#", ""), 16) | 0xFF000000;
        } catch (Exception e) {
            return Ui.PRIMARY;
        }
    }
}
