# Kanade 安卓实验版（kanade-android）

> ⚠️ **实验版本，未经真机测试。** 本项目基于上游 [ShirabeNetwork/Kanade](https://github.com/ShirabeNetwork/Kanade) **0.4.2-beta** 的官方 Android ffi 包（含 libcronet 154.0.8037.49）做的极简客户端。上游 ffi 标记为 experimental，只在模拟器上测过；本 APK 同样没有在真机上验证过，连接、保活、耗电都可能有问题。**debug 签名**（CI 每次构建 keystore 不同），升级必须先卸载旧版再装新版，不能覆盖安装。请自行评估风险后再安装。

## 功能

- 中文极简界面：`kanade://` 链接导入，或手填服务器域名 / 端口（默认 443）/ SNI（可空）/ 用户名 / 密码
- 启动时先验证服务器可达、登录可通过（最长 15 秒），状态与日志区显示结果和错误分类
- 本地 **SOCKS5 127.0.0.1:1080**（无账号密码），前台服务保活
- 内存/连接限制（Android 需 App 自己设置）：连接上限 200、空闲超时 10 分钟，系统回收内存（onTrimMemory）时释放空闲连接；旧版 0.4.0-beta-exp1 无任何限制，可能被系统 OOM 杀，请勿再用
- 本版改用上游 0.4.2-beta 的 Builder API（`KanadeClient.Builder` + `KanadeInbounds.socks5`），功能与 0.4.1-beta-exp1 相同
- 配置（含密码）用 Android Keystore AES-GCM 加密保存在本机
- App 内「许可证」按钮可查看上游许可证全文

## 限制（先说清）

- **只有 SOCKS5，没有 TUN/VPN、没有分流、没有 DNS 接管**：App 本身不接管系统流量，不支持 SOCKS5 的 App 用不了
- 仅 **arm64-v8a**，Android 7.0（API 24）以上
- 实验版、未真机测试、debug 签名（见顶部警告）

## 安装

1. 从 [Releases](https://github.com/mirorr404/kanade-android/releases) 下载 `kanade-android-0.4.2-beta-exp1-arm64.apk`，用同目录 `SHA256SUMS` 校验。
2. 允许「安装未知应用」后安装。
3. 首次打开允许通知权限（前台服务保活要用）。

## 使用

1. 填 `kanade://` 链接（优先），或手填服务器信息。
2. 点「启动」，状态显示「运行中，SOCKS5 127.0.0.1:1080」即成功。
3. 其他 App 里把代理设为 **SOCKS5 127.0.0.1:1080** 即可走 Kanade。
4. 点「停止」断开。出错时日志区会显示错误分类（UNREACHABLE / REFUSED 等）。

## 服务器兼容

- wire 兼容 **Kanade 0.3.1 服务器，客户端不用升级服务器**，现有 `kanade://` 链接可直接用。
- 上游 0.4.2-beta 要求服务端更新 Envoy 配置，那是服务端部署的事，与本客户端无关；用现有服务器的无需为本版做任何改动。

## 从源码构建

需要 JDK 17 和 Android SDK（build-tools 34.0.0、platform android-34）。上游 Android 包不在仓库里，构建时由脚本从上游 Release 下载并校验 SHA256：

```sh
export ANDROID_HOME=/path/to/android-sdk
sh scripts/build.sh
```

产物在 `build/outputs/kanade-android-0.4.2-beta-exp1-arm64.apk`（debug 签名，keystore 本地生成，不入库）。

仓库里也保留了 Gradle 工程文件（`settings.gradle` / `build.gradle` / `app/build.gradle`），依赖上游本地 Maven 仓库 `local-maven/`（同样由 `scripts/fetch-upstream.sh` 获取）；CI 与上面手动脚本走同一条构建路径。

## 许可证与署名

- 本项目与上游 Kanade 均为 **AGPL-3.0 + No Capture** 附加条件，source-available、**非 OSI 开源**。全文见 [LICENSE](LICENSE) 与 [COPYING](COPYING)，署名见 [NOTICE](NOTICE)。
- 上游：[ShirabeNetwork/Kanade](https://github.com/ShirabeNetwork/Kanade) 0.4.2-beta（客户端 ffi 与 Android 包）；libcronet 154.0.8037.49 来自上游 Kanade-Cronet，其许可证文本随 App 内置（assets/kanade/）。
- 分发本 App 或其修改版时，须遵守 AGPL-3.0 + No Capture 条款并保留上述署名与许可证文本。
