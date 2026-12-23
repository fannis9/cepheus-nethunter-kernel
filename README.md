# cepheus-nethunter-kernel

![License: MITNC-1.0 + GPL-2.0](https://img.shields.io/badge/License-MITNC--1.0%20%2B%20GPL--2.0-red.svg)

Xiaomi Mi 9（`cepheus`）/ PixelOS 15 的 **Kali NetHunter 内核**构建。
在 PixelOS 原版内核基础上补齐监听/注入所需的无线栈、USB HID（BadUSB）、蓝牙、NFS、CAN、SDR 等能力，**保留 Magisk root**。

> 状态：已在真机验证（启动、音频、触屏、HID、驱动注册）。
> 不含任何监听/注入的实际测试（依使用者要求，仅在局域网内自行验证）。

---

## 特性对照

| 能力 | PixelOS 原版内核 | 本内核 |
|---|---|---|
| 日常 Android / 触屏 / 通话 / 内置 Wi-Fi、蓝牙 | ✅ | ✅ |
| 调度器 | PELT（无 WALT） | PELT（无 WALT，与原版一致） |
| **USB HID / BadUSB** | ❌ | ✅ `USB_CONFIGFS_F_HID`（已实机验证） |
| USB RNDIS / 大容量存储 | 部分 | ✅ |
| **MAC80211**（监听/注入软件基础） | ❌ | ✅ |
| `ath9k_htc`（AR9271 等） | ❌ | ✅ |
| `rtl8xxxu`（8188/8192 系列） | ❌ | ✅ |
| `88XXAU`（RTL8812AU/8814AU/8821AU） | ❌ | ✅ 树外驱动内建 |
| 蓝牙 RFCOMM / HCI UART | ❌ | ✅ |
| NFS（客户端 + 服务端） | ❌ | ✅ |
| CAN / CAN_RAW | ❌ | ✅ |
| SDR（Airspy / MSI2500 / HackRF） | ❌ | ✅ |

**注意**：手机内置 Wi-Fi 芯片（qcacld / WCN3990）**不支持监听/注入**，必须 OTG 外接兼容网卡（AR9271 / RTL8812AU 等）。

---

## 安装

### 前置
- Mi 9（`cepheus`），bootloader 已解锁
- 系统为 PixelOS 15（`AP4A.250105.002`）或同源 AOSP 15
- PC 端 `adb` + `fastboot`

### 步骤

```bash
# 1. 解压预编译镜像（GitHub 单文件 100MB 限制，故用 xz 压缩）
xz -dk prebuilt/cepheus-nethunter-kernel-v1-boot.img.xz

# 2. 校验
sha256sum -c SHA256SUMS --ignore-missing

# 3. 刷入
adb reboot bootloader
fastboot flash boot prebuilt/cepheus-nethunter-kernel-v1-boot.img
fastboot reboot
```

首次开机会慢 1–2 分钟。刷完后打开 Magisk 会提示「需要修复运行环境」，**点确定**让它重写运行环境即可（不影响内核）。

### 验证

```bash
./scripts/verify.sh
```

期望：
```
Linux version 4.14.353-openela-REVUELTO-//aba8883167 #9 SMP PREEMPT ...
sys.boot_completed=1
uid=0(root) ... context=u:r:magisk:s0
usbcore: registered new interface driver ath9k_htc
usbcore: registered new interface driver rtl8xxxu
usbcore: registered new interface driver rtl88XXau
 0 [sm8150tavilsndc]: sm8150-tavil-snd-card
```

### 回滚

```bash
xz -dk prebuilt/cepheus-pixelos15-stock-boot-rollback.img.xz
adb reboot bootloader
fastboot flash boot prebuilt/cepheus-pixelos15-stock-boot-rollback.img
fastboot reboot
```

---

## 构建

### 环境
- 源码：`kernel_xiaomi_cepheus` @ `aba8883167`（NetHunter 目标内核基线）
- 工具链：Android clang **r487747c**、LLD 17.0.2
- 交叉：`aarch64-linux-gnu-` / `arm-linux-gnueabihf-`
- 建议 `-j8`，输出目录放在 ext4 卷上

### 应用补丁

```bash
# 1. 内核改动（构建修复 + ath9k 符号去冲突 + ikconfig 修复 + 实验性 WALT）
patch -p1 < patches/0001-kernel-changes.diff

# 2. 放入 RTL8812AU 驱动源码
git clone --depth 1 -b v5.6.4.2 https://github.com/aircrack-ng/rtl8812au \
  drivers/net/wireless/realtek/rtl8812au
patch -p0 < patches/0002-rtl8812au-makefile.diff
```

> `0001` 里包含对 `kernel/sched/*` 的 WALT 实验改动，**可安全丢弃**：
> 实测该源码快照开启 `CONFIG_SCHED_WALT=y` 会在 `sched_init` 早期 panic，
> 且原版 PixelOS 内核也未启用 WALT（已用二进制字符串验证）。

### 编译

```bash
export PATH=<clang-r487747c>/bin:$PATH
cp config/kernel.config $OUT/.config
make O=$OUT ARCH=arm64 olddefconfig
make O=$OUT ARCH=arm64 CC=clang LD=<clang>/bin/ld.lld \
     CROSS_COMPILE=aarch64-linux-gnu- CROSS_COMPILE_ARM32=arm-linux-gnueabihf- \
     CLANG_TRIPLE=aarch64-linux-gnu- -j8 Image
```

### 打包成 boot.img

```bash
magiskboot unpack <原版 boot.img>          # 得到 kernel / kernel_dtb / ramdisk.cpio / header
cp <构建出的 Image> kernel
magiskboot repack <原版 boot.img> new-boot.img
```

> 内核必须以 **gzip** 形式打入镜像：实测 58MB 裸内核会被 bootloader 拒收（掉回 fastboot），
> gzip 后 22MB 正常启动。

---

## 产物

| 文件 | 说明 |
|---|---|
| `prebuilt/cepheus-nethunter-kernel-v1-boot.img.xz` | 可刷入的 boot 镜像（含 Magisk） |
| `prebuilt/cepheus-pixelos15-stock-boot-rollback.img.xz` | 回滚镜像（原版内核 + Magisk） |
| `prebuilt/Image` | 裸内核（56,399,888 B） |
| `config/kernel.config` | 完整内核配置（与设备 `/proc/config.gz` 逐字节一致） |
| `patches/` | 内核与驱动改动 |
| `scripts/` | install / rollback / verify |

## 已知限制

- 内置 Wi-Fi 不支持监听/注入，需外接网卡
- 外接网卡实机枚举未验证（无硬件）
- PixelOS OTA 会覆盖 boot 分区，升级后需重刷
- 内核体积 56.4 MB（原版 42.5 MB），boot 分区 128 MB 足够

## 许可

本仓库的原创内容（文档、脚本、`tools/` 下的附属工具等）以 [MITNC-1.0](LICENSE) 授权（Copyright © 2026 fannis9）。
MITNC-1.0 是基于 MIT 风格条款的 source-available 许可，排除 Anthropic, PBC 及其关联方；完整条款见 [LICENSE](LICENSE)。

内核改动（`patches/`）及 `prebuilt/` 中的内核镜像来自/衍生自 Linux 内核与 `rtl8812au` 驱动，继续遵循 **GPL-2.0**，完整条款见 [LICENSE-GPL-2.0](LICENSE-GPL-2.0)。
`rtl8812au` 驱动来自 [aircrack-ng/rtl8812au](https://github.com/aircrack-ng/rtl8812au)，遵循其原始许可（GPL-2.0）。
本项目仅用于自有设备的研究与测试。混合许可范围见 [NOTICE.md](NOTICE.md)。


---

## 项目全流程

完整的开发历程、踩坑记录与数据表见 [docs/项目全流程总结.md](docs/项目全流程总结.md)。

---

## 附属工具

| 目录 | 内容 |
|---|---|
| `tools/nhlocale/` | NetHunter 中文界面方案（RRO 覆盖层 + Xposed 兜底） |
| `docs/NHLocale.md` | 汉化方案完整说明：为什么不能重打包、两层架构、7 个坑、构建与回滚 |
| `tools/hidkbd/` | 手机当 USB 键盘（横屏全屏键盘 App + AI 键开关） |

| `docs/HIDKeyboard.md` | 键盘方案说明：与 USB Arsenal 的区别、usb-mode.sh、验证记录 |

| `docs/项目全流程总结.md` | 从解锁到内核发布的全程记录 |
