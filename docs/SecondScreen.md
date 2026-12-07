> ⚠️ **本方案已于 2026-12-07 移除**
>
> 手机端 App（`com.nhlocale.secondscreen`）、aFreeRDP、电脑端 systemd 服务、
> Xvfb/x11vnc/noVNC 进程与 GNOME RDP 共享均已停用并清理。
> 本文档仅作为技术存档保留（方案设计、踩坑、验证记录）。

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

---

## 9. 手机端自动引导（长按 AI 键）

目标：电脑端什么都没启动时，**长按 AI 键**让手机自己去电脑上敲命令把副屏拉起来。

### 流程

```
长按 AI 键 ≥ 800ms
   ↓
1. 切 HID 键盘（usb-mode.sh hid）
2. Super+Space     ← 切到英文输入源（关键，见下）
3. Ctrl+Alt+T      ← 开终端
4. 输入绝对路径命令 + 回车
5. Super+Space 切回、usb-mode.sh adb 收尾
```

### 踩坑记录（两个）

| 坑 | 现象 | 解决 |
|---|---|---|
| **中文输入法** | 打出来的字母变成拼音候选，命令全乱 | 打字前先 `Super+Space` 切到英文布局（这台机器是 ibus + Rime） |
| **PATH** | `mi9ss start` 报 command not found（Alt+F2/终端环境不同） | 改用**绝对路径** `/home/fannis/.local/share/mi9-second-screen/second-screen.sh start` |

另外验证过：`Alt+F2` 运行对话框在这台 GNOME 上不可靠，必须走终端（`Ctrl+Alt+T`）。

### 实测

```
2026-12-07 23:06:32 bootstrap 开始
2026-12-07 23:06:36 已开终端
2026-12-07 23:06:50 已执行: .../second-screen.sh start
→ 电脑侧：✅ Xvfb 启动，LISTEN :5902 :6080
→ 手机侧：画面采样 (30,36,48) = 桌面背景色 ✅
```

### AI 键完整手势表

| 手势 | 前台 | 动作 |
|---|---|---|
| 单击 | 桌面 | 打开 HID 键盘 |
| 单击 | 键盘 | 关闭键盘 |
| 单击 | 副屏 | 关闭副屏 |
| 双击 | 桌面 | 打开副屏 |
| 双击 | 键盘 | 无动作（防冲突） |
| 双击 | 副屏 | 关闭副屏 |
| **长按 ≥800ms** | 任意 | **在电脑上自动拉起副屏服务** |

---

## 13. 镜像真实桌面（RDP → X11 → noVNC 桥）

目标：手机上看到**当前 GNOME 桌面**，并且整块按比例装进屏幕。

### 为什么不用手机端 RDP 客户端

试过 aFreeRDP：能连（`fannis/123456`），但它的分辨率只有 4 个预设（1280x1024 / 1440x900 / 1920x1080 / 1920x1200），
且**只会「填满并裁切」**，1920×1080 铺到 2340×1080 上会裁掉上下。没有 fit/缩放选项。
书签库 `bookmarks.db` 还被 `encrypted_db_key` 加密，无法直接改。

### 采用桥接方案

```
GNOME 会话 ──RDP:3389──▶ xfreerdp3（跑在电脑上）
                              │ 渲染成 X11 窗口
                              ▼
                          Xvfb :2 ──x11vnc──▶ noVNC(resize=scale) ──adb reverse──▶ 手机
```

- 缩放由 **noVNC 的 `resize=scale`** 负责 → 整块桌面等比缩进屏幕，不再裁切
- 鼠标/键盘经 noVNC → xfreerdp → GNOME，操作是通的
- 全部由 `second-screen.sh start` 拉起，systemd 用户服务开机自启

### 关键命令

```bash
second-screen.sh start   # Xvfb + openbox + xfreerdp3 + x11vnc + websockify
second-screen.sh stop
```

`start` 内部：

```bash
Xvfb :2 -screen 0 1600x900x24 &
DISPLAY=:2 openbox &
DISPLAY=:2 xfreerdp3 /v:127.0.0.1:3389 /u:fannis /p:123456 /cert:ignore \
    /size:1600x900 /clipboard &
x11vnc -display :2 -rfbport 5902 -forever -shared -nopw &
websockify --web /usr/share/novnc 6080 localhost:5902 &
```

手机端 URL 必须是 `resize=scale`（不是 `resize=remote`，后者会去改远端分辨率导致放大裁切）：

```
http://127.0.0.1:6080/vnc.html?autoconnect=1&resize=scale&reconnect=1
```

### RDP 服务端配置（一次性）

```bash
grdctl rdp set-tls-cert  <cert>; grdctl rdp set-tls-key <key>
grdctl rdp set-auth-methods credentials
grdctl rdp set-credentials fannis 123456
grdctl rdp disable-view-only
grdctl rdp enable
```

### 实测

```
systemctl --user is-active mi9-second-screen.service → active
Xvfb OK / x11vnc OK / noVNC OK / RDP→X11 桥 OK
手机画面：整块桌面等比缩入 2340x1080，无裁切
```
