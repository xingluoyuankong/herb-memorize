package com.herb.memorize;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 学习/复习卡片（不背单词式流程）：
 * ① 按启用题型出题（药⇄功效/主治/考点，单选或多选）→ ② 即时反馈 → ③ 详情（按显示设置过滤） → ④ 自评定级。
 * 每个内容点可单独朗读，「朗读全部」按语音设置过滤。
 */
public class StudyActivity extends Activity {

    private Store store;
    private Subject subject;
    private final List<Item> queue = new ArrayList<>();
    private final Random rnd = new Random();
    private int idx = 0;
    private Tts tts;

    /** 当前题目 */
    private QuizGen.Q quiz;
    private final Set<Integer> picked = new HashSet<>();   // 多选已选
    private final List<TextView> optViews = new ArrayList<>();
    private boolean answered = false;
    private TextView confirmBtn;

    private LinearLayout body;
    private LinearLayout actions;
    private TextView counter;
    private LinearLayout barBg;
    private final Handler handler = new Handler();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) { finish(); return; }
        tts = Tts.get(this);

        String mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "learn";

        queue.addAll(store.dueNow(subject.id));
        if ("learn".equals(mode)) queue.addAll(store.fresh(subject.id, 10));
        if (queue.isEmpty()) queue.addAll(store.fresh(subject.id, 10));

        setContentView(build());
        render();
    }

    @Override
    protected void onDestroy() {
        tts.stopAll();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private String key(String label) {
        return Tts.key(subject.id, queue.get(idx).id, label);
    }

    private String text(String label, String value) {
        return queue.get(idx).title + "，" + label + "。" + value;
    }

    /** 朗读全部内容点（按语音设置勾选的内容点，顺序固定） */
    private void speakAll() {
        List<String[]> list = tts.buildSpeakList(subject.id, queue.get(idx));
        if (!list.isEmpty()) tts.playAll(list);
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 18));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);

        counter = Ui.text(this, "", 12, Ui.SUB, false);
        counter.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(counter);

        TextView stop = Ui.text(this, "⏹ 停止", 12, Ui.WARN, true);
        stop.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        stop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tts.stopAll(); }
        });
        top.addView(stop);
        root.addView(top);

        barBg = new LinearLayout(this);
        barBg.setBackground(Ui.round(Ui.LINE, 3, this));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 4));
        blp.topMargin = Ui.dp(this, 10);
        barBg.setLayoutParams(blp);
        root.addView(barBg);

        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        slp.topMargin = Ui.dp(this, 16);
        sv.setLayoutParams(slp);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body);
        root.addView(sv);

        actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 12);
        actions.setLayoutParams(alp);
        root.addView(actions);

        return root;
    }

    private void render() {
        tts.stopAll();
        handler.removeCallbacksAndMessages(null);
        body.removeAllViews();
        actions.removeAllViews();
        barBg.removeAllViews();
        answered = false;
        picked.clear();
        optViews.clear();
        confirmBtn = null;

        if (idx >= queue.size()) {
            counter.setText("");
            // 组奖励：learn 模式=首组+20；review 模式且无待复习=复习完成+10
            if ("review".equals(getIntent().getStringExtra("mode"))) {
                if (store.dueNow(subject.id).size() <= queue.size()) store.rewardReviewDone();
            } else {
                store.rewardGroup();
            }
            TextView done = Ui.serif(this, "本轮完成", 30, Ui.PRIMARY);
            done.setGravity(Gravity.CENTER);
            done.setPadding(0, Ui.dp(this, 60), 0, Ui.dp(this, 10));
            body.addView(done);
            TextView tip = Ui.text(this, "已学完 " + queue.size() + " 个条目，休息一下再继续。\n当前积分 🪙 "
                    + store.coins(), 13, Ui.SUB, false);
            tip.setGravity(Gravity.CENTER);
            body.addView(tip);
            TextView ok = Ui.button(this, "返 回", Ui.PRIMARY, 0xFFFFFFFF);
            ok.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { finish(); }
            });
            actions.addView(ok);
            return;
        }

        Item it = queue.get(idx);
        counter.setText("第 " + (idx + 1) + " / " + queue.size() + " 个");

        float ratio = Math.max(0.02f, (idx + 1f) / queue.size());
        View fill = new View(this);
        fill.setBackground(Ui.round(Ui.PRIMARY, 3, this));
        barBg.addView(fill, new LinearLayout.LayoutParams(0, Ui.dp(this, 4), ratio));
        View rest = new View(this);
        barBg.addView(rest, new LinearLayout.LayoutParams(0, Ui.dp(this, 4), Math.max(0.001f, 1 - ratio)));

        renderQuiz(it);
    }

    // ---------- ① 出题（按启用题型随机） ----------

    private void renderQuiz(Item it) {
        List<String> types = QuizGen.availableTypes(subject, store.questionTypes());
        QuizGen.Q q = null;
        for (int i = 0; i < 8 && q == null; i++)
            q = QuizGen.make(subject, it, types.get(rnd.nextInt(types.size())), rnd);
        if (q == null) { renderDetail(); return; }      // 理论上不会发生
        quiz = q;

        // 题干卡
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.lpm(this));

        card.addView(Ui.chip(this, q.chip, Ui.ACCENT, 0x143F6E5A));

        boolean bigStem = q.stem.length() <= 6;         // 药名 → 大字；长句 → 小字
        TextView stem;
        if (bigStem) {
            stem = Ui.serif(this, q.stem, 44, Ui.TEXT);
            stem.setPadding(0, Ui.dp(this, 12), 0, 0);
        } else {
            stem = Ui.text(this, q.stem, 17, Ui.TEXT, true);
            stem.setTypeface(android.graphics.Typeface.SERIF);
            stem.setLineSpacing(Ui.dp(this, 6), 1f);
            stem.setPadding(0, Ui.dp(this, 14), 0, 0);
        }
        card.addView(stem);

        if (q.note.length() > 0) {
            TextView note = Ui.text(this, q.note, 12, Ui.GOLD, true);
            note.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(note);
        }

        final String qAudio = q.audio;
        // 内置语音包标签：裸功效/裸主治/裸考点/裸注解有现成音频，其余走系统引擎
        final String hearKey = key(q.rawLabel != null ? q.rawLabel : "题干");
        TextView hear = Ui.text(this, "🔊 听一遍", 13, Ui.GOLD, true);
        hear.setPadding(0, Ui.dp(this, 10), 0, 0);
        hear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tts.playOne(hearKey, qAudio); }
        });
        card.addView(hear);
        body.addView(card);

        // 选项（单选 4 个 / 多选 4~6 个）
        for (int i = 0; i < q.options.size(); i++) {
            final int k = i;
            String label = q.multi ? "○  " + q.options.get(i) : q.options.get(i);
            TextView opt = Ui.text(this, label, q.multi ? 15 : 18, Ui.TEXT, true);
            opt.setGravity(q.multi ? Gravity.CENTER_VERTICAL : Gravity.CENTER);
            opt.setMinHeight(Ui.dp(this, 54));
            opt.setBackground(Ui.roundStroke(0xFFFFFFFF, 14, Ui.LINE, this));
            opt.setElevation(Ui.dp(this, 1f));
            opt.setPadding(Ui.dp(this, 16), Ui.dp(this, q.multi ? 12 : 16),
                    Ui.dp(this, 16), Ui.dp(this, q.multi ? 12 : 16));
            opt.setClickable(true);
            opt.setLayoutParams(Ui.lpm(this));
            opt.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { if (quiz.multi) togglePick(k); else answer(k); }
            });
            optViews.add(opt);
            body.addView(opt);
        }

        // 多选确认按钮
        if (q.multi) {
            confirmBtn = Ui.button(this, "确 认（已选 0）", Ui.PRIMARY, 0xFFFFFFFF);
            confirmBtn.setAlpha(0.45f);
            confirmBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { judgeMulti(); }
            });
            body.addView(Ui.space(this, 4));
            body.addView(confirmBtn);
        }
    }

    // ---------- 多选：勾选 / 取消 ----------

    private void togglePick(int k) {
        if (answered) return;
        TextView opt = optViews.get(k);
        if (picked.contains(k)) {
            picked.remove(k);
            opt.setText("○  " + quiz.options.get(k));
            opt.setBackground(Ui.roundStroke(0xFFFFFFFF, 14, Ui.LINE, this));
            opt.setTextColor(Ui.TEXT);
        } else {
            picked.add(k);
            opt.setText("●  " + quiz.options.get(k));
            opt.setBackground(Ui.roundStroke(0x143F6E5A, 14, Ui.ACCENT, this));
            opt.setTextColor(Ui.ACCENT);
        }
        if (confirmBtn != null) {
            int n = picked.size();
            confirmBtn.setText(n == 0 ? "确 认" : "确 认（已选 " + n + "）");
            confirmBtn.setAlpha(n == 0 ? 0.45f : 1f);
        }
        tts.stopAll();                                   // 勾选时打断朗读，避免吵
    }

    // ---------- 多选：确认判定 ----------

    private void judgeMulti() {
        if (answered || picked.isEmpty()) return;
        answered = true;
        boolean right = picked.equals(quiz.correct);
        if (right) store.rewardCorrect();

        lockOptions();
        for (int i = 0; i < optViews.size(); i++) {
            TextView opt = optViews.get(i);
            boolean isCorrect = quiz.correct.contains(i);
            boolean isPicked = picked.contains(i);
            if (isCorrect && isPicked) {
                opt.setBackground(Ui.roundStroke(0x1F3F6E5A, 14, Ui.ACCENT, this));
                opt.setTextColor(Ui.ACCENT);
                opt.setText("✓  " + quiz.options.get(i));
            } else if (isCorrect) {                      // 漏选
                opt.setBackground(Ui.roundStroke(0x1F3F6E5A, 14, Ui.ACCENT, this));
                opt.setTextColor(Ui.ACCENT);
                opt.setText("＋  " + quiz.options.get(i));
            } else if (isPicked) {                       // 多选错项
                opt.setBackground(Ui.roundStroke(0x1FB4543F, 14, Ui.WARN, this));
                opt.setTextColor(Ui.WARN);
                opt.setText("✗  " + quiz.options.get(i));
            } else {
                opt.setTextColor(Ui.SUB);
            }
        }
        feedback(right, right ? "✓ 全部选对" : "✗ 绿色为正确项，＋为漏选");
    }

    // ---------- 单选判定 ----------

    private void answer(int k) {
        if (answered) return;
        answered = true;
        boolean right = quiz.correct.contains(k);
        if (right) store.rewardCorrect();

        lockOptions();
        for (int i = 0; i < optViews.size(); i++) {
            TextView opt = optViews.get(i);
            if (quiz.correct.contains(i)) {
                opt.setBackground(Ui.roundStroke(0x1F3F6E5A, 14, Ui.ACCENT, this));
                opt.setTextColor(Ui.ACCENT);
            } else if (i == k) {
                opt.setBackground(Ui.roundStroke(0x1FB4543F, 14, Ui.WARN, this));
                opt.setTextColor(Ui.WARN);
            } else {
                opt.setTextColor(Ui.SUB);
            }
        }
        feedback(right, right ? "✓ 答对了" : "✗ 答错了，记住它");
    }

    /** 锁定选项，防止重复点击 */
    private void lockOptions() {
        for (TextView opt : optViews) opt.setClickable(false);
        if (confirmBtn != null) confirmBtn.setClickable(false);
    }

    /** 即时反馈 → 延迟进详情 */
    private void feedback(boolean right, String msg) {
        TextView fb = Ui.text(this, msg, 14, right ? Ui.ACCENT : Ui.WARN, true);
        fb.setGravity(Gravity.CENTER);
        fb.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        body.addView(fb);

        if (right) tts.playOne(key("药名"), quiz.target.title);

        handler.postDelayed(new Runnable() {
            public void run() { renderDetail(); }
        }, right ? 750 : 1400);
    }

    // ---------- ③ 完整详情（按「背诵显示内容」过滤） ----------

    private void renderDetail() {
        body.removeAllViews();
        actions.removeAllViews();
        Set<String> show = store.showParts();
        Item it = quiz != null ? quiz.target : queue.get(idx);

        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.lpm(this));

        if (it.group != null && it.group.length() > 0)
            card.addView(Ui.chip(this, it.group, Ui.ACCENT, 0x143F6E5A));

        TextView name = Ui.serif(this, it.title, 46, Ui.TEXT);
        name.setPadding(0, Ui.dp(this, 14), 0, 0);
        card.addView(name);

        LinearLayout pyRow = new LinearLayout(this);
        pyRow.setOrientation(LinearLayout.HORIZONTAL);
        pyRow.setGravity(Gravity.CENTER_VERTICAL);
        pyRow.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));

        if (show.contains("拼音") && it.subtitle != null && it.subtitle.length() > 0)
            pyRow.addView(Ui.text(this, it.subtitle, 14, Ui.SUB, false));

        TextView nameSp = Ui.speakBtn(this, Ui.ACCENT);
        nameSp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Item cur = queue.get(idx);
                tts.playOne(key("药名"),
                        cur.title + (cur.subtitle.length() > 0 ? "，" + cur.subtitle : ""));
            }
        });
        pyRow.addView(nameSp);

        TextView allBtn = Ui.text(this, "  ▶ 朗读全部", 13, Ui.PRIMARY, true);
        allBtn.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        allBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { speakAll(); }
        });
        pyRow.addView(allBtn);
        card.addView(pyRow);

        if (show.contains("别名")) {
            String alias = it.field("别名");
            if (alias.length() > 0) card.addView(Ui.text(this, "别名：" + alias, 12, Ui.SUB, false));
        }

        body.addView(card);

        LinearLayout detail = new LinearLayout(this);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setLayoutParams(Ui.lpm(this));

        if (show.contains("歌诀") && it.verse != null && it.verse.length() > 0) {
            LinearLayout verseBox = new LinearLayout(this);
            verseBox.setOrientation(LinearLayout.VERTICAL);
            verseBox.setBackground(Ui.roundStroke(Ui.VERSE_BG, 14, 0x40B08A3E, this));
            verseBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            verseBox.setLayoutParams(Ui.lpm(this));

            LinearLayout vh = new LinearLayout(this);
            vh.setOrientation(LinearLayout.HORIZONTAL);
            vh.setGravity(Gravity.CENTER_VERTICAL);
            vh.addView(Ui.chip(this, "歌诀", Ui.GOLD, 0x22B08A3E));
            TextView vs = Ui.speakBtn(this, Ui.GOLD);
            vs.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Item cur = queue.get(idx);
                    tts.playOne(key("歌诀"), cur.title + "歌诀。" + cur.verse);
                }
            });
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            vs.setLayoutParams(vlp);
            vs.setGravity(Gravity.END);
            vh.addView(vs);
            verseBox.addView(vh);

            TextView vt = Ui.text(this, it.verse, 15, 0xFF6B4A20, false);
            vt.setTypeface(android.graphics.Typeface.SERIF);
            vt.setLineSpacing(Ui.dp(this, 6), 1f);
            vt.setPadding(0, Ui.dp(this, 8), 0, 0);
            verseBox.addView(vt);
            detail.addView(verseBox);
        }

        // 字段行（按显示设置过滤；功效/主治排最前）
        LinearLayout rows = Ui.card(this);
        rows.setLayoutParams(Ui.lpm(this));
        boolean any = false;
        for (int i = 0; i < it.keys.size(); i++) {
            final String k = it.keys.get(i);
            if (k.equals("别名")) continue;               // 名称卡已显示
            if (!show.contains(k)) continue;
            final String v = it.values.get(i);
            rows.addView(Ui.fieldRow(this, k, v, Ui.ACCENT, new View.OnClickListener() {
                public void onClick(View view) { tts.playOne(key(k), text(k, v)); }
            }));
            rows.addView(Ui.divider(this));
            any = true;
        }
        if (any) rows.removeViewAt(rows.getChildCount() - 1);
        else rows.addView(Ui.text(this, "（内容点已全部隐藏，可在设置中开启）", 12, Ui.SUB, false));
        detail.addView(rows);

        if (show.contains("图片") && it.image != null && it.image.length() > 0) {
            // 图片入口卡：赭石描边 + 预览提示，点击看大图
            LinearLayout imgCard = new LinearLayout(this);
            imgCard.setOrientation(LinearLayout.HORIZONTAL);
            imgCard.setGravity(Gravity.CENTER_VERTICAL);
            imgCard.setBackground(Ui.roundStroke(0xFFFFFFFF, 14, 0x408A5A3B, this));
            imgCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
            imgCard.setLayoutParams(Ui.lpm(this));
            imgCard.setClickable(true);

            TextView ic = Ui.text(this, "🌿", 22, Ui.PRIMARY, false);
            ic.setPadding(0, 0, Ui.dp(this, 12), 0);
            imgCard.addView(ic);

            LinearLayout im = new LinearLayout(this);
            im.setOrientation(LinearLayout.VERTICAL);
            im.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            im.addView(Ui.text(this, "药物图片", 14, Ui.TEXT, true));
            im.addView(Ui.text(this, "看一眼，帮助记忆（点击放大）", 10, Ui.SUB, false));
            imgCard.addView(im);

            TextView go = Ui.text(this, "›", 24, Ui.SUB, false);
            imgCard.addView(go);

            imgCard.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Item cur = queue.get(idx);
                    Intent i = new Intent(StudyActivity.this, ImageActivity.class);
                    i.putExtra("image", cur.image);
                    i.putExtra("title", cur.title);
                    startActivity(i);
                }
            });
            detail.addView(imgCard);
        }

        body.addView(detail);

        // ④ 自评定级
        actions.removeAllViews();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        String[] labels = {"不认识", "模 糊", "认 识"};
        int[] colors = {Ui.WARN, Ui.GOLD, Ui.ACCENT};
        for (int i = 0; i < 3; i++) {
            final int g = i;
            TextView btn = Ui.button(this, labels[i], colors[i], 0xFFFFFFFF);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.leftMargin = Ui.dp(this, 10);
            btn.setLayoutParams(lp);
            btn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Item cur = queue.get(idx);
                    store.grade(subject.id, cur.id, g);
                    store.countToday();
                    idx++;
                    render();
                }
            });
            row.addView(btn);
        }
        actions.addView(row);
    }
}
