# AppMgr 车机风版（应用总览 / 应用管理）

把 **AppMgr v1.6（应用抽屉，包名 `ginlemon.smartdrawer`）** 按车机系统的视觉与交互规范重做的一版：统一配色、字体、圆角、水波纹反馈、图标风格与触控尺寸，同时去掉配置备份/导入与首次配置向导，只保留「看应用、开应用、管应用」这一件事。

- 包名：`ginlemon.smartdrawer`
- 版本：`1.6.6-车机风`（versionCode 13：新增「自启动管理」—— 基于系统组件状态识别并禁止/允许应用开机自启动，重启保留；v1.6.5 已含「运行中应用」页面与一键清理）
- 兼容：Android 8.0+（minSdk 26，targetSdk 36）
- 安装包：[`dist/AppMgr-v1.6.6-车机风.apk`](dist/AppMgr-v1.6.6-车机风.apk)（约 90 KB，**平台密钥签名（freescale/NXP，`CN=Android`）**，用于车机）
- 重要：从 v1.6.5 起改为系统平台签名，**无法覆盖安装旧版 debug 签名包**；v1.6.5 → v1.6.6 同为平台签名可直接覆盖安装

## 界面预览

| 主界面 | 设置弹窗 | 系统应用文件夹 |
| --- | --- | --- |
| ![主界面](docs/screenshots/01-home.jpg) | ![设置](docs/screenshots/02-settings.jpg) | ![系统应用文件夹](docs/screenshots/03-system-folder.jpg) |

| 长按弹出菜单 | 排序模式 | 重排快捷操作 |
| --- | --- | --- |
| ![长按菜单](docs/screenshots/04-long-press-menu.jpg) | ![排序模式](docs/screenshots/05-reorder.jpg) | ![重排快捷操作](docs/screenshots/07-reorder-actions.png) |

| 搜索过滤 | 图标大小实时预览 | 设置：图标大小与恢复默认 |
| --- | --- | --- |
| ![搜索过滤](docs/screenshots/06-search.png) | ![实时预览](docs/screenshots/08-icon-preview.png) | ![图标大小设置](docs/screenshots/10-settings-size.jpg) |

| 隐藏应用管理 | 空状态提示 | 运行中应用（v1.6.5） |
| --- | --- | --- |
| ![隐藏应用管理](docs/screenshots/09-hidden-manager.png) | ![空状态提示](docs/screenshots/11-empty-state.png) | ![运行中应用](docs/screenshots/12-running.png) |

| 多进程展开（v1.6.5） | 结束应用确认（v1.6.5） |
| --- | --- |
| ![多进程展开](docs/screenshots/13-running-expand.png) | ![结束确认](docs/screenshots/14-running-kill-confirm.png) |

| 设置：自启动管理入口（v1.6.6） | 自启动管理列表（v1.6.6） |
| --- | --- |
| ![自启动入口](docs/screenshots/15-autostart-entry.png) | ![自启动列表](docs/screenshots/16-autostart-list.png) |

| 允许 / 部分禁止 / 受保护（v1.6.6） | 系统应用只读（v1.6.6） |
| --- | --- |
| ![自启动状态](docs/screenshots/17-autostart-states.png) | ![自启动系统应用](docs/screenshots/18-autostart-system.png) |

> 截图取自 Android 13 车机模拟器（2348×1080，320dpi）。v1.6.5 的「运行中应用」与 v1.6.6 的「自启动管理」完整功能需要系统平台签名权限，截图为授予 `REAL_GET_TASKS` / `FORCE_STOP_PACKAGES` / `CHANGE_COMPONENT_ENABLED_STATE` 后实测；未授权环境会显示提示并降级为只读（运行页仅列出本应用，自启动页仅可查看状态）。

## 功能特性

