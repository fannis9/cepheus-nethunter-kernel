package com.nhlocale.aikeydemo;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import android.view.Gravity;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView tv = new TextView(this);
        tv.setPadding(48, 96, 48, 48);
        tv.setTextSize(16f);
        tv.setGravity(Gravity.TOP);
        tv.setText("AI 键接口示例\n\n"
            + "本应用注册了广播接收器：\n"
            + "  action = com.nhlocale.aikey.PRESSED\n"
            + "  extras = keycode(int), timestamp(long)\n\n"
            + "按下手机侧面的 AI 键，本应用会弹出提示，\n"
            + "同时在 logcat 打印 AIKeyDemo 日志。\n\n"
            + "你自己的 App 只要复制这段 Manifest：\n"
            + "<receiver android:name=\".YourReceiver\" android:exported=\"true\">\n"
            + "  <intent-filter>\n"
            + "    <action android:name=\"com.nhlocale.aikey.PRESSED\"/>\n"
            + "  </intent-filter>\n"
            + "</receiver>");
        setContentView(tv);
    }
}
