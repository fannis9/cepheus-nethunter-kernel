#!/system/bin/sh
# AI 键（DTBO 已改码为 720 = BTN_TRIGGER_HAPPY17）对外接口
#  1) 显式广播 com.nhlocale.aikey.PRESSED → 所有声明了该 action 的 App
#  2) /data/adb/nh_aikey/action.sh         主脚本
#  3) /data/adb/nh_aikey/action.d/*.sh     插件脚本（按文件名顺序）
MODDIR=${0%/*}
DATA=/data/adb/nh_aikey
LOG=$DATA/aikey.log
ACTION=com.nhlocale.aikey.PRESSED
mkdir -p "$DATA/action.d"

[ -f "$DATA/action.sh" ] || cat > "$DATA/action.sh" <<'ACT'
#!/system/bin/sh
# ===== AI 键动作（主脚本，改这里）=====
#   am start -n com.offsec.nethunter/.AppNavHomeActivity   # 打开 NetHunter
#   screencap -p /sdcard/Pictures/aikey-$(date +%s).png     # 截图
#   cmd flashlight toggle                                   # 手电筒
echo "$(date '+%F %T') AI 键按下" >> /data/adb/nh_aikey/aikey.log
ACT
chmod 755 "$DATA/action.sh"

sleep 20
DEVS=""
for d in /dev/input/event*; do
  [ -r "$d" ] || continue
  if getevent -pl "$d" 2>/dev/null | grep -q "gpio-keys"; then DEVS="$d"; break; fi
done
[ -n "$DEVS" ] || { echo "$(date '+%F %T') gpio-keys not found" >> "$LOG"; exit 0; }
echo "$(date '+%F %T') watching $DEVS" >> "$LOG"

broadcast_all() {
  TS=$1
  # 隐式广播（前台 App 可收到）
  am broadcast -a "$ACTION" --ei keycode 720 --el timestamp "$TS" >/dev/null 2>&1
  # 显式广播：逐个命中声明的 Receiver（Android 15 后台限制下唯一可靠方式）
  cmd package query-receivers -a "$ACTION" 2>/dev/null \
    | awk '
        /^ *name=/        { n=$0; sub(/^ *name=/,"",n) }
        /^ *packageName=/ { p=$0; sub(/^ *packageName=/,"",p);
                            if (n != "") { printf "%s/%s\n", p, n; n="" } }
      ' \
    | while read -r comp; do
        [ -n "$comp" ] || continue
        am broadcast -n "$comp" -a "$ACTION" --ei keycode 720 --el timestamp "$TS" >/dev/null 2>&1
      done
}

handle() {
  TS=$(date +%s%3N)
  broadcast_all "$TS" &
  sh "$DATA/action.sh" >/dev/null 2>&1 &
  for s in "$DATA"/action.d/*.sh; do
    [ -f "$s" ] || continue
    sh "$s" "$TS" >/dev/null 2>&1 &
  done
}

LAST=0
getevent -l "$DEVS" 2>/dev/null | while read -r line; do
  case "$line" in
    *"BTN_TRIGGER_HAPPY17"*"DOWN"*|*"KEY_F1"*"DOWN"*)
      NOW=$(date +%s%3N)
      # 防抖：400ms 内的重复事件忽略（按键抖动 / 重复上报）
      [ $((NOW - LAST)) -lt 400 ] && continue
      LAST=$NOW
      handle &
      ;;
  esac
done
