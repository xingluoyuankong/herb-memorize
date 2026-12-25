package com.herb.memorize;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 界面样式：宣纸底 + 赭石/青绿 + 宋体标题 */
public class Ui {

    public static final int BG = 0xFFF7F3EA;
    public static final int CARD = 0xFFFFFFFF;
    public static final int PRIMARY = 0xFF8A5A3B;
    public static final int PRIMARY_DARK = 0xFF6E452C;
    public static final int ACCENT = 0xFF3F6E5A;
    public static final int GOLD = 0xFFB08A3E;
    public static final int TEXT = 0xFF2A2521;
    public static final int SUB = 0xFF8C8177;
    public static final int LINE = 0xFFEDE4D3;
    public static final int WARN = 0xFFB4543F;
    public static final int VERSE_BG = 0xFFFBF4E2;

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(int color, float radiusDp, int strokeColor, Context c) {
        GradientDrawable d = round(color, radiusDp, c);
        d.setStroke(dp(c, 1), strokeColor);
        return d;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(dp(c, 3), 1f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView serif(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color, false);
        t.setTypeface(Typeface.SERIF);
        return t;
    }

    /** 主按钮 */
    public static TextView button(Context c, String label, int bg, int fg) {
        TextView t = text(c, label, 16, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(bg, 14, c));
        t.setPadding(dp(c, 16), dp(c, 15), dp(c, 16), dp(c, 15));
        t.setClickable(true);
        return t;
    }

    /** 描边按钮 */
    public static TextView ghost(Context c, String label, int stroke) {
        TextView t = text(c, label, 15, stroke, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(roundStroke(0x00FFFFFF, 14, stroke, c));
        t.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 13));
        t.setClickable(true);
        return t;
    }

    /** 小标签 */
    public static TextView chip(Context c, String label, int fg, int bgColor) {
        TextView t = text(c, label, 11, fg, true);
        t.setBackground(round(bgColor, 6, c));
        t.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        return t;
    }

    /** 行内朗读按钮（🔊） */
    public static TextView speakBtn(Context c, int tint) {
        TextView t = text(c, "🔊", 15, tint, false);
        t.setPadding(dp(c, 6), dp(c, 2), dp(c, 6), dp(c, 2));
        t.setClickable(true);
        return t;
    }

    /** 字段行：标签 + 朗读钮 + 内容（点击 🔊 朗读该字段） */
    public static LinearLayout fieldRow(Context c, String label, String value, int labelColor,
                                        View.OnClickListener onSpeak) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(c, 7), 0, dp(c, 7));

        TextView key = text(c, label, 12, SUB, false);
        key.setMinWidth(dp(c, 40));
        row.addView(key);

        TextView sp = speakBtn(c, labelColor);
        sp.setOnClickListener(onSpeak);
        row.addView(sp);

        TextView val = text(c, value, 15, TEXT, false);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        vlp.leftMargin = dp(c, 2);
        val.setLayoutParams(vlp);
        row.addView(val);
        return row;
    }

    /** 卡片容器（带轻微阴影） */
    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, 18, c));
        l.setElevation(dp(c, 1.5f));
        int p = dp(c, 18);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static View space(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dp)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f)));
        lp.topMargin = dp(c, 10);
        lp.bottomMargin = dp(c, 10);
        v.setLayoutParams(lp);
        v.setBackgroundColor(LINE);
        return v;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpm(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        return lp;
    }

    /** 分区标题：左侧竖线 + 小字 */
    public static LinearLayout sectionTitle(Context c, String s) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(c, 6), 0, dp(c, 8));

        View bar = new View(c);
        bar.setBackground(round(PRIMARY, 2, c));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(c, 3), dp(c, 13));
        blp.rightMargin = dp(c, 7);
        bar.setLayoutParams(blp);
        row.addView(bar);

        row.addView(text(c, s, 13, SUB, true));
        return row;
    }

    public static int mix(int a, int b, float t) {
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a);
        int br = Color.red(b), bg = Color.green(b), bb = Color.blue(b);
        return Color.rgb((int) (ar + (br - ar) * t), (int) (ag + (bg - ag) * t), (int) (ab + (bb - ab) * t));
    }
}
