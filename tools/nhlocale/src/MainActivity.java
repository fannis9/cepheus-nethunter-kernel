package com.nhlocale;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import android.view.Gravity;

/** 模块入口：显示说明，无需交互。 */
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView tv = new TextView(this);
        tv.setPadding(48, 96, 48, 48);
        tv.setTextSize(16f);
        tv.setGravity(Gravity.TOP);
        tv.setText("NetHunter 汉化模块 v1\n\n"
                + "工作方式：运行时替换 com.offsec.nethunter 的资源字符串。\n"
                + "不修改 APK、不改签名、不影响官方更新。\n\n"
                + "启用方法：\n"
                + "1. 在 Vector（原 LSPosed）→ 模块 → 勾选本模块\n"
                + "2. 作用域勾选 NetHunter\n"
                + "3. 强制停止 NetHunter 后重新打开\n\n"
                + "当前词条数：见日志 [NHLocale] hooked");
        setContentView(tv);
    }
}
