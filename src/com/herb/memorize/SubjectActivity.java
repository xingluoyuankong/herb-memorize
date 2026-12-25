package com.herb.memorize;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 单个科目的学习首页 */
public class SubjectActivity extends Activity {

    private Store store;
    private Subject subject;
    private RingView ring;
    private TextView statReview, statMastered, statStreak, footer;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) {
            finish();
            return;
        }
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
        root.setPadding(p, Ui.dp(this, 20), p, Ui.dp(this, 24));
        sv.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 12), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);

        TextView title = Ui.serif(this, subject.name, 28, Ui.PRIMARY);
        title.setLetterSpacing(0.06f);
        top.addView(title);
        root.addView(top);

        TextView sub = Ui.text(this, subject.desc + "　·　" + subject.items.size() + " 个条目",
                12, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 20));
        root.addView(sub);

        LinearLayout hero = Ui.card(this);
        hero.setLayoutParams(Ui.lpm(this));
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);

        ring = new RingView(this);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96));
        ring.setLayoutParams(rlp);
        hero.addView(ring);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        rightLp.leftMargin = Ui.dp(this, 20);
        right.setLayoutParams(rightLp);

        statReview = statRow(right, "待复习", "0");
        statMastered = statRow(right, "已掌握", "0");
        statStreak = statRow(right, "连续学习", "0 天");
        hero.addView(right);
        root.addView(hero);

        TextView learn = Ui.button(this, "开始学习", Ui.PRIMARY, 0xFFFFFFFF);
        LinearLayout.LayoutParams llp = Ui.lpm(this);
        llp.topMargin = Ui.dp(this, 4);
        learn.setLayoutParams(llp);
        learn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(StudyActivity.class, "mode", "learn"); }
        });
        root.addView(learn);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setLayoutParams(Ui.lpm(this));

        TextView review = Ui.button(this, "开始复习", Ui.ACCENT, 0xFFFFFFFF);
        review.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        review.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(StudyActivity.class, "mode", "review"); }
        });

        TextView verse = Ui.ghost(this, "歌 诀", Ui.GOLD);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        vlp.leftMargin = Ui.dp(this, 12);
        verse.setLayoutParams(vlp);
        verse.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(VerseActivity.class, null, null); }
        });

        row1.addView(review);
        row1.addView(verse);
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setLayoutParams(Ui.lpm(this));

        TextView quiz = Ui.ghost(this, "测 验", Ui.PRIMARY);
        quiz.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        quiz.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(QuizActivity.class, null, null); }
        });

        TextView lib = Ui.ghost(this, "全 库", Ui.PRIMARY);
        LinearLayout.LayoutParams libLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        libLp.leftMargin = Ui.dp(this, 12);
        lib.setLayoutParams(libLp);
        lib.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(LibraryActivity.class, null, null); }
        });

        row2.addView(quiz);
        row2.addView(lib);
        root.addView(row2);

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        row3.setLayoutParams(Ui.lpm(this));

        TextView listen = Ui.ghost(this, "🎧 随身听", Ui.ACCENT);
        listen.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        listen.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(ListenActivity.class, null, null); }
        });

        TextView stats = Ui.ghost(this, "📊 学习数据", Ui.PRIMARY);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        stLp.leftMargin = Ui.dp(this, 12);
        stats.setLayoutParams(stLp);
        stats.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(StatsActivity.class, null, null); }
        });

        row3.addView(listen);
        row3.addView(stats);
        root.addView(row3);

        footer = Ui.text(this, "", 11, Ui.SUB, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(this, 14), 0, 0);
        root.addView(footer);

        return sv;
    }

    private void open(Class<?> cls, String k, String v) {
        Intent i = new Intent(this, cls).putExtra("subject", subject.id);
        if (k != null) i.putExtra(k, v);
        startActivity(i);
    }

    private TextView statRow(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));

        TextView l = Ui.text(this, label, 12, Ui.SUB, false);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(l);

        TextView v = Ui.text(this, value, 15, Ui.TEXT, true);
        row.addView(v);

        parent.addView(row);
        return v;
    }

    private void refresh() {
        ring.setProgress(store.todayCount(), 10);
        ring.setLabel("今日");
        statReview.setText(store.dueNow(subject.id).size() + " 个");
        statMastered.setText(store.masteredCount(subject.id) + " 个");
        statStreak.setText(store.streak() + " 天");
        footer.setText("已学 " + store.learnedCount(subject.id) + " / " + subject.items.size()
                + " · 数据仅存本机");
    }
}
