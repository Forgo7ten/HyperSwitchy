# 开发与贡献

[返回 README](../README.md)

<a name="build"></a>

## 构建与本地检查

- **工具链**：项目使用 **Gradle Wrapper 9.6.0**、**AGP 9.5.3**（内置 Kotlin 支持）、**Kotlin Compose 插件 2.2.10**、**JDK 21 LTS**（兼容 JDK 17–25）。Java 编译目标为 JVM 11。
- **Android SDK**：`compileSdk 37`、`targetSdk 37`、`minSdk 33`。可通过 Android Studio SDK Manager 安装，并在环境变量 `ANDROID_HOME` 或本机 `local.properties` 中设置 `sdk.dir`（不要提交个人 SDK 路径）。
- **网络与代理**：首次构建需要访问 Gradle 分发地址、Google Maven 与 Maven Central。若本机使用代理，可在用户全局 `~/.gradle/gradle.properties` 中配置 `systemProp.http.proxyHost` / `systemProp.https.proxyHost` 与端口，避免把个人代理配置提交到仓库。

从工程根目录运行：

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --continue
```

如需同时构建验证探针 `:credprobe`：

```sh
./gradlew :credprobe:assembleDebug
```

Windows PowerShell：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --continue
```

| 内容 | 路径（相对仓库根目录） |
| --- | --- |
| 单元测试 XML | `app/build/test-results/testDebugUnitTest/` |
| 单元测试 HTML | `app/build/reports/tests/testDebugUnitTest/index.html` |
| Lint HTML | `app/build/reports/lint-results-debug.html` |
| 主应用 Debug APK | `app/build/outputs/apk/debug/app-debug.apk` |
| 验证探针 Debug APK | `credprobe/build/outputs/apk/debug/credprobe-debug.apk` |

`--continue` 让互不依赖的任务尽量跑完；仍需查看退出码与各任务报告。不要把 assemble 成功当作单测、Lint 或设备测试都通过。debug APK 使用本机构建签名，不一定能直接覆盖另一台机器打出的同包应用，请勿直接卸载来绕过冲突（可能丢失已保存的原始配置）。

<a name="release"></a>

## Release 签名与发布

[app/build.gradle.kts](../app/build.gradle.kts) 通过环境变量读取 Release 签名配置，未设置环境变量时自动构建未签名的 Release APK（便于 F-Droid 等环境进行可复现构建校验）。

### 1. 本地签名构建

建议将正式签名密钥（`.jks` / PKCS#12）存放在仓库目录之外的私有位置（如 `~/.local/share/android-keys/`，权限 `600`）并做好加密备份，**切勿放入仓库目录**。需要本地打包签名 Release APK 时，通过临时环境变量传入：

```sh
read -rsp "Keystore password: " KS_PW; echo
RELEASE_KEYSTORE_PATH="/path/to/release.jks" \
RELEASE_KEY_ALIAS="your-alias" \
RELEASE_KEYSTORE_PASSWORD="$KS_PW" \
RELEASE_KEY_PASSWORD="$KS_PW" \
./gradlew :app:assembleRelease
unset KS_PW
```

构建产物位于 `app/build/outputs/apk/release/app-release.apk`。

### 2. GitHub Actions 自动签名发布

[.github/workflows/release.yml](../.github/workflows/release.yml) 负责自动测试、R8 打包、V2/V3 签名、`apksigner` 校验、生成 `.sha256` 校验文件并发布 GitHub Release。

在 GitHub 仓库的 **Settings → Secrets and variables → Actions → Repository secrets**（注意不是 Variables，也不是 Environment secrets）配置以下 4 项：

| Repository secret 名称 | 说明 |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | 密钥文件的单行 Base64（`base64 -w 0 /path/to/release.jks`） |
| `RELEASE_KEYSTORE_PASSWORD` | Keystore 密码 |
| `RELEASE_KEY_ALIAS` | 证书别名（可用 `keytool -list -v -keystore <file>` 查看） |
| `RELEASE_KEY_PASSWORD` | Key 密码（PKCS#12 格式下通常与 Keystore 密码相同） |

也可以在仓库根目录通过 GitHub CLI（`gh`）交互写入（密码不回显、不留终端历史）：

