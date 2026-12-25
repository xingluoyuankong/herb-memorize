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
import java.util.List;

/**
 * 随身听（磨耳朵模式）：遍历科目条目，朗读「药名 → 歌诀/功效」。
 * 支持上一条/暂停继续/下一条、定时关闭（15/30/60 分钟）。
 */
public class ListenActivity extends Activity {

    private Store store;
    private Subject subject;
    private Tts tts;

    private int idx = 0;
    private boolean playing = false;
    private long stopAt = 0;                 // 0 = 不限时
    private final Handler handler = new Handler();

    private TextView titleTv, verseTv, statusTv;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) { finish(); return; }
        tts = Tts.get(this);
        setContentView(build());
        play();
    }

    @Override
    protected void onDestroy() {
        playing = false;
        tts.stopAll();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 22);
        root.setPadding(p, Ui.dp(this, 20), p, Ui.dp(this, 24));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);
        top.addView(Ui.serif(this, "随身听 · " + subject.name, 20, Ui.PRIMARY));
        root.addView(top);

        TextView tip = Ui.text(this, "闭上眼睛听——药名 + 歌诀，磨耳朵用", 12, Ui.SUB, false);
        tip.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 18));
        root.addView(tip);

        // 主卡：当前条目
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.lpm(this));
        card.setGravity(Gravity.CENTER);

        titleTv = Ui.serif(this, "—", 40, Ui.TEXT);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 6));
        card.addView(titleTv);

        verseTv = Ui.text(this, "", 14, Ui.SUB, false);
        verseTv.setGravity(Gravity.CENTER);
        verseTv.setLineSpacing(Ui.dp(this, 6), 1f);
        verseTv.setPadding(0, 0, 0, Ui.dp(this, 16));
        card.addView(verseTv);

        statusTv = Ui.text(this, "", 11, Ui.ACCENT, false);
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setPadding(0, 0, 0, Ui.dp(this, 8));
        card.addView(statusTv);
        root.addView(card);

        // 播放控制
        LinearLayout ctrl = new LinearLayout(this);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER);
        ctrl.setPadding(0, Ui.dp(this, 14), 0, 0);

        TextView prev = Ui.text(this, "⏮", 26, Ui.PRIMARY, false);
        prev.setPadding(Ui.dp(this, 22), 0, Ui.dp(this, 22), 0);
        prev.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                idx = (idx - 1 + subject.items.size()) % subject.items.size();
                play();
            }
        });
        ctrl.addView(prev);

        final TextView toggle = Ui.text(this, "⏸", 30, Ui.PRIMARY, false);
        toggle.setPadding(Ui.dp(this, 26), 0, Ui.dp(this, 26), 0);
        toggle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                playing = !playing;
                toggle.setText(playing ? "⏸" : "▶");
                if (playing) play(); else tts.stopAll();
            }
        });
        ctrl.addView(toggle);

        TextView next = Ui.text(this, "⏭", 26, Ui.PRIMARY, false);
        next.setPadding(Ui.dp(this, 22), 0, Ui.dp(this, 22), 0);
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                idx = (idx + 1) % subject.items.size();
                play();
            }
        });
        ctrl.addView(next);
        root.addView(ctrl);

        // 定时关闭
        LinearLayout timer = new LinearLayout(this);
        timer.setOrientation(LinearLayout.HORIZONTAL);
        timer.setGravity(Gravity.CENTER);
        timer.setPadding(0, Ui.dp(this, 18), 0, 0);

        timer.addView(Ui.text(this, "定时关闭：", 12, Ui.SUB, false));
        int[] mins = {15, 30, 60};
        for (final int m : mins) {
            TextView b = Ui.ghost(this, m + "分", Ui.ACCENT);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Ui.dp(this, 8);
            b.setLayoutParams(lp);
            b.setTextSize(12);
            b.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    stopAt = System.currentTimeMillis() + m * 60_000L;
                    statusTv.setText("将在 " + m + " 分钟后停止");
                }
            });
            timer.addView(b);
        }
        TextView clear = Ui.ghost(this, "不限时", Ui.SUB);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = Ui.dp(this, 8);
        clear.setLayoutParams(clp);
        clear.setTextSize(12);
        clear.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                stopAt = 0;
                statusTv.setText("");
            }
        });
        timer.addView(clear);
        root.addView(timer);

        // 进度
        TextView pos = Ui.text(this, "", 11, Ui.SUB, false);
        pos.setGravity(Gravity.CENTER);
        pos.setPadding(0, Ui.dp(this, 16), 0, 0);
        pos.setText("第 1 / " + subject.items.size() + " 个 · 播完自动下一条");
        root.addView(pos);
        posTv = pos;

        return root;
    }

    private TextView posTv;

    private void play() {
        Item it = subject.items.get(idx);
        titleTv.setText(it.title);
        String sub = it.verse != null && it.verse.length() > 0 ? it.verse : it.field("功效");
        verseTv.setText(sub);
        posTv.setText("第 " + (idx + 1) + " / " + subject.items.size() + " 个 · 播完自动下一条");
        playing = true;

        List<String[]> list = new ArrayList<>();
        list.add(new String[]{Tts.key(subject.id, it.id, "药名"),
                it.title + (it.subtitle.length() > 0 ? "，" + it.subtitle : "")});
        if (it.verse != null && it.verse.length() > 0)
            list.add(new String[]{Tts.key(subject.id, it.id, "歌诀"), it.title + "歌诀。" + it.verse});
        String ef = it.field("功效");
        if (ef.length() > 0)
            list.add(new String[]{Tts.key(subject.id, it.id, "功效"), it.title + "，功效。" + ef});
        tts.playAll(list);

        // 播完自动下一条 + 定时检查
        handler.postDelayed(new Runnable() {
            public void run() { tick(); }
        }, 1500);
    }

    private void tick() {
        if (!playing) return;
        if (stopAt > 0 && System.currentTimeMillis() >= stopAt) {
            finish();
            return;
        }
        if (!tts.isBusy()) {
            idx = (idx + 1) % subject.items.size();
            play();
            return;
        }
        handler.postDelayed(new Runnable() {
            public void run() { tick(); }
        }, 800);
    }
}
