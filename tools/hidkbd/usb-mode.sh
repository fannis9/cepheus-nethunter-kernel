#!/system/bin/sh
# /system/bin/usb-mode.sh —— 切换 USB 连接模式
#   usb-mode.sh adb            普通 ADB + 文件传输（默认）
#   usb-mode.sh hid            伪装成 USB 键盘（保留 adb 功能项，但会重新枚举）
#   usb-mode.sh toggle         在两种模式间切换
#   usb-mode.sh status         查看当前模式
#   usb-mode.sh type "文本"    键盘模式下往电脑打字（需先 hid）
#   usb-mode.sh key <键名>     发单个按键，如 enter / esc / f5 / space

G=/config/usb_gadget/g1
CFG=$G/configs/b.1
HID=$G/functions/hid.usb0
UDC=$(cat $G/UDC 2>/dev/null)
[ -n "$UDC" ] || UDC=a600000.dwc3
FLAG=/data/adb/nh_usbswitch/.mode

mkdir -p /data/adb/nh_usbswitch

rebind() {
  echo "" > $G/UDC 2>/dev/null
  sleep 0.3
  echo "$UDC" > $G/UDC 2>/dev/null
  sleep 0.8
}

hid_present() { [ -e "$CFG/hid.usb0" ]; }

write_desc() {
  mkdir -p $HID
  echo 1 > $HID/protocol 2>/dev/null
  echo 1 > $HID/subclass 2>/dev/null
  echo 8 > $HID/report_length 2>/dev/null
  # 标准 Boot Keyboard 描述符
  printf '\x05\x01\x09\x06\xa1\x01\x05\x07\x19\xe0\x29\xe7\x15\x00\x25\x01\x75\x01\x95\x08\x81\x02\x95\x01\x75\x08\x81\x01\x95\x06\x75\x08\x15\x00\x25\x65\x05\x07\x19\x00\x29\x65\x81\x00\xc0' > $HID/report_desc
}

mode_adb() {
  [ -e "$CFG/hid.usb0" ] && rm -f "$CFG/hid.usb0"
  rm -rf "$HID" 2>/dev/null
  echo adb > $FLAG
  rebind
  echo "已切换到 ADB 模式"
}

mode_hid() {
  write_desc
  [ -e "$CFG/hid.usb0" ] || ln -s "$HID" "$CFG/hid.usb0"
  echo hid > $FLAG
  rebind
  echo "已切换到 HID 键盘模式（/dev/hidg0）"
}

case "$1" in
  adb)    mode_adb ;;
  hid)    mode_hid ;;
  toggle)
    if hid_present; then mode_adb; else mode_hid; fi ;;
  status)
    echo -n "当前模式: "; cat $FLAG 2>/dev/null || echo "未知"
    echo -n "config 中 HID: "; hid_present && echo "已启用" || echo "未启用"
    echo -n "config 功能项: "; for l in $CFG/*; do [ -L "$l" ] && printf "%s " "$(basename "$l")"; done; echo
    echo -n "UDC: "; cat $G/UDC 2>/dev/null; echo
    echo -n "/dev/hidg0: "; [ -e /dev/hidg0 ] && echo "存在" || echo "不存在" ;;
  type)
    [ -e /dev/hidg0 ] || { echo "先执行 usb-mode.sh hid"; exit 1; }
    shift
    text="$*"
    [ -n "$text" ] || { echo "用法: usb-mode.sh type \"文本\""; exit 1; }
    i=0
    while [ $i -lt ${#text} ]; do
      ch=$(printf '%s' "$text" | cut -c$((i+1)))
      # 把字符转成 HID 键码（仅 ASCII 字母数字与常见符号）
      set -- $(printf '%s' "$ch" | od -An -tu1)
      b=$1
      mod=0
      case "$b" in
        32) code=44 ;; 33) mod=2; code=30 ;; 34) mod=2; code=52 ;; 35) mod=2; code=32 ;;
        36) mod=2; code=33 ;; 37) mod=2; code=34 ;; 38) mod=2; code=36 ;; 39) code=52 ;;
        40) mod=2; code=38 ;; 41) mod=2; code=39 ;; 42) mod=2; code=37 ;; 43) mod=2; code=46 ;;
        44) code=54 ;; 45) code=45 ;; 46) code=55 ;; 47) code=56 ;; 58) mod=2; code=51 ;;
        59) code=51 ;; 61) code=56 ;; 63) mod=2; code=56 ;; 64) mod=2; code=31 ;;
        91) code=47 ;; 92) code=49 ;; 93) code=48 ;; 94) mod=2; code=35 ;; 95) mod=2; code=45 ;;
        96) code=53 ;; 123) mod=2; code=47 ;; 125) mod=2; code=48 ;;
        *)
          if [ "$b" -ge 48 ] && [ "$b" -le 57 ]; then code=$((b-19))
          elif [ "$b" -ge 65 ] && [ "$b" -le 90 ]; then code=$((b-61))
          elif [ "$b" -ge 97 ] && [ "$b" -le 122 ]; then code=$((b-93))
          else code=0; fi ;;
      esac
      if [ "$code" != "0" ]; then
        printf "$(printf '\\x%02x\\x00\\x%02x\\x00\\x00\\x00\\x00\\x00' $mod $code)" > /dev/hidg0
        printf '\x00\x00\x00\x00\x00\x00\x00\x00' > /dev/hidg0
      fi
      i=$((i+1))
      sleep 0.03
    done
    echo "已发送: $text" ;;
  key)
    [ -e /dev/hidg0 ] || { echo "先执行 usb-mode.sh hid"; exit 1; }
    shift
    case "$1" in
      enter)   c=40 ;; esc) c=41 ;; backspace) c=42 ;; tab) c=43 ;; space) c=44 ;;
      f1) c=58 ;; f2) c=59 ;; f3) c=60 ;; f4) c=61 ;; f5) c=62 ;; f6) c=63 ;;
      f7) c=64 ;; f8) c=65 ;; f9) c=66 ;; f10) c=67 ;; f11) c=68 ;; f12) c=69 ;;
      up) c=82 ;; down) c=81 ;; left) c=80 ;; right) c=79 ;;
      del) c=76 ;; home) c=74 ;; end) c=77 ;;
      *) echo "未知按键: $1"; exit 1 ;;
    esac
    printf "$(printf '\\x00\\x00\\x%02x\\x00\\x00\\x00\\x00\\x00' $c)" > /dev/hidg0
    printf '\x00\x00\x00\x00\x00\x00\x00\x00' > /dev/hidg0
    echo "已发送按键: $1" ;;
  *)
    echo "用法: usb-mode.sh {adb|hid|toggle|status|type <文本>|key <键名>}" ;;
esac
