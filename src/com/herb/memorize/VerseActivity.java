package com.herb.memorize;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 歌诀总览：按分组列出，点击朗读 */
public class VerseActivity extends Activity {

    private Store store;
    private Subject subject;
    private Tts tts;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        subject = store.subject(getIntent().getStringExtra("subject"));
        if (subject == null) { finish(); return; }
        tts = Tts.get(this);
        setContentView(build());
    }

    @Override
    protected void onDestroy() {
        tts.stopAll();
        super.onDestroy();
    }

    private View build() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        outer.setPadding(p, Ui.dp(this, 20), p, 0);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);

        top.addView(Ui.serif(this, "歌 诀", 22, Ui.TEXT));

        TextView cnt = Ui.text(this, "　" + subject.items.size() + " 首 · 点卡片看详情 · 🔊 朗读", 11, Ui.SUB, false);
        cnt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(cnt);
        outer.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        slp.topMargin = Ui.dp(this, 12);
        sv.setLayoutParams(slp);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Ui.dp(this, 24));
        sv.addView(root);
        outer.addView(sv);

        fill();
        return outer;
    }

    private void fill() {
        for (String g : subject.groups) {
            List<Item> list = subject.byGroup(g);
            root.addView(Ui.sectionTitle(this, g + "　" + list.size() + " 个"));
            for (final Item it : list) {
                if (it.verse == null || it.verse.length() == 0) continue;

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(Ui.round(Ui.CARD, 14, this));
                card.setElevation(Ui.dp(this, 1));
                card.setPadding(Ui.dp(this, 15), Ui.dp(this, 12), Ui.dp(this, 15), Ui.dp(this, 12));
                LinearLayout.LayoutParams lp = Ui.lpm(this);
                lp.bottomMargin = Ui.dp(this, 8);
                card.setLayoutParams(lp);

                LinearLayout head = new LinearLayout(this);
                head.setOrientation(LinearLayout.HORIZONTAL);
                head.setGravity(Gravity.CENTER_VERTICAL);

                head.addView(Ui.serif(this, it.title, 18, Ui.TEXT));
                if (it.subtitle.length() > 0)
                    head.addView(Ui.text(this, "　" + it.subtitle, 11, Ui.SUB, false));

                TextView sp = Ui.text(this, "🔊", 14, Ui.GOLD, false);
                sp.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                sp.setGravity(Gravity.END);
                sp.setClickable(true);
                sp.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), 0, Ui.dp(this, 4));
                sp.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        tts.playOne(Tts.key(subject.id, it.id, "歌诀"),
                                it.title + "歌诀。" + it.verse);
                    }
                });
                head.addView(sp);
                card.addView(head);

                TextView verse = Ui.text(this, it.verse, 14, Ui.PRIMARY_DARK, false);
                verse.setTypeface(android.graphics.Typeface.SERIF);
                verse.setPadding(0, Ui.dp(this, 6), 0, 0);
                verse.setLineSpacing(Ui.dp(this, 5), 1f);
                card.addView(verse);

                // 卡片点击 → 药物详情页
                card.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Intent i = new Intent(VerseActivity.this, DetailActivity.class);
                        i.putExtra("subject", subject.id);
                        i.putExtra("itemId", it.id);
                        startActivity(i);
                    }
                });
                root.addView(card);
            }
        }
    }
}
