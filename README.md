# C管家（CarBox Manager）

一个干净、可审计的车机工具箱，面向 Android 4.0.3+（API 15+）车机/电视盒子。功能参考了 `tv.fun.master`（电视管家）的交互与功能清单，但**没有复制它的代码、资源、native 库、广告/统计 SDK 或守护进程**；本工程是独立实现。

## 功能

- **一键清理**：缓存、日志、旧 APK；不动系统分区，不删高德地图/大文件；桌面包（com.c.launcher）的缓存自动跳过。
- **内存加速**：一键请求系统结束后台缓存进程省运存（标准 `KILL_BACKGROUND_PROCESSES` API，不 root）；前台应用自动忽略，桌面包（com.c.launcher）、默认启动器与清理白名单应用永远跳过；执行前列出候选清单二次确认，结果显示释放内存与清理明细。
- **存储清理**：分类扫描缓存、日志、旧 APK、高德离线地图、50MB 以上大文件；逐类选择、确认后删除。
- **应用管理**：应用列表、搜索、系统应用开关、APK/数据大小、应用信息、强行停止、卸载、卸载残留清理；默认桌面/桌面包（com.c.launcher）禁止强停/禁用。
- **自启动管理**：列出声明 `BOOT_COMPLETED` 的应用；有本地 ADB 时可禁用/启用开机广播组件（只关开机自启，不停用整个应用；默认桌面包受保护）。
- **扫码传 APK**：车机开热点/连 WiFi，手机扫码打开局域网页面，上传 `.apk`，车机直接调起安装器。
- **U 盘安装**：扫描 `/storage`、`/mnt` 等位置的 APK，选择安装。
- **网络测试**：本机 IP、网关、DNS、Ping、HTTPS 连通性。
- **设备信息**：型号、Android 版本、ABI、存储、内存、屏幕、WiFi/IP、运行时间、本地 ADB 状态。
- **设置**：清理白名单（路径前缀）、上传端口（默认 8200）、上传后自动安装、安装后自动删安装包。
- **高级功能激活**：部分高级操作需激活后使用；App 内相机扫描二维码或手动输入激活码完成激活，激活一次长期有效。日常清理、设备信息、网络测试无需激活。

## 安全边界

这是刻意做的“安全模式”：

- 删除只允许在外部存储根目录、应用自己的 cache/files 目录内；`/system`、`/vendor`、`/proc`、`/sys`、`/dev` 和别人的 `/data` 一律拒绝。
- 不申请 `CLEAR_APP_CACHE`、`MOUNT_UNMOUNT_FILESYSTEMS`、`WRITE_SETTINGS` 这类普通应用拿不到的特权权限。
- 不 root、不利用漏洞、不静默安装、不静默卸载、不常驻守护进程。
- 其他应用的“禁用/启用/清除数据/强行停止”只有在车机本地 ADB（`127.0.0.1:5555`）可用时才显示，并且二次确认；没有 ADB 时自动降级到标准 Android API。
- 上传服务只监听局域网，URL 带一次性随机 token，只接受 `.apk`，上限 300MB；离开页面即停止。
- 不包含广告、统计（UMeng/tvos_sdk）、`AdvertService` 等。

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | 本地扫码上传、网络测试 |
| `READ/WRITE_EXTERNAL_STORAGE`（旧系统） | 清理缓存/日志/APK |
| `MANAGE_EXTERNAL_STORAGE`（Android 11+） | 完整扫描 `Android/data` 下的缓存 |
| `REQUEST_INSTALL_PACKAGES` | 安装上传/ U 盘的 APK |
| `QUERY_ALL_PACKAGES` | 应用列表、自启动列表 |
| `KILL_BACKGROUND_PROCESSES` | 标准 API 强行停止；内存加速结束后台缓存进程 |
| `GET_PACKAGE_SIZE` | APK 大小 |
| `PACKAGE_USAGE_STATS` | 可选的“数据大小”；需在系统设置里授予用量访问 |
| `CAMERA`（可选） | 扫描二维码激活；没有相机时手动输入激活码 |

## 构建

产物路径：`out/app-debug.apk`（或 `app/build/outputs/apk/debug/app-debug.apk`）。

### GitHub Actions

推送到 GitHub 后，`.github/workflows/android.yml` 会自动运行，产物在 Actions 的 `carboxmanager-debug` artifact。

