# 手机当 USB 键盘（横屏全屏键盘 App）

按 AI 键 → 手机变成电脑键盘；再按一次 → 关闭并恢复普通 ADB。

---

## 1. 和 NetHunter 自带 USB Arsenal 的区别

| | NetHunter USB Arsenal | 本项目 |
|---|---|---|
| USB 功能 | **独占**，设 `hid` 会把 adb 顶掉 | **追加** `hid.usb0`，adb 与键盘共存 |
| 描述符 | 鼠标 | 键盘（Boot Keyboard，8 字节报告） |
| 恢复 | 需手动 reset / 重启 | 退出 App 自动切回 ADB |
| 界面 | 只有 payload 编辑器 | 横屏全键位键盘，点一下就打字 |

---

## 2. 组成

| 组件 | 位置 | 作用 |
|---|---|---|
| `usb-mode.sh` | `/system/bin/`（Magisk 模块 `nh_usbswitch`） | 切换 USB gadget 模式 |
| `hid-kbd.apk` | `com.nhlocale.hidkbd` | 横屏键盘 UI + 写 `/dev/hidg0` |
| `action.sh` | `/data/adb/nh_aikey/action.sh` | AI 键开关 App |

---

## 3. usb-mode.sh

```bash
usb-mode.sh adb            # 移除 hid 功能项，重新绑定 → 普通 ADB
usb-mode.sh hid            # 建 hid.usb0（键盘描述符）+ 链入 b.1 + 重绑
usb-mode.sh toggle         # 切换
usb-mode.sh status         # 当前模式 / 是否有 hid / 功能项列表 / hidg0
usb-mode.sh type "hello"   # 键盘模式下往电脑打字（ASCII）
usb-mode.sh key enter      # 单键：enter/esc/tab/space/f1..f12/up/down/left/right/del/home/end
```

实现要点：

- gadget 路径 `/config/usb_gadget/g1`，当前配置 `b.1`，UDC `a600000.dwc3`
- 键盘用 **Boot Keyboard 描述符**（`protocol=1, subclass=1, report_length=8`）
- 切换靠清空再写 `UDC` 触发重新枚举

---

## 4. 键盘 App

横屏强制（`android:screenOrientation="landscape"`），五排布局：

```
1 2 3 4 5 6 7 8 9 0 - = ⌫
Tab q w e r t y u i o p [ ] \
Caps a s d f g h j k l ; ' ⏎
Shift z x c v b n m , . / Shift
Ctrl Alt Esc ← ↑ ↓ → [空格] 退出
```

- Shift / Ctrl / Alt / Caps 为粘滞键（点亮蓝色表示生效）
- Caps 对字母自动叠 Shift
- `FLAG_KEEP_SCREEN_ON` 保持屏幕常亮
- 启动时 `su -c "usb-mode.sh hid; chmod 666 /dev/hidg0"`，随后直接写 `/dev/hidg0`
- 退出（onDestroy）自动 `usb-mode.sh adb`

写入格式：8 字节 `[modifier, 0, keycode, 0,0,0,0,0]`，按下后紧跟全 0 释放报告。

---

## 5. AI 键开关

`/data/adb/nh_aikey/action.sh`：

```sh
if dumpsys window | grep -q "mCurrentFocus=.*com.nhlocale.hidkbd"; then
  input keyevent 4          # 前台 → 发 BACK → finish → onDestroy 恢复 ADB
else
  am start -n com.nhlocale.hidkbd/.KbdActivity
fi
```

---

## 6. 验证记录

**切换（脚本模拟 AI 键）**

```
第 1 次 → mCurrentFocus=com.nhlocale.hidkbd/.KbdActivity, 模式=hid, 功能项=f1 hid.usb0
第 2 次 → mCurrentFocus=app.lawnchair,                   模式=adb, HID 未启用
```

**电脑侧收到按键**（点手机的 q / w，抓 `/dev/input/event21`）

```
KEY code=16 (q) value=1
KEY code=16 (q) value=0
KEY code=17 (w) value=1
KEY code=17 (w) value=0
```

**电脑识别结果**

```
lsusb 18d1:4ee7: 两个接口
  bInterfaceClass 255  ADB Interface
  bInterfaceClass   3  HID Interface (Protocol 1 Keyboard)
/dev/input/by-id/usb-Xiaomi_Xiaomi_Mi_9_81a4d2ec-if01-event-kbd
```

---

## 7. 注意

- 切到 HID 后 adb **不会断**（功能项是追加的），所以随时能 `usb-mode.sh adb` 切回来
- 若 adb 因故掉了：AI 键仍能触发（Magisk 模块开机运行），按一下即可关闭键盘并恢复
- 首次使用需给 `com.nhlocale.hidkbd` 授予 root（已写入 `magisk.db` policies，policy=2）

---

## 8. v2 增强（震动 / 变色 / 组合键 / 配色）

| 特性 | 实现 |
|---|---|
| **震动反馈** | 每次按下 `Vibrator.vibrate(VibrationEffect.createOneShot(12, 90))`（API26+），失败静默 |
| **按下变色** | `OnTouchListener` 在 `ACTION_DOWN` 时把背景调亮 60，`ACTION_UP/CANCEL` 还原 |
| **组合键** | 底部一行 10 个：Ctrl+C/V/X/Z/A/S/F、Alt+Tab、Win+R、Ctrl+Shift+Esc；一次报告同时带修饰位与键码 |
| **功能键配色** | 见下表 |