- **应用总览**：分页网格列出车机上的全部应用，支持按页滑动、页码圆点指示。
- **搜索**：点左下角搜索按钮展开顶部搜索条，按应用名称或包名实时过滤，无结果有提示；点「×」清空文字、再点一次或按返回键关闭搜索。
- **自动刷新**：注册 `PACKAGE_ADDED / REMOVED / REPLACED / CHANGED` 广播，U 盘安装或卸载应用后列表自动更新，无需退出重进。
- **后台加载与缓存**：应用扫描与图标解码放到后台单线程执行，主线程不卡顿；图标按包名做 `LruCache` 缓存，包变化时自动失效。
- **系统应用折叠**：系统应用收拢成一个文件夹图标，进入后单独展示（`FolderActivity`）。
- **长按管理**：长按任意应用弹出操作面板 —— 隐藏应用 / 调整位置 / 应用信息 / 卸载。
- **排序模式**：点击任意图标弹出「置顶 / 上移一位 / 下移一位」快捷面板，也支持按住图标直接拖到目标位置；点右侧「确认」保存顺序并退出。主界面与系统应用文件夹均支持。
- **运行中应用（v1.6.5 新增，入口在主界面右下角、设置按钮左侧）**
  - **整机内存概览**：已用 / 总内存、可用内存、可释放估算、内存进度条；每 3 秒自动刷新，页面暂停时停止轮询，也可点右上角刷新。
  - **全量运行应用列表**：`ActivityManager.getRunningAppProcesses()` 获取全部进程，按包名合并多进程，按 PSS 内存（`getProcessMemoryInfo`）降序排列；显示图标、名称、包名、状态标签（前台 / 前台服务 / 可见 / 服务 / 后台 / 缓存）、内存值与占比。
  - **多进程展开**：一个应用有多个进程时，点击卡片展开 / 收起各子进程（进程名、PID、各自 PSS 内存）。
  - **结束应用**：单个应用点「结束」→ 确认弹窗（显示预计释放内存；前台/系统应用附带风险提示）→ `forceStopPackage` 真正结束（反射 `ActivityManager.forceStopPackage`，失败依次降级 `forceStopPackageAsUser`、`am force-stop`、`killBackgroundProcesses`）。
  - **一键清理**：按当前可清理候选（默认仅用户应用，可在设置开启包含系统应用）批量结束并显示预计释放内存；完成后刷新列表与统计。
  - **白名单保护**（不可结束）：本应用、默认桌面（所有 HOME 应用）、已启用输入法（含当前默认输入法）、`FLAG_PERSISTENT` 常驻应用、`uid < 10000` 的核心系统共享进程（不展示）。
  - **权限提示**：若未获得 `REAL_GET_TASKS`（例如用普通调试签名安装），页面顶部显示红色提示且只显示本应用进程，不会误报可杀范围。
- **自启动管理（v1.6.6 新增，入口：设置 → 自启动管理、长按应用 → 禁止/允许自启动）**
  - **判定依据**：扫描应用清单里监听 `BOOT_COMPLETED` / `LOCKED_BOOT_COMPLETED` / `QUICKBOOT_POWERON` 等开机广播的 receiver；直接读取系统组件启用状态（`getComponentEnabledSetting`），不依赖本应用自己的记录，因此**其他工具或系统设置里已做的修改也能准确识别**。
  - **禁止 / 允许**：调用 `PackageManager.setComponentEnabledSetting` 把开机接收器设为 `DISABLED` / `DEFAULT`（带 `DONT_KILL_APP`，不立即杀掉正在运行的应用）。状态由系统 PackageManager 持久化在 `package-restrictions.xml`，**AppMgr 不必常驻后台、也不必开机自启，重启后依然生效**。
  - **状态展示**：`允许自启`（全部启用）/ `已禁止`（全部禁用）/ `部分禁止`（列出「已禁用 x / 共 y 个启动组件」，常见于一个应用声明多个开机接收器且只被其他工具禁用了其中部分）/ `应用已停用`（整包被系统停用，只读展示）。
  - **只读保护**：系统应用（`FLAG_SYSTEM` 或位于 `/system`、`/vendor`、`/product` 等分区，共 29 个左右）与受保护应用（桌面、输入法、常驻应用、共享系统 UID）仅展示状态与标签（系统 / 受保护），不提供修改按钮，避免影响车机正常启动。
  - **权限降级**：`CHANGE_COMPONENT_ENABLED_STATE` 为 `signature|privileged` 权限，未用平台签名安装时弹窗顶部显示红色提示「仅可查看状态」，点击禁止/允许只弹出提示且不会改动系统状态。
- **设置弹窗**：
  - 显示系统应用（开关）
  - 显示应用自己（开关）
  - 显示隐藏应用（开关）
  - 打开应用后自动退出本界面（开关，主界面与系统文件夹启动应用时生效）
  - 一键清理时包含系统应用（开关，默认关闭）
  - **隐藏应用管理**：列出所有已隐藏应用（图标 / 名称 / 包名），可逐个「恢复」或「全部恢复」
  - **自启动管理**：打开自启动管理列表（见上）
  - **图标大小**：滑杆拖动实时预览网格变化；「恢复默认」回到标准档；取消/返回键撤回未保存的预览
- **空状态提示**：所有应用被隐藏或筛选无结果时显示明确提示。
- **车机风视觉**：深色底 `#0D141C`，卡片 `#18222E`，强调蓝 `#8AB4F8`，主文字 `#F2F6FA`，描边 `#2F3E4F / #33445A`；圆角 14–28dp，水波纹反馈。
- **已移除**：配置备份 / 导入配置、首次启动配置向导；方向键/翻页键切页（v1.6.4 起不再拦截系统按键）。

## 权限说明（系统平台签名授予）

| 权限 | 用途 |
| --- | --- |
| `android.permission.REAL_GET_TASKS` | 获取全量运行应用进程（Android 8.0 起普通应用只返回自己进程） |
| `android.permission.FORCE_STOP_PACKAGES` | 调用系统 `forceStopPackage` 真正结束应用（等同系统设置“强行停止”） |
| `android.permission.KILL_BACKGROUND_PROCESSES` | 兜底结束后台进程 |
| `android.permission.QUERY_ALL_PACKAGES` / `REQUEST_DELETE_PACKAGES` | 列举全部应用、发起卸载 |
| `android.permission.CHANGE_COMPONENT_ENABLED_STATE` | 修改应用开机广播接收器的启用状态，实现禁止 / 允许自启动 |

