# IrisSSH

**简体中文** | [English](README_EN.md)

面向 Android 的现代 SSH 客户端：交互体验参考 JuiceSSH，视觉严格遵循 **Material Design 2**，终端配色与 App 主题完全分离。纯 Kotlin + Jetpack Compose 实现，数据使用 SQLCipher + Android Keystore 加密保存。

## 功能特点

- **身份管理**：密码 / 私钥（OpenSSH、PEM、PKCS#8，支持 bcrypt 加密口令）导入；多个主机可复用同一身份；已保存凭据需通过设备锁屏验证后查看；被主机引用时禁止删除。
- **主机管理**：新建 / 编辑 / 删除、分组、按最近使用时间排序、搜索；支持「SSH 主机」与「本地终端」两种类型；每台主机可配置初始命令、重连恢复命令（如 `tmux attach`）。
- **跳板机**：可选择多台主机组成跳板链（`本机 → A → B → target`），逐跳独立身份与主机密钥校验。
- **SSH**：基于 `sshlib`，支持密码 / 公钥认证、PTY、窗口尺寸同步、keepalive（30s）、断线指数退避自动重连；远端 shell 退出（`exit` 或被信号终止）时直接关闭会话，不提示重连。
- **本地终端**：通过 JNI `localpty` 为应用沙箱内的 `/system/bin/sh -i` 分配伪终端（非 root，仅 `arm64-v8a`），拥有正常回显、提示符与行编辑；进程结束直接关闭会话。
- **主机密钥**：TOFU 首次确认（展示 SHA256 指纹）；密钥变更时红色警告并默认阻断，需显式确认才覆盖；设置页可管理已信任密钥。
- **终端**：基于 `termlib`（libvterm JNI），支持 truecolor / 256 色、宽字符、回看、选区与复制、URL / OSC 8 链接点击、鼠标上报、bracketed paste。
- **快捷按键排**：双行 9 键布局（`ESC / | - HOME ↑ END PGUP FN` + `TAB CTRL ALT SHIFT ← ↓ → PGDN ⌨`）；软键盘已显示时单击终端画布可切换快捷栏；`FN` 切换 F1–F12；`SHIFT / CTRL / ALT` 支持单击粘滞与双击锁定，并作用于软键盘输入；支持按键长按连发（70 ms 间隔）。
- **多会话**：顶部会话标签切换 / 断开；退到主界面后会话继续运行；`SessionService` 前台服务（`specialUse`）降低被系统回收概率；常驻通知支持「断开连接 / 全部断开」。
- **终端外观**：12 套配色、3 套内置等宽字体（JetBrains Mono / IBM Plex Mono / Cascadia Mono）、字号 5–24sp、TERM 类型（`xterm-256color` 等）；配色、字号、字体统一在「设置 → 终端外观」中调整，修改后立即应用到所有活跃会话；终端页不设顶栏，把更多视野留给终端。
- **主题与多语言**：亮 / 暗 / 跟随系统主题，10 个预设强调色 + HSV 取色器 + HEX 自定义强调色；支持 English、简体中文、繁體中文、Deutsch、Français、日本語、한국어、Русский，默认跟随系统。
- **安全与隐私**：SQLCipher 加密数据库（密钥由 Keystore 包裹）、凭据 Keystore 信封加密、`allowBackup=false` 且备份规则排除全部数据域、隐私模式隐藏主机地址与用户名、查看凭据需锁屏验证。
- **其他**：忽略电池优化入口、屏幕常亮、滑动切换首页标签与会话标签、删除主机联动断线、设置页「第三方开源许可」。
- **Material 2**：页面只使用 `androidx.compose.material`（M2）组件与 M2 主题。

**尚未实现**：端口转发（本地 / 远程 / SOCKS5）、SFTP、快捷栏自定义布局、应用锁 / 截屏保护、进程被杀后的会话恢复、硬件键盘 `Ctrl+Shift+C/V` 快捷键。

## 技术栈

| 组件 | 版本 | 说明 |
|---|---|---|
| Gradle | 9.9.4 | wrapper 已提交并带 SHA-256 校验 |
| Android Gradle Plugin | 9.5.3 | 内置 Kotlin 支持 |
| Kotlin | 2.4.21 | |
| KSP | 2.3.16 | Room 注解处理 |
| Compose BOM | 2026.12.00 | 仅使用 `androidx.compose.material`（M2） |
| compileSdk / targetSdk / minSdk | 37.1 / 36 / 24 | |
| termlib | 0.4.0 | 终端（libvterm JNI） |
| sshlib | 0.6.15 | SSH、跳板、认证 |
| SQLCipher for Android | 4.22.0 | 加密数据库 |
| Room | 2.8.5 | 本地数据库 |
| JDK | 21 | 工具链；Java 17 字节码目标 |

## 项目结构

单 Gradle 模块 `:app`，源码位于 `app/src/main/kotlin/dev/iris/ssh/`：

