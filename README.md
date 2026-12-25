# AppMgr 车机风版（应用总览 / 应用管理）

把 **AppMgr v1.6（应用抽屉，包名 `ginlemon.smartdrawer`）** 按车机系统的视觉与交互规范重做的一版：统一配色、字体、圆角、水波纹反馈、图标风格与触控尺寸，同时去掉配置备份/导入与首次配置向导，只保留「看应用、开应用、管应用」这一件事。

- 包名：`ginlemon.smartdrawer`
- 版本：`1.6.4-车机风`（versionCode 11：新增重排快捷操作、设置实时预览与恢复默认、隐藏应用管理、空状态提示、打开应用后自动退出；移除方向键/翻页键切页）
- 兼容：Android 8.0+（minSdk 26，targetSdk 36）
- 安装包：[`dist/AppMgr-v1.6.4-车机风.apk`](dist/AppMgr-v1.6.4-车机风.apk)（约 63 KB，debug 签名，仅用于测试安装；正式安装请换成你自己的签名）

## 界面预览

| 主界面 | 设置弹窗 | 系统应用文件夹 |
| --- | --- | --- |
| ![主界面](docs/screenshots/01-home.jpg) | ![设置](docs/screenshots/02-settings.jpg) | ![系统应用文件夹](docs/screenshots/03-system-folder.jpg) |

| 长按弹出菜单 | 排序模式 | 重排快捷操作（v1.6.4） |
| --- | --- | --- |
| ![长按菜单](docs/screenshots/04-long-press-menu.jpg) | ![排序模式](docs/screenshots/05-reorder.jpg) | ![重排快捷操作](docs/screenshots/07-reorder-actions.png) |

| 搜索过滤 | 图标大小实时预览（v1.6.4） | 设置：图标大小与恢复默认 |
| --- | --- | --- |
| ![搜索过滤](docs/screenshots/06-search.png) | ![实时预览](docs/screenshots/08-icon-preview.png) | ![图标大小设置](docs/screenshots/10-settings-size.png) |

| 隐藏应用管理（v1.6.4） | 空状态提示（v1.6.4） |
| --- | --- |
| ![隐藏应用管理](docs/screenshots/09-hidden-manager.png) | ![空状态提示](docs/screenshots/11-empty-state.png) |

> 截图取自 Android 13 车机模拟器（2348×1080，320dpi）。

## 功能特性

- **应用总览**：分页网格列出车机上的全部应用，支持按页滑动、页码圆点指示。
- **搜索**：点左下角搜索按钮展开顶部搜索条，按应用名称或包名实时过滤，无结果有提示；点「×」清空文字、再点一次或按返回键关闭搜索。
- **自动刷新**：注册 `PACKAGE_ADDED / REMOVED / REPLACED / CHANGED` 广播，U 盘安装或卸载应用后列表自动更新，无需退出重进。
- **后台加载与缓存**：应用扫描与图标解码放到后台单线程执行，主线程不卡顿；图标按包名做 `LruCache` 缓存，包变化时自动失效；卸载结果不再与 `onResume` 重复扫描。
- **系统应用折叠**：系统应用收拢成一个文件夹图标，进入后单独展示（`FolderActivity`）。
- **长按管理**：长按任意应用弹出操作面板 —— 隐藏应用 / 调整位置 / 应用信息 / 卸载。
- **排序模式（v1.6.4 增强）**：
  - 点击任意图标弹出「置顶 / 上移一位 / 下移一位」快捷面板，不必在车机屏上精准拖拽；
  - 也支持按住图标直接拖到目标位置；
  - 点右侧「确认」保存顺序并退出。主界面与系统应用文件夹均支持。
- **打开应用后自动退出（v1.6.4）**：设置中可开启「打开应用后自动退出本界面」，点开应用后抽屉自动关闭；从系统文件夹启动应用时同样生效。
- **设置弹窗**：
  - 显示系统应用（开关）
  - 显示应用自己（开关）
  - 显示隐藏应用（开关）
  - 打开应用后自动退出本界面（开关）
  - **隐藏应用管理**：列出所有已隐藏应用（图标 / 名称 / 包名），可逐个「恢复」或「全部恢复」，恢复后立即刷新列表
  - **图标大小**：滑杆拖动时实时预览网格变化；「恢复默认」一键回到标准档（第 3 级）；点「取消」或返回键会撤回未保存的预览
