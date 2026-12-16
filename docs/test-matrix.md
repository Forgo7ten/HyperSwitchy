# 凭据提供者与自动填充实测对照说明（Xiaomi HyperOS 3.0.7.0）

[返回 README](../README.md) · [HyperOS 机制与排障](hyperos.md)

本文记录在 **Xiaomi HyperOS 3.0.7.0** 上，针对 `credential_service_primary`、`credential_service` 和 `autofill_service` 三项系统设置的对照实测方法、测试矩阵与结论。所有结果仅代表该测试设备与系统版本上的实测现象，不作为全部 HyperOS 机型或版本的通用保证。

> **数据与安全边界**：本轮全部测试均在个人用户（`user 0`）下使用虚拟测试数据完成，未读取、保存或修改真实密码库与账号凭据；遇到通行密钥创建弹窗时仅核验目标提供者并取消。测试结束后，已卸载临时探针应用并将全部系统设置恢复为测试前快照。

---

## 1. 测试环境

| 项目 | 版本 / 信息 |
| --- | --- |
| 设备 | Xiaomi 15 Pro（`haotian`） |
| 系统版本 | **Xiaomi HyperOS 3.0.7.0**（`OS3.0.7.0.WOBCNXM`），Android 16 |
| 测试用户 | 当前个人用户（`user 0`，未涉及工作资料或双开用户） |
| HyperSwitchy | `1.0.0`（`versionCode=1`），Shizuku 已运行并授权 |
| 浏览器 | Google Chrome `158.0.8127.125` |
| 参与测试的密码管理器 | KeePassDX `4.5.9`、Keepass2Android `1.16-r2`、Bitwarden `2026.12.0`、小米密码管理器（`com.miui.contentcatcher`）、Google 密码管理工具（`com.google.android.gms`） |

涉及的三个 `Settings.Secure` 键与组件简称：

- `credential_service_primary`：首选凭据提供者（单组件）
- `credential_service`：启用的凭据提供者列表（`:` 分隔）
- `autofill_service`：传统 Android 自动填充服务（单组件）

下表简称对应完整组件名：

| 简称 | 凭据提供者组件（`CredentialProviderService`） | 自动填充组件（`AutofillService`） |
| --- | --- | --- |
| **KeePassDX（KPX）** | `com.kunzisoft.keepass.free/com.kunzisoft.keepass.credentialprovider.passkey.PasskeyProviderService` | `com.kunzisoft.keepass.free/com.kunzisoft.keepass.credentialprovider.autofill.KeeAutofillService` |
| **Keepass2Android（KP2A）** | `keepass2android.keepass2android/crc645711bb98a3bdacd1.Kp2aCredentialProviderService` | `keepass2android.keepass2android/keepass2android.services.Kp2aAutofillService` |
| **Bitwarden（BW）** | `com.x8bit.bitwarden/com.x8bit.bitwarden.Autofill.CredentialProviderService` | `com.x8bit.bitwarden/com.x8bit.bitwarden.Autofill.AutofillService` |
| **小米** | `com.miui.contentcatcher/com.miui.credential.provider.XiaomiCredentialProviderService` | `com.miui.contentcatcher/com.miui.contentcatcher.autofill.services.MiuiAutofillService` |
| **Google（GMS）** | `com.google.android.gms/com.google.android.gms.auth.api.credentials.credman.service.PasswordAndPasskeyService` | `com.google.android.gms/com.google.android.gms.autofill.service.AutofillService` |

---

## 2. 测试方法

为区分“设置已写入”与“目标密码管理器确实被唤起”，测试覆盖三条独立调用链路，并在每次切换后不重启设备直接复测：

1. **传统 Android Autofill 链路（验证探针 `:credprobe` / `com.test.credprobe`）**
   - 页面包含标准 `EditText` 用户名/密码输入框（`autofillHints="username"/"password"`，`isCredential=false`），调用 `AutofillManager.requestAutofill()` 并点击用户名输入框触发焦点与输入法。
   - 同时核对：`AutofillManager.isEnabled()` / `getAutofillServiceComponentName()`、`dumpsys autofill`、`logcat` 中 `AutofillSession` 与目标服务 `bindService` 日志，以及屏幕上是否弹出可见填充提示。
2. **原生 Credential Manager API 链路（验证探针 `:credprobe`）**
   - 直接调用 Android 平台 `CredentialManager.createCredential()`（`TYPE_PASSWORD_CREDENTIAL`，无需 `assetlinks.json`）与 `getCredential()`（同时包含 `TYPE_PASSWORD_CREDENTIAL` 和 `TYPE_PUBLIC_KEY_CREDENTIAL`）。
   - 核对系统 `com.android.credentialmanager/.CredentialSelectorActivity` 弹窗文案及 `CredentialManager` 服务绑定日志。