```
dev.iris.ssh.app                   应用壳、导航、依赖组装、ViewModel、设置存储
dev.iris.ssh.core.common           通用结果 / 错误类型
dev.iris.ssh.core.model            领域模型
dev.iris.ssh.core.designsystem     Material 2 色板、字体、形状、elevation
dev.iris.ssh.core.ui               通用 M2 组件
dev.iris.ssh.core.database         Room + SQLCipher
dev.iris.ssh.core.crypto           Keystore 信封 SecretStore、数据库密钥
dev.iris.ssh.core.ssh              sshlib 适配、跳板、PTY
dev.iris.ssh.core.terminal         termlib 适配、配色、本地 PTY、按键处理
dev.iris.ssh.core.data             Repository 实现
dev.iris.ssh.service.session       SessionManager、前台 SessionService
dev.iris.ssh.feature.*             连接 / 主机 / 身份 / 设置 / 终端页面
```

本地终端原生代码在 `app/src/main/cpp/localpty.c`，仓库内已提交预编译的 `app/src/main/jniLibs/arm64-v8a/liblocalpty.so`。如需重新编译：

```bash
"$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang" \
  -shared -fPIC -O2 -Wall -Wextra -Werror \
  -o app/src/main/jniLibs/arm64-v8a/liblocalpty.so app/src/main/cpp/localpty.c
```

## 编译流程

**前置条件**：JDK 21、Android SDK（`platforms;android-37.1`、`build-tools;37.0.0`），并设置 `ANDROID_HOME` 或在 `local.properties` 中配置 `sdk.dir`。只有重新编译 `liblocalpty.so` 时才需要 Android NDK。

```bash
# 1. Debug APK + 单元测试
./gradlew assembleDebug testDebugUnitTest test

# 2. Lint
./gradlew lintDebug

# 3. Release APK（未配置发布 keystore 时回退为 debug 签名）
./gradlew assembleRelease
```

产物：
- Debug：`app/build/outputs/apk/debug/app-debug.apk`
- Release：`app/build/outputs/apk/release/app-release.apk`

### 发布签名

Release 构建从环境变量读取签名配置：

| 环境变量 | 说明 |
|---|---|
| `IRIS_RELEASE_KEYSTORE` | keystore 文件路径 |
| `IRIS_RELEASE_KEYSTORE_PASSWORD` | keystore 密码 |
| `IRIS_RELEASE_KEY_ALIAS` | 密钥别名 |
| `IRIS_RELEASE_KEY_PASSWORD` | 密钥密码 |

未设置 `IRIS_RELEASE_KEYSTORE` 时使用 debug 密钥签名，保证 APK 可直接安装；正式发布请配置下方 secrets。

## CI / CD

仓库内置两个 GitHub Actions 工作流：

- **`CI`**（`.github/workflows/ci.yml`）：在推送到 `main`、Pull Request 和手动触发时运行 Material 2 源码检查、`assembleDebug`、单元测试与 `lintDebug`，并上传 debug APK 及测试 / Lint 报告作为工作流产物。
- **`Release`**（`.github/workflows/release.yml`）：推送 `v*` 标签（如 `git tag v1.0.0 && git push origin v1.0.0`）或手动触发时构建 Release APK 并上传产物；标签触发时自动创建 GitHub Release 并附带 APK。

可选的发布签名 secrets：

| Secret | 说明 |
|---|---|
| `RELEASE_KEYSTORE_BASE64` | keystore 的 base64 内容（`base64 -w0 release.jks`） |
| `RELEASE_KEYSTORE_PASSWORD` | keystore 密码 |
| `RELEASE_KEY_ALIAS` | 密钥别名 |
| `RELEASE_KEY_PASSWORD` | 密钥密码 |

未配置 `RELEASE_KEYSTORE_BASE64` 时工作流会使用 debug keystore 签名并输出警告。

## 开源协议

本项目采用 **Apache License 2.0**，详见 [LICENSE](LICENSE)。

第三方组件及其许可证：

| 组件 | 许可证 |
|---|---|
| termlib | Apache-2.0 |
| libvterm | MIT |
| sshlib | Apache-2.0 |
| SQLCipher for Android | BSD-3-Clause |
| AndroidX / Jetpack Compose / Material Components | Apache-2.0 |
| Kotlin / kotlinx.coroutines | Apache-2.0 |
| Ktor | Apache-2.0 |
| Google Tink | Apache-2.0 |
| BouncyCastle | MIT |
| SLF4J | MIT |
| JetBrains Mono、IBM Plex Mono、Cascadia Code | SIL Open Font License 1.1 |

所有第三方商标与许可证归各自所有者所有。

## 备注

- 仅保留 `arm64-v8a` ABI；不支持 32 位 ARM 与 x86 / x86_64 模拟器。
- 本仓库只包含可构建的项目源码与说明，不包含设计 / 开发过程文档。