`REAL_GET_TASKS`、`FORCE_STOP_PACKAGES` 与 `CHANGE_COMPONENT_ENABLED_STATE` 均为 `signature|privileged` 保护级别：使用车机平台密钥签名后系统自动授予，无需 `sharedUserId=android.uid.system`，也无需 root 或 ADB 常驻。

## 构建

环境要求：macOS、Android SDK（`build-tools 33.0.2`、`platforms/android-33`）、JDK 8。

```bash
# 默认平台签名（读取 ../apk_analysis/keys/platform.pk8 与 platform.x509.pem）
bash build.sh
# 产物：build/AppMgr-1.6.6-车机风.apk（SIGNED_OK，约 90 KB）

# 如需用别的平台密钥目录
KEYS_DIR=/path/to/keys bash build.sh
# 或单独指定密钥与证书
SIGN_KEY=/path/platform.pk8 SIGN_CERT=/path/platform.x509.pem bash build.sh

# 仅模拟器 / 非系统环境测试时，可临时用 debug 签名
SIGN_MODE=debug bash build.sh
```

- 平台密钥不属于本仓库（不要提交私钥）；`KEYS_DIR` 默认指向仓库同级的 `apk_analysis/keys/`。
- 可用环境变量：`SIGN_MODE=platform|debug`、`KEYS_DIR`、`SIGN_KEY`、`SIGN_CERT`、`ANDROID_BUILD_TOOLS`、`ANDROID_JAR`、`JDK8_HOME`、`KEYSTORE`（debug 模式）。
- 构建链路：`aapt2 compile/link → javac (JDK 8) → d8 → zipalign → apksigner (v1+v2)`，无 Gradle。

## 目录结构

```
.
├── AndroidManifest.xml          # minSdk 26 / targetSdk 36，含 REAL_GET_TASKS / FORCE_STOP_PACKAGES / CHANGE_COMPONENT_ENABLED_STATE 等权限
├── build.sh                     # 一键构建（默认平台签名）
├── res/
│   ├── drawable/                # 矢量图标（返回/设置/搜索/内存芯片/刷新/隐藏/置顶/上下移/删除等）
│   └── values/                  # colors / strings / styles
├── src/ginlemon/smartdrawer/
│   ├── MainActivity.java        # 主界面（网格 + 搜索 + 自动刷新 + 运行中/设置入口）
│   ├── RunningAppsActivity.java # 运行中应用页面（内存概览 + 列表 + 进程展开 + 结束/一键清理）
│   ├── RunningAppsRepo.java     # 运行进程/PSS 内存采集、白名单与 forceStop 结束实现
│   ├── AutoStartDialog.java     # 自启动管理弹窗（用户/系统分区、状态标签、禁止/允许、权限降级）
│   ├── AutoStartRepo.java       # 开机广播接收器扫描、组件启用状态读取与修改
│   ├── FolderActivity.java      # 系统应用文件夹
│   ├── PagedGridView.java       # 分页网格 + 拖拽排序 + 置顶/上移/下移 + 多档图标尺寸
│   ├── SettingsDialog.java      # 设置弹窗（滚动内容 + 固定底部按钮 + 图标大小预览）
│   ├── HiddenAppsDialog.java    # 隐藏应用管理（逐个恢复 / 全部恢复）
│   ├── ConfirmDialog.java       # 确认弹窗
│   ├── UiKit.java               # 车机风设计令牌与控件工厂
│   ├── UiUtil.java              # 长按菜单、重排快捷面板、启动、卸载、页码指示等
│   ├── AppConfig.java           # SharedPreferences：隐藏集合、顺序、开关、图标档位等
│   ├── AppsRepo.java            # 应用列表加载（单次扫描 / 后台线程 / 图标缓存）
│   ├── AppItem.java             # 应用数据模型
│   └── IconUtil.java            # 图标处理 / 文件夹底色
├── docs/screenshots/            # 实机截图
├── dist/                        # 已构建 APK
└── build/                       # 构建中间产物（.gitignore 忽略）
```

## 说明

- 本项目是在 **AppMgr v1.6** 基础上做界面重构与功能增强：源码由 APK 反编译后重写 UI 层（`UiKit` / `UiUtil` / 各弹窗与主界面等），业务流程与文案尽量保持原样，包名不变。原应用及相关权利归原作者所有。
- 系统签名版升级需使用同一平台密钥签名；如更换密钥同样需要先卸载。
- 系统应用被结束后若带前台服务/系统绑定可能被系统自动拉起，属正常现象；受保护白名单中的桌面、输入法、本应用不会被一键清理结束。
- 自启动管理修改的是**当前用户**下应用组件的启用状态（与系统「强行停止/停用」一致的多用户行为）；车机通常只有一个常用用户，如设备启用了多用户需在对应驾驶者账号下操作。
- 仅供学习与个人车机使用，请勿用于商业分发。
