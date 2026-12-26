package com.herb.memorize;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 首页：今日任务横幅 + 科目列表 + 语音设置 */
public class MainActivity extends Activity {

    private Store store;
    private LinearLayout list;
    private TextView footer;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 22);
        root.setPadding(p, Ui.dp(this, 30), p, Ui.dp(this, 24));
        sv.addView(root);

        TextView title = Ui.serif(this, "记一记", 34, Ui.PRIMARY);
        title.setLetterSpacing(0.1f);
        root.addView(title);

        TextView sub = Ui.text(this, "多科目记忆 · 间隔复习 · 歌诀助记", 12, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 18));
        root.addView(sub);

        root.addView(Ui.sectionTitle(this, "今日任务"));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        root.addView(Ui.sectionTitle(this, "我的科目"));
        subjectList = new LinearLayout(this);
        subjectList.setOrientation(LinearLayout.VERTICAL);
        root.addView(subjectList);

        // 背诵文档入口（导入任意文档 → 选段 → 音色配音 → 听录音）
        TextView docEntry = Ui.text(this, "📄 背书 · 导入文档配音", 15, 0xFFFFFFFF, true);
        docEntry.setGravity(Gravity.CENTER);
        docEntry.setBackground(Ui.round(Ui.ACCENT, 14, this));
        docEntry.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams dlp = Ui.lpm(this);
        dlp.topMargin = Ui.dp(this, 4);
        docEntry.setLayoutParams(dlp);
        docEntry.setClickable(true);
        docEntry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, DocActivity.class));
            }
        });
        root.addView(docEntry);

        // 语音设置入口
        TextView settings = Ui.text(this, "⚙ 语音设置（朗读内容 · 音色）", 13, Ui.ACCENT, true);
        settings.setBackground(Ui.roundStroke(0x00FFFFFF, 12, Ui.LINE, this));
        settings.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        settings.setClickable(true);
        LinearLayout.LayoutParams slp = Ui.lpm(this);
        slp.topMargin = Ui.dp(this, 16);
        settings.setLayoutParams(slp);
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        root.addView(settings);

        footer = Ui.text(this, "", 11, Ui.SUB, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(this, 14), 0, 0);
        root.addView(footer);

        return sv;
    }

    private LinearLayout subjectList;

    private LinearLayout bannerCell(LinearLayout parent, String value, String label) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView v = Ui.text(this, value, 20, 0xFFFFFFFF, true);
        v.setGravity(Gravity.CENTER);
        cell.addView(v);
        TextView l = Ui.text(this, label, 10, 0xFFE8D9C4, false);
        l.setGravity(Gravity.CENTER);
        cell.addView(l);
        parent.addView(cell);
        return cell;
    }

    private void refresh() {
        list.removeAllViews();
        subjectList.removeAllViews();
        int total = 0, learned = 0, dueAll = 0, todayAll = store.todayCount();
        for (final Subject s : store.subjects()) {
            total += s.items.size();
            learned += store.learnedCount(s.id);
            dueAll += store.dueNow(s.id).size();
        }

        // 今日任务横幅
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setBackground(Ui.round(Ui.PRIMARY, 18, this));
        banner.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        banner.setLayoutParams(Ui.lpm(this));

        LinearLayout bRow = new LinearLayout(this);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        bRow.setGravity(Gravity.CENTER_VERTICAL);
        bannerCell(bRow, dueAll + " 个", "待复习");
        bannerCell(bRow, todayAll + " 个", "今日已学");
        bannerCell(bRow, store.streak() + " 天", "连续学习");
        banner.addView(bRow);

        LinearLayout bRow2 = new LinearLayout(this);
        bRow2.setOrientation(LinearLayout.HORIZONTAL);
        bRow2.setGravity(Gravity.CENTER_VERTICAL);
        bRow2.setPadding(0, Ui.dp(this, 12), 0, 0);
        TextView coin = Ui.text(this, "🪙 " + store.coins() + " 积分", 15, 0xFFFFFFFF, true);
        coin.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        bRow2.addView(coin);
        TextView ci = Ui.text(this, store.checkedInToday() ? "今日已签到 ✓" : "签到领积分 → 设置页",
                11, 0xFFE8D9C4, false);
        bRow2.addView(ci);
        banner.addView(bRow2);

        TextView mot = Ui.text(this,
                dueAll > 0 ? "先清复习，再学新的，记得更牢。" : "复习清零，今天学点新的吧。",
                11, 0xFFE8D9C4, false);
        mot.setGravity(Gravity.CENTER);
        mot.setPadding(0, Ui.dp(this, 10), 0, 0);
        banner.addView(mot);
        list.addView(banner);

        // 科目卡
        for (final Subject s : store.subjects()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(Ui.round(Ui.CARD, 18, this));
            card.setElevation(Ui.dp(this, 1.5f));
            card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
            card.setLayoutParams(Ui.lpm(this));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            TextView name = Ui.serif(this, s.name, 22, Ui.TEXT);
            left.addView(name);

            TextView desc = Ui.text(this, s.desc, 11, Ui.SUB, false);
            desc.setPadding(0, Ui.dp(this, 4), 0, 0);
            left.addView(desc);

            int due = store.dueNow(s.id).size();
            TextView cnt = Ui.text(this, s.items.size() + " 个条目 · 已学 " + store.learnedCount(s.id)
                            + (due > 0 ? " · 待复习 " + due : ""),
                    11, Ui.ACCENT, false);
            cnt.setPadding(0, Ui.dp(this, 6), 0, 0);
            left.addView(cnt);

            row.addView(left);

            TextView arrow = Ui.text(this, "›", 24, Ui.SUB, false);
            row.addView(arrow);
            card.addView(row);

            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this, SubjectActivity.class).putExtra("subject", s.id));
                }
            });
            subjectList.addView(card);
        }

        footer.setText("共 " + store.subjects().size() + " 个科目 · " + total + " 个条目 · 已学 " + learned);
    }
}
