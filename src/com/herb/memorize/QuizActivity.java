package com.herb.memorize;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 测验（10 题计分）：按「设置 → 测验题型」随机出题，
 * 单选直接判分；多选勾选后点确认。答完即出下一题。
 */
public class QuizActivity extends Activity {

    private static final int TOTAL = 10;

    private Store store;
    private Subject subject;
    private final Random rnd = new Random();
    private final List<Item> pool = new ArrayList<>();
    private int qIndex = 0;
    private int score = 0;

    private LinearLayout root;
    private LinearLayout body;
    private TextView progressTv;

    private QuizGen.Q current;
    private final Set<Integer> picked = new HashSet<>();
    private final List<TextView> optViews = new ArrayList<>();
    private boolean answered = false;
    private TextView confirmBtn;
    private final Handler handler = new Handler();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) { finish(); return; }
        pool.addAll(subject.items);
        Collections.shuffle(pool, rnd);
        setContentView(container());
        next();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private View container() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 20), p, Ui.dp(this, 20));

        ScrollView sv = new ScrollView(this);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body);
        root.addView(sv);
        return root;
    }

    private void next() {
        handler.removeCallbacksAndMessages(null);
        body.removeAllViews();
        optViews.clear();
        picked.clear();
        confirmBtn = null;
        answered = false;

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);

        progressTv = Ui.text(this, (Math.min(qIndex + 1, TOTAL)) + " / " + TOTAL + "　得分 " + score,
                13, Ui.SUB, false);
        progressTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(progressTv);
        body.addView(top);

        if (qIndex >= TOTAL) {
            showResult();
            return;
        }

        current = make();
        if (current == null) {                          // 极端情况：没有可用题型
            TextView t = Ui.text(this, "没有可出的题型，请到设置开启。", 14, Ui.SUB, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 40), 0, 0);
            body.addView(t);
            return;
        }

        LinearLayout card = Ui.card(this);
        LinearLayout.LayoutParams lp = Ui.lpm(this);
        lp.topMargin = Ui.dp(this, 14);
        card.setLayoutParams(lp);

        card.addView(Ui.chip(this, current.chip, Ui.ACCENT, 0x143F6E5A));

        boolean bigStem = current.stem.length() <= 6;
        TextView sub;
        if (bigStem) {
            sub = Ui.serif(this, current.stem, 36, Ui.TEXT);
            sub.setPadding(0, Ui.dp(this, 10), 0, 0);
        } else {
            sub = Ui.text(this, current.stem, 17, Ui.TEXT, true);
            sub.setTypeface(android.graphics.Typeface.SERIF);
            sub.setLineSpacing(Ui.dp(this, 5), 1f);
            sub.setPadding(0, Ui.dp(this, 12), 0, 0);
        }
        card.addView(sub);

        if (current.note.length() > 0) {
            TextView note = Ui.text(this, current.note, 12, Ui.GOLD, true);
            note.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(note);
        }
        body.addView(card);

        for (int i = 0; i < current.options.size(); i++) {
            final int k = i;
            String label = current.multi ? "○  " + current.options.get(i) : current.options.get(i);
            TextView opt = Ui.text(this, label, current.multi ? 15 : 16, Ui.TEXT, true);
            opt.setGravity(current.multi ? Gravity.CENTER_VERTICAL : Gravity.CENTER_VERTICAL);
            opt.setMinHeight(Ui.dp(this, 52));
            opt.setBackground(Ui.roundStroke(0xFFFFFFFF, 12, Ui.LINE, this));
            opt.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
            opt.setLayoutParams(Ui.lpm(this));
            opt.setClickable(true);
            opt.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (current.multi) togglePick(k); else answer(k);
                }
            });
            optViews.add(opt);
            body.addView(opt);
        }

        if (current.multi) {
            confirmBtn = Ui.button(this, "确 认", Ui.PRIMARY, 0xFFFFFFFF);
            confirmBtn.setAlpha(0.45f);
            confirmBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { judgeMulti(); }
            });
            body.addView(confirmBtn);
        }
    }

    /** 抽一条目 + 随机可用题型 */
    private QuizGen.Q make() {
        List<String> types = QuizGen.availableTypes(subject, store.questionTypes());
        for (int attempt = 0; attempt < 8; attempt++) {
            Item target = pool.get(qIndex % pool.size());
            QuizGen.Q q = QuizGen.make(subject, target,
                    types.get(rnd.nextInt(types.size())), rnd);
            if (q != null) return q;
            qIndex++;                                    // 该条目没有可用字段，换下一条
        }
        return null;
    }

    // ---------- 多选 ----------

    private void togglePick(int k) {
        if (answered) return;
        TextView opt = optViews.get(k);
        if (picked.contains(k)) {
            picked.remove(k);
            opt.setText("○  " + current.options.get(k));
            opt.setBackground(Ui.roundStroke(0xFFFFFFFF, 12, Ui.LINE, this));
            opt.setTextColor(Ui.TEXT);
        } else {
            picked.add(k);
            opt.setText("●  " + current.options.get(k));
            opt.setBackground(Ui.roundStroke(0x143F6E5A, 12, Ui.ACCENT, this));
            opt.setTextColor(Ui.ACCENT);
        }
        if (confirmBtn != null) {
            int n = picked.size();
            confirmBtn.setText(n == 0 ? "确 认" : "确 认（已选 " + n + "）");
            confirmBtn.setAlpha(n == 0 ? 0.45f : 1f);
        }
    }

    private void judgeMulti() {
        if (answered || picked.isEmpty()) return;
        answered = true;
        boolean right = picked.equals(current.correct);
        if (right) score++;

        for (int i = 0; i < optViews.size(); i++) {
            TextView opt = optViews.get(i);
            boolean isCorrect = current.correct.contains(i);
            boolean isPicked = picked.contains(i);
            if (isCorrect && isPicked) {
                opt.setBackground(Ui.roundStroke(0x1F3F6E5A, 12, Ui.ACCENT, this));
                opt.setTextColor(Ui.ACCENT);
                opt.setText("✓  " + current.options.get(i));
            } else if (isCorrect) {
                opt.setBackground(Ui.roundStroke(0x1F3F6E5A, 12, Ui.ACCENT, this));
                opt.setTextColor(Ui.ACCENT);
                opt.setText("＋  " + current.options.get(i));
            } else if (isPicked) {
                opt.setBackground(Ui.roundStroke(0x1FB4543F, 12, Ui.WARN, this));
                opt.setTextColor(Ui.WARN);
                opt.setText("✗  " + current.options.get(i));
            } else {
                opt.setTextColor(Ui.SUB);
            }
        }
        for (TextView opt : optViews) opt.setClickable(false);
        confirmBtn.setClickable(false);
        advance(right ? 550 : 1100);
    }

    // ---------- 单选 ----------

    private void answer(int k) {
        if (answered) return;
        answered = true;
        boolean right = current.correct.contains(k);
        if (right) score++;

        for (int i = 0; i < optViews.size(); i++) {
            TextView opt = optViews.get(i);
            if (current.correct.contains(i)) {
                opt.setBackground(Ui.roundStroke(0x1F3F6E5A, 12, Ui.ACCENT, this));
                opt.setTextColor(Ui.ACCENT);
            } else if (i == k) {
                opt.setBackground(Ui.roundStroke(0x1FB4543F, 12, Ui.WARN, this));
                opt.setTextColor(Ui.WARN);
            } else {
                opt.setTextColor(Ui.SUB);
            }
            opt.setClickable(false);
        }
        advance(550);
    }

    private void advance(long delay) {
        handler.postDelayed(new Runnable() {
            public void run() {
                qIndex++;
                next();
            }
        }, delay);
    }

    private void showResult() {
        TextView done = Ui.serif(this, score + " / " + TOTAL, 48, Ui.PRIMARY);
        done.setGravity(Gravity.CENTER);
        done.setPadding(0, Ui.dp(this, 50), 0, Ui.dp(this, 8));
        body.addView(done);

        String tip = score >= 9 ? "记得很牢。" : score >= 7 ? "不错，再巩固一轮。" : "回到卡片多过两遍。";
        TextView t = Ui.text(this, tip, 14, Ui.SUB, false);
        t.setGravity(Gravity.CENTER);
        body.addView(t);

        TextView again = Ui.button(this, "再来一组", Ui.PRIMARY, 0xFFFFFFFF);
        LinearLayout.LayoutParams lp = Ui.lpm(this);
        lp.topMargin = Ui.dp(this, 28);
        again.setLayoutParams(lp);
        again.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                qIndex = 0;
                score = 0;
                Collections.shuffle(pool, rnd);
                body.removeAllViews();
                next();
            }
        });
        body.addView(again);

        TextView back = Ui.button(this, "返 回", 0xFFFFFFFF, Ui.PRIMARY);
        back.setBackground(Ui.roundStroke(0xFFFFFFFF, 12, Ui.PRIMARY, this));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        body.addView(back);
    }
}
