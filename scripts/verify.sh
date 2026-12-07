#!/usr/bin/env bash
# 安装后自检
set -uo pipefail
ADB=${ADB:-adb}
echo "== 内核 =="; $ADB shell cat /proc/version
echo "== 启动 =="; $ADB shell 'getprop sys.boot_completed; getprop init.svc.bootanim'
echo "== root =="; $ADB shell 'su -c id' 
echo "== 驱动 =="; $ADB shell 'su -c "dmesg | grep -E \"rtl88XXau|ath9k_htc|rtl8xxxu|HCI UART\"" | head -6'
echo "== 音频 =="; $ADB shell 'su -c "cat /proc/asound/cards" | head -2'
