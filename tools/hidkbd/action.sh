#!/system/bin/sh
# AI 键：切换 HID 键盘 App
#   前台 → 关闭（走 onBackPressed → finish → 自动恢复 ADB）
#   不在前台 → 打开
if dumpsys window 2>/dev/null | grep -q "mCurrentFocus=.*com.nhlocale.hidkbd"; then
  input keyevent 4
else
  am start -n com.nhlocale.hidkbd/.KbdActivity >/dev/null 2>&1
fi
