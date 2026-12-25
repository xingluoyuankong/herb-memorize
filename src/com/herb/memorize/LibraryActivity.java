package com.herb.memorize;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 全库：搜索 / 分组 → 条目 → 详情 */
public class LibraryActivity extends Activity {

    private Store store;
    private Subject subject;
    private Tts tts;
    private LinearLayout root;
    private TextView header;
    private EditText search;
    private String currentGroup;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        tts = Tts.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) { finish(); return; }
        setContentView(build());
        showGroups();
    }

    private View build() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        outer.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 18));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (currentGroup != null) {
                    currentGroup = null;
                    search.setText("");
                    showGroups();
                } else finish();
            }
        });
        top.addView(back);

        header = Ui.serif(this, subject.name, 22, Ui.TEXT);
        header.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(header);
        outer.addView(top);

        search = new EditText(this);
        search.setHint("搜名称 / 拼音 / 任意字段");
        search.setHintTextColor(Ui.SUB);
        search.setTextColor(Ui.TEXT);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setBackground(Ui.roundStroke(0xFFFFFFFF, 12, Ui.LINE, this));
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 12);
        search.setLayoutParams(slp);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                String q = e.toString().trim();
                if (q.length() == 0) {
                    if (currentGroup == null) showGroups(); else showGroup(currentGroup);
                } else showSearch(q);
            }
        });
        outer.addView(search);

        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        svlp.topMargin = Ui.dp(this, 14);
        sv.setLayoutParams(svlp);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Ui.dp(this, 20));
        sv.addView(root);
        outer.addView(sv);
        return outer;
    }

    private void showGroups() {
        currentGroup = null;
        header.setText(subject.name);
        root.removeAllViews();
        for (final String g : subject.groups) {
            int n = subject.byGroup(g).size();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.round(Ui.CARD, 14, this));
            row.setElevation(Ui.dp(this, 1));
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            row.setLayoutParams(Ui.lpm(this));

            TextView name = Ui.text(this, g, 16, Ui.TEXT, false);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(name);
            row.addView(Ui.text(this, n + " 个", 12, Ui.SUB, false));
            row.addView(Ui.text(this, "  ›", 16, Ui.SUB, false));

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showGroup(g); }
            });
            root.addView(row);
        }
    }

    private void showGroup(String g) {
        currentGroup = g;
        header.setText(g);
        root.removeAllViews();
        for (Item it : subject.byGroup(g)) root.addView(itemRow(it));
    }

    private void showSearch(String q) {
        currentGroup = null;
        header.setText("搜索");
        root.removeAllViews();
        String ql = norm(q);
        List<Item> hits = new ArrayList<>();
        for (Item it : subject.items) {
            boolean hit = it.title.contains(q) || norm(it.subtitle).contains(ql);
            if (!hit) {
                for (String v : it.values) {
                    if (v.contains(q)) { hit = true; break; }
                }
            }
            if (hit) hits.add(it);
        }
        if (hits.isEmpty()) {
            TextView t = Ui.text(this, "没有找到「" + q + "」", 13, Ui.SUB, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 40), 0, 0);
            root.addView(t);
            return;
        }
        TextView cnt = Ui.text(this, "共 " + hits.size() + " 个", 12, Ui.SUB, false);
        cnt.setPadding(0, 0, 0, Ui.dp(this, 8));
        root.addView(cnt);
        for (Item it : hits) root.addView(itemRow(it));
    }

    private View itemRow(final Item it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(Ui.round(Ui.CARD, 14, this));
        row.setElevation(Ui.dp(this, 1));
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        row.setLayoutParams(Ui.lpm(this));

        LinearLayout line1 = new LinearLayout(this);
        line1.setOrientation(LinearLayout.HORIZONTAL);
        line1.setGravity(Gravity.CENTER_VERTICAL);

        line1.addView(Ui.serif(this, it.title, 20, Ui.TEXT));
        if (it.subtitle.length() > 0)
            line1.addView(Ui.text(this, "  " + it.subtitle, 11, Ui.SUB, false));

        Store.Progress pr = store.progress(subject.id, it.id);
        TextView badge = Ui.text(this, pr.learned ? ("Lv." + pr.lv) : "未学", 10,
                pr.learned ? Ui.ACCENT : Ui.SUB, true);
        badge.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        badge.setBackground(Ui.round(pr.learned ? 0x143F6E5A : 0x0F000000, 5, this));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.leftMargin = Ui.dp(this, 8);
        badge.setLayoutParams(blp);
        line1.addView(badge);
        row.addView(line1);

        String brief = it.values.isEmpty() ? "" : it.values.get(Math.min(1, it.values.size() - 1));
        if (brief.length() > 0) {
            TextView ef = Ui.text(this, brief, 12, Ui.SUB, false);
            ef.setPadding(0, Ui.dp(this, 5), 0, 0);
            ef.setMaxLines(2);
            row.addView(ef);
        }

        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openDetail(it); }
        });
        return row;
    }

    /** 统一跳转独立详情页（按「背诵显示内容」过滤渲染） */
    private void openDetail(Item it) {
        tts.stopAll();
        Intent i = new Intent(LibraryActivity.this, DetailActivity.class);
        i.putExtra("subject", subject.id);
        i.putExtra("itemId", it.id);
        startActivity(i);
    }

    private String norm(String s) {
        return strip(s.toLowerCase()).replace(" ", "").replace("'", "");
    }

    private String strip(String s) {
        String table = "āáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜü";
        String plain = "aaaaeeeeiiiioooouuuuuuuuu";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int idx = table.indexOf(c);
            sb.append(idx >= 0 ? plain.charAt(idx) : c);
        }
        return sb.toString().replace('v', 'u');
    }

    @Override
    public void onBackPressed() {
        if (currentGroup != null) {
            currentGroup = null;
            search.setText("");
            showGroups();
        } else { tts.stopAll(); super.onBackPressed(); }
    }

    @Override
    protected void onDestroy() {
        tts.stopAll();
        super.onDestroy();
    }
}
