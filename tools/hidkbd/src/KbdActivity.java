package com.nhlocale.hidkbd;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 横屏全键位键盘：点按键 → HID 往电脑打字 */
public class KbdActivity extends Activity {
    private TextView status, btnShift, btnCtrl, btnAlt, btnCaps;
    private int shift = 0, ctrl = 0, alt = 0, caps = 0;

    private static final int C_BG = 0xFF0E1218, C_KEY = 0xFF232A36, C_KEY2 = 0xFF2E3745,
            C_TXT = 0xFFE6EDF3, C_ACC = 0xFF4C8DFF, C_OK = 0xFF7EE787, C_WARN = 0xFFFF6B6B;

    /** 键位表：label, code, 需要shift? */
    private static final Object[][] ROW1 = {
            {"1",0x1e,0},{"2",0x1f,0},{"3",0x20,0},{"4",0x21,0},{"5",0x22,0},
            {"6",0x23,0},{"7",0x24,0},{"8",0x25,0},{"9",0x26,0},{"0",0x27,0},
            {"-",0x2d,0},{"=",0x2e,0},{"⌫",0x2a,0}};
    private static final Object[][] ROW2 = {
            {"q",0x14,0},{"w",0x1a,0},{"e",0x08,0},{"r",0x15,0},{"t",0x17,0},
            {"y",0x1c,0},{"u",0x18,0},{"i",0x0c,0},{"o",0x12,0},{"p",0x13,0},
            {"[",0x2f,0},{"]",0x30,0},{"\\",0x31,0}};
    private static final Object[][] ROW3 = {
            {"a",0x04,0},{"s",0x16,0},{"d",0x07,0},{"f",0x09,0},{"g",0x0a,0},
            {"h",0x0b,0},{"j",0x0d,0},{"k",0x0e,0},{"l",0x0f,0},
            {";",0x33,0},{"'",0x34,0},{"⏎",0x28,0}};
    private static final Object[][] ROW4 = {
            {"z",0x1d,0},{"x",0x1b,0},{"c",0x06,0},{"v",0x19,0},{"b",0x05,0},
            {"n",0x11,0},{"m",0x10,0},{",",0x36,0},{".",0x37,0},{"/",0x38,0}};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        int p = dp(4);
        root.setPadding(p, p, p, p);

        status = new TextView(this);
        status.setTextColor(C_OK);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        status.setGravity(Gravity.CENTER);
        status.setText("正在初始化…");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(20));
        root.addView(status, slp);

        LinearLayout r1 = row(root, 1f), r2 = row(root, 1f),
                     r3 = row(root, 1f), r4 = row(root, 1f), r5 = row(root, 1f);

        // 第一行：数字 + 符号 + 退格
        for (Object[] k : ROW1) addKey(r1, (String) k[0], (Integer) k[1], (Integer) k[2], 1f);
        // 第二行：Tab + qwerty
        addKey(r2, "Tab", 0x2b, 0, 1.3f);
        for (Object[] k : ROW2) addKey(r2, (String) k[0], (Integer) k[1], (Integer) k[2], 1f);
        // 第三行：Caps + asdf + Enter
        btnCaps = addKey(r3, "Caps", -1, 0, 1.3f);
        for (Object[] k : ROW3) addKey(r3, (String) k[0], (Integer) k[1], (Integer) k[2], 1f);
        // 第四行：Shift + zxcvbnm + 符号
        btnShift = addKey(r4, "Shift", -2, 0, 1.6f);
        for (Object[] k : ROW4) addKey(r4, (String) k[0], (Integer) k[1], (Integer) k[2], 1f);
        addKey(r4, "Shift", -2, 0, 1.6f);
        // 第五行：Ctrl / Alt / Esc / 方向 / Space / 退出
        btnCtrl = addKey(r5, "Ctrl", -3, 0, 1.2f);
        btnAlt  = addKey(r5, "Alt", -4, 0, 1.1f);
        addKey(r5, "Esc", 0x29, 0, 1.1f);
        addKey(r5, "←", 0x50, 0, 0.9f);
        addKey(r5, "↑", 0x52, 0, 0.9f);
        addKey(r5, "↓", 0x51, 0, 0.9f);
        addKey(r5, "→", 0x4f, 0, 0.9f);
        addKey(r5, "␣", 0x2c, 0, 4f);
        TextView quit = addKey(r5, "退出", -5, 0, 1.4f);
        quit.setTextColor(0xFFFFFFFF);

        setContentView(root);

        String err = Hid.open();
        if (err == null) { status.setText("HID 就绪 · 点按键向电脑打字"); status.setTextColor(C_OK); }
        else { status.setText(err); status.setTextColor(C_WARN); }
        repaint();
    }

    private LinearLayout row(LinearLayout parent, float weight) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        parent.addView(r, new LinearLayout.LayoutParams(-1, 0, weight));
        return r;
    }

    /** code: >0 普通键；-1 Caps；-2 Shift；-3 Ctrl；-4 Alt；-5 退出 */
    private TextView addKey(LinearLayout row, String label, final int code, final int needShift, float weight) {
        final TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(C_TXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        boolean fn = code < 0;
        d.setColor(code == -5 ? 0xFFC24B4B : (fn ? C_KEY2 : C_KEY));
        d.setCornerRadius(dp(6));
        t.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, weight);
        int m = dp(2);
        lp.setMargins(m, m, m, m);
        t.setLayoutParams(lp);
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onKey(code, needShift); }
        });
        row.addView(t);
        return t;
    }

    private void onKey(int code, int needShift) {
        if (code == -5) { finish(); return; }
        if (code == -1) { caps = caps == 0 ? 1 : 0; repaint(); return; }
        if (code == -2) { shift = shift == 0 ? Hid.MOD_SHIFT : 0; repaint(); return; }
        if (code == -3) { ctrl = ctrl == 0 ? Hid.MOD_CTRL : 0; repaint(); return; }
        if (code == -4) { alt = alt == 0 ? Hid.MOD_ALT : 0; repaint(); return; }
        int mod = shift | ctrl | alt;
        if (caps != 0 && isLetter(code)) mod ^= Hid.MOD_SHIFT;
        if (needShift != 0) mod |= Hid.MOD_SHIFT;
        Hid.key(mod, code);
        if (shift != 0) { shift = 0; repaint(); }
    }

    private boolean isLetter(int code) { return code >= 0x04 && code <= 0x1d; }

    private void repaint() {
        if (btnShift != null) btnShift.setTextColor(shift != 0 ? C_ACC : C_TXT);
        if (btnCtrl != null)  btnCtrl.setTextColor(ctrl != 0 ? C_ACC : C_TXT);
        if (btnAlt != null)   btnAlt.setTextColor(alt != 0 ? C_ACC : C_TXT);
        if (btnCaps != null)  btnCaps.setTextColor(caps != 0 ? C_ACC : C_TXT);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        Hid.close();
        Hid.restore();          // 退出键盘 → 自动切回普通 ADB
        super.onDestroy();
    }

    @Override public void onBackPressed() { finish(); }
}
