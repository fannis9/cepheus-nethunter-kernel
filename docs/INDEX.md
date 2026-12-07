# mi9-nethunter 项目总索引

Xiaomi Mi 9（cepheus）/ PixelOS 15 全套改造工程归档。

## 一、按用途找东西

| 我要… | 去哪 |
|---|---|
| 刷回原厂 / 回滚内核 | `03-images/`、`11-backups/partitions/`（96 个分区镜像） |
| 重装系统 | `01-roms/miui/`（MIUI 12.5.6）、`01-roms/pixelos/`（PixelOS 15） |
| 装 Kali | `01-roms/nethunter/`（2026.3 full） |
| 换内核 | `03-images/nethunter-kernel-v1-boot.img`（已是当前内核） |
| 看汉化怎么做的 | `12-nhlocale/`、`gh-repo/docs/NHLocale.md` |
| 看 AI 键怎么改的 | `13-aikey/`、`gh-repo/docs/AIKey.md` |
| 手机当键盘 | `14-hidkbd/`、`gh-repo/docs/HIDKeyboard.md` |
| 看全部历程 | `07-docs/项目全流程总结.md`（17 章 / 794 行 / 35 条经验） |
| 看原始对话 | `10-conversations/`（3 条 Codex + 2 条 DSH） |
| 工具链 | `05-tools/`（adb/fastboot/magiskboot/TWRP）、`02-kernel/`（clang 软链） |

## 二、目录说明

```
01-roms/          8.2G  原厂与第三方 ROM
02-kernel/         链接   源码树 / 构建目录 / 两套 clang
03-images/        1.5G  可刷镜像（内核、Magisk、回滚、出厂、旧候选）
04-modules/        34M  Magisk 模块（含自制 su-fix / hosts）
05-tools/         212M  adb / fastboot / magiskboot / TWRP / APK
06-logs/          394M  刷机日志、dmesg、截图
07-docs/           96K  文档副本
08-repo/          140M  GitHub 仓库副本
09-work/          6.5G  Codex 工作目录（源码、构建输出）
10-conversations/ 136M  5 条对话原始记录
11-backups/       3.0G  96 个分区镜像 + 原始 DTBO
12-nhlocale/      262K  NetHunter 汉化（RRO 覆盖层 + Xposed）
13-aikey/          65M  AI 键改造（DTBO 双份 + 模块 + 示例）
14-hidkbd/         52K  HID 键盘（APK + 源码 + usb-mode.sh）
```

## 三、手机当前状态

| 项 | 值 |
|---|---|
| 内核 | `4.14.353-openela-REVUELTO-//aba8883167 #9`（已刷 boot） |
| Root | Magisk 31.1，`su` 正常 |
| 汉化 | RRO 覆盖层 + Xposed 模块，362 条资源串 |
| AI 键 | DTBO 改码 `0x2b1 → 0x2d0`，单击切换 HID 键盘 |
| HID 键盘 | `com.nhlocale.hidkbd`，横屏 5 行，修饰键一次性粘滞 |
| Kali | chroot 在 `/data/local/nhsystem/kali-arm64` |

## 四、三条回滚路径

```bash
# 1. 只回滚内核
fastboot flash boot 03-images/factory-boot-pixelos15.img

# 2. 回滚 AI 键映射
fastboot flash dtbo 13-aikey/dtbo-original.img

# 3. 回滚汉化
rm -rf /data/adb/modules/nh_overlay /data/adb/modules/nh_locale && reboot
```

## 五、GitHub

https://github.com/fannis9/cepheus-nethunter-kernel

| 目录 | 内容 |
|---|---|
| `prebuilt/` | 可刷镜像 + 校验和 |
| `patches/` | 内核源码改动 |
| `tools/nhlocale/` | 汉化方案 |
| `tools/aikey/` | AI 键改造 |
| `tools/hidkbd/` | USB 键盘 App |
| `docs/` | 全流程总结、三个专篇、最终状态 |
