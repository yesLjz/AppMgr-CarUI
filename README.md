# AppMgr 车机风版（应用总览 / 应用管理）

把 **AppMgr v1.6（应用抽屉，包名 `ginlemon.smartdrawer`）** 按车机系统的视觉与交互规范重做的一版：统一配色、字体、圆角、水波纹反馈、图标风格与触控尺寸，同时去掉配置备份/导入与首次配置向导，只保留「看应用、开应用、管应用」这一件事。

- 包名：`ginlemon.smartdrawer`
- 版本：`1.6.3-车机风`（versionCode 10，新增搜索、后台加载与图标缓存、安装卸载自动刷新、按键/旋钮翻页）
- 兼容：Android 8.0+（minSdk 26，targetSdk 36）
- 安装包：[`dist/AppMgr-v1.6.3-车机风.apk`](dist/AppMgr-v1.6-车机风.apk)（约 50 KB，debug 签名，仅用于测试安装；正式安装请换成你自己的签名）

## 界面预览

| 主界面 | 设置弹窗 | 系统应用文件夹 |
| --- | --- | --- |
| ![主界面](docs/screenshots/01-home.jpg) | ![设置](docs/screenshots/02-settings.jpg) | ![系统应用文件夹](docs/screenshots/03-system-folder.jpg) |

| 长按弹出菜单 | 调整位置 / 排序模式 |
| --- | --- |
| ![长按菜单](docs/screenshots/04-long-press-menu.jpg) | ![排序模式](docs/screenshots/05-reorder.jpg) |

| 搜索过滤（v1.6.3） | 方向键/旋钮翻页（v1.6.3） |
| --- | --- |
| ![搜索过滤](docs/screenshots/06-search.png) | ![按键翻页](docs/screenshots/07-key-page2.png) |

> 截图取自 Android 13 车机模拟器（2348×1080）。

## 功能特性

- **应用总览**：分页网格列出车机上的全部应用，支持按页滑动、页码圆点指示。
- **搜索（v1.6.3）**：点左下角搜索按钮展开顶部搜索条，按应用名称或包名实时过滤，无结果有提示；点「×」清空文字、再点一次或按返回键关闭搜索。
- **按键/旋钮翻页（v1.6.3）**：`DPAD_LEFT / PAGE_UP` 上一页，`DPAD_RIGHT / PAGE_DOWN` 下一页；搜索框聚焦时左右键仍用于移动光标。
- **自动刷新（v1.6.3）**：注册 `PACKAGE_ADDED / REMOVED / REPLACED / CHANGED` 广播，U 盘安装或卸载应用后列表自动更新，无需退出重进。
- **后台加载与缓存（v1.6.3）**：应用扫描与图标解码放到后台单线程执行，主线程不卡顿；图标按包名做 `LruCache` 缓存，包变化时自动失效；卸载结果不再与 `onResume` 重复扫描。
- **系统应用折叠**：系统应用收拢成一个文件夹图标，进入后单独展示（`FolderActivity`）。
- **长按管理**：长按任意应用弹出操作面板 —— 隐藏应用 / 调整位置 / 应用信息 / 卸载。
- **拖拽排序**：进入排序模式后按住图标直接拖到目标位置，点右侧「确认」退出并保存顺序。
- **设置弹窗**：
  - 显示系统应用（开关）
  - 显示应用自己（开关）
  - 显示隐藏应用（开关）
  - 图标大小滑杆（多档位）
- **车机风视觉**：
  - 深色底 `#0D141C`，卡片 `#18222E`，强调蓝 `#8AB4F8`，主文字 `#F2F6FA`，描边 `#2F3E4F / #33445A`
  - 圆角 14–28dp，按钮 46–48dp，水波纹（Ripple）点击反馈，适合车载弱光环境与触控操作
- **已移除**：配置备份 / 导入配置、首次启动配置向导及对应字符串和 `public.xml`。

## 构建

环境要求：macOS、Android SDK（`build-tools 33.0.2`、`platforms/android-33`）、JDK 8。

```bash
# 直接构建（本机已有的 debug.keystore：~/.android/debug.keystore）
bash build.sh
# 产物：build/AppMgr-1.6.3-车机风.apk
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
│   ├── drawable/                # 矢量图标（返回/设置/隐藏/交换/信息/删除等）、卡片与按钮底、启动图标
│   └── values/                  # colors / strings / styles
├── src/ginlemon/smartdrawer/
│   ├── MainActivity.java        # 主界面（应用总览 + 搜索 + 按键翻页 + 包变化广播刷新）
│   ├── FolderActivity.java      # 系统应用文件夹
│   ├── PagedGridView.java       # 分页网格 + 拖拽排序 + 多档图标尺寸
│   ├── SettingsDialog.java      # 设置弹窗（滚动内容 + 固定底部按钮）
│   ├── ConfirmDialog.java       # 确认弹窗（卸载/隐藏）
│   ├── UiKit.java               # 车机风设计令牌与控件工厂
│   ├── UiUtil.java              # 长按菜单、启动、卸载、页码指示等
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
