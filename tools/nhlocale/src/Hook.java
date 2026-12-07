package com.nhlocale;

import android.content.res.Resources;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class Hook implements IXposedHookLoadPackage {
    private static final String TARGET = "com.offsec.nethunter";
    private static final String PREFIX = TARGET + ":string/";
    private static final Map<Integer, String> NAMES = new HashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger TVDBG = new java.util.concurrent.atomic.AtomicInteger();
    private static final ThreadLocal<Boolean> IN_ARRAY = new ThreadLocal<Boolean>() {
        @Override protected Boolean initialValue() { return Boolean.FALSE; }
    };

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!TARGET.equals(lp.packageName)) return;
        XposedBridge.log("[NHLocale] BUILD-v10 hooked " + TARGET);
        installViewHook();
        installMenuHook();
        XposedBridge.hookAllMethods(Resources.class, "getString", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    Resources res = (Resources) p.thisObject;
                    Object a0 = p.args.length > 0 ? p.args[0] : null;
                    if (!(a0 instanceof Integer)) return;
                    int id = (Integer) a0;
                    String zh = lookup(res, id);
                    if (zh == null) return;
                    if (p.args.length == 1) {
                        p.setResult(zh);
                    } else if (p.args.length == 2 && p.args[1] instanceof Object[]) {
                        p.setResult(String.format(Locale.getDefault(), zh, (Object[]) p.args[1]));
                    } else {
                        Object[] rest = new Object[p.args.length - 1];
                        System.arraycopy(p.args, 1, rest, 0, rest.length);
                        p.setResult(String.format(Locale.getDefault(), zh, rest));
                    }
                } catch (Throwable t) {
                    XposedBridge.log("[NHLocale] " + t);
                }
            }
        });
        XposedBridge.hookAllMethods(Resources.class, "getStringArray", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (IN_ARRAY.get()) return;
                try {
                    Resources res = (Resources) p.thisObject;
                    Object a0 = p.args.length > 0 ? p.args[0] : null;
                    if (!(a0 instanceof Integer)) return;
                    IN_ARRAY.set(Boolean.TRUE);
                    String[] arr;
                    try { arr = res.getStringArray((Integer) a0); }
                    finally { IN_ARRAY.set(Boolean.FALSE); }
                    if (arr == null || arr.length == 0) return;
                    boolean changed = false;
                    String[] copy = new String[arr.length];
                    for (int i = 0; i < arr.length; i++) {
                        String zh = arr[i] == null ? null : ZhText.get(arr[i]);
                        copy[i] = zh != null ? zh : arr[i];
                        if (zh != null) changed = true;
                    }
                    if (changed) p.setResult(copy);
                } catch (Throwable t) {
                    IN_ARRAY.set(Boolean.FALSE);
                    XposedBridge.log("[NHLocale] arr " + t);
                }
            }
        });
        XposedBridge.hookAllMethods(Resources.class, "getText", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    Resources res = (Resources) p.thisObject;
                    Object a0 = p.args.length > 0 ? p.args[0] : null;
                    if (!(a0 instanceof Integer)) return;
                    String zh = lookup(res, (Integer) a0);
                    if (zh != null) p.setResult(zh);
                } catch (Throwable t) {
                    XposedBridge.log("[NHLocale] " + t);
                }
            }
        });
    }


    private static void installMenuHook() {
        String[] classes = {
            "androidx.appcompat.view.menu.MenuItemImpl",
            "com.android.internal.view.menu.MenuItemImpl"
        };
        for (String cn : classes) {
            try {
                Class<?> c = Class.forName(cn);
                java.util.Set<XC_MethodHook.Unhook> hs = XposedBridge.hookAllMethods(c, "setTitle", new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        try {
                            Object a0 = p.args.length > 0 ? p.args[0] : null;
                            if (!(a0 instanceof CharSequence)) return;
                            String zh = ZhText.get(a0.toString());
                            if (zh != null) p.args[0] = zh;
                        } catch (Throwable ignore) {}
                    }
                });
                XposedBridge.log("[NHLocale] menu hooks " + cn + " = " + hs.size());
            } catch (Throwable t) {
                XposedBridge.log("[NHLocale] menu hook skip " + cn + ": " + t);
            }
        }
    }

    private static void installViewHook() {
        XposedBridge.log("[NHLocale] enter installViewHook");
        try {
            Class<?> tv = Class.forName("android.widget.TextView");
            java.util.Set<XC_MethodHook.Unhook> hs = XposedBridge.hookAllMethods(tv, "setText", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        Object a0 = p.args.length > 0 ? p.args[0] : null;
                        if (!(a0 instanceof CharSequence)) return;
                        String en = a0.toString();
                        int dn = TVDBG.getAndIncrement();
                        if (dn < 40) XposedBridge.log("[NHLocale] tv#" + dn + " " + p.thisObject.getClass().getSimpleName() + " = " + en);
                        String zh = ZhText.get(en);
                        if (zh == null) return;
                        if (a0 instanceof android.text.Spanned) {
                            android.text.Spanned sp = (android.text.Spanned) a0;
                            android.text.SpannableString ss = new android.text.SpannableString(zh);
                            if (zh.length() == en.length()) {
                                for (Object span : sp.getSpans(0, sp.length(), Object.class)) {
                                    int st = sp.getSpanStart(span), ed = sp.getSpanEnd(span);
                                    if (st >= 0 && ed <= ss.length())
                                        ss.setSpan(span, st, ed, sp.getSpanFlags(span));
                                }
                                p.args[0] = ss;
                            } else {
                                p.args[0] = zh;
                            }
                        } else {
                            p.args[0] = zh;
                        }
                    } catch (Throwable ignore) {}
                }
            });
            XposedBridge.log("[NHLocale] tv hooks installed = " + hs.size());
        } catch (Throwable t) {
            XposedBridge.log("[NHLocale] tv hook failed: " + t);
        }
    }

    private static final java.util.concurrent.atomic.AtomicInteger DBG = new java.util.concurrent.atomic.AtomicInteger();
    private static String lookup(Resources res, int id) {
        String r = lookup0(res, id);
        int n = DBG.getAndIncrement();
        if (n < 25) {
            String full = null;
            try { full = res.getResourceName(id); } catch (Throwable ignore) {}
            XposedBridge.log("[NHLocale] #" + n + " id=0x" + Integer.toHexString(id)
                    + " name=" + full + " hit=" + (r != null));
        }
        return r;
    }

    private static String lookup0(Resources res, int id) {
        String full = NAMES.get(id);
        if (full == null) {
            try { full = res.getResourceName(id); } catch (Throwable t) { return null; }
            NAMES.put(id, full);
        }
        if (full == null || !full.startsWith(PREFIX)) return null;
        return ZhMap.get(full.substring(PREFIX.length()));
    }
}
