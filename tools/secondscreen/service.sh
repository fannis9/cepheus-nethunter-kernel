#!/system/bin/sh
# AI 键：单击 / 双击（等待足够长，确保第二下能被捕获）
MODDIR=${0%/*}
DATA=/data/adb/nh_aikey
LOG=$DATA/aikey.log
ACTION=com.nhlocale.aikey.PRESSED
LASTF=$DATA/.last_down
WAITF=$DATA/.wait_ms
mkdir -p "$DATA/action.d"

# 可调参数（毫秒）
[ -f "$WAITF" ] || echo 900 > "$WAITF"
WAIT_MS=$(cat "$WAITF" 2>/dev/null || echo 900)
DOUBLE_MS=$((WAIT_MS + 100))

[ -f "$DATA/action.sh" ] || cp "$MODDIR/defaults/action.sh" "$DATA/action.sh" 2>/dev/null
[ -f "$DATA/action-double.sh" ] || cp "$MODDIR/defaults/action-double.sh" "$DATA/action-double.sh" 2>/dev/null
chmod 755 "$DATA/action.sh" "$DATA/action-double.sh" 2>/dev/null

sleep 15
DEVS=""
for d in /dev/input/event*; do
  [ -r "$d" ] || continue
  if getevent -pl "$d" 2>/dev/null | grep -q "gpio-keys"; then DEVS="$d"; break; fi
done
[ -n "$DEVS" ] || { echo "$(date '+%F %T') gpio-keys not found" >> "$LOG"; exit 0; }
echo "$(date '+%F %T') watching $DEVS (wait=${WAIT_MS}ms double=${DOUBLE_MS}ms)" >> "$LOG"

broadcast_all() {
  TS=$1
  am broadcast -a "$ACTION" --ei keycode 720 --el timestamp "$TS" >/dev/null 2>&1
  cmd package query-receivers -a "$ACTION" 2>/dev/null \
    | awk '/^ *name=/{n=$0; sub(/^ *name=/,"",n)} /^ *packageName=/{p=$0; sub(/^ *packageName=/,"",p); if(n!=""){printf "%s/%s\n",p,n; n=""}}' \
    | while read -r comp; do
        [ -n "$comp" ] || continue
        am broadcast -n "$comp" -a "$ACTION" --ei keycode 720 --el timestamp "$TS" >/dev/null 2>&1
      done
}

DOWN_TS=0

on_down() {
  DOWN_TS=$(date +%s%3N)
  echo "$DOWN_TS" > "$DATA/.down_ts"
  on_press
}

on_up() {
  NOW=$(date +%s%3N)
  D=$(cat "$DATA/.down_ts" 2>/dev/null || echo 0)
  [ "$D" = "0" ] && return
  HOLD=$((NOW - D))
  echo 0 > "$DATA/.down_ts"
  if [ $HOLD -ge 800 ]; then
    echo 0 > "$LASTF"                      # 取消单击
    echo "$(date '+%F %T') 长按(${HOLD}ms)" >> "$LOG"
    sh "$DATA/action-long.sh" >/dev/null 2>&1 &
  fi
}

on_press() {
  NOW=$(date +%s%3N)
  PREV=$(cat "$LASTF" 2>/dev/null || echo 0)
  echo "$NOW" > "$LASTF"
  if [ $((NOW - PREV)) -lt $DOUBLE_MS ]; then
    echo 0 > "$LASTF"                       # 重置，避免三击
    echo "$(date '+%F %T') 双击" >> "$LOG"
    sh "$DATA/action-double.sh" >/dev/null 2>&1 &
  else
    ( sleep $((WAIT_MS / 1000)).$(( (WAIT_MS % 1000) / 100 ))
      if [ "$(cat "$LASTF" 2>/dev/null)" = "$NOW" ]; then
        echo "$(date '+%F %T') 单击" >> "$LOG"
        sh "$DATA/action.sh" >/dev/null 2>&1 &
      fi ) &
  fi
  broadcast_all "$NOW" &
  for s in "$DATA"/action.d/*.sh; do
    [ -f "$s" ] || continue
    sh "$s" "$NOW" >/dev/null 2>&1 &
  done
}

getevent -l "$DEVS" 2>/dev/null | while read -r line; do
  case "$line" in
    *"BTN_TRIGGER_HAPPY17"*"DOWN"*|*"KEY_F1"*"DOWN"*) on_down & ;;
    *"BTN_TRIGGER_HAPPY17"*"UP"*|*"KEY_F1"*"UP"*) on_up & ;;
  esac
done
