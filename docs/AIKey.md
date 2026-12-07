# Mi 9 AI 键（小爱键）改成通用扩展接口

## 1. 这颗键原来是什么

- 硬件：`gpio_keys / ai_key`，GPIO `<... 0x61>`，**定义在 DTBO 叠加层**（不在 boot 的 DTB）
- 原始 `linux,code = <0x2b1>`（689，`KEY_AI`，内核头里同值别名 `KEY_MACRO_RECORD_STOP`）
- 按下时系统还会通过 keylayout 把它映射成 `VOLUME_UP`，所以**按 AI 键会调音量**

## 2. 改法：DTBO 原地打补丁

DTBO 是 Android DTBO 镜像格式（magic `0xd7b7ab1e`），本机只有一个 entry（CEPHEUS overlay，233,616 字节）。

只把 `ai_key` 节点的 `linux,code` 从 4 字节 `000002b1` 改成 `000002d0`（`KEY_MACRO1` / 内核名 `BTN_TRIGGER_HAPPY17`）：

```
dtbo0.dtb 中 "linux,code" 属性值命中偏移 143776
文件绝对偏移 143848（= dtbo 数据偏移 64 + 143784）
```

**4 字节等宽替换，不影响 DTBO 头、不需要重算偏移。**

### 刷新

```bash
fastboot flash dtbo dtbo-aikey-720.img     # 32 MB，与原分区等大
fastboot reboot
```

### 回滚

```bash
fastboot flash dtbo dtbo-original.img
```

原始与修改后的两份镜像都在 `13-aikey/` 存档。

## 3. 改完之后

```
getevent -pl /dev/input/event3
  KEY (0001): KEY_VOLUMEUP  BTN_TRIGGER_HAPPY17     ← 689 变成 720
```

按 AI 键**不再改变音量**（keylayout 里没有 720 的映射）。

## 4. 对外接口（给别的 App 用）

Magisk 模块 `nh_aikey`：

| 组件 | 路径 | 作用 |
|---|---|---|
| 监听 | `service.sh` | 开机 20s 后定位 `gpio-keys` 设备，`getevent` 阻塞读 |
| 主脚本 | `/data/adb/nh_aikey/action.sh` | 按键时执行（用户自己写） |
| 插件目录 | `/data/adb/nh_aikey/action.d/*.sh` | 目录内所有脚本依次执行 |
| 广播 | `com.nhlocale.aikey.PRESSED` | 任何 App 注册 Receiver 即可收到 |

### 广播协议

```
action : com.nhlocale.aikey.PRESSED
extras : keycode (int, 恒为 720)
         timestamp (long, 毫秒)
```

Manifest 声明：

```xml
<receiver android:name=".YourReceiver" android:exported="true">
    <intent-filter>
        <action android:name="com.nhlocale.aikey.PRESSED"/>
    </intent-filter>
</receiver>
```

**注意**：Android 15 对后台 App 的隐式广播有限制，所以模块内部会先用
`cmd package query-receivers -a <action>` 查出所有声明者，再**逐个显式投递**
（`am broadcast -n pkg/cls`），确保后台/已停止的 App 也能收到。

### 防抖

400 ms 内的重复 DOWN 事件会被忽略（按键抖动与重复上报）。

### keylayout

模块同时提供 `system/usr/keylayout/gpio-keys.kl`：

```
key 114   VOLUME_UP
key 115   VOLUME_DOWN
key 720   F1
```

映射成 `KEYCODE_F1`（131），任何 App 也能直接在 `onKeyDown` 里处理 F1。

## 5. 验证记录

```
# 主脚本
2026-12-07 21:17:12 AI 键按下

# 示例 App（显式广播投递成功）
AIKeyDemo: AI key pressed: keycode=720 ts=1796649433736
```

Toast 被系统抑制（`Suppressing toast ... by user request`）是 Android 15 对后台 App 的策略，
日志与广播本身正常。

## 6. 示例 App

`demo/` 目录：`AndroidManifest.xml` + `src/` + 编译好的 `aikey-demo.apk`。
装到手机后打开一次，按 AI 键即可在 logcat 看到 `AIKeyDemo` 日志。
