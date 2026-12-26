package com.herb.memorize;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 背书：导入任意文档（txt / md / docx / pdf / epub）→ 提取文字分段 →
 * 选段 / 选页 / 指定段落范围 → 用音色模型配音 → 直接播放或导出音频文件。
 */
public class DocActivity extends Activity {

    private static final int REQ_PICK = 1001;

    private Store store;
    private Tts tts;

    private LinearLayout root;
    private ScrollView sv;

    private Doc doc;                 // null = 文档列表模式
    private boolean[] sel;
    private final List<TextView> paraViews = new ArrayList<>();
    private final List<LinearLayout> paraRows = new ArrayList<>();
    private final List<View> pageBars = new ArrayList<>();
    private final List<Integer> pageBarPages = new ArrayList<>();

    private TextView statusTv;
    private TextView selInfoTv;
    private boolean voicing = false;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.get(this);
        tts = Tts.get(this);
        try { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getApplicationContext()); } catch (Throwable ignored) {}
        String openId = getIntent().getStringExtra("docId");
        if (openId != null && openId.length() > 0) {
            Doc d = DocStore.load(this, openId);
            if (d != null) { doc = d; openDoc(d); return; }
        }
        showList();
    }

    @Override
    protected void onDestroy() {
        tts.stopAll();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ================= 列表模式 =================

    private void showList() {
        doc = null;
        paraViews.clear();
        paraRows.clear();
        pageBars.clear();
        pageBarPages.clear();

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        outer.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 24));

        outer.addView(topBar("背书 · 文档配音"));

        TextView tip = Ui.text(this, "导入课本、讲义、笔记（txt / md / docx / pdf / epub），自动分段；选段后用「设置 → 云端音色」合成的音色配音，配完直接听录音。",
                12, Ui.SUB, false);
        tip.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 14));
        outer.addView(tip);

        TextView imp = Ui.button(this, "＋ 导入文档", Ui.PRIMARY, 0xFFFFFFFF);
        imp.setLayoutParams(Ui.lpm(this));
        imp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickDoc(); }
        });
        outer.addView(imp);

        TextView manual = Ui.ghost(this, "✎ 手动输入一段文字配音", Ui.ACCENT);
        manual.setLayoutParams(Ui.lpm(this));
        manual.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { manualInput(); }
        });
        outer.addView(manual);

        List<Doc> docs = DocStore.listMeta(this);
        if (docs.isEmpty()) {
            TextView empty = Ui.text(this, "还没有导入文档。点上面按钮从手机里选一个文件。\n\n（扫描版图片 PDF 提不出文字，需要文字版 PDF）",
                    12, Ui.SUB, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 30), 0, 0);
            outer.addView(empty);
        } else {
            outer.addView(Ui.sectionTitle(this, "已导入文档（点开选段配音）"));
        }

        for (int i = docs.size() - 1; i >= 0; i--) {
            final Doc meta = docs.get(i);
            LinearLayout card = Ui.card(this);
            card.setLayoutParams(Ui.lpm(this));

            TextView name = Ui.text(this, meta.name, 16, Ui.TEXT, true);
            name.setMaxLines(2);
            card.addView(name);

            int voiced = DocStore.voicedCount(this, meta.id);
            TextView info = Ui.text(this, meta.count + " 段 · 已配音 " + voiced + " 段",
                    11, voiced > 0 ? Ui.ACCENT : Ui.SUB, false);
            info.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(info);

            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Doc d = DocStore.load(DocActivity.this, meta.id);
                    if (d == null) { toast("文档已不存在"); showList(); return; }
                    openDoc(d);
                }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    confirmDelete(meta);
                    return true;
                }
            });
            outer.addView(card);
        }

        TextView foot = Ui.text(this, "长按文档可删除（同时删掉它的配音）", 10, Ui.SUB, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 12), 0, 0);
        outer.addView(foot);

        sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        sv.addView(outer);
        setContentView(sv);
    }

    /** 手动输入一段文字 → 直接生成可直接配音的文档 */
    private void manualInput() {
        final EditText et = new EditText(this);
        et.setHint("粘贴或输入要背诵的文字");
        et.setTextSize(15);
        et.setTextColor(Ui.TEXT);
        et.setHintTextColor(0xFFB9B0A5);
        et.setMinLines(4);
        et.setMaxLines(10);
        et.setBackground(Ui.roundStroke(0xFFFFFFFF, 10, Ui.LINE, this));
        int p = Ui.dp(this, 12);
        et.setPadding(p, p, p, p);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        box.addView(et);
        new AlertDialog.Builder(this).setTitle("输入文字")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("生成文档", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        String raw = et.getText().toString().trim();
                        if (raw.length() == 0) { toast("没有输入文字"); return; }
                        Doc doc = new Doc();
                        doc.id = "manual" + System.currentTimeMillis();
                        String head = raw.replaceAll("\\s+", " ");
                        doc.name = head.length() > 14 ? head.substring(0, 14) + "…" : head;
                        String[] paras = raw.split("\n\\s*\n");
                        int page = 1;
                        for (String pp : paras) {
                            String t = pp.replaceAll("[ \\t]+", " ").trim();
                            if (t.length() == 0) continue;
                            if (t.length() > 400) {
                                for (String ch : splitManual(t, 300)) {
                                    doc.text.add(ch); doc.page.add(page);
                                }
                            } else {
                                doc.text.add(t); doc.page.add(page);
                            }
                            page++;
                        }
                        if (doc.text.isEmpty()) { toast("没有可用文字"); return; }
                        DocStore.save(DocActivity.this, doc);
                        toast("已生成「" + doc.name + "」：" + doc.text.size() + " 段");
                        openDoc(doc);
                    }
                }).show();
    }

    private java.util.List<String> splitManual(String s, int max) {
        java.util.List<String> out = new java.util.ArrayList<>();
        int st = 0;
        while (st < s.length()) {
            int end = Math.min(s.length(), st + max);
            String part = s.substring(st, end).trim();
            if (part.length() > 0) out.add(part);
            st = end;
        }
        return out;
    }

    private void pickDoc() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/plain", "text/markdown", "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/epub+zip", "application/octet-stream"
        });
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            toast("无法打开文件选择器：" + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        String name = queryName(uri);
        toast("正在解析文档…");
        new Thread(new Runnable() {
            public void run() {
                final DocParser.Result r = DocParser.parse(DocActivity.this, uri, name);
                ui.post(new Runnable() {
                    public void run() {
                        if (r.error != null || r.doc == null) {
                            toast(r.error == null ? "解析失败" : r.error);
                            return;
                        }
                        DocStore.save(DocActivity.this, r.doc);
                        toast("已导入：" + r.doc.name + "（" + r.doc.size() + " 段）");
                        openDoc(r.doc);
                    }
                });
            }
        }).start();
    }

    private String queryName(Uri uri) {
        String name = null;
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Exception ignored) {}
        finally { if (c != null) c.close(); }
        if (name == null || name.length() == 0) {
            String path = uri.getPath();
            if (path != null) {
                int i = path.lastIndexOf('/');
                name = i >= 0 ? path.substring(i + 1) : path;
            }
        }
        return name == null ? "未命名文档" : name;
    }

    private void confirmDelete(final Doc meta) {
        new AlertDialog.Builder(this)
                .setTitle("删除文档")
                .setMessage("删除「" + meta.name + "」以及它的全部配音？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        DocStore.delete(DocActivity.this, meta.id);
                        showList();
                    }
                }).show();
    }

    // ================= 文档详情 =================

    private void openDoc(Doc d) {
        doc = d;
        sel = new boolean[d.size()];
        paraViews.clear();
        paraRows.clear();
        pageBars.clear();
        pageBarPages.clear();

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.BG);
        int p = Ui.dp(this, 20);
        outer.setPadding(p, Ui.dp(this, 16), p, Ui.dp(this, 24));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 12), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (voicing) toast("正在配音，请稍候…"); else showList();
            }
        });
        top.addView(back);

        TextView title = Ui.text(this, doc.name, 18, Ui.TEXT, true);
        title.setMaxLines(1);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(title);
        outer.addView(top);

        selInfoTv = Ui.text(this, "", 12, Ui.ACCENT, true);
        selInfoTv.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        outer.addView(selInfoTv);

        statusTv = Ui.text(this, "", 11, Ui.SUB, false);
        statusTv.setPadding(0, 0, 0, Ui.dp(this, 8));
        outer.addView(statusTv);

        // 操作按钮
        LinearLayout b1 = new LinearLayout(this);
        b1.setOrientation(LinearLayout.HORIZONTAL);
        b1.setLayoutParams(Ui.lpm(this));
        b1.addView(btnHalf("配音所选", Ui.PRIMARY, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { voiceSelected(); }
        }, 0));
        b1.addView(btnHalf("播放所选", Ui.ACCENT, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { playSelected(); }
        }, 12));
        outer.addView(b1);

        LinearLayout b2 = new LinearLayout(this);
        b2.setOrientation(LinearLayout.HORIZONTAL);
        b2.setLayoutParams(Ui.lpm(this));
        b2.addView(btnHalf("全选", Ui.SUB, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { selectAll(true); }
        }, 0));
        b2.addView(btnHalf("清空选择", Ui.SUB, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { selectAll(false); }
        }, 12));
        outer.addView(b2);

        LinearLayout b3 = new LinearLayout(this);
        b3.setOrientation(LinearLayout.HORIZONTAL);
        b3.setLayoutParams(Ui.lpm(this));
        b3.addView(btnHalf("按页选择", Ui.GOLD, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { pickPage(); }
        }, 0));
        b3.addView(btnHalf("按段选范围", Ui.GOLD, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { pickRange(); }
        }, 12));
        outer.addView(b3);

        LinearLayout b4 = new LinearLayout(this);
        b4.setOrientation(LinearLayout.HORIZONTAL);
        b4.setLayoutParams(Ui.lpm(this));
        b4.addView(btnHalf("整篇配音", Ui.PRIMARY_DARK, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { selectAll(true); voiceSelected(); }
        }, 0));
        b4.addView(btnHalf("导出配音", Ui.ACCENT, 0xFFFFFFFF, new View.OnClickListener() {
            public void onClick(View v) { exportAudio(); }
        }, 12));
        outer.addView(b4);

        // 段落列表
        outer.addView(Ui.sectionTitle(this, "点段落可勾选；🔊 配好音的直接听"));
        int lastPage = -1;
        for (int i = 0; i < doc.size(); i++) {
            final int idx = i;
            int pg = doc.page.get(i);
            if (pg != lastPage) {
                lastPage = pg;
                LinearLayout bar = new LinearLayout(this);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                bar.setGravity(Gravity.CENTER_VERTICAL);
                bar.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
                TextView chip = Ui.chip(this, "第 " + pg + " 页", Ui.PRIMARY, 0x228A5A3B);
                bar.addView(chip);
                TextView pgTip = Ui.text(this, "　点这里选中本页", 10, Ui.SUB, false);
                pgTip.setPadding(0, 0, 0, 0);
                bar.addView(pgTip);
                bar.setClickable(true);
                final int pageNo = pg;
                bar.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { selectPage(pageNo); }
                });
                pageBars.add(bar);
                pageBarPages.add(pg);
                outer.addView(bar);
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
            row.setBackground(Ui.round(sel[i] ? 0x223F6E5A : 0xFFFFFFFF, 12, this));

            final TextView box = Ui.text(this, sel[i] ? "☑" : "☐", 17, sel[i] ? Ui.ACCENT : Ui.SUB, false);
            box.setPadding(0, 0, Ui.dp(this, 8), 0);
            row.addView(box);

            TextView tv = Ui.text(this, (idx + 1) + ". " + doc.text.get(i), 14, Ui.TEXT, false);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(tv);
            paraViews.add(tv);

            final TextView sp = Ui.text(this, DocStore.hasAudio(this, doc.id, i) ? "🔊" : "🎙", 16,
                    DocStore.hasAudio(this, doc.id, i) ? Ui.ACCENT : Ui.SUB, false);
            sp.setPadding(Ui.dp(this, 8), 0, 0, 0);
            sp.setClickable(true);
            sp.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    File f = DocStore.audioFile(DocActivity.this, doc.id, idx);
                    if (f.exists() && f.length() > 800) {
                        tts.playFileNow(f);
                    } else {
                        voiceOne(idx);
                    }
                }
            });
            row.addView(sp);

            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    sel[idx] = !sel[idx];
                    refreshRow(idx);
                    refreshSelInfo();
                }
            });

            paraRows.add(row);
            outer.addView(row);
        }

        sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        sv.addView(outer);
        setContentView(sv);
        refreshSelInfo();
    }

    private TextView btnHalf(String label, int bg, int fg, View.OnClickListener l, int leftMarginDp) {
        TextView t = Ui.button(this, label, bg, fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        if (leftMarginDp > 0) lp.leftMargin = Ui.dp(this, leftMarginDp);
        t.setLayoutParams(lp);
        t.setTextSize(14);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        t.setOnClickListener(l);
        return t;
    }

    private LinearLayout topBar(String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 12), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        row.addView(back);
        row.addView(Ui.serif(this, title, 22, Ui.PRIMARY));
        return row;
    }

    // ================= 选择 =================

    private void refreshRow(int i) {
        LinearLayout row = paraRows.get(i);
        row.setBackground(Ui.round(sel[i] ? 0x223F6E5A : 0xFFFFFFFF, 12, this));
        ((TextView) row.getChildAt(0)).setText(sel[i] ? "☑" : "☐");
        ((TextView) row.getChildAt(0)).setTextColor(sel[i] ? Ui.ACCENT : Ui.SUB);
    }

    private void refreshSelInfo() {
        if (doc == null) return;
        int n = 0;
        for (boolean s : sel) if (s) n++;
        int voiced = DocStore.voicedCount(this, doc.id);
        selInfoTv.setText("共 " + doc.size() + " 段 · 已配音 " + voiced + " 段 · 已选 " + n + " 段");
        for (int i = 0; i < paraRows.size(); i++) {
            TextView sp = (TextView) paraRows.get(i).getChildAt(2);
            boolean has = DocStore.hasAudio(this, doc.id, i);
            sp.setText(has ? "🔊" : "🎙");
            sp.setTextColor(has ? Ui.ACCENT : Ui.SUB);
        }
    }

    private void selectAll(boolean on) {
        if (sel == null) return;
        for (int i = 0; i < sel.length; i++) sel[i] = on;
        for (int i = 0; i < paraRows.size(); i++) refreshRow(i);
        refreshSelInfo();
    }

    private void selectPage(int page) {
        for (int i = 0; i < sel.length; i++) sel[i] = doc.page.get(i) == page;
        for (int i = 0; i < paraRows.size(); i++) refreshRow(i);
        refreshSelInfo();
        toast("已选中第 " + page + " 页");
    }

    private void pickPage() {
        int max = doc.maxPage();
        String[] opts = new String[max];
        for (int i = 0; i < max; i++) opts[i] = "第 " + (i + 1) + " 页";
        new AlertDialog.Builder(this).setTitle("选择一页（整页文字）")
                .setItems(opts, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        selectPage(w + 1);
                    }
                }).show();
    }

    private void pickRange() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);

        box.addView(Ui.text(this, "从第几段到第几段（含两端，1 ~ " + doc.size() + "）", 12, Ui.SUB, false));

        final EditText from = new EditText(this);
        from.setHint("起始段，如 3");
        from.setInputType(InputType.TYPE_CLASS_NUMBER);
        from.setTextSize(15);
        box.addView(from);

        final EditText to = new EditText(this);
        to.setHint("结束段，如 8（留空 = 只选起始段）");
        to.setInputType(InputType.TYPE_CLASS_NUMBER);
        to.setTextSize(15);
        box.addView(to);

        new AlertDialog.Builder(this).setTitle("指定段落范围")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("选中", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        int a, b;
                        try { a = Integer.parseInt(from.getText().toString().trim()); } catch (Exception e) { a = 1; }
                        try { b = Integer.parseInt(to.getText().toString().trim()); } catch (Exception e) { b = a; }
                        if (a > b) { int t = a; a = b; b = t; }
                        a = Math.max(1, Math.min(doc.size(), a));
                        b = Math.max(1, Math.min(doc.size(), b));
                        for (int i = 0; i < sel.length; i++) sel[i] = (i + 1 >= a && i + 1 <= b);
                        for (int i = 0; i < paraRows.size(); i++) refreshRow(i);
                        refreshSelInfo();
                        toast("已选中第 " + a + " ~ " + b + " 段");
                    }
                }).show();
    }

    // ================= 配音 =================

    private void voiceOne(int idx) {
        if (voicing) return;
        if (!commCheck()) return;
        File out = DocStore.audioFile(this, doc.id, idx);
        voicing = true;
        statusTv.setText("正在配音第 " + (idx + 1) + " 段…");
        tts.synthBatch(store, java.util.Collections.singletonList(doc.text.get(idx)),
                java.util.Collections.singletonList(out),
                new CloudTts.Cb() {
                    public void done(boolean ok, String msg) {
                        refreshSelInfo();
                    }
                },
                new CloudTts.Cb() {
                    public void done(boolean ok, String msg) {
                        voicing = false;
                        statusTv.setText(ok ? "配音完成，点 🔉 试听" : "配音失败：" + msg);
                        refreshSelInfo();
                    }
                });
    }

    private void voiceSelected() {
        if (voicing) { toast("正在配音中…"); return; }
        if (!commCheck()) return;
        final List<String> texts = new ArrayList<>();
        final List<File> outs = new ArrayList<>();
        for (int i = 0; i < sel.length; i++) {
            if (!sel[i]) continue;
            File f = DocStore.audioFile(this, doc.id, i);
            if (f.exists() && f.length() > 800) continue;
            texts.add(doc.text.get(i));
            outs.add(f);
        }
        if (texts.isEmpty()) {
            toast("所选段落都已配过音了，点 🔊 直接听");
            return;
        }
        voicing = true;
        final int total = texts.size();
        statusTv.setText("配音中 0/" + total + "…");
        final int[] done = {0};
        tts.synthBatch(store, texts, outs,
                new CloudTts.Cb() {
                    public void done(boolean ok, String msg) {
                        done[0]++;
                        statusTv.setText("配音中 " + done[0] + "/" + total + "…");
                    }
                },
                new CloudTts.Cb() {
                    public void done(boolean ok, String msg) {
                        voicing = false;
                        statusTv.setText("配音结束：" + msg);
                        refreshSelInfo();
                    }
                });
    }

    private boolean commCheck() {
        if (store.cloudBaseUrl().length() == 0 || store.cloudApiKey().length() == 0
                || store.cloudVoice().length() == 0) {
            toast("请先到「设置 → 云音色配音」填好地址 / 密钥 / 音色");
            return false;
        }
        return true;
    }

    // ================= 播放 / 导出 =================

    private void playSelected() {
        List<File> files = new ArrayList<>();
        for (int i = 0; i < sel.length; i++) {
            if (!sel[i]) continue;
            File f = DocStore.audioFile(this, doc.id, i);
            if (f.exists() && f.length() > 800) files.add(f);
        }
        if (files.isEmpty()) {
            toast("所选段落还没配音，先点「配音所选」");
            return;
        }
        tts.playFiles(files);
        statusTv.setText("正在播放所选 " + files.size() + " 段");
    }

    private void exportAudio() {
        new Thread(new Runnable() {
            public void run() {
                int ok = 0, fail = 0;
                String folder = "Download/记一记配音/" + doc.name.replaceAll("[\\\\/:*?\"<>|]", "_") + "/";
                File tmpMerge = new File(getCacheDir(), "merge_" + doc.id + ".mp3");
                try (OutputStream merge = new java.io.FileOutputStream(tmpMerge)) {
                    boolean any = false;
                    for (int i = 0; i < doc.size(); i++) {
                        File f = DocStore.audioFile(DocActivity.this, doc.id, i);
                        if (!f.exists() || f.length() <= 800) continue;
                        String fn = String.format("%04d.mp3", i + 1);
                        try {
                            ContentValues cv = new ContentValues();
                            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fn);
                            cv.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg");
                            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, folder);
                            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                            if (uri == null) { fail++; continue; }
                            try (FileInputStream in = new FileInputStream(f);
                                 OutputStream os = getContentResolver().openOutputStream(uri)) {
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                            }
                            ok++;
                        } catch (Exception e) {
                            fail++;
                        }
                        // 合并全文
                        try (FileInputStream in = new FileInputStream(f)) {
                            byte[] buf = new byte[16384];
                            int n;
                            while ((n = in.read(buf)) > 0) merge.write(buf, 0, n);
                            any = true;
                        } catch (Exception ignored) {}
                    }
                    if (any && tmpMerge.length() > 800) {
                        try {
                            ContentValues cv = new ContentValues();
                            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, "全文合集.mp3");
                            cv.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mpeg");
                            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, folder);
                            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                            if (uri != null) {
                                try (FileInputStream in = new FileInputStream(tmpMerge);
                                     OutputStream os = getContentResolver().openOutputStream(uri)) {
                                    byte[] buf = new byte[16384];
                                    int n;
                                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                } catch (Exception ignored) {}
                tmpMerge.delete();
                final int fOk = ok, fFail = fail;
                ui.post(new Runnable() {
                    public void run() {
                        if (fOk == 0) toast("没有可导出的配音，先配音再导出");
                        else toast("已导出 " + fOk + " 段到 手机存储/Download/记一记配音/"
                                + doc.name.replaceAll("[\\\\/:*?\"<>|]", "_") + "/"
                                + (fFail > 0 ? "（失败 " + fFail + "）" : ""));
                    }
                });
            }
        }).start();
    }

    private void toast(String s) {
        try { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); } catch (Exception ignored) {}
    }
}