## 9. 配色表

| 区域 | 颜色 | 值 |
|---|---|---|
| 数字行 | 深灰蓝 | `#1B2331` |
| 字母 | 深灰 | `#262F3D` |
| 符号（Tab/方向键） | 灰蓝 | `#2B3546` |
| 修饰键（Shift/Ctrl/Alt/Caps） | 紫 | `#3A2F55`（激活 `#7C5CFF`） |
| Enter | 蓝 | `#2F6FEB` |
| 退格 | 暗红 | `#7A3B3B` |
| Esc | 琥珀 | `#8A5A1E` |
| 组合键行 | 青绿 | `#1F5C4D` |
| 退出 | 红 | `#C24B4B` |

## 10. 组合键验证

点手机的 `Ctrl+A`，电脑侧抓到（`/dev/input/event21`）：

```
code=29 (LEFTCTRL) value=1
code=30 (a)        value=1
code=29 (LEFTCTRL) value=0
code=30 (a)        value=0
```

修饰位与键码在**同一条 8 字节报告**里发出，因此是真正的组合键而不是先后两次按键。

---

## 11. 手动组合键（v2.1）

修好了一个交互问题：修饰键原来是「点一下锁定、再点一次解锁」，按完字母不会松手，导致连续打字时
Ctrl 一直生效。现在改为**一次性粘滞（one-shot）**：

```
点 Ctrl  → 变亮紫（表示待生效）
点 s     → 电脑收到 LEFTCTRL + s（同一条报告）
         → Ctrl 自动熄灭，可以立刻做下一个组合
```

验证（点 Ctrl 再点 s）：

```
code=29 (LEFTCTRL) value=1
code=31 (s)        value=1
code=29 (LEFTCTRL) value=0
code=31 (s)        value=0
```

- Shift / Ctrl / Alt 都是 one-shot
- Caps 仍是开关式，对字母自动叠 Shift
- 底部的组合键行仍保留，作为「一键快捷方式」的补充

配色上，激活的修饰键会从深紫 `#3A2F55` 变为亮紫 `#7C5CFF`，一眼能看出当前待生效的修饰键。

---

## 12. v2.2 布局收敛

按使用反馈做了三处调整：

| 调整 | 说明 |
|---|---|
| **移除组合键行** | 底部青绿那行删掉，改为完全靠「先点修饰键再按字母」手动组合 |
| **字母/数字加大加粗** | 字号 15sp → **24sp**，`Typeface.DEFAULT_BOLD`；行高随之上调，更好点 |
| **去掉震动** | 移除 `Vibrator` 与 `VibrationEffect` 依赖，按键只做变色反馈 |

现在共 5 行：

```
1 2 3 4 5 6 7 8 9 0 - = ⌫
Tab q w e r t y u i o p [ ] \
Caps a s d f g h j k l ; '  ⏎
Shift z x c v b n m , . /    Shift
Ctrl Alt Esc ← ↑ ↓ → [空格]  退出
```

修饰键仍是一次性粘滞（亮紫 → 按字母 → 自动熄灭），Shift/Ctrl/Alt 互不干扰，Caps 为开关式。

---

## 14. v2.3：补上 Win（Super）键

底行修饰键原来是 `Ctrl / Alt / Esc`，缺 Win 键。新增 **⊞**（HID `MOD_GUI = 0x08`，Linux 侧为 `LEFTMETA`）：

```
Ctrl  Alt  ⊞  Esc  ← ↑ ↓ →  [空格]  退出
```

- 与 Shift/Ctrl/Alt 一样是**一次性粘滞**：点亮 → 下一个键带 Super → 自动松开
- 激活时底色由深紫变亮紫

验证（点 ⊞ 再按字母，电脑侧抓 `/dev/input/event21`）：

```
code=125 (LEFTMETA/Win) value=1
code=31  (s)            value=1
code=125 (LEFTMETA/Win) value=0
code=31  (s)            value=0
```

---

## 15. v2.4：去掉退出键

底行红色「退出」按钮移除，空格键加宽（权重 4 → 5.4）补满整行：

```
Ctrl  Alt  ⊞  Esc  ← ↑ ↓ →  [————空格————]
```

退出方式：系统**返回手势 / 返回键**。`onBackPressed()` → `finish()` → `onDestroy()` 里执行
`usb-mode.sh adb`，USB 自动切回 ADB 模式。

实测：

```
按返回键 → mCurrentFocus=app.lawnchair（已退出）
         → usb-mode.sh status: 当前模式 adb，HID 未启用
```

---

## 16. v2.5：方向键与空格调换

```
调整前：Ctrl  Alt  ⊞  Esc  ← ↑ ↓ →  [—空格—]
调整后：Ctrl  Alt  ⊞  Esc  [—空格—]  ← ↑ ↓ →
```

空格移到 Esc 右侧（权重 5.4），方向键集中到右下角。左手够修饰键、右手拇指够方向键，接近实体键盘习惯。
