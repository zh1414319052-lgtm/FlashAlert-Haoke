# 来电短信闪光提醒 · 浩科社区优化版 / Flash Alert (Haoke Edition)

> **正式版公开下载入口 / Official Download Page**: [浩科工具站 · 来电短信闪光提醒详情页 (`https://www.haoke.org/software/63ae1a5a70b72c77`)](https://www.haoke.org/software/63ae1a5a70b72c77)
>
> **上游开源项目 / Upstream Project**: [FlashAlert by Jose (`@jnda`)](https://gitlab.com/jnda/FlashAlert) · 上游基线提交 `aaf047e5b0a91c8a9b0be5102e39a7bed5da0739`（`v3.0.3`）  
> **开源协议 / License**: GNU General Public License v3.0 or later (`GPL-3.0-or-later`)，完整保留上游版权与作者归属。

---

## 🇨🇳 简体中文说明（当前正式版：`3.0.3-haoke.1` / `versionCode: 23384380`）

### 本版核心优化与新增功能
- **完整中英文双语与系统首选语言跟随**：严格按系统首选语言列表第一项自动匹配简体中文或英文（非中英文默认英文），覆盖桌面名称、页面标题、设置项、弹窗、小组件与系统快捷开关磁贴。
- **10 项实用增强功能**：
  1. **一键闪光节奏预设**：急促高频、心跳双闪、呼吸慢闪、三连短闪、SOS 摩斯、轻柔单闪 6 组预设一键填入与高亮回显。
  2. **智能防打扰与翻转感应**：仅在静音/震动时闪光、距离传感器口袋防误触、智能翻转提醒（手机朝下用后置闪光灯，朝上自动切屏幕边缘呼吸光）。
  3. **临时暂停提醒**：支持一键暂停 30 分钟 / 1 小时 / 2 小时 / 至明早 08:00，到点自动恢复并同步桌面小组件与状态栏磁贴。
  4. **电池优化防杀体检**：权限诊断新增第 9 项「电池优化白名单」一键检测与跳转。
  5. **单应用专属边缘光色**：可在应用通知列表中为单个 App 自定义屏幕边缘光颜色与指示色点。
  6. **本地关键词过滤**：支持短信与应用通知纯本地白名单/黑名单关键词过滤。
  7. **重要联系人（VIP）规则**：支持通讯录选取或手动添加 VIP，配置专属节奏、边缘光色并可穿透静默时段与勿扰模式。
  8. **一键快速止闪**：闪光过程中翻转手机或轻按音量键即可立刻止闪。
  9. **本地触发与拦截记录**：纯本地环形保留最近 50 条触发、VIP 穿透、拦截原因与止闪记录，便于排查未闪原因。
  10. **可调亮度快捷手电筒与 SOS 应急灯**：多档硬件亮度调节、常亮手电筒与标准摩斯电码 SOS 求救频闪。
- **全新软件图标与「光学信号仪 · Beacon Optical」深浅色 UI**：
  - 全新自适应图标（深曜石径向光学底 + 琥珀金闪电与双层琥珀/青绿脉冲光弧 + Android 13+ 单色主题图标）。
  - 全量重绘暖陶瓷浅色 / 暗室光学深色界面、曜石黑总控主卡、暗室手电筒光学腔体、1×1 与 4×1 桌面小组件、平滑 Fragment 转场动效，以及全应用统一 24dp 圆角弹窗。
- **核心缺陷修复**：修复屏幕边缘光与锁屏唤醒、摄像头/手电筒状态竞争、JSON 配置导入导出完整性、通知过滤与主题切换弹窗复现等问题。
- **浩科签名版本更新检查（Android v2）**：仅通过只读 HTTPS 访问 `https://www.haoke.org/api/client-updates/v2/Android/fr.jnda.android.flashalert.haoke/stable`，使用内置固定 Ed25519 公钥验签并严格核对软件 ID、包名、签名证书指纹、有效期与防回滚；支持前台温和检查与「关于 → 检查浩科版更新」手动检查，**零遥测、零广告、零账号收集、未启用旧远程弹窗**。

### 正式版身份与校验信息
- **包名（Application ID）**：`fr.jnda.android.flashalert.haoke`（与官方包名 `fr.jnda.android.flashalert` 独立共存）
- **正式版本**：`3.0.3-haoke.1`（`versionCode: 23384380`）
- **系统与架构要求**：Android 7.0+（API 24+），纯 Java/Kotlin 无原生 `.so`，通用支持 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64`
- **正式安装包大小**：`3,796,197` 字节（约 3.62 MB）
- **正式安装包 SHA-256**：`82224f8a8a51cf024e47682c295dc36cc77849ac2c712f85127cc7d284ece5a0`
- **发布签名证书 SHA-256**：`49e50f7101fe5488ae768038bd82a0591f72e195cb77c8f277bc0adf13ce4a70`（独立 RSA-3072 PKCS12 签名，v2/v3 验签通过）
- **权限说明**：在保留上游来电/短信/通知/闪光/精确闹钟/悬浮窗等原有功能权限基础上，仅新增 `android.permission.INTERNET` 用于只读浩科签名版本更新检查。

### 验证状态与已知边界
- **自动化测试**：23 个测试套件、100 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过），覆盖核心逻辑、10 项新增功能、中英本地化与真实生产签名信封 Ed25519 互通验签。
- **静态分析与安全审计**：`lintDebug` 0 错误；APK 归档与 `inspect_apk` 检查无私钥、无凭据、无调试类泄漏，无遥测与旧弹窗模块。
- **真机验收边界**：上一版同源码 QA 构建已在 Android 17 真机完成冷启动、首次引导、浅色/深色主控台、临时暂停、手电筒常亮/SOS、触发记录、关于页、设置中心、节奏配置、自定义配置及 VIP/权限诊断弹窗逐屏视觉与交互验证；最终圆角弹窗收尾与正式签名 Release 包按用户指令跳过重复真机安装测试，真实来电/短信蜂窝到达和桌面小组件宿主摆放需按实际设备系统策略使用验证。

### 本地构建方式
本仓库不包含任何签名私钥或密码。使用 JDK 17 与 Android SDK（compileSdk 37）执行：
```bash
# 调试构建与全量单元测试
./gradlew testDebugUnitTest lintDebug assembleDebug

# 使用外部独立签名环境变量构建正式 Release 包
export FLASHALERT_KEYSTORE_PATH="/path/to/your-release.p12"
export FLASHALERT_KEYSTORE_ALIAS="your-alias"
export FLASHALERT_STORE_PASS="***"
export FLASHALERT_KEY_PASS="***"
./gradlew assembleRelease
```

---

## 🇺🇸 English Overview (Release `3.0.3-haoke.1` / `versionCode: 23384380`)

**Flash Alert (Haoke Edition)** is a community-enhanced Android fork of [FlashAlert](https://gitlab.com/jnda/FlashAlert) (`v3.0.3`, commit `aaf047e5`) distributed under **GPL-3.0-or-later**.

- **Official Download Page**: [Haoke Tools Software Page (`https://www.haoke.org/software/63ae1a5a70b72c77`)](https://www.haoke.org/software/63ae1a5a70b72c77)
- **What's New in `3.0.3-haoke.1`**:
  - Full Simplified Chinese & English localization following the device's primary system language.
  - 10 new utilities: 6 one-tap flash pattern presets, silent/vibrate-only & pocket proximity guard & smart flip auto-switching, temporary snooze/pause (30m / 1h / 2h / until 08:00), battery-optimization whitelist diagnostics, per-app custom edge flash color, local keyword whitelist/blacklist filter, VIP contact DND/quiet-hours bypass, flip/volume-key quick stop, 50-entry local alert history, and adjustable-brightness torch & SOS strobe.
  - Brand-new adaptive launcher icon & **Beacon Optical** light/dark design system across all screens, 24dp rounded Material 3 dialogs, 1×1 and 4×1 home-screen widgets, and smooth fragment transitions.
  - Read-only **Haoke Android v2 Ed25519 signed update checks** (Settings/About manual check + quiet foreground check; zero telemetry, zero ads, no legacy remote popup).
- **Release Metadata**:
  - `applicationId`: `fr.jnda.android.flashalert.haoke`
  - `minSdk`: 24 (Android 7.0+) · Pure JVM/Kotlin (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`)
  - APK Size: `3,796,197` bytes · SHA-256: `82224f8a8a51cf024e47682c295dc36cc77849ac2c712f85127cc7d284ece5a0`
  - Signing Certificate SHA-256: `49e50f7101fe5488ae768038bd82a0591f72e195cb77c8f277bc0adf13ce4a70`
  - Verification: 23 unit-test suites (100 tests, 0 failures/errors/skipped), `lintDebug` 0 errors, static APK & signature checks passed. Real-device UI/flow verification completed on Android 17 prior to final rounded-dialog polish and release signing (final re-install skipped per user instruction).

---

## Upstream Attribution & Support

Original project **FlashAlert** by Jose (`@jnda`):
- Upstream Repository: https://gitlab.com/jnda/FlashAlert
- Upstream F-Droid Listing: https://f-droid.org/packages/fr.jnda.android.flashalert/
- Support Upstream Author: [Liberapay](https://liberapay.com/jonda/donate) · [Buy Me a Coffee](https://buymeacoffee.com/jonda)
- Contributors: see [CONTRIBUTORS.md](CONTRIBUTORS.md) and [LICENSE](LICENSE).
