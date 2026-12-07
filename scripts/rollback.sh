#!/usr/bin/env bash
# 还原为安装前的 boot 镜像（PixelOS 15 + Magisk）
set -euo pipefail
ADB=${ADB:-adb}; FB=${FB:-fastboot}; IMG=${IMG:-cepheus-pixelos15-stock-boot-rollback.img}
$ADB reboot bootloader; sleep 6
$FB flash boot "$IMG"
$FB reboot
echo "已还原。"