- **空状态提示（v1.6.4）**：所有应用都被隐藏或筛选无结果时显示明确提示，而不是空白页面。
- **车机风视觉**：
  - 深色底 `#0D141C`，卡片 `#18222E`，强调蓝 `#8AB4F8`，主文字 `#F2F6FA`，描边 `#2F3E4F / #33445A`
  - 圆角 14–28dp，按钮 46–48dp，水波纹（Ripple）点击反馈，适合车载弱光环境与触控操作
- **已移除**：配置备份 / 导入配置、首次启动配置向导及对应字符串和 `public.xml`；方向键/翻页键切页（v1.6.4 起不再拦截系统按键）。

## 构建

环境要求：macOS、Android SDK（`build-tools 33.0.2`、`platforms/android-33`）、JDK 8。

```bash
# 直接构建（本机已有的 debug.keystore：~/.android/debug.keystore）
bash build.sh
# 产物：build/AppMgr-1.6.4-车机风.apk
```

可用环境变量覆盖默认路径（找不到 `KEYSTORE` 时会自动用 keytool 生成一个 debug keystore）：

| 变量 | 默认值 |
| --- | --- |
| `ANDROID_BUILD_TOOLS` | `~/Library/Android/sdk/build-tools/33.0.2` |
| `ANDROID_JAR` | `~/Library/Android/sdk/platforms/android-33/android.jar` |
| `JDK8_HOME` | `/Library/Java/JavaVirtualMachines/jdk1.8.0_161.jdk/Contents/Home` |
| `KEYSTORE` | `~/.android/debug.keystore` |

构建链路：`aapt2 compile/link → javac (JDK 8) → d8 → zipalign → apksigner (v1+v2)`，全程无 Gradle，十几秒出包。

## 目录结构

```
.
├── AndroidManifest.xml          # 清单：minSdk 26 / targetSdk 36，仅申请 QUERY_ALL_PACKAGES、REQUEST_DELETE_PACKAGES
├── build.sh                     # 一键构建脚本
├── res/
│   ├── drawable/                # 矢量图标（返回/设置/搜索/隐藏/置顶/上移/下移/删除等）、卡片与按钮底、启动图标
│   └── values/                  # colors / strings / styles
├── src/ginlemon/smartdrawer/
│   ├── MainActivity.java        # 主界面（应用总览 + 搜索 + 包变化广播刷新 + 排序快捷操作）
│   ├── FolderActivity.java      # 系统应用文件夹
│   ├── PagedGridView.java       # 分页网格 + 拖拽排序 + 置顶/上移/下移 + 多档图标尺寸
│   ├── SettingsDialog.java      # 设置弹窗（滚动内容 + 固定底部按钮 + 图标大小实时预览 + 恢复默认）
│   ├── HiddenAppsDialog.java    # 隐藏应用管理（逐个恢复 / 全部恢复）
│   ├── ConfirmDialog.java       # 确认弹窗（卸载/隐藏）
│   ├── UiKit.java               # 车机风设计令牌与控件工厂
│   ├── UiUtil.java              # 长按菜单、重排快捷面板、启动、卸载、页码指示等
│   ├── AppConfig.java           # SharedPreferences：隐藏集合、顺序、开关、图标档位
│   ├── AppsRepo.java            # 应用列表加载（单次扫描 / 后台线程 / 图标缓存）
│   ├── AppItem.java             # 应用数据模型
│   └── IconUtil.java            # 图标处理 / 文件夹底色
├── docs/screenshots/            # 实机截图
├── dist/                        # 已构建 APK
└── build/                       # 构建中间产物（.gitignore 忽略）
```

## 说明

- 本项目是在 **AppMgr v1.6** 基础上做界面重构与功能精简：源码由 APK 反编译后重写 UI 层（`UiKit` / `UiUtil` / 各弹窗与主界面等），业务流程与文案尽量保持原样，包名不变。原应用及相关权利归原作者所有。
- 因签名不同，覆盖安装前需先卸载旧版（相同包名）。
- 仅供学习与个人车机使用，请勿用于商业分发。
