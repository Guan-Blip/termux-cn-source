# Termux 中文版

基于 [termux/termux-app](https://github.com/termux/termux-app) 源码进行中文化、界面与体验优化的个人版本，面向中文用户，保留原版全部核心能力与开源署名。

- **中文版作者**：一株紫罗兰
- **原项目**：Termux（termux/termux-app）
- **原作者**：Fredrik Fornwall 及 Termux 贡献者
- **开源协议**：GPLv3（与上游一致，仅 GPLv3）

> 本版本是 Termux 的衍生作品。按照 GPLv3 要求，衍生作品须以相同协议（GPLv3）开源、保留原作者版权与署名、标注修改者，并提供对应源码。本仓库即为其完整源码。

[English documentation](README_EN.md) · [简体中文文档](README.md)

## 界面预览

<p align="center">
  <img src="docs/screenshots/01-home-terminal.jpg" width="30%" alt="星空背景终端与悬浮球">
  <img src="docs/screenshots/05-mirror-speedtest-done.jpg" width="30%" alt="12 个国内镜像源真实测速">
  <img src="docs/screenshots/02-settings-panel.jpg" width="30%" alt="设置中心与配色">
</p>

## 主要优化

- **中文化但不生硬**：界面与提示中文化，技术术语（pkg、apt、session 等）保留英文；内置简体中文资源 `values-zh-rCN`。
- **12 个国内镜像源**：清华、中科大、北外、上交、南大、北大、浙大、腾讯云、华中科大、南科大、哈工大、山大；打开源面板即并发真实下载测速（显示 MB/s / KB/s），支持一键自动选最快、点击即切换。测速带频率保护：3 分钟内最多向镜像站发出 20 次实测请求，超出后不再请求、静默复用该源上次实测结果（应用界面不显示限速提示，规则以本说明为准）。
- **初始化自动修复**：首次安装或重装自动配置国内源、清理旧配置，并检测修复 ffmpeg / libglslang 符号缺失与 dpkg 卡住等常见软件包问题。
- **自绘界面**：贴边悬浮小卡片菜单（不遮挡终端）、可自由拖动并记忆位置的悬浮球、多会话侧栏、目录快捷切换（`~` 与 `/storage/emulated/0`）。
- **配色与背景**：8 套纯色 + 8 套混搭渐变配色，默认背景直接跟随所选配色（选配色即见效，不再与场景背景打架）；「场景背景」作为次级入口，另含 10 套自绘写实场景（含夕阳、雪岭晨光、雨夜等），切换时自动配套终端前景色与 16 色 ANSI。
- **显示风格三档**：中文版（默认）、优化版、原生 Termux；提示符可在设置中切换。
- **启动欢迎**：中文版与优化版各有独立排版（问候、日期时间、当前源、工作目录与常用命令速查），可在设置中开启或关闭，切换后即时预览、新会话同样生效。
- **命令计时**：可显示每条命令或仅慢命令（≥1s）的运行时长。
- **推荐软件包**：138 个常用包分 6 组，支持搜索；「导入包名」支持手动输入、TXT 文件、JSON 文件，并可导出 TXT / JSON 清单便于分享。
- **保留署名与协议**：原作者 Fredrik Fornwall 与 GPLv3 协议全文在「设置 → 关于」中完整展示；同页还可查看 termux-shared 许可证（MIT + 例外）与 Apache 2.0 声明（terminal-view / terminal-emulator 中源自 Android-Terminal-Emulator 的代码）。

## 开发说明

- **需求与设计**：一株紫罗兰
- **代码实现**：由 AI 编程助手协助完成（AI 辅助开发）
- **测试与验收**：一株紫罗兰
- 上游 Termux 源码版权归原作者 Fredrik Fornwall 及贡献者所有；本版本依 GPLv3 保留署名与协议，并如实标注修改者与开发方式。

## 从源码构建

需要 JDK 17、Android SDK（compileSdk 36、build-tools 36.0.0）与 NDK 29，并配置 `ANDROID_HOME`。

```bash
export ANDROID_HOME=/opt/android-sdk
TERMUX_APP_VERSION_NAME="0.118.0-cn" TERMUX_APK_VERSION_TAG="cn" \
  ./gradlew assembleDebug --no-daemon
```

产物位于 `app/build/outputs/apk/debug/`，仅打包 `arm64-v8a`。示例版本名可自行改为 `0.118.0-cnN`。

## 下载

- **源码**：直接克隆本仓库即可。
- **预编译 APK**：如有发布，会附加在本仓库 [Releases](https://github.com/Guan-Blip/termux-cn-source/releases) 页面；当前以源码构建为主。
- **与官方 Termux 共存**：中文版使用独立包名 `com.violet`，**无需卸载官方 Termux 即可直接安装**，两个版本可同时使用、互不影响。
- 注：共存版数据目录独立，官方版中的软件包、会话与配置不会自动迁移；官方 Termux 插件（API / Float 等）按包名配对官方版，与共存版不互通。
- 若从官方 Termux 升级到同包名版本（未来发布），不同来源签名不同，混装会报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`，需先卸载再安装，并参考 [Backing up Termux](https://wiki.termux.com/wiki/Backing_up_Termux) 备份后再操作。

## 中文优化相关文件

| 路径 | 说明 |
| --- | --- |
| `app/src/main/java/com/termux/app/Cn*.java` | 主题、背景、显示风格、面板、初始化等自研模块 |
| `app/src/main/res/raw/cn_*.sh`、`cn_motd*.txt` | 初始化脚本、欢迎页 / 提示符 / 命令计时脚本 |
| `app/src/main/assets/CN_LICENSE.txt` | GPLv3 协议全文（应用内查看） |
| `app/src/main/assets/CN_TERMUX_SHARED_LICENSE.txt` | termux-shared 模块许可证（MIT + 例外声明） |
| `app/src/main/assets/CN_APACHE_LICENSE.txt` | Apache 2.0 声明与协议全文（Android-Terminal-Emulator 相关代码） |
| `app/src/main/res/values-zh-rCN/` | 简体中文字符串 |
| `app/src/main/res/drawable/cn_*.xml` | 自绘卡片、输入框、按钮样式 |

## 协议与署名

- 上游 `termux/termux-app` 采用 **GPLv3 only**；`terminal-view`、`terminal-emulator` 中来自 Android-Terminal-Emulator 的部分采用 Apache 2.0（见 `terminal-view/LICENSE.md`、`terminal-emulator/LICENSE.md`），`termux-shared` 采用 MIT 并带例外声明（见 `termux-shared/LICENSE.md`）。
- 以上协议全文均随源码提供（`app/src/main/assets/CN_*.txt`），可在应用内「设置 → 关于」直接打开查看。
- 再分发时请保留原作者 Fredrik Fornwall 及贡献者署名、GPLv3 声明与全文；继续修改请标注你的修改与署名，并以 GPLv3 开源对应源码。详见 [LICENSE.md](LICENSE.md)。
