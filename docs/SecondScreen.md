# 手机当电脑副屏（USB 直连）

双击 AI 键 → 手机打开「副屏」App → 显示电脑的第二个虚拟桌面。

**全程走 USB（adb reverse），不经过 Wi-Fi/LAN。**

---

## 1. 架构

```
电脑                                   手机
┌──────────────────────────┐          ┌─────────────────────┐
│ Xvfb :2  1600x900        │          │ 副屏 App (WebView)  │
│   └ openbox              │          │   ↓ http://127.0.0.1│
│ x11vnc  :5902            │          │     :6080/vnc.html  │
│ noVNC   :6080            │          └─────────────────────┘
└──────────────────────────┘                    ▲
        ▲                                       │ adb reverse
        └───────────── USB 线 ──────────────────┘
```

- 电脑端：`Xvfb` 提供虚拟显示器，`x11vnc` 导出，`websockify` 把 VNC 转成 WebSocket + 提供 noVNC 页面
- 手机端：「副屏」App 就是一个全屏 WebView，加载 `127.0.0.1:6080`
- 传输：`adb reverse tcp:6080 tcp:6080` 把手机的 127.0.0.1:6080 转发到电脑

## 2. 电脑端脚本

`pc-second-screen.sh {start|stop|usb|status}`

```bash
pc-second-screen.sh start           # 启动虚拟屏 + VNC + noVNC + USB 转发
pc-second-screen.sh stop
pc-second-screen.sh usb             # 仅重建 adb reverse（拔插线后需要）
pc-second-screen.sh status
```

虚拟屏上跑程序：

```bash
DISPLAY=:2 firefox          # 浏览器开到副屏
DISPLAY=:2 xterm
```

## 3. 手机端

双击 AI 键 → `com.nhlocale.secondscreen/.ScreenActivity`

App 只做三件事：全屏 WebView、加载 noVNC、`FLAG_KEEP_SCREEN_ON`。

## 4. 为什么不用自研 RFB 客户端

先写过一版原生 RFB 客户端（Raw 编码直连 5902），握手、鼠标注入都通了，但**像素格式对不上**：

- `SetPixelFormat` 里 red/green/blue 的 max 字段是 **2 字节大端**，写成 `0xFF 0xFF`（=65535）会让服务器用 16 位通道
- x11vnc 对该请求处理不稳定（日志显示 max 65535、shifts 16/0/8，通道相互重叠）
- Xvnc（TigerVNC）握手流程与 x11vnc 不同，我们的极简客户端连不上

改为 WebView + noVNC 后颜色、缩放、鼠标键盘注入全部由成熟的 JS 客户端处理，稳定。

## 5. 使用要点

| 场景 | 操作 |
|---|---|
| 拔插 USB 后没画面 | 电脑执行 `pc-second-screen.sh usb` |
| 手机重启后 | 同上（adb reverse 不持久） |
| 电脑重启后 | `pc-second-screen.sh start` |
| 想换分辨率 | `pc-second-screen.sh start 1920x1080` |
| 想在副屏跑程序 | `DISPLAY=:2 <命令>` |

## 6. 与主屏的关系

副屏是**独立的 X 服务器**（`:2`），不是把现有 GNOME 桌面拉长——因为本机是 Wayland 会话，
GNOME 不支持向外部合成器扩展虚拟输出。副屏上的窗口用 `DISPLAY=:2` 启动，
与主桌面互不干扰，适合放终端、监控、聊天、参考文档这类窗口。

## 7. 实测

```
# 屏幕显示
手机显示 1600x900 画面，颜色与虚拟屏一致（#1E2430 深色背景正确还原）

# 双击 AI 键
mCurrentFocus=com.nhlocale.secondscreen/.ScreenActivity
```

---

## 8. 自动化（手机端零命令）

电脑侧两个**用户级 systemd 服务**，登录即启动，不装驱动、不改系统配置：

| 单元 | 作用 |
|---|---|
| `mi9-second-screen.service` | `oneshot`，启动 Xvfb + openbox + x11vnc + noVNC |
| `mi9-usb-watch.service` | 常驻，每 3 秒检查手机是否在 adb 中，自动补 `adb reverse` |

安装：

```bash
cp mi9-second-screen.service mi9-usb-watch.service ~/.config/systemd/user/
systemctl --user daemon-reload
systemctl --user enable --now mi9-second-screen.service mi9-usb-watch.service
```

卸载：

```bash
systemctl --user disable --now mi9-second-screen.service mi9-usb-watch.service
rm ~/.config/systemd/user/mi9-{second-screen,usb-watch}.service
```

### 现在的使用方式

```
插上数据线 → 手机双击 AI 键 → 副屏出现
```

不需要在电脑上敲任何命令。拔插线、手机重启、`adb kill-server` 之后，
守护进程会在 3 秒内自动重建转发（实测通过）。

### 验证记录

```
systemctl --user is-active mi9-second-screen.service mi9-usb-watch.service
active
active

adb kill-server → 8 秒后
UsbFfs tcp:6080 tcp:6080
UsbFfs tcp:5902 tcp:5902
日志: 2026-12-07 22:55:18 已建立 USB 转发
```
