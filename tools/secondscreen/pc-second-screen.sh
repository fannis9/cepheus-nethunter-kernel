#!/usr/bin/env bash
# 手机当电脑副屏（USB 直连，不走网络）
#   电脑端：Xvfb 虚拟屏 + x11vnc + noVNC
#   手机端：「副屏」App 内嵌 WebView 打开 noVNC（经 adb reverse）
set -u
DISP=:2
GEOM=${2:-1600x900}
PORT_VNC=5902
PORT_WEB=6080
DIR=/home/fannis/.local/share/mi9-second-screen
ADB=/run/media/fannis/9E84A80684A7DF51/prodect/forUbuntu/mi9-nethunter/05-tools/platform-tools/adb

start() {
  pkill -x Xvfb 2>/dev/null; pkill -x x11vnc 2>/dev/null
  pkill -x openbox 2>/dev/null; pkill -f "websockify --web" 2>/dev/null
  sleep 1
  Xvfb $DISP -screen 0 ${GEOM}x24 -nolisten tcp > $DIR/xvfb.log 2>&1 &
  sleep 2
  DISPLAY=$DISP openbox > $DIR/openbox.log 2>&1 &
  sleep 1
  env -u WAYLAND_DISPLAY -u XDG_SESSION_TYPE x11vnc -display $DISP -rfbport $PORT_VNC \
      -forever -shared -nopw > $DIR/x11vnc.log 2>&1 &
  sleep 1
  websockify --web /usr/share/novnc $PORT_WEB localhost:$PORT_VNC > $DIR/websockify.log 2>&1 &
  sleep 1
  DISPLAY=$DISP xsetroot -solid '#1E2430'
  # 副屏默认放一个终端，避免空屏
  if command -v xterm >/dev/null 2>&1; then
    DISPLAY=$DISP xterm -bg '#101820' -fg '#7EE787' -geometry 100x28+40+40 -title '副屏终端' >/dev/null 2>&1 &
  fi
  echo "副屏已启动"
  echo "  虚拟显示器 $DISP ${GEOM}"
  mirror_real_desktop
  echo "  在这块屏跑程序: DISPLAY=$DISP <命令>"
  usb
}

# 把真实 GNOME 桌面通过本机 RDP 渲染到副屏（缩放交给 noVNC）
mirror_real_desktop() {
  command -v xfreerdp3 >/dev/null 2>&1 || return 0
  pkill -f "[x]freerdp3 /v:127" 2>/dev/null
  sleep 1
  DISPLAY=$DISP nohup xfreerdp3 /v:127.0.0.1:3389 /u:fannis /p:123456 \
      /cert:ignore /size:1600x900 /dynamic-resolution /clipboard \
      > $DIR/rdp-client.log 2>&1 &
  echo "  真实桌面已镜像到副屏（RDP→X11→noVNC）"
}

stop() {
  pkill -f "[x]freerdp3 /v:127" 2>/dev/null
  pkill -f "websockify --web" 2>/dev/null
  pkill -x x11vnc 2>/dev/null; pkill -x openbox 2>/dev/null; pkill -x Xvfb 2>/dev/null
  echo "副屏已停止"
}

usb() {
  $ADB reverse tcp:$PORT_WEB tcp:$PORT_WEB >/dev/null 2>&1
  $ADB reverse tcp:$PORT_VNC tcp:$PORT_VNC >/dev/null 2>&1
  echo "  USB 转发已建立:"; $ADB reverse --list | sed 's/^/    /'
}

status() {
  echo -n "Xvfb   : "; pgrep -x Xvfb >/dev/null && echo "运行中 ($DISP)" || echo "未运行"
  echo -n "x11vnc : "; pgrep -x x11vnc >/dev/null && echo "运行中 ($PORT_VNC)" || echo "未运行"
  echo -n "noVNC  : "; pgrep -f "websockify --web" >/dev/null && echo "运行中 ($PORT_WEB)" || echo "未运行"
  echo -n "USB转发: "; $ADB reverse --list | tr '\n' ' '; echo
}

case "${1:-}" in
  start) start ;;
  stop) stop ;;
  usb) usb ;;
  status) status ;;
  *) echo "用法: $0 {start [宽x高]|stop|usb|status}" ;;
esac
