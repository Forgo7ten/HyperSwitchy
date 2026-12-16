<p align="center">
  <img src="icon.svg" width="96" height="96" alt="HyperSwitchy" />
</p>

<h1 align="center">HyperSwitchy</h1>

<p align="center">
  面向小米 HyperOS 的系统助手、长按电源键与通行密钥（Passkey）／自动填充提供者切换工具
</p>

<p align="center">
  <img alt="Android API 33+" src="https://img.shields.io/badge/Android-13%2B%20(API%2033%2B)-3DDC84?logo=android&logoColor=white" />
  <img alt="Passkey API 34+" src="https://img.shields.io/badge/Passkey%20%2F%20CredMan-Android%2014%2B-4285F4" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Material 3" src="https://img.shields.io/badge/UI-Jetpack%20Compose%20%2F%20Material%203-6750A4" />
  <img alt="Shizuku" src="https://img.shields.io/badge/Privilege-Shizuku%20(No%20Root)-009688" />
  <img alt="License: GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue" />
</p>

---

## 简介

在国行 HyperOS 上，系统设置常隐藏或限制修改**默认数字助理**、**长按电源键行为**以及**系统通行密钥（Passkey）提供者**，用户往往需要反复通过电脑执行 ADB 命令。

**HyperSwitchy** 通过 [Shizuku](https://shizuku.rikka.app/)（无需 Root、无需无障碍监听按键）直接读取和修改对应系统配置，并在首次修改前保存原始配置以便随时还原。

## 核心功能

| 页面 | 功能说明 |
| --- | --- |
| **助手** | 独立配置长按电源键动作（关机菜单 / 直启超级小爱 / 跟随系统数字助理）与系统默认数字助理（动态发现语音交互服务及 `ACTION_ASSIST` 应用）；自动检测 HyperOS「后台弹出界面」权限（AppOp `10021`）与后台省电冻结状态（`MILLET_NO_RESTRICT_APP`）并引导修复；内置超级小爱兼容提示与系统快捷手势入口。 |
| **凭据** | 动态发现本机已安装的 `CredentialProviderService` 与 `AutofillService`；支持单选首选凭据提供者、独立开关其他启用项、自动填充跟随首选或解耦单独选择、跳转系统凭据设置页，以及一键恢复三项原始配置。 |
| **设置** | 查看与管理 Shizuku 授权状态（预留 Dhizuku 检测入口）、切换浅色 / 深色 / 跟随系统主题与 Material You 动态取色、查看版本与第三方开源许可。 |

## 环境要求

- **系统版本**：Android 13+（`minSdk 33`）；系统凭据／通行密钥提供者切换需要 **Android 14+**（API 34+）。
- **权限后端**：已安装并启动 [Shizuku](https://shizuku.rikka.app/guide/setup/)（支持无线调试或电脑 ADB 启动，无需 Root）。
- **系统兼容**：电源键路由与后台弹出权限依赖小米 HyperOS 机制，已在国行 **Xiaomi HyperOS 3.0.7.0（Android 16）** 真机实测，不保证兼容全部机型或 ROM。

## 安装与使用

1. 从 Releases 下载安装包，或[从源码构建 APK](docs/development.md#build)。
2. 安装并启动 **Shizuku**，打开 HyperSwitchy 并授予 Shizuku 权限。
3. **切换语音助手**：
   - 在「助手」页选择默认数字助理，并将长按电源键设为「跟随系统数字助理」。
   - 若长按仅闪一下无界面（或在第三方应用内只闪框），按页面提示授予「后台弹出界面」权限并将目标助手的电量消耗／省电策略设为「无限制」（详情见 [HyperOS 行为与排障](docs/hyperos.md#popup)）。
4. **切换通行密钥／密码管理器**：
   - 在「凭据」页选择「首选凭据提供者」（如 KeePassDX、Keepass2Android、Bitwarden 等），按需开启或关闭「跟随首选凭据提供者」。
   - 修改后立即生效，无需重启；重新发起 Passkey 或表单填充请求即可验证。

## 重要兼容说明（HyperOS 实测）

- **`autofill_service` 与 `credential_service_primary` 相互独立**：Passkey / Credential Manager 请求只看 `credential_service_primary` 与 `credential_service`；传统表单自动填充只看 `autofill_service`。
- **Chrome WebAuthn 与 Google 共存限制**：在 Xiaomi HyperOS 3.0.7.0 实测中，只要 `credential_service` 启用了 Google 密码管理工具，无论其排在何处，Chrome WebAuthn 弹窗都会被 Google 抢占；关闭 Google 后即可正常路由到第三方首选提供者。
- **不接触密码库内容**：HyperSwitchy 仅调整系统路由配置，不读取、迁移或保存任何密码与通行密钥；「恢复原始配置」仅还原系统设置，不影响已创建的凭据。

完整实测数据见 [Xiaomi HyperOS 3.0.7.0 凭据与自动填充实测对照矩阵](docs/test-matrix.md) 与 [HyperOS 机制与排障](docs/hyperos.md)。

## 项目结构与本地构建

仓库包含两个 Gradle 模块：

- `:app` — HyperSwitchy 主应用（`com.lee.hyperswitchy`）
- `:credprobe` — 轻量级独立验证工具（`com.test.credprobe`），用于快速触发传统 Autofill 与原生 Android `CredentialManager` 请求并观察日志与弹窗路由

```sh
# 单元测试、Lint 与主应用 Debug APK
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --continue

# 构建验证探针 APK（可选）
./gradlew :credprobe:assembleDebug
```

详细工具链要求、源码导航与排障见 [开发与贡献文档](docs/development.md)。

## 文档导航

- [HyperOS 机制、兼容限制和排障](docs/hyperos.md)
- [Xiaomi HyperOS 3.0.7.0 凭据与自动填充实测对照矩阵](docs/test-matrix.md)
- [构建、代码导航与贡献](docs/development.md)

## 问题反馈

提交 Issue 时请附带 App 版本、机型、ROM 与 Android 版本、目标助手或密码管理器版本、复现步骤及脱敏后的设置读回值，参考 [问题报告说明](docs/development.md#report-an-issue)。请勿上传真实账号、密码库、通行密钥内容、设备序列号或完整原始日志。

## 开源协议

本项目采用 [GNU General Public License v3.0 (GPL-3.0-or-later)](LICENSE) 开源。

## 致谢与声明

- 感谢 [Shizuku](https://github.com/RikkaApps/Shizuku-API) 提供免 Root 权限能力。
- 本项目与小米（Xiaomi / HyperOS）及文中提及的第三方助手、密码管理器无隶属关系。