```sh
base64 -w 0 /path/to/release.jks | gh secret set RELEASE_KEYSTORE_BASE64 -R <owner>/<repo>
gh secret set RELEASE_KEY_ALIAS -R <owner>/<repo>
gh secret set RELEASE_KEYSTORE_PASSWORD -R <owner>/<repo>
gh secret set RELEASE_KEY_PASSWORD -R <owner>/<repo>
```

配置完成后，有两种触发发布方式（均会校验 Tag 与 [app/build.gradle.kts](../app/build.gradle.kts) 中的 `versionName` 一致）：

- **手动触发（推荐）**：在 GitHub **Actions → Release → Run workflow** 选择默认分支运行，工作流会自动读取 `versionName` 并创建对应 `v<versionName>` Tag 与 Release。
- **推送 Tag 触发**：先更新 `versionCode` / `versionName` 并提交，再推送对应 Tag（如 `git tag v1.0.0 && git push origin v1.0.0`）。

## 代码导航

| 位置 | 职责 |
| --- | --- |
| [MainActivity.kt](../app/src/main/java/com/lee/hyperswitchy/MainActivity.kt)、[HyperSwitchy.kt](../app/src/main/java/com/lee/hyperswitchy/HyperSwitchy.kt) | Compose 三页导航、外观和回前台刷新。 |
| [AssistantViewModel.kt](../app/src/main/java/com/lee/hyperswitchy/AssistantViewModel.kt) | Shizuku 生命周期、页面状态、串行修改和读回。 |
| [AssistantState.kt](../app/src/main/java/com/lee/hyperswitchy/AssistantState.kt)、[AssistantPage.kt](../app/src/main/java/com/lee/hyperswitchy/AssistantPage.kt) | 助理候选发现、长按模式和权限提示。 |
| [CredentialsPage.kt](../app/src/main/java/com/lee/hyperswitchy/CredentialsPage.kt)、[ProviderRepository.kt](../app/src/main/java/com/lee/hyperswitchy/ProviderRepository.kt)、[ProviderSettings.kt](../app/src/main/java/com/lee/hyperswitchy/ProviderSettings.kt) | 凭据和 Autofill 的界面、组件发现和设置计算。 |
| [IAssistantControl.aidl](../app/src/main/aidl/com/lee/hyperswitchy/IAssistantControl.aidl)、[AssistantControl.kt](../app/src/main/java/com/lee/hyperswitchy/AssistantControl.kt) | Shizuku UserService 提供有限操作，不对 UI 暴露通用 Shell 接口。凭据设置写前比对、写后核对；三项不是原子事务，失败时尝试回退。 |
| [JVM 测试](../app/src/test/java/com/lee/hyperswitchy/)、[设备测试](../app/src/androidTest/java/com/lee/hyperswitchy/) | 测试排序、保留旧首选等纯逻辑；系统服务实际行为需要真机验证。 |
| [ProbeActivity.java](../credprobe/src/main/java/com/test/credprobe/ProbeActivity.java) | 独立验证探针模块 `:credprobe`，用于测试传统 Autofill、融合 Autofill 与原生 `CredentialManager` 调用。 |

## 提交改动前

1. 保持范围聚焦长按电源键、助手与凭据；更改 ROM 私有配置时注明实测机型和版本。不要将“已发现配置键”当作系统支持。
2. 先跑本地测试。牵涉系统路由时，请按[实测对照矩阵](test-matrix.md)的方法验证真实路由、设置读回与恢复。
3. 更新简体中文和英文资源；改文档时逐个核对相对链接。勿提交账号数据、真实凭据、设备序列号、调试签名密钥、SDK 配置或原始日志。

<a name="report-an-issue"></a>

## 报告兼容问题

给出 App 版本、机型、系统版本、目标助手或密码管理器及其版本、是否使用 Shizuku，说明「预期什么、点了什么、实际发生什么」。必要时只附相关设置项及脱敏状态。请勿附真实账号、密码库、通行密钥内容、访问令牌或完整设备日志。

第三方组件和依赖许可可在「设置 → 开源许可」查看相关说明；该页面不是 HyperSwitchy 源码的许可证。
