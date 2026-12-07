package com.nhlocale.hidkbd;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

/** HID 键盘输出：通过 root 打开 gadget 并把报告写到 /dev/hidg0 */
final class Hid {
    static final int MOD_CTRL = 0x01, MOD_SHIFT = 0x02, MOD_ALT = 0x04, MOD_GUI = 0x08;
    private static FileOutputStream out;

    static String su(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            p.waitFor();
            return sb.toString().trim();
        } catch (Exception e) {
            return "ERR:" + e;
        }
    }

    /** 打开 gadget 并让 App 能写 /dev/hidg0；返回 null 表示成功，否则返回错误信息 */
    static String open() {
        su("/system/bin/usb-mode.sh hid >/dev/null 2>&1; sleep 1; chmod 666 /dev/hidg0 2>/dev/null");
        File f = new File("/dev/hidg0");
        if (!f.exists()) return "未找到 /dev/hidg0（root 未授权或 USB 未连接）";
        try {
            out = new FileOutputStream(f);
            return null;
        } catch (Exception e) {
            return "无法写入 /dev/hidg0: " + e;
        }
    }

    static void close() {
        try { if (out != null) out.close(); } catch (Exception ignore) {}
        out = null;
    }

    static synchronized void key(int mod, int code) {
        if (out == null) return;
        try {
            out.write(new byte[]{(byte) mod, 0, (byte) code, 0, 0, 0, 0, 0});
            out.flush();
            out.write(new byte[]{0, 0, 0, 0, 0, 0, 0, 0});
            out.flush();
        } catch (Exception ignore) {}
    }

    /** 恢复 ADB 模式 */
    static void restore() { su("/system/bin/usb-mode.sh adb >/dev/null 2>&1"); }

    private Hid() {}
}
