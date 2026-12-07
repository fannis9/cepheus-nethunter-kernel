package com.nhlocale.hidkbd;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 横屏全键位键盘：震动 + 按下变色 + 组合键 + 功能键配色 */
public class KbdActivity extends Activity {
    private TextView status, btnShift, btnCtrl, btnAlt, btnCaps;
    private int shift = 0, ctrl = 0, alt = 0, caps = 0;
    private Vibrator vib;

    // 配色
    private static final int C_BG   = 0xFF0E1218;
    private static final int C_NUM  = 0xFF1B2331;   // 数字
    private static final int C_LET  = 0xFF262F3D;   // 字母
    private static final int C_SYM  = 0xFF2B3546;   // 符号
    private static final int C_MOD  = 0xFF3A2F55;   // 修饰键（紫）
    private static final int C_MOD_ON = 0xFF7C5CFF; // 修饰键激活
    private static final int C_ENT  = 0xFF2F6FEB;   // Enter（蓝）
    private static final int C_DEL  = 0xFF7A3B3B;   // 退格（暗红）
    private static final int C_ESC  = 0xFF8A5A1E;   // Esc（琥珀）
    private static final int C_COMBO= 0xFF1F5C4D;   // 组合键（青绿）
    private static final int C_QUIT = 0xFFC24B4B;   // 退出（红）
    private static final int C_TXT  = 0xFFE6EDF3;
    private static final int C_ACC  = 0xFFFFFFFF;

    private static final Object[][] ROW1 = {
            {"1",0x1e,0},{"2",0x1f,0},{"3",0x20,0},{"4",0x21,0},{"5",0x22,0},
            {"6",0x23,0},{"7",0x24,0},{"8",0x25,0},{"9",0x26,0},{"0",0x27,0},
            {"-",0x2d,0},{"=",0x2e,0}};
    private static final Object[][] ROW2 = {
            {"q",0x14,0},{"w",0x1a,0},{"e",0x08,0},{"r",0x15,0},{"t",0x17,0},
            {"y",0x1c,0},{"u",0x18,0},{"i",0x0c,0},{"o",0x12,0},{"p",0x13,0},
            {"[",0x2f,0},{"]",0x30,0},{"\\",0x31,0}};
    private static final Object[][] ROW3 = {
            {"a",0x04,0},{"s",0x16,0},{"d",0x07,0},{"f",0x09,0},{"g",0x0a,0},
            {"h",0x0b,0},{"j",0x0d,0},{"k",0x0e,0},{"l",0x0f,0},
            {";",0x33,0},{"'",0x34,0}};
    private static final Object[][] ROW4 = {
            {"z",0x1d,0},{"x",0x1b,0},{"c",0x06,0},{"v",0x19,0},{"b",0x05,0},
            {"n",0x11,0},{"m",0x10,0},{",",0x36,0},{".",0x37,0},{"/",0x38,0}};

    /** 组合键：label, modifier, keycode */
    private static final Object[][] COMBOS = {
            {"Ctrl+C", Hid.MOD_CTRL, 0x06},
            {"Ctrl+V", Hid.MOD_CTRL, 0x19},
            {"Ctrl+X", Hid.MOD_CTRL, 0x1b},
            {"Ctrl+Z", Hid.MOD_CTRL, 0x1d},
            {"Ctrl+A", Hid.MOD_CTRL, 0x04},
            {"Ctrl+S", Hid.MOD_CTRL, 0x16},
            {"Ctrl+F", Hid.MOD_CTRL, 0x09},
            {"Alt+Tab", Hid.MOD_ALT, 0x2b},
            {"Win+R", Hid.MOD_GUI, 0x15},
            {"C+S+Esc", Hid.MOD_CTRL | Hid.MOD_SHIFT, 0x29}};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        int p = dp(4);
        root.setPadding(p, p, p, p);

        status = new TextView(this);
        status.setTextColor(0xFF7EE787);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        status.setGravity(Gravity.CENTER);
        status.setText("正在初始化…");
        root.addView(status, new LinearLayout.LayoutParams(-1, dp(18)));

        LinearLayout r1 = row(root, 1f), r2 = row(root, 1f), r3 = row(root, 1f),
                     r4 = row(root, 1f), r5 = row(root, 1f), r6 = row(root, 0.85f);

        for (Object[] k : ROW1) addKey(r1, (String) k[0], (Integer) k[1], C_NUM, 1f, 0);
        addKey(r1, "⌫", 0x2a, C_DEL, 1.4f, 0);

        addKey(r2, "Tab", 0x2b, C_SYM, 1.3f, 0);
        for (Object[] k : ROW2) addKey(r2, (String) k[0], (Integer) k[1], C_LET, 1f, 0);

        btnCaps = addKey(r3, "Caps", -1, C_MOD, 1.4f, 0);
        for (Object[] k : ROW3) addKey(r3, (String) k[0], (Integer) k[1], C_LET, 1f, 0);
        addKey(r3, "⏎", 0x28, C_ENT, 1.6f, 0);

        btnShift = addKey(r4, "Shift", -2, C_MOD, 1.7f, 0);
        for (Object[] k : ROW4) addKey(r4, (String) k[0], (Integer) k[1], C_LET, 1f, 0);
        btnShift = addKey(r4, "Shift", -2, C_MOD, 1.7f, 0);