3. **浏览器真实 WebAuthn Passkey 链路（Chrome → `https://webauthn.io`）**
   - 在 `webauthn.io` 填入临时测试用户名并点击 `Register` 触发 `navigator.credentials.create()`。
   - 核对系统 `CredentialSelectorActivity` 弹窗指向的默认保存提供者（核验后均按返回键取消，不保存真实凭据）。
4. **附加验证**
   - **独立写入联动检测**：仅执行 `settings --user 0 put secure credential_service_primary ...`（及 `credential_service`），不写 `autofill_service`，等待后回读三项设置。
   - **Android 15+ 融合自动填充检测**：探针对输入框设置 `View.setIsCredential(true)` 与 `setPendingCredentialRequest(...)`，观察系统 `FillUi` 行为。

---

## 3. 对照矩阵一：`autofill_service` 与 `credential_service_primary` 相同 / 不同 / 置空

| 编号 | 组合类型 | `credential_service_primary` | `credential_service` | `autofill_service` | 传统 Autofill 表单（原生探针） | 原生 `CredentialManager`（创建 / 获取） | Chrome WebAuthn（`webauthn.io` 注册） |
| --- | --- | --- | --- | --- | --- | --- | --- |
| A1 | 相同（基线） | KeePassDX | `KPX : 小米` | **KeePassDX** | 绑定 `KeeAutofillService`；**屏幕可见弹出「使用 KeePassDX 登录」** | 弹窗指向 **KeePassDX** | 弹窗指向 **KeePassDX** |
| A2 | 不同 | KeePassDX | `KPX : 小米` | **Bitwarden** | `AutofillSession` 绑定 **Bitwarden** | 仍指向 **KeePassDX** | 仍指向 **KeePassDX** |
| A3 | 不同 | **Keepass2Android** | `KP2A : 小米` | **KeePassDX** | 绑定 `KeeAutofillService`；**屏幕可见弹出「使用 KeePassDX 登录」** | 弹窗指向 **Keepass2Android** | 弹窗指向 **Keepass2Android** |
| A4 | 不同 | KeePassDX | `KPX : 小米` | **小米** | 绑定 `MiuiAutofillService` | 仍指向 **KeePassDX** | 仍指向 **KeePassDX** |
| A5 | 不同 | KeePassDX | `KPX : 小米` | **Google** | 绑定 GMS `AutofillService` | — | 仍指向 **KeePassDX** |
| A6 | 置空 | KeePassDX | `KPX : 小米` | **`null`（已删除）** | `AFM enabled=false`、`INPUT_UNAVAILABLE`（传统填充失效） | 仍指向 **KeePassDX** | 仍指向 **KeePassDX** |
| A7 | 相同（KP2A） | Keepass2Android | `KP2A : 小米` | **Keepass2Android** | 绑定 `Kp2aAutofillService`（日志回调 `BuildEntryDatasets found 0 entries`） | 弹窗指向 **Keepass2Android** | — |
| A8 | 相同（GMS） | Google | `Google : 小米` | **Google** | 绑定 GMS `AutofillService` | 弹窗指向 **Google 密码管理工具** | — |
| A9 | 相同（BW） | Bitwarden | `BW : 小米` | **Bitwarden** | 绑定 Bitwarden `AutofillService`（无可见卡片） | 已绑定 `BW CredentialProviderService`，但 10 秒超时回退小米 | — |

### 矩阵一结论

1. **`autofill_service` 真实有效且即时生效（无需重启）。** 更改后 `dumpsys autofill`、`AutofillManager` 与实际绑定的 `AutofillService` 立即切换；删除（`null`）后传统自动填充立即关闭。
2. **`autofill_service` 与 `credential_service_primary` 在系统层面完全独立：**
   - Passkey / Credential Manager 请求（无论原生还是 Chrome WebAuthn）**只看 `credential_service_primary` 与 `credential_service`**，不受 `autofill_service` 不同或置空的影响。
   - 传统表单自动填充**只看 `autofill_service`**，不受 `credential_service_primary` 影响（见 A3：首选为 KP2A、Autofill 为 KeePassDX 时，WebAuthn 弹 KP2A，传统表单仍弹「使用 KeePassDX 登录」）。