### GitCode 私库（推荐给你用）

1. 把整个 `cbutler` 目录推到你的 GitCode 私库（main/master）。
2. 打开仓库的 **流水线 / Actions**：
   - 如果当前 GitCode 支持 `.gitcode/workflows/*.yml`，直接运行 `Android CI`；
   - 如果不识别该 YAML，新建一个流水线，执行命令：`bash ci/build_android.sh`。
3. 构建完成后取 `out/app-debug.apk`。

`ci/build_android.sh` 会在需要时自动下载 JDK 17、Android SDK 34、Gradle 8.5，然后 `assembleDebug`；不依赖本地的 Android Studio。私库的编译由你在 GitCode 上运行，不需要把账号/密码给我。

### 签名

`app/carbox-debug.keystore` 是工程内置的**共享 debug 签名**，本地和 GitCode 构建都用它，所以两边出的 APK 可以互相覆盖升级。它只用于调试，不能当 release 签名。

- 旧 0.1 版本的本地/GitCode APK 用的是各自随机 debug key，和 0.2.0 签名不同；**第一次装 0.2.0 前要先卸载旧版一次**。
- release 签名通过环境变量提供：`CARBOX_KEYSTORE`、`CARBOX_KEYSTORE_PASSWORD`、`CARBOX_KEY_ALIAS`、`CARBOX_KEY_PASSWORD`；未设置时 release 不签名。

### 本地

需要 JDK 17 + Android SDK（platform 34、build-tools 34）+ Gradle 8.x：

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
gradle assembleDebug
```

Windows 可用 WSL/Git Bash 执行 `bash ci/build_android.sh`；工程没有放 Gradle Wrapper 的二进制 jar，CI 脚本会下载 Gradle。

## 使用提示

- Android 11+ 首次清理需要授予“所有文件访问权限”；Android 8+ 首次安装需要允许“安装未知应用”。
- 高德离线地图自动识别 `amapauto`、`autonavi`、`Android/data/com.autonavi.*` 等常见目录；删除后需要重新下载地图。白名单可用于保护不想被清理的路径。
- 车机没网时，先开热点或连 WiFi，再扫码上传。
- 应用数据大小需要“用量访问权限”；没有授权时只显示 APK 大小。
- 内存加速的释放数字是当次估算，仅供参考；卡顿明显时优先排查常驻应用的自启动。
- 自启动禁用只关开机广播组件，不停用整个应用；默认桌面/桌面包（com.c.launcher）受保护，禁用/强停会被拦截。

## 目录

```
app/                        Android 工程
  src/main/java/...         功能实现
  src/main/res/             布局与资源
ci/build_android.sh         通用 Linux CI 构建脚本
.github/workflows/          GitHub Actions
```

## 已知限制

- 没有本地 ADB 时，普通应用无法清其他应用的数据/缓存，也无法关闭其他应用的自启动；这是 Android 权限模型决定的，工程不会用 root 或漏洞绕过。
- 高德地图路径是启发式识别；特殊 ROM 的自定义目录可能扫不到，可先用“大文件”分类查看。
- 上传页面使用局域网 HTTP（`usesCleartextTraffic=true`），请只在可信网络使用；离开上传页会停止服务。
- 目标 `targetSdk 30`、最低 `minSdk 15`（Android 4.0.3），优先兼容老车机；如果以后上架应用商店，需要按商店政策调整 `QUERY_ALL_PACKAGES` / `MANAGE_EXTERNAL_STORAGE`。
- 激活为本地记录，不依赖联网校验；激活二维码/激活码可见 `docs/tutorial.md`。
- 车机没有摄像头时只能手动输入激活码；API 15 目前通过构建 + lint，仍建议在真实 4.0.3/4.4 车机上验证扫码、安装器和存储权限。

## GitHub 下载与构建

- GitHub 公开仓库：`https://github.com/gcy529/cbutler`
- 最新正式版 APK（固定文件名，免登录直链）：`https://github.com/gcy529/cbutler/releases/latest/download/CarBoxManager.apk`
- Release 内提供 SHA-256 与签名证书指纹说明；当前 Release 包为共享 debug 测试签名，可与同签名版本直接覆盖安装。
- 本仓库内 keystore 与图片以 base64 存于 `ci/binary-assets/`，本地构建前执行 `python3 ci/restore_binary_assets.py` 还原（GitHub Actions 已自动执行）。