        btnCtrl = addKey(r5, "Ctrl", -3, C_MOD, 1.3f, 0);
        btnAlt  = addKey(r5, "Alt",  -4, C_MOD, 1.1f, 0);
        addKey(r5, "Esc", 0x29, C_ESC, 1.1f, 0);
        addKey(r5, "←", 0x50, C_SYM, 0.9f, 0);
        addKey(r5, "↑", 0x52, C_SYM, 0.9f, 0);
        addKey(r5, "↓", 0x51, C_SYM, 0.9f, 0);
        addKey(r5, "→", 0x4f, C_SYM, 0.9f, 0);
        addKey(r5, "␣", 0x2c, C_LET, 4f, 0);
        addKey(r5, "退出", -5, C_QUIT, 1.4f, 0);

        for (Object[] c : COMBOS) {
            final int mod = (Integer) c[1], code = (Integer) c[2];
            TextView t = addKey(r6, (String) c[0], 0, C_COMBO, 1f, 0);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { Hid.key(mod, code); }
            });
        }

        setContentView(root);
        String err = Hid.open();
        if (err == null) status.setText("HID 就绪 · 先点 Ctrl/Alt/Shift 再按字母 = 组合键");
        else { status.setText(err); status.setTextColor(0xFFFF6B6B); }
    }

    private LinearLayout row(LinearLayout parent, float weight) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        parent.addView(r, new LinearLayout.LayoutParams(-1, 0, weight));
        return r;
    }

    private TextView addKey(LinearLayout row, String label, final int code, final int color,
                            float weight, int unused) {
        final TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(C_TXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(Gravity.CENTER);
        setBg(t, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, weight);
        int m = dp(2);
        lp.setMargins(m, m, m, m);
        t.setLayoutParams(lp);
        t.setClickable(true);

        // 按下：变色 + 震动
        t.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    setBg(t, lighten(color));
                    buzz();
                } else if (e.getAction() == MotionEvent.ACTION_UP
                        || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    restoreBg(t, code, color);
                }
                return false;
            }
        });
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onKey(code, color); }
        });
        row.addView(t);
        return t;
    }

    private void restoreBg(TextView t, int code, int color) {
        if (code == -2)      setBg(t, shift != 0 ? C_MOD_ON : C_MOD);
        else if (code == -3) setBg(t, ctrl  != 0 ? C_MOD_ON : C_MOD);
        else if (code == -4) setBg(t, alt   != 0 ? C_MOD_ON : C_MOD);
        else if (code == -1) setBg(t, caps  != 0 ? C_MOD_ON : C_MOD);
        else                 setBg(t, color);
    }

    private void setBg(TextView t, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(6));
        t.setBackground(d);
    }

    private static int lighten(int c) {
        int r = Math.min(255, ((c >> 16) & 0xFF) + 60);
        int g = Math.min(255, ((c >> 8) & 0xFF) + 60);
        int b = Math.min(255, (c & 0xFF) + 60);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void buzz() {
        try {
            if (vib == null || !vib.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26)
                vib.vibrate(VibrationEffect.createOneShot(12, 90));
            else
                vib.vibrate(12);
        } catch (Throwable ignore) {}
    }

    private void onKey(int code, int color) {
        if (code == -5) { finish(); return; }
        if (code == -1) { caps = caps == 0 ? 1 : 0; return; }
        if (code == -2) { shift = shift == 0 ? Hid.MOD_SHIFT : 0; repaint(); return; }
        if (code == -3) { ctrl  = ctrl  == 0 ? Hid.MOD_CTRL  : 0; repaint(); return; }
        if (code == -4) { alt   = alt   == 0 ? Hid.MOD_ALT   : 0; repaint(); return; }
        int mod = shift | ctrl | alt;
        if (caps != 0 && code >= 0x04 && code <= 0x1d) mod ^= Hid.MOD_SHIFT;
        Hid.key(mod, code);
        // 修饰键为一次性：作用完就释放，方便连续做不同组合
        if (shift != 0 || ctrl != 0 || alt != 0) {
            shift = 0; ctrl = 0; alt = 0;
            repaint();
        }
    }

    private void repaint() {
        if (btnShift != null) btnShift.setTextColor(shift != 0 ? C_ACC : C_TXT);
        if (btnCtrl != null)  btnCtrl.setTextColor(ctrl != 0 ? C_ACC : C_TXT);
        if (btnAlt != null)   btnAlt.setTextColor(alt != 0 ? C_ACC : C_TXT);
        if (btnCaps != null)  btnCaps.setTextColor(caps != 0 ? C_ACC : C_TXT);
        if (btnShift != null) setBg(btnShift, shift != 0 ? C_MOD_ON : C_MOD);
        if (btnCtrl != null)  setBg(btnCtrl,  ctrl  != 0 ? C_MOD_ON : C_MOD);
        if (btnAlt != null)   setBg(btnAlt,   alt   != 0 ? C_MOD_ON : C_MOD);
        if (btnCaps != null)  setBg(btnCaps,  caps  != 0 ? C_MOD_ON : C_MOD);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override public void onBackPressed() { finish(); }

    @Override protected void onDestroy() {
        Hid.close();
        Hid.restore();
        super.onDestroy();
    }
}
