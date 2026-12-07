package com.nhlocale.aikeydemo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.widget.Toast;

/** 示例：任何 App 只要注册这个 Receiver 就能收到 AI 键事件。 */
public class AiKeyReceiver extends BroadcastReceiver {
    public static final String ACTION = "com.nhlocale.aikey.PRESSED";

    @Override public void onReceive(Context ctx, Intent intent) {
        if (!ACTION.equals(intent.getAction())) return;
        int code = intent.getIntExtra("keycode", -1);
        long ts = intent.getLongExtra("timestamp", 0L);
        Log.i("AIKeyDemo", "AI key pressed: keycode=" + code + " ts=" + ts);
        Toast.makeText(ctx, "收到 AI 键事件 (keycode=" + code + ")", Toast.LENGTH_SHORT).show();
    }
}
