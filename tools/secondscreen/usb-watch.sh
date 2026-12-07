#!/usr/bin/env bash
# 常驻：发现手机就自动建立 adb reverse（6080 / 5902）
ADB=/run/media/fannis/9E84A80684A7DF51/prodect/forUbuntu/mi9-nethunter/05-tools/platform-tools/adb
SERIAL=81a4d2ec
last=""
while true; do
  state=$($ADB -s $SERIAL get-state 2>/dev/null | tr -d '\r')
  if [ "$state" = "device" ]; then
    have=$($ADB reverse --list 2>/dev/null | grep -c "tcp:6080")
    if [ "$have" = "0" ]; then
      $ADB reverse tcp:6080 tcp:6080 >/dev/null 2>&1
      $ADB reverse tcp:5902 tcp:5902 >/dev/null 2>&1
      echo "$(date '+%F %T') 已建立 USB 转发: $($ADB reverse --list | tr '\n' ' ')" >> /home/fannis/.local/share/mi9-second-screen/usb-watch.log
    fi
  fi
  sleep 3
done