3. **仅写 `credential_service_primary` 不会自动改写 `autofill_service`。** 单独用 `settings put secure` 修改 `credential_service_primary`（或同时修改 `credential_service`）后回读，`autofill_service` 保持原值不变。两项同步变化是由上层设置界面（如系统「密码和账号」首选切换，或 HyperSwitchy 开启「跟随首选凭据提供者」时）主动同时写入的。
4. **让 `autofill_service` 真正可见生效的条件：**
   - 系统侧需写入目标 `AutofillService` 组件；
   - 目标密码管理器自身需允许响应当前场景（KeePassDX 在无匹配项时也提供手动「使用 KeePassDX 登录」入口；KP2A 收到 `onFillRequest` 后无匹配条目默认不弹卡片；Bitwarden 在本机刚安装未登录且 `MIUIOP(10008)` 为 `ignore` 时未返回响应）；
   - Chrome 的**普通网页账号密码填充**还需在 Chrome 内开启「设置 → 自动填充服务 → 使用其他服务进行自动填充」（不影响 Chrome 的 Passkey 走 Credential Manager）。

---

## 4. 对照矩阵二：`credential_service` 排序、Google 共存与小米提供者（Chrome WebAuthn）

以下测试全部固定 `credential_service_primary = KeePassDX`、`autofill_service = KeePassDX`，仅改变 `credential_service` 内容与顺序，在 Chrome `webauthn.io` 触发 Passkey 创建：

| 编号 | `credential_service` 配置 | Chrome WebAuthn 弹窗指向 | 现象说明 |
| --- | --- | --- | --- |
| B1 | `KeePassDX : 小米` | **KeePassDX** | 正常指向首选提供者 |
| B2 | `KeePassDX`（移除小米） | **KeePassDX** | 本机此次测试未复现“移除小米不触发” |
| B3 | `KeePassDX : Google : 小米`（Google 居中） | **Google 密码管理工具** | **被 Google 抢占** |
| B4 | `KeePassDX : 小米 : Google`（Google 置末） | **Google 密码管理工具** | **被 Google 抢占** |
| B5 | `Google : KeePassDX : 小米`（Google 置首） | **Google 密码管理工具** | **被 Google 抢占** |
| B6 | `KeePassDX : Google`（无小米） | **Google 密码管理工具** | **被 Google 抢占** |

### 矩阵二结论

1. **在 Xiaomi HyperOS 3.0.7.0 的 Chrome WebAuthn 场景下，Google 无法与第三方首选共存：** 只要 `credential_service` 中启用了 Google（`PasswordAndPasskeyService`），**无论 Google 排在最前、中间还是最后，也无论是否保留小米**，系统弹窗均会直接指向 **Google 密码管理工具**（且该 ROM 的 `CredentialSelectorActivity` 对话框仅提供「取消 / 继续」，未提供切换其他提供者的入口）。
2. **解决方法：** 仅调整 `credential_service` 顺序无法规避 Chrome WebAuthn 抢占；如需第三方密码管理器接管 Passkey，须在「其他凭据提供者」中**关闭 Google 密码管理工具**。
3. **关于小米提供者：** 本轮在 `webauthn.io` 和原生探针中移除小米（B2）均能正常唤起 KeePassDX，但考虑到早期测试曾观察到部分场景异常，HyperSwitchy 默认保留小米提供者属于保守兼容策略。
4. **原生密码创建 vs Chrome WebAuthn 差异：** 在原生探针调用 `createCredential(TYPE_PASSWORD_CREDENTIAL)` 且配置为 `KeePassDX : 小米 : Google` 时，弹窗仍指向 KeePassDX，未复现抢占；但真实浏览器 WebAuthn Passkey（`CreatePublicKeyCredential`）必然触发抢占，因此不能用普通密码创建测试代替 WebAuthn 验收。

---

## 5. HyperOS 3.0.7.0 其他实测细节

- **Android 15+ Autofill-CredMan 融合布局异常**：`dumpsys autofill` 显示 `mAutofillCredmanIntegrationEnabled=true`，但探针在输入框启用 `setIsCredential(true)` + `setPendingCredentialRequest` 后，`FillUi` 抛出 `InflateException`（`com.android.credentialmanager:layout/credman_dropdown_presentation_layout` 无法加载 `TextView` / `ImageView`）。这意味着该系统版本下传统登录框仍主要依赖独立的 `autofill_service` 链路。
- **HyperSwitchy 界面排序与写入排序分离**：
  - 界面列表由 [ProviderRepository.kt](../app/src/main/java/com/lee/hyperswitchy/ProviderRepository.kt) 按「非 Google 在前、Google 沉底，再按显示名排序」生成；
  - 写入 `credential_service` 的顺序由 [ProviderSettings.kt](../app/src/main/java/com/lee/hyperswitchy/ProviderSettings.kt) 按固定权重 `首选(0) → 其他第三方(1) → 小米(2) → Google(3)` 计算，不依赖界面勾选先后。
- **HyperSwitchy UI 写入与恢复**：同步验证了通过应用界面切换首选、关闭/重开自动填充跟随、独立选择自动填充、开关 Google（触发兼容提示）、跳转系统「密码和账号」设置页，以及点击「恢复原始配置」完整还原全部三项设置。
