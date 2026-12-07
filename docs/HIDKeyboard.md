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
