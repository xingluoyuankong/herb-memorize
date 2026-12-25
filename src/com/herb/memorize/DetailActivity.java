package com.herb.memorize;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Set;

/**
 * 统一详情页：歌诀页 / 全库 / 学习反馈等入口共用。
 * 按「设置 → 背诵显示内容」过滤字段；每项可单独朗读，支持朗读全部。
 */
public class DetailActivity extends Activity {

    private Store store;
    private Subject subject;
    private Item it;
    private Tts tts;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        tts = Tts.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        int itemId = getIntent().getIntExtra("itemId", -1);
        if (subject == null || itemId < 0) { finish(); return; }
        it = subject.byId(itemId);
        if (it == null) { finish(); return; }
        setContentView(build());
    }

    @Override
    protected void onDestroy() {
        tts.stopAll();
        super.onDestroy();
    }

    private View build() {
        Set<String> show = store.showParts();

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        outer.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 24));

        // 顶栏
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);
        top.addView(Ui.serif(this, it.title, 22, Ui.TEXT));
        TextView grp = Ui.text(this, "　" + (it.sub.length() > 0 ? it.sub : it.group), 12, Ui.SUB, false);
        grp.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(grp);
        outer.addView(top);
        outer.addView(Ui.space(this, 12));

        // 名称卡
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.lpm(this));

        card.addView(Ui.serif(this, it.title, 42, Ui.TEXT));

        LinearLayout pyRow = new LinearLayout(this);
        pyRow.setOrientation(LinearLayout.HORIZONTAL);
        pyRow.setGravity(Gravity.CENTER_VERTICAL);
        pyRow.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        if (show.contains("拼音") && it.subtitle.length() > 0)
            pyRow.addView(Ui.text(this, it.subtitle, 14, Ui.SUB, false));

        TextView nameSp = Ui.speakBtn(this, Ui.ACCENT);
        nameSp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tts.playOne(Tts.key(subject.id, it.id, "药名"),
                        it.title + (it.subtitle.length() > 0 ? "，" + it.subtitle : ""));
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
        outer.addView(card);

        // 歌诀盒
        if (show.contains("歌诀") && it.verse.length() > 0) {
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
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            vs.setLayoutParams(vlp);
            vs.setGravity(Gravity.END);
            vs.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    tts.playOne(Tts.key(subject.id, it.id, "歌诀"), it.title + "歌诀。" + it.verse);
                }
            });
            vh.addView(vs);
            verseBox.addView(vh);

            TextView vt = Ui.text(this, it.verse, 15, 0xFF6B4A20, false);
            vt.setTypeface(android.graphics.Typeface.SERIF);
            vt.setLineSpacing(Ui.dp(this, 6), 1f);
            vt.setPadding(0, Ui.dp(this, 8), 0, 0);
            verseBox.addView(vt);
            outer.addView(verseBox);
        }

        // 字段卡（按显示设置过滤；功效/主治优先靠前的字段顺序）
        LinearLayout rows = Ui.card(this);
        rows.setLayoutParams(Ui.lpm(this));
        boolean any = false;
        for (int i = 0; i < it.keys.size(); i++) {
            final String k = it.keys.get(i);
            if (k.equals("别名")) continue;                 // 别名已在名称卡展示
            if (!show.contains(k)) continue;
            final String v = it.values.get(i);
            rows.addView(Ui.fieldRow(this, k, v, Ui.ACCENT, new View.OnClickListener() {
                public void onClick(View view) { tts.playOne(Tts.key(subject.id, it.id, k), it.title + "，" + k + "。" + v); }
            }));
            rows.addView(Ui.divider(this));
            any = true;
        }
        if (any) rows.removeViewAt(rows.getChildCount() - 1);   // 去掉末尾多余分隔线

        Store.Progress pr = store.progress(subject.id, it.id);
        if (pr.learned) {
            rows.addView(Ui.fieldRow(this, "进度",
                    "Lv." + pr.lv + "　答对 " + pr.right + " · 答错 " + pr.wrong, Ui.GOLD, null));
        } else {
            rows.addView(Ui.fieldRow(this, "进度", "尚未学习", Ui.SUB, null));
        }
        outer.addView(rows);

        // 图片入口
        if (show.contains("图片") && it.image != null && it.image.length() > 0) {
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
            imgCard.addView(Ui.text(this, "›", 24, Ui.SUB, false));

            imgCard.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(DetailActivity.this, ImageActivity.class);
                    i.putExtra("image", it.image);
                    i.putExtra("title", it.title);
                    startActivity(i);
                }
            });
            outer.addView(imgCard);
        }

        ScrollView sv = new ScrollView(this);
        sv.addView(outer);
        return sv;
    }

    /** 朗读全部（按设置的内容点） */
    private void speakAll() {
        java.util.List<String[]> list = tts.buildSpeakList(subject.id, it);
        if (!list.isEmpty()) tts.playAll(list);
    }
}
