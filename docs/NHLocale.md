# NetHunter 汉化方案（cepheus / Android 15）

给 Kali NetHunter App（`com.offsec.nethunter` 2026.3）做中文界面的完整实现记录。

**核心结论：不要重打包 APK。** 正确做法是 **RRO 资源覆盖层 + Xposed 兜底**。

---

## 1. 为什么不能重打包

| 尝试 | 结果 |
|---|---|
| `apktool d` → 加 `values-zh-rCN` → `apktool b` | 失败：`resource 'drawable/$mtrl_...' has invalid entry name` |
| `apktool b --use-aapt2` | 同样失败：APK 被 **resource shrinker** 处理过，存在 `$` 开头的匿名资源名，aapt2 拒绝重编译 |
| 删掉那些 `$` 资源 | 会导致 Material 开关/勾选控件 inflate 崩溃，不能删 |

另外重打包必须**重新签名** → 必须卸载官方 App → App 数据丢失，且官方更新无法覆盖安装。

---

## 2. 最终架构：两层

### 第一层：RRO 资源覆盖层（主力，稳定）

Android 原生 Runtime Resource Overlay，替换目标应用的资源值，**不改目标 APK、不动签名**。

```
/data/adb/modules/nh_overlay/system/product/overlay/NHLocaleOverlay/NHLocaleOverlay.apk
```

清单：

```xml
<manifest package="com.nhlocale.overlay">
    <overlay android:targetPackage="com.offsec.nethunter"
             android:isStatic="true" android:priority="1"/>
    <application android:hasCode="false"/>
</manifest>
```

资源文件需**同时**提供 `res/values/strings.xml`（默认值）和 `res/values-zh-rCN/strings.xml`，
否则 aapt2 会以 `removing resource ... without required default value` 把条目全部丢弃。

`isStatic=true` + 放在 `product/overlay` → 开机自动生效，无需 `cmd overlay enable`。

### 第二层：Xposed 模块（兜底硬编码）

NetHunter 有一批字符串**硬编码在 dex 里**（`Root Status`、`HID Status`、`CAN Status`、`Network Interface Status` 等），
资源覆盖层管不到，用 Xposed 运行时替换：

| 钩子 | 用途 |
|---|---|
| `Resources.getString(int)` | 按资源名映射 |
| `Resources.getText(int)` | 同上 |
| `Resources.getStringArray(int)` | 按文本映射（带 ThreadLocal 防重入） |
| `TextView.setText(CharSequence)` | 按字面量映射，含 **Spanned** 分支（长度一致时保留 span） |
| `MenuItemImpl.setTitle(...)` | 抽屉菜单标题（首次 inflate 有效） |

---

## 3. 踩过的坑（重要）

| # | 现象 | 原因 | 解决 |
|---|---|---|---|
| 1 | 模块日志里没有新代码的输出 | **ART 缓存了旧 dex** | 每次改代码**必须 `versionCode +1`** 并重启 |
| 2 | `getStringArray` 钩子里 `StackOverflowError` | 钩子内部又调同名方法 | `ThreadLocal<Boolean>` 防重入 |
| 3 | 界面时而中文时而英文 | 菜单重绘走 `MenuItem` 缓存路径；列表重绑走 Spanned | 补 `MenuItem` 钩子 + Spanned 分支 |
| 4 | Vector 管理器看不到新模块 | 它拉取全量包列表的 IPC 超 binder 缓冲（`DeadObjectException: small parcel`） | 把模块做成**系统应用**（Magisk 挂 `/system/priv-app`） |
| 5 | `vector-cli modules enable` 后仍报 `Failed to find path` | CLI 写入的 `apk_path` 为空 | 直接改 `/data/adb/lspd/config/modules_config.db` 填路径 |
| 6 | 覆盖层装上但无效 | 只有 `values-zh-rCN` 没有默认 `values` | 两套都放 |
| 7 | `cmd overlay enable` 报 `SecurityException: commit failed` | 静态覆盖层已启用 | 无需操作，`[x]` 即已启用 |

---

## 4. 构建步骤

### 4.1 覆盖层

```bash
mkdir -p res/values res/values-zh-rCN
# 两份内容相同的 strings.xml（key 与目标应用一致）
aapt2 compile --dir res -o res.zip
aapt2 link -o overlay.apk -I android.jar --manifest AndroidManifest.xml \
      -R res.zip --min-sdk-version 26 --target-sdk-version 35 --auto-add-overlay
zipalign -f -p 4 overlay.apk overlay-aligned.apk
apksigner sign --ks keystore.jks --out NHLocaleOverlay.apk overlay-aligned.apk
```

推送为 Magisk 模块：

```bash
mkdir -p /data/adb/modules/nh_overlay/system/product/overlay/NHLocaleOverlay
cp NHLocaleOverlay.apk /data/adb/modules/nh_overlay/system/product/overlay/NHLocaleOverlay/
# module.prop 里写 id/name/version/description
reboot
cmd overlay list | grep nhlocale     # 应显示 [x] com.nhlocale.overlay
```

### 4.2 Xposed 模块

```bash
javac -source 8 -target 8 -bootclasspath android.jar -cp api-82.jar -d classes src/com/nhlocale/*.java
d8 --release --min-api 26 --lib android.jar --classpath api-82.jar --output dex classes/*.class
# 打包：classes.dex + assets/xposed_init(内容 com.nhlocale.Hook) + AndroidManifest.xml
zip -0 apk resources.arsc && zip apk classes.dex AndroidManifest.xml assets/xposed_init
zipalign -f -p 4 ... && apksigner sign ...
```

> `resources.arsc` **必须不压缩**（Android 11+ 要求 4 字节对齐），否则安装报 `Failed parse during installPackageLI`。

安装为系统应用（否则 Vector 识别不到）：

```bash
mkdir -p /data/adb/modules/nh_locale/system/priv-app/NHLocale
cp nh-locale.apk /data/adb/modules/nh_locale/system/priv-app/NHLocale/NHLocale.apk
pm uninstall com.nhlocale      # 若已作为普通应用安装过
reboot
vector-cli modules ls           # 应出现 com.nhlocale enabled
vector-cli scope set com.nhlocale com.offsec.nethunter/0
```

---

## 5. 词表

| 文件 | 说明 |
|---|---|
| `zh-all.tsv` | `资源名<TAB>中文`，362 条，覆盖主界面与常用子页 |
| `extras.tsv` | `英文原文<TAB>中文`，用于 dex 硬编码串 |

新增翻译：往 tsv 加行 → 重新生成 `strings.xml` 与 `ZhMap/ZhText` → 重编覆盖层（改 `versionCode`）→ 重启。

应用自有字符串共 **943 条**，当前覆盖 **362 条**（主界面、抽屉、设置、Chroot 管理器、HID、USB Arsenal、MAC 修改器、音频、VNC 等）。

---

## 6. 回滚

```bash
# 移除覆盖层
rm -rf /data/adb/modules/nh_overlay && reboot

# 移除汉化模块（Vector 里停用即可，或）
rm -rf /data/adb/modules/nh_locale && reboot
```

NetHunter 本体未被修改，回滚后立即恢复英文界面。
