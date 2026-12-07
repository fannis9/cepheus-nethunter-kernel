# 手机最终状态（2026-12-07 21:02 重启验证）

## 硬件 / 系统

| 项 | 值 |
|---|---|
| 设备 | Xiaomi Mi 9（`cepheus`），BL 已解锁 |
| 系统 | PixelOS 15 `AP4A.250105.002` |
| Root | Magisk 31.1（`su -c id` → uid=0，`u:r:magisk:s0`） |
| 内核 | `4.14.353-openela-REVUELTO-//aba8883167 #9`，**已刷入 boot 分区** |
| 数据 | Kali chroot 在 `/data/local/nhsystem/kali-arm64`（卸载重装 App 不受影响） |

## 内核能力（重启后实测）

```
usbcore: registered new interface driver ath9k_htc     ✅
usbcore: registered new interface driver rtl8xxxu      ✅
usbcore: registered new interface driver rtl88XXau     ✅
sm8150-tavil-snd-card                                   ✅ 声卡
fts 触屏                                                ✅
```

## Magisk 模块（9 个，全部开机自加载）

```
hosts  nethunter  nh_locale  nh_overlay  su-fix
violet_box_module  violet_global_device_spoof
zygisk_shamiko  zygisk_vector
```

| 模块 | 作用 |
|---|---|
| `nethunter` | Kali NetHunter 主模块 |
| `su-fix` | 移除 NetHunter 的 su 死链 + 恢复 bootkali 六个入口 |
| `nh_locale` | 汉化 Xposed 模块（系统应用形式挂载） |
| `nh_overlay` | 汉化 RRO 资源覆盖层 |
| `zygisk_vector` / `zygisk_shamiko` | Zygisk 框架与 root 隐藏 |

## 汉化

| 层 | 状态 |
|---|---|
| RRO 覆盖层 `com.nhlocale.overlay` | `[x]` 已启用，362 条资源字符串 |
| Xposed 模块 `com.nhlocale` | enabled，作用域 `com.offsec.nethunter` |
| 效果 | 首页 / 抽屉 / 设置 / Chroot 管理器等全中文，**重启后依旧生效，来回切换不跳变** |

## 回滚路径

| 目标 | 操作 |
|---|---|
| 恢复英文界面 | `rm -rf /data/adb/modules/nh_overlay /data/adb/modules/nh_locale` + 重启 |
| 恢复原版内核 | `fastboot flash boot cepheus-pixelos15-stock-boot-rollback.img` |
| 完全出厂 | 重刷 MIUI `cepheus_images_V12.5.6.0.RFACNXM`（4.1 GB，已归档） |

## 已知限制

- 内置 Wi-Fi（qcacld / WCN3990）不支持监听/注入，需 OTG 外接网卡
- 外接网卡实机枚举未验证（无硬件）
- PixelOS OTA 会覆盖 boot 分区，升级后需重刷内核
- 汉化覆盖 362 / 943 条，剩余为 CAN / NFC / 蓝牙 / Mana / 子页说明
