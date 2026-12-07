#!/system/bin/sh
# 长按 AI 键 → 在电脑上自动拉起源码副屏
#   1. 切 HID 键盘
#   2. Super+Space 切到英文输入源（中文输入法会吃掉字母）
#   3. Ctrl+Alt+T 开终端
#   4. 输入命令并回车
#   5. 切回纯 ADB、切回原输入源
LOG=/data/adb/nh_aikey/bootstrap.log
U=/system/bin/usb-mode.sh
CMD="${1:-/home/fannis/.local/share/mi9-second-screen/second-screen.sh start}"

echo "$(date '+%F %T') bootstrap 开始: $CMD" >> $LOG

sh $U hid >/dev/null 2>&1
i=0; while [ ! -e /dev/hidg0 ] && [ $i -lt 10 ]; do sleep 1; i=$((i+1)); done
[ -e /dev/hidg0 ] || { echo "$(date '+%F %T') 无 hidg0" >> $LOG; exit 1; }
sleep 2

sh $U combo 8 space >/dev/null 2>&1     # Super+Space：切输入源到英文
sleep 1
sh $U combo 5 t >/dev/null 2>&1         # Ctrl+Alt+T：终端
echo "$(date '+%F %T') 已开终端" >> $LOG
sleep 5

sh $U type "$CMD" >/dev/null 2>&1
sleep 1
sh $U key enter >/dev/null 2>&1
echo "$(date '+%F %T') 已执行: $CMD" >> $LOG
sleep 4

sh $U combo 8 space >/dev/null 2>&1     # 切回原输入源
sleep 1
sh $U adb >/dev/null 2>&1
echo "$(date '+%F %T') 完成" >> $LOG
