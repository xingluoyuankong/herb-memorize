package com.herb.memorize;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/**
 * 可缩放图片：双指捏合缩放（1x~5x）、单指拖动、双击在适配/放大间切换。
 * 替换原先固定 FIT_CENTER 的 ImageView，解决"图片不能放大"。
 */
public class ZoomImageView extends ImageView {

    private final Matrix matrix = new Matrix();
    private float scale = 1f;
    private float minScale = 1f;
    private float maxScale = 5f;
    private final PointF last = new PointF();
    private boolean dragging = false;
    private int viewW, viewH;
    private float fitScale = 1f;

    private final ScaleGestureDetector sgd = new ScaleGestureDetector(getContext(),
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector d) {
                    float ns = scale * d.getScaleFactor();
                    ns = Math.max(minScale, Math.min(maxScale, ns));
                    focusZoom(d.getFocusX(), d.getFocusY(), ns / scale);
                    scale = ns;
                    clamp();
                    return true;
                }
            });

    private final GestureDetector gd = new GestureDetector(getContext(),
            new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDoubleTap(MotionEvent e) {
                    if (scale > fitScale * 1.05f) {
                        resetTo(minScale, e.getX(), e.getY());
                    } else {
                        focusZoom(e.getX(), e.getY(), 2.5f / scale);
                        scale = 2.5f;
                        clamp();
                    }
                    return true;
                }
            });

    public ZoomImageView(Context c) { super(c); init(); }
    public ZoomImageView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        setScaleType(ImageView.ScaleType.MATRIX);
        setAdjustViewBounds(false);
    }

    public void setBitmap(Bitmap bmp) {
        super.setImageBitmap(bmp);
        post(new Runnable() {
            public void run() { layoutReady(); }
        });
    }

    private void layoutReady() {
        viewW = getWidth();
        viewH = getHeight();
        android.graphics.drawable.Drawable d = getDrawable();
        if (d == null || viewW == 0 || viewH == 0) return;
        float bw = d.getIntrinsicWidth(), bh = d.getIntrinsicHeight();
        if (bw <= 0 || bh <= 0) return;
        fitScale = Math.min(viewW / bw, viewH / bh);
        minScale = fitScale;
        scale = fitScale;
        matrix.reset();
        matrix.setScale(scale, scale);
        // 居中
        matrix.postTranslate((viewW - bw * scale) / 2f, (viewH - bh * scale) / 2f);
        setImageMatrix(matrix);
    }

    private void focusZoom(float fx, float fy, float factor) {
        float[] v = new float[9];
        matrix.getValues(v);
        matrix.postScale(factor, factor, fx, fy);
        setImageMatrix(matrix);
    }

    private void resetTo(float target, float fx, float fy) {
        float f = target / scale;
        matrix.postScale(f, f, fx, fy);
        scale = target;
        clamp();
    }

    /** 限制平移范围：图片边界不出屏幕（缩小状态下居中） */
    private void clamp() {
        if (viewW == 0 || viewH == 0) return;
        android.graphics.drawable.Drawable d = getDrawable();
        if (d == null) return;
        float[] v = new float[9];
        matrix.getValues(v);
        float tx = v[Matrix.MTRANS_X];
        float ty = v[Matrix.MTRANS_Y];
        float bw = d.getIntrinsicWidth() * v[Matrix.MSCALE_X];
        float bh = d.getIntrinsicHeight() * v[Matrix.MSCALE_Y];

        float minX, maxX;
        if (bw <= viewW) { minX = maxX = (viewW - bw) / 2f; }
        else { minX = viewW - bw; maxX = 0; }
        float minY, maxY;
        if (bh <= viewH) { minY = maxY = (viewH - bh) / 2f; }
        else { minY = viewH - bh; maxY = 0; }

        float nx = Math.max(minX, Math.min(maxX, tx));
        float ny = Math.max(minY, Math.min(maxY, ty));
        if (nx != tx || ny != ty) matrix.postTranslate(nx - tx, ny - ty);
        setImageMatrix(matrix);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        sgd.onTouchEvent(ev);
        gd.onTouchEvent(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                last.set(ev.getX(), ev.getY());
                dragging = true;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (dragging && ev.getPointerCount() == 1 && scale > minScale * 1.01f) {
                    float dx = ev.getX() - last.x;
                    float dy = ev.getY() - last.y;
                    matrix.postTranslate(dx, dy);
                    clamp();
                    last.set(ev.getX(), ev.getY());
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                break;
        }
        return true;
    }
}
