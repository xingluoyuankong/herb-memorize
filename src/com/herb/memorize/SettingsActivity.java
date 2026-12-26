package com.herb.memorize;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 语音设置：默认朗读内容点 + 音色选择（可试听） */
public class SettingsActivity extends Activity {

    private Tts tts;
    private Set<String> parts;
    private LinearLayout partList;
    private LinearLayout voiceList;
    private TextView voiceStatus;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        tts = Tts.get(this);
        store = Store.get(this);
        parts = tts.selectedParts();
        setContentView(build());
        renderPackRow();
        renderParts();
        renderShows();
        renderTypes();
        renderVoices();
        renderCloudSwitch();
        cloudInputs[0].setText(store.cloudBaseUrl());
        cloudInputs[1].setText(store.cloudApiKey());
        cloudInputs[2].setText(store.cloudModel());
        cloudInputs[3].setText(store.cloudVoice());
        refreshCheckin();
    }

    @Override
    protected void onPause() {
        saveAllCloudFields();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        tts.stopAll();
        super.onDestroy();
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        root.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 24));
        sv.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.text(this, "←", 22, Ui.PRIMARY, false);
        back.setPadding(0, 0, Ui.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back);
        top.addView(Ui.serif(this, "设置", 22, Ui.TEXT));
        root.addView(top);

        // ===== 积分 & 签到 =====
        LinearLayout c0 = Ui.card(this);
        c0.setLayoutParams(Ui.lpm(this));
        LinearLayout coinRow = new LinearLayout(this);
        coinRow.setOrientation(LinearLayout.HORIZONTAL);
        coinRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout coinLeft = new LinearLayout(this);
        coinLeft.setOrientation(LinearLayout.VERTICAL);
        coinLeft.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        coinVal = Ui.text(this, "🪙 " + store.coins() + " 积分", 24, Ui.PRIMARY, true);
        coinLeft.addView(coinVal);
        coinTip = Ui.text(this, "学习/答对/签到都能赚积分", 10, Ui.SUB, false);
        coinLeft.addView(coinTip);
        coinRow.addView(coinLeft);

        checkinBtn = Ui.button(this, "签到 +10", Ui.ACCENT, 0xFFFFFFFF);
        checkinBtn.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        checkinBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doCheckIn(); }
        });
        coinRow.addView(checkinBtn);
        c0.addView(coinRow);
        root.addView(c0);

        // ===== 默认播放内容 =====
        LinearLayout c1 = Ui.card(this);
        c1.setLayoutParams(Ui.lpm(this));
        c1.addView(Ui.text(this, "「朗读全部」播放的内容", 16, Ui.TEXT, true));
        c1.addView(Ui.text(this, "勾选后，点「▶ 朗读全部」将按此顺序依次朗读；单项 🔊 不受影响。",
                11, Ui.SUB, false));
        c1.addView(Ui.space(this, 6));
        partList = new LinearLayout(this);
        partList.setOrientation(LinearLayout.VERTICAL);
        c1.addView(partList);
        root.addView(c1);

        // ===== 背诵显示内容 =====
        LinearLayout c3 = Ui.card(this);
        c3.setLayoutParams(Ui.lpm(this));
        c3.addView(Ui.text(this, "背诵显示的内容", 16, Ui.TEXT, true));
        c3.addView(Ui.text(this, "控制学习详情页/药物详情显示哪些内容，不勾选的将隐藏。",
                11, Ui.SUB, false));
        c3.addView(Ui.space(this, 6));
        showList = new LinearLayout(this);
        showList.setOrientation(LinearLayout.VERTICAL);
        c3.addView(showList);
        root.addView(c3);

        // ===== 测验题型 =====
        LinearLayout c4 = Ui.card(this);
        c4.setLayoutParams(Ui.lpm(this));
        c4.addView(Ui.text(this, "测验题型", 16, Ui.TEXT, true));
        c4.addView(Ui.text(this, "学习/测验随机从勾选的题型中出题；多选题需选全才算对。",
                11, Ui.SUB, false));
        c4.addView(Ui.space(this, 6));
        typeList = new LinearLayout(this);
        typeList.setOrientation(LinearLayout.VERTICAL);
        c4.addView(typeList);
        root.addView(c4);

        // ===== 音色 =====
        LinearLayout c2 = Ui.card(this);
        c2.setLayoutParams(Ui.lpm(this));
        c2.addView(Ui.text(this, "音色", 16, Ui.TEXT, true));
        // 内置语音包开关
        packRow = new LinearLayout(this);
        packRow.setOrientation(LinearLayout.HORIZONTAL);
        packRow.setGravity(Gravity.CENTER_VERTICAL);
        packRow.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        packRow.setClickable(true);
        c2.addView(packRow);

        voiceStatus = Ui.text(this, "", 11, Ui.SUB, false);
        voiceStatus.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        c2.addView(voiceStatus);
        voiceList = new LinearLayout(this);
        voiceList.setOrientation(LinearLayout.VERTICAL);
        c2.addView(voiceList);
        root.addView(c2);

        // ===== 云端音色（OpenAI 兼容 /v1/audio/speech） =====
        LinearLayout c5 = Ui.card(this);
        c5.setLayoutParams(Ui.lpm(this));
        c5.addView(Ui.text(this, "云音色配音", 16, Ui.TEXT, true));
        c5.addView(Ui.text(this, "接入自己的音色模型：配一次，之后直接听本地录音。留空则仍用内置语音包。",
                11, Ui.SUB, false));
        c5.addView(Ui.space(this, 6));

        cloudSwitchRow = new LinearLayout(this);
        cloudSwitchRow.setOrientation(LinearLayout.HORIZONTAL);
        cloudSwitchRow.setGravity(Gravity.CENTER_VERTICAL);
        cloudSwitchRow.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        cloudSwitchRow.setClickable(true);
        c5.addView(cloudSwitchRow);

        c5.addView(cloudField("服务地址（/v1）", "https://你的域名/v1", 0));
        c5.addView(cloudField("API 密钥", "sk-...", 1));
        c5.addView(cloudField("模型名", "tts-union", 2));
        c5.addView(cloudField("音色 ID", "0001-晓晓", 3));

        LinearLayout cRow = new LinearLayout(this);
        cRow.setOrientation(LinearLayout.HORIZONTAL);
        cRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crlp.topMargin = Ui.dp(this, 8);
        cRow.setLayoutParams(crlp);

        TextView fetch = Ui.ghost(this, "获取音色列表", Ui.ACCENT);
        fetch.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        fetch.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { fetchCloudVoices(); }
        });
        cRow.addView(fetch);

        TextView pick = Ui.ghost(this, "选择音色", Ui.PRIMARY);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        plp.leftMargin = Ui.dp(this, 10);
        pick.setLayoutParams(plp);
        pick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showVoicePicker(); }
        });
        cRow.addView(pick);
        c5.addView(cRow);

        cloudStatus = Ui.text(this, "", 11, Ui.SUB, false);
        cloudStatus.setPadding(0, Ui.dp(this, 6), 0, 0);
        c5.addView(cloudStatus);
        root.addView(c5);

        return sv;
    }

    private LinearLayout cloudSwitchRow, cloudFieldsBox;
    private TextView cloudStatus;
    private EditText[] cloudInputs = new EditText[4];

    private LinearLayout cloudField(String label, String hint, final int idx) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        box.setLayoutParams(lp);

        box.addView(Ui.text(this, label, 12, Ui.SUB, false));
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(0xFFB9B0A5);
        et.setTextColor(Ui.TEXT);
        et.setTextSize(14);
        et.setSingleLine(true);
        if (idx == 1) et.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        else et.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        et.setBackground(Ui.roundStroke(0xFFFFFFFF, 10, Ui.LINE, this));
        et.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        box.addView(et);
        cloudInputs[idx] = et;

        et.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (!hasFocus) saveCloudField(idx);
            }
        });
        return box;
    }

    private void saveCloudField(int idx) {
        String v = cloudInputs[idx].getText().toString().trim();
        if (idx == 0) store.setCloudBaseUrl(v);
        else if (idx == 1) store.setCloudApiKey(v);
        else if (idx == 2) store.setCloudModel(v);
        else store.setCloudVoice(v);
    }

    private void saveAllCloudFields() {
        for (int i = 0; i < 4; i++) saveCloudField(i);
    }

    private void renderCloudSwitch() {
        final boolean on = tts.cloudPreferred();
        cloudSwitchRow.removeAllViews();
        cloudSwitchRow.setBackground(Ui.round(on ? 0x143F6E5A : 0x00000000, 10, this));
        TextView box = Ui.text(this, on ? "☑" : "☐", 18, on ? Ui.ACCENT : Ui.SUB, false);
        box.setPadding(0, 0, Ui.dp(this, 10), 0);
        cloudSwitchRow.addView(box);
        cloudSwitchRow.addView(Ui.text(this, "优先使用云音色（配过的直接播录音）", 14, on ? Ui.TEXT : Ui.SUB, true));
        cloudSwitchRow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tts.setCloudPreferred(!tts.cloudPreferred());
                renderCloudSwitch();
            }
        });
    }

    private void fetchCloudVoices() {
        saveAllCloudFields();
        cloudStatus.setText("正在拉取音色列表…");
        CloudTts.get().fetchVoices(store, new CloudTts.Cb() {
            public void done(final boolean ok, final String msg) {
                cloudStatus.setText(msg);
                if (ok) toast(msg);
            }
        });
    }

    private void showVoicePicker() {
        saveAllCloudFields();
        List<CloudTts.Voice> vs = CloudTts.get().cachedVoices(store);
        if (vs.isEmpty()) {
            toast("先点「获取音色列表」");
            return;
        }
        String[] labels = new String[vs.size()];
        String cur = store.cloudVoice();
        for (int i = 0; i < vs.size(); i++) {
            CloudTts.Voice v = vs.get(i);
            labels[i] = v.name + "（" + v.id + "）" + (v.id.equals(cur) ? " ✓" : "");
        }
        new android.app.AlertDialog.Builder(this).setTitle("选择音色")
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        CloudTts.Voice v = vs.get(w);
                        store.setCloudVoice(v.id);
                        cloudInputs[3].setText(v.id);
                        cloudStatus.setText("已选音色：" + v.name + "（" + v.id + "）");
                        toast("已选：" + v.name);
                    }
                }).show();
    }

    private void toast(String s) {
        try { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show(); } catch (Exception ignored) {}
    }

    private Store store;
    private LinearLayout showList, typeList, packRow;
    private TextView coinVal, coinTip, checkinBtn;

    private void renderPackRow() {
        final boolean on = tts.preferPack();
        packRow.removeAllViews();
        packRow.setBackground(Ui.round(on ? 0x143F6E5A : 0x00000000, 10, this));
        TextView box = Ui.text(this, on ? "☑" : "☐", 18, on ? Ui.ACCENT : Ui.SUB, false);
        box.setPadding(0, 0, Ui.dp(this, 10), 0);
        packRow.addView(box);
        packRow.addView(Ui.text(this, "优先播放内置语音包", 14, on ? Ui.TEXT : Ui.SUB, true));
        TextView hint = Ui.text(this, on ? "已开启" : "仅系统引擎", 10, on ? Ui.ACCENT : Ui.SUB, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        hint.setGravity(Gravity.END);
        hint.setLayoutParams(hlp);
        packRow.addView(hint);
        packRow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tts.setPreferPack(!tts.preferPack());
                renderPackRow();
            }
        });
    }

    private void doCheckIn() {
        int r = store.checkIn();
        if (r < 0) {
            coinTip.setText("今天已签到，明天再来～");
            return;
        }
        coinVal.setText("🪙 " + store.coins() + " 积分");
        coinTip.setText("签到成功 +" + r + " 积分！");
        checkinBtn.setText("已签到");
        checkinBtn.setBackground(Ui.round(0xFFCCCCCC, 14, this));
        checkinBtn.setClickable(false);
        tts.preview("签到成功，获得" + r + "积分");
    }

    private void refreshCheckin() {
        if (store.checkedInToday()) {
            checkinBtn.setText("已签到");
            checkinBtn.setBackground(Ui.round(0xFFCCCCCC, 14, this));
            checkinBtn.setClickable(false);
        }
    }

    // ---------- 内容点勾选 ----------

    private void renderParts() {
        partList.removeAllViews();
        for (final String name : Tts.ALL_PARTS) {
            final boolean on = parts.contains(name);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            row.setBackground(Ui.round(on ? 0x143F6E5A : 0x00000000, 10, this));
            row.setClickable(true);

            TextView box = Ui.text(this, on ? "☑" : "☐", 18, on ? Ui.ACCENT : Ui.SUB, false);
            box.setPadding(0, 0, Ui.dp(this, 10), 0);
            row.addView(box);
            row.addView(Ui.text(this, name, 15, on ? Ui.TEXT : Ui.SUB, false));

            TextView hint = Ui.text(this, on ? "播放" : "跳过", 10, on ? Ui.ACCENT : Ui.SUB, false);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            hint.setGravity(Gravity.END);
            hint.setLayoutParams(hlp);
            row.addView(hint);

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (parts.contains(name)) {
                        // 至少保留一个
                        if (parts.size() == 1) return;
                        parts.remove(name);
                    } else {
                        parts.add(name);
                    }
                    tts.setSelectedParts(parts);
                    renderParts();
                }
            });
            partList.addView(row);
        }
    }

    // ---------- 背诵显示内容勾选 ----------

    private void renderShows() {
        java.util.Set<String> show = store.showParts();
        showList.removeAllViews();
        for (final String name : Store.ALL_SHOW) {
            final boolean on = show.contains(name);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            row.setBackground(Ui.round(on ? 0x143F6E5A : 0x00000000, 10, this));
            row.setClickable(true);

            TextView box = Ui.text(this, on ? "☑" : "☐", 18, on ? Ui.ACCENT : Ui.SUB, false);
            box.setPadding(0, 0, Ui.dp(this, 10), 0);
            row.addView(box);
            row.addView(Ui.text(this, name, 15, on ? Ui.TEXT : Ui.SUB, false));

            TextView hint = Ui.text(this, on ? "显示" : "隐藏", 10, on ? Ui.ACCENT : Ui.SUB, false);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            hint.setGravity(Gravity.END);
            hint.setLayoutParams(hlp);
            row.addView(hint);

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    java.util.Set<String> cur = store.showParts();
                    if (on) {
                        if (cur.size() <= 1) return;     // 至少显示一项
                        cur.remove(name);
                    } else {
                        cur.add(name);
                    }
                    store.setShowParts(cur);
                    renderShows();
                }
            });
            showList.addView(row);
        }
    }

    // ---------- 测验题型勾选 ----------

    private void renderTypes() {
        java.util.Set<String> on = store.questionTypes();
        typeList.removeAllViews();
        for (final String[] t : QuizGen.TYPES) {
            final String id = t[0];
            final boolean selected = on.contains(id);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            row.setBackground(Ui.round(selected ? 0x143F6E5A : 0x00000000, 10, this));
            row.setClickable(true);

            TextView box = Ui.text(this, selected ? "☑" : "☐", 18,
                    selected ? Ui.ACCENT : Ui.SUB, false);
            box.setPadding(0, 0, Ui.dp(this, 10), 0);
            row.addView(box);
            row.addView(Ui.text(this, t[1], 15, selected ? Ui.TEXT : Ui.SUB, false));

            TextView hint = Ui.text(this, selected ? "出题" : "停用", 10,
                    selected ? Ui.ACCENT : Ui.SUB, false);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            hint.setGravity(Gravity.END);
            hint.setLayoutParams(hlp);
            row.addView(hint);

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    java.util.Set<String> cur = store.questionTypes();
                    if (selected) {
                        if (cur.size() <= 1) return;     // 至少保留一种题型
                        cur.remove(id);
                    } else {
                        cur.add(id);
                    }
                    store.setQuestionTypes(cur);
                    renderTypes();
                }
            });
            typeList.addView(row);
        }
    }

    // ---------- 音色 ----------

    private void renderVoices() {
        voiceList.removeAllViews();
        int real = tts.chineseVoices().size();
        voiceStatus.setText("内置语音包为固定音色；下面的音色只对语音包没有的内容生效"
                + (real > 0 ? " · 系统 " + real + " 个音色" : ""));
        String cur = tts.selectedPreset();

        for (final String[] ps : Tts.PRESETS) {
            addPresetRow(ps[0], ps[0].equals(cur));
        }

        // 系统音色（真实 voice）折叠区
        List<android.speech.tts.Voice> voices = tts.chineseVoices();
        if (!voices.isEmpty()) {
            TextView sysTitle = Ui.text(this, "—— 系统音色（原始声音）——", 11, Ui.SUB, false);
            sysTitle.setGravity(Gravity.CENTER);
            sysTitle.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            voiceList.addView(sysTitle);
            String curV = tts.selectedVoice() == null ? "" : tts.selectedVoice().getName();
            addVoiceRow(null, "不用系统音色（跟随上方预设）", curV.isEmpty());
            for (final android.speech.tts.Voice v : voices) {
                addVoiceRow(v.getName(), voiceLabel(v), v.getName().equals(curV));
            }
        }
    }

    private String voiceLabel(android.speech.tts.Voice v) {
        java.util.Locale loc = v.getLocale();
        String tag = loc == null ? "" : ("(" + loc.getLanguage() + (loc.getCountry().length() > 0 ? "-" + loc.getCountry() : "") + ")");
        String q = v.getQuality() == android.speech.tts.Voice.QUALITY_HIGH ? " · 高清"
                : v.getQuality() == android.speech.tts.Voice.QUALITY_VERY_HIGH ? " · 超清" : "";
        return v.getName() + tag + q;
    }

    private void addPresetRow(final String presetName, boolean selected) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        row.setBackground(Ui.round(selected ? 0x148A5A3B : 0x00000000, 10, this));
        row.setClickable(true);

        TextView mark = Ui.text(this, selected ? "◉" : "○", 16, selected ? Ui.PRIMARY : Ui.SUB, false);
        mark.setPadding(0, 0, Ui.dp(this, 10), 0);
        row.addView(mark);

        TextView name = Ui.text(this, presetName, 15, selected ? Ui.TEXT : Ui.SUB, selected);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(name);

        TextView tryBtn = Ui.text(this, "试听", 12, Ui.ACCENT, true);
        tryBtn.setBackground(Ui.roundStroke(0x00000000, 8, Ui.ACCENT, this));
        tryBtn.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        tryBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                // 试听：临时切到该预设，播完恢复
                final String backup = tts.selectedPreset();
                tts.selectPreset(presetName);
                tts.preview(presetName + "。桂枝，味辛甘，性温。发汗解肌，温通经脉。");
                v.postDelayed(new Runnable() {
                    public void run() {
                        if (!presetName.equals(tts.selectedPreset())) return;
                        tts.selectPreset(backup);
                    }
                }, 4000);
            }
        });
        row.addView(tryBtn);

        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tts.selectPreset(presetName);
                renderVoices();
            }
        });
        voiceList.addView(row);
    }

    private void addVoiceRow(final String voiceName, String label, boolean selected) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        row.setBackground(Ui.round(selected ? 0x148A5A3B : 0x00000000, 10, this));
        row.setClickable(true);

        TextView mark = Ui.text(this, selected ? "◉" : "○", 16, selected ? Ui.PRIMARY : Ui.SUB, false);
        mark.setPadding(0, 0, Ui.dp(this, 10), 0);
        row.addView(mark);

        TextView name = Ui.text(this, label, 13, selected ? Ui.TEXT : Ui.SUB, selected);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(name);

        TextView tryBtn = Ui.text(this, "试听", 12, Ui.ACCENT, true);
        tryBtn.setBackground(Ui.roundStroke(0x00000000, 8, Ui.ACCENT, this));
        tryBtn.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
        tryBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tts.selectVoice(voiceName);
                tts.preview("桂枝，味辛甘，性温。发汗解肌，温通经脉。");
            }
        });
        row.addView(tryBtn);

        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                tts.selectVoice(voiceName);
                renderVoices();
            }
        });
        voiceList.addView(row);
    }

    private void postRetryVoices() {
        voiceStatus.setText("语音引擎启动中…");
        voiceList.postDelayed(new Runnable() {
            public void run() {
                if (tts.engineReady()) renderVoices();
                else postRetryVoices();
            }
        }, 600);
    }
}
