package com.herb.memorize;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** 今日进度环 */
public class RingView extends View {

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int progress = 0;
    private int goal = 10;
    private String label = "今日";

    public RingView(Context c) {
        super(c);
        bgPaint.setStyle(Paint.Style.STROKE);
        bgPaint.setStrokeWidth(Ui.dp(c, 9));
        bgPaint.setColor(Ui.LINE);

        fgPaint.setStyle(Paint.Style.STROKE);
        fgPaint.setStrokeWidth(Ui.dp(c, 9));
        fgPaint.setStrokeCap(Paint.Cap.ROUND);
        fgPaint.setColor(Ui.PRIMARY);

        numPaint.setColor(Ui.TEXT);
        numPaint.setTextSize(Ui.dp(c, 26));
        numPaint.setTypeface(Typeface.SERIF);
        numPaint.setTextAlign(Paint.Align.CENTER);

        labelPaint.setColor(Ui.SUB);
        labelPaint.setTextSize(Ui.dp(c, 11));
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setProgress(int p, int g) {
        progress = Math.max(0, p);
        goal = Math.max(1, g);
        invalidate();
    }

    public void setLabel(String s) {
        label = s;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float stroke = Ui.dp(getContext(), 9);
        float pad = stroke / 2 + Ui.dp(getContext(), 2);
        float size = Math.min(w, h) - pad * 2;
        float left = (w - size) / 2f, top = (h - size) / 2f;
        rect.set(left, top, left + size, top + size);

        canvas.drawArc(rect, 0, 360, false, bgPaint);

        float ratio = Math.min(1f, progress / (float) goal);
        if (ratio > 0) {
            canvas.drawArc(rect, -90, 360 * ratio, false, fgPaint);
        }

        float cx = w / 2f, cy = h / 2f;
        canvas.drawText(String.valueOf(progress), cx, cy + Ui.dp(getContext(), 4), numPaint);
        canvas.drawText(label, cx, cy + Ui.dp(getContext(), 22), labelPaint);
    }
}
