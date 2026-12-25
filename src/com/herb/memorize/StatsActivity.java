package com.herb.memorize;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 学习仪表盘：连续打卡 / 今日 / 累计 / 掌握度分布 */
public class StatsActivity extends Activity {

    private Store store;
    private Subject subject;
    private RingView ring;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) { finish(); return; }
        setContentView(build());
        refresh();
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 24));
        sv.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);
        top.addView(Ui.serif(this, "学习数据", 22, Ui.PRIMARY));
        root.addView(top);

        // 今日概览卡：环 + 四格
        LinearLayout hero = Ui.card(this);
        hero.setLayoutParams(Ui.lpm(this));
        hero.setGravity(Gravity.CENTER_HORIZONTAL);

        ring = new RingView(this);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 110), Ui.dp(this, 110));
        rlp.topMargin = Ui.dp(this, 8);
        ring.setLayoutParams(rlp);
        hero.addView(ring);

        TextView today = Ui.text(this, "", 12, Ui.SUB, false);
        today.setGravity(Gravity.CENTER);
        today.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        hero.addView(today);
        todayTv = today;

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        grid.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        g1 = gridCell(grid, "—", "连续打卡");
        g2 = gridCell(grid, "—", "今日学习");
        g3 = gridCell(grid, "—", "累计学习");
        g4 = gridCell(grid, "—", "已掌握");
        hero.addView(grid);
        root.addView(hero);

        // 等级分布
        LinearLayout dist = Ui.card(this);
        dist.setLayoutParams(Ui.lpm(this));
        dist.addView(Ui.text(this, "记忆等级分布", 15, Ui.TEXT, true));
        dist.addView(Ui.text(this, "Lv0 未记 · Lv1-3 短期 · Lv4+ 已掌握（间隔 7 天+）",
                10, Ui.SUB, false));
        distRows = new LinearLayout(this);
        distRows.setOrientation(LinearLayout.VERTICAL);
        distRows.setPadding(0, Ui.dp(this, 8), 0, 0);
        dist.addView(distRows);
        root.addView(dist);

        return sv;
    }

    private TextView todayTv, g1, g2, g3, g4;
    private LinearLayout distRows;

    private TextView gridCell(LinearLayout parent, String value, String label) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView v = Ui.text(this, value, 22, Ui.PRIMARY, true);
        v.setGravity(Gravity.CENTER);
        cell.addView(v);
        TextView l = Ui.text(this, label, 10, Ui.SUB, false);
        l.setGravity(Gravity.CENTER);
        cell.addView(l);
        parent.addView(cell);
        return v;
    }

    private void refresh() {
        int learned = store.learnedCount(subject.id);
        int mastered = store.masteredCount(subject.id);
        int total = subject.items.size();
        int todayCnt = store.todayCount();

        ring.setProgress(todayCnt, 10);
        ring.setLabel("今日");
        todayTv.setText("今日目标 10 个 · 已学 " + todayCnt);
        g1.setText(store.streak() + " 天");
        g2.setText(String.valueOf(todayCnt));
        g3.setText(learned + " / " + total);
        g4.setText(mastered + " / " + total);

        // 等级分布
        distRows.removeAllViews();
        int[] buckets = new int[6];   // 0 / 1 / 2 / 3 / 4-5 / 6+
        for (Item it : subject.items) {
            Store.Progress pr = store.progress(subject.id, it.id);
            int lv = pr.learned ? pr.lv : 0;
            int bi = lv == 0 ? 0 : Math.min(lv >= 6 ? 5 : lv, 5);
            buckets[bi]++;
        }
        String[] names = {"未学习", "Lv1", "Lv2", "Lv3", "Lv4-5", "Lv6+"};
        int max = 1;
        for (int v : buckets) max = Math.max(max, v);
        for (int i = 0; i < 6; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));

            row.addView(Ui.text(this, names[i], 11, Ui.SUB, false));

            LinearLayout bar = new LinearLayout(this);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                    Ui.dp(this, 10), Math.max(0.02f, buckets[i] / (float) max));
            bar.setLayoutParams(blp);
            bar.setBackground(Ui.round(i >= 4 ? Ui.ACCENT : Ui.mix(Ui.LINE, Ui.PRIMARY, i / 5f), 4, this));
            LinearLayout.LayoutParams wrap = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            LinearLayout holder = new LinearLayout(this);
            holder.setOrientation(LinearLayout.HORIZONTAL);
            holder.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
            holder.addView(bar, blp);
            holder.setLayoutParams(wrap);
            row.addView(holder);

            row.addView(Ui.text(this, String.valueOf(buckets[i]), 12, Ui.TEXT, true));
            distRows.addView(row);
        }
    }
}
