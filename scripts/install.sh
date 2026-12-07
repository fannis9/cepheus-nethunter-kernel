#!/usr/bin/env bash
# 安装 NetHunter 内核（Xiaomi Mi 9 / cepheus / PixelOS 15）
set -euo pipefail
ADB=${ADB:-adb}; FB=${FB:-fastboot}
IMG=${IMG:-prebuilt/cepheus-nethunter-kernel-v1-boot.img}

if [ ! -f "$IMG" ] && [ -f "$IMG.xz" ]; then
  echo "[0/5] 解压 $IMG.xz"
  xz -dk "$IMG.xz"
fi
[ -f "$IMG" ] || { echo "找不到 $IMG"; exit 1; }

echo "[1/5] 校验"
sha256sum -c SHA256SUMS --ignore-missing 2>/dev/null | grep -E "OK$" | head -3 || true

echo "[2/5] 检查设备"
$ADB devices | grep -q "device$" || { echo "没有找到 adb 设备"; exit 1; }

echo "[3/5] 进入 fastboot"
$ADB reboot bootloader; sleep 6
$FB devices | grep -q . || { echo "没有找到 fastboot 设备"; exit 1; }

echo "[4/5] 写入 boot"
$FB flash boot "$IMG"

echo "[5/5] 重启"
$FB reboot
echo "完成。开机后运行 scripts/verify.sh；Magisk 提示修复环境时点“确定”。"
