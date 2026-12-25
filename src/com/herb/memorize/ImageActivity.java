package com.herb.memorize;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;

/** 药物图片查看（按需打开，不强制） */
public class ImageActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String path = getIntent().getStringExtra("image");
        String title = getIntent().getStringExtra("title");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF1C1916);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 18));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, 0xFFF2EADF, false);
        back.setPadding(0, 0, Ui.dp(this, 12), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);

        TextView t = Ui.serif(this, title == null ? "" : title, 20, 0xFFF2EADF);
        top.addView(t);
        root.addView(top);

        TextView hint = Ui.text(this, "图片来源：公开图库 · 仅供识别参考，以实物与教材为准", 10, 0xFF9A9086, false);
        hint.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 10));
        root.addView(hint);

        // 可缩放图片区（双指捏合 / 双击放大，不再用 ScrollView 固定视图）
        ZoomImageView zoom = new ZoomImageView(this);
        zoom.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        Bitmap bmp = null;
        try {
            if (path != null && path.length() > 0) {
                InputStream in = getAssets().open(path);
                bmp = BitmapFactory.decodeStream(in);
                in.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (bmp != null) {
            zoom.setBitmap(bmp);
            root.addView(zoom);
            TextView tip = Ui.text(this, "双指捏合缩放 · 双击放大/还原 · 单指拖动", 11, 0xFFB8AC9E, false);
            tip.setGravity(Gravity.CENTER);
            tip.setPadding(0, Ui.dp(this, 6), 0, 0);
            root.addView(tip);
        } else {
            TextView miss = Ui.text(this, "暂无图片", 15, 0xFF9A9086, false);
            miss.setGravity(Gravity.CENTER);
            miss.setPadding(0, Ui.dp(this, 80), 0, 0);
            root.addView(miss);
        }

        setContentView(root);
    }
}
