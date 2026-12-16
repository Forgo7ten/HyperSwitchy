# HyperOS 行为与排障

[返回 README](../README.md)

这里描述的是已在特定系统上观察到的行为和当前版本的实现，不是所有 HyperOS 版本的保证。完整对照数据见 [Xiaomi HyperOS 3.0.7.0 实测对照矩阵](test-matrix.md)。

<a name="power"></a>

## 电源键与系统默认数字助理

两项设置独立。HyperSwitchy 不会为了改长按动作而一起替换默认助手。

| 长按选项 | HyperOS 读取的值 | 在目标机型上的结果 |
| --- | --- | --- |
| 关机菜单 | `none` | 打开电源菜单 |
| 超级小爱 | `launch_voice_assistant` | 使用小米专用入口，忽略默认数字助理 |
| 跟随系统数字助理 | `launch_google_search` | 交给 Android 的默认数字助理；不是强制用 Google |

**默认小爱不等于直启小爱。** 测试过的超级小爱版本在系统标准助理入口禁用了会话 UI，可能表现为长按没有界面。遇到“跟随 + 小爱”时可点页面上的「改为直启超级小爱」。反过来，直启小爱同时保留其他默认助理是合法组合，应用只提示长按仍会走小爱；其他系统入口是否可用取决于 ROM 和助理。

<a name="popup"></a>

## 长按只闪一下，没有出现第三方助手

常见原因有两类，HyperSwitchy 都会在「助手」页自动检测：

1. **检查基础路由**：核对长按是否设为「跟随系统数字助理」，以及系统默认助理是否正确。
2. **后台弹出界面（AppOp `10021`）受限**：在测试过的小米系统上，厂商 AppOp `10021` 被拒绝时，语音会话可能已启动，但后台界面仍被拦截。需要时点「立即授权」并确认，或到目标助理的系统应用权限页手动允许「后台弹出界面」。该权限对目标应用整体生效，切换默认助理不会自动撤销已给旧应用的权限。
3. **HyperOS 后台墓碑冻结（Greezer / Millet）导致仅在桌面有效、应用内只闪框**：
   - **现象**：在桌面长按可正常弹出第三方助手，但在小红书、微信等第三方应用内长按仅出现边缘闪框（`AssistDisclosure`），切回目标助手后才立刻弹出语音界面。
   - **原因**：HyperOS Greezer 默认仅内置豁免超级小爱（`com.miui.voiceassist`），不会动态豁免 `android.app.role.ASSISTANT`。打开第三方应用会触发 Launch Mode Freeze 冻结后台助手进程；在 `freezebinder_enable:true` 下，系统发往语音交互服务的异步（`oneway`）Binder 请求会被挂起在内核队列中不解冻进程，直到手动切到该助手解冻后才执行 `onShow()`。
   - **解决**：点 HyperSwitchy 页面上的「前往应用设置」，进入目标助手的 **电量消耗／省电策略 → 无限制**（系统会将其写入 `PowerKeeper` 数据库、`Settings.System.MILLET_NO_RESTRICT_APP` 与 `deviceidle` 白名单，彻底豁免 Greezer 冻结）。返回 HyperSwitchy 后状态会自动刷新为「无限制」。
4. 如果仍未弹出，参照[问题报告说明](development.md#report-an-issue)记录 ROM、目标应用版本和权限状态。不同 ROM 的设置入口和 AppOp 行为可能不同。

<a name="credentials"></a>

## 通行密钥和传统自动填充不是同一项

| 系统设置（当前 Android 用户） | 说明 |
| --- | --- |
| `credential_service_primary` | 首选凭据提供者。HyperSwitchy 切换时写入单个组件。 |
| `credential_service` | 启用的凭据提供者列表。旧首选变成普通启用项，可在「其他凭据提供者」里关闭。 |
| `autofill_service` | 传统 Android Autofill 服务。它与首选凭据提供者可属于不同应用。 |

设置名见 [AOSP Settings.Secure](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-16.0.0_r2/core/java/android/provider/Settings.java)。[Android 15 起，支持集成的应用也可把 Credential Manager 结果显示在自动填充界面](https://developer.android.com/identity/autofill/credential-manager-autofill)。**看到键盘建议或下拉建议，不等于知道是哪条链路，也不能据此判断是谁设置了传统自动填充服务。**

- **列表里找不到某个密码管理器。** 只有目标应用实际暴露对应的 Android 系统服务，才会出现在该列表。支持普通自动填充不代表也支持系统通行密钥提供者，反之亦然。请先核对应用及版本；不要仅根据应用名称判断是否支持。
- **首选换了，普通表单仍由旧应用接收。** 检查「跟随首选凭据提供者」开关。只有同一应用有唯一匹配的自动填充服务时才联动，否则保留原 Autofill 设置。关闭跟随可手动选择。
- **小米和 Google 的顺序。** HyperSwitchy 发现小米提供者时默认保留它，非首选的 Google 排在启用列表末尾。但在 Xiaomi HyperOS 3.0.7.0 上对 Chrome WebAuthn 实测发现：**只要 `credential_service` 中启用了 Google，无论它排在最前、中间还是最后，也无论是否保留小米，WebAuthn 弹窗都会被 Google 抢占**。如需第三方密码管理器稳定接管通行密钥，请关闭「其他凭据提供者」中的 Google 密码管理工具（详见[实测对照矩阵](test-matrix.md)）。
- **写入后没立即生效。** 先退出正在进行的请求并重新打开页面，确认界面和系统设置读回一致。如启用了非首选 Google，可临时关闭它做对照。保存状态不代表所有浏览器、站点和请求都会走同一路由；不要把重启当作固定步骤。必要时由用户决定手动重启后复测。
- **选择器提示了提供者，但登录没有验证。** 界面提示只说明这次请求选中了某服务，不证明创建、取回、登录或任何云同步。使用专门的测试数据验证，勿贴出凭据、二维码或完整日志。

<a name="restore"></a>

## 恢复设置

「助手」可分开恢复电源键与默认助理；「凭据」恢复首次修改前记录的首选、启用列表和传统自动填充服务。它不是每次切换的撤销按钮，也不撤销后台弹出权限、自动填充跟随开关或已创建的凭据。

从临时提供者切回原首选时，临时提供者可能仍在启用列表。要还原测试前状态，应逐项核对首选、启用列表（含顺序）、自动填充和应用内跟随开关，不能只看首选名称。**更新时不要为了解决签名冲突就直接卸载或清除数据**，否则应用保存的原值可能丢失。

## 只读 ADB 核对命令

可通过以下只读命令核对当前 Android 用户的实际系统配置（连接多台设备时请加 `-s <序列号>`）：

```sh
user_id=$(adb shell am get-current-user | tr -d '\r')
adb shell settings --user "$user_id" get system long_press_power_key
adb shell cmd role get-role-holders --user "$user_id" android.app.role.ASSISTANT
adb shell settings --user "$user_id" get system MILLET_NO_RESTRICT_APP
adb shell settings --user "$user_id" get secure credential_service_primary
adb shell settings --user "$user_id" get secure credential_service
adb shell settings --user "$user_id" get secure autofill_service
```
