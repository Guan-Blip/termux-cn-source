<div align="center">

# Termux 中文版 · TZRMUX

**面向中文用户的 Termux 衍生版：全中文界面、12 个国内镜像源实测选速、自绘悬浮菜单与多套配色。**

[![License](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84.svg)
![ABI](https://img.shields.io/badge/ABI-arm64--v8a-orange.svg)
![Package](https://img.shields.io/badge/package-com.violet-8B5CF6.svg)
[![Upstream](https://img.shields.io/badge/upstream-termux%2Ftermux--app-181717.svg)](https://github.com/termux/termux-app)

[界面预览](#界面预览) · [功能特性](#功能特性) · [安装与共存](#安装与共存) · [从源码构建](#从源码构建) · [常见问题](#常见问题) · [English](README_EN.md)

</div>

Termux 中文版（TZRMUX）是 [termux/termux-app](https://github.com/termux/termux-app) 的第三方中文衍生版，基于上游 **0.118.0** 源码修改（修改日期：2026-12-29）。它在保留原版终端与包管理能力的前提下，针对中文用户重做了界面、镜像源与上手体验。

> **衍生声明**：本项目由 一株紫罗兰 个人维护，与上游 Termux 项目无隶属关系；相关问题请反馈到本仓库 [Issues](https://github.com/Guan-Blip/termux-cn-source/issues)。上游原作者为 Fredrik Fornwall 及 Termux 贡献者，本衍生版沿用 **GPLv3 only** 协议。

## 界面预览

<p align="center">
  <img src="docs/screenshots/01-home-terminal.jpg" width="19%" alt="主界面：星空背景、中文欢迎页与悬浮菜单">
  <img src="docs/screenshots/02-settings-panel.jpg" width="19%" alt="设置面板：配色、字体、保活与镜像源">
  <img src="docs/screenshots/03-recommended-packages.jpg" width="19%" alt="推荐软件包：138 个常用包一键安装">
  <img src="docs/screenshots/04-mirror-speedtest-running.jpg" width="19%" alt="国内镜像源：并发测速中">
  <img src="docs/screenshots/05-mirror-speedtest-done.jpg" width="19%" alt="国内镜像源：实测速度结果">
</p>
<p align="center"><sub>主界面 · 设置面板 · 推荐软件包 · 镜像源测速 · 测速结果</sub></p>

## 功能特性

### 国内镜像源

- 内置 **12 个国内镜像源**：清华、中科大、北外、上交、南大、北大、浙大、腾讯云、华中科大、南科大、哈工大、山大。
- 打开源面板即并发进行**真实下载测速**，结果显示为 `MB/s` / `KB/s`；支持一键「自动测速并选最快」，也可点击任意一个源立即切换。
- **测速频率保护**：3 分钟滑动窗口内最多向镜像站发出 20 次实测请求，超出后不再请求，静默复用该源上一次的实测结果（界面不显示限速提示）。
- 首次安装或重装时**自动配置国内源**并清理旧配置，无需手动改 `sources.list`。

### 界面与配色

- **自绘界面**：贴边悬浮小卡片菜单（不遮挡终端）、可自由拖动并记忆位置的悬浮球、多会话侧栏，以及 `~` 与 `/storage/emulated/0` 目录快捷切换。
- **配色与背景**：8 套纯色 + 8 套混搭渐变配色，默认背景直接跟随所选配色；另有「场景背景」次级入口，提供 10 套自绘写实场景（夕阳、雪岭晨光、雨夜等），切换时自动配套终端前景色与 16 色 ANSI。
- **显示风格三档**：中文版（默认）、优化版、原生 Termux；提示符可在设置中切换。

### 终端体验

- **启动欢迎页**：中文版与优化版各有独立排版，包含问候语、日期时间、当前镜像源、工作目录与常用命令速查；可在设置中开启或关闭，切换后即时预览，新会话同样生效。
- **命令计时**：可显示每条命令或仅慢命令（≥ 1 秒）的运行时长。
- **初始化自动修复**：检测并修复 ffmpeg / libglslang 符号缺失、dpkg 卡住等常见软件包问题。

### 推荐软件包

- **138 个常用包**，分为 6 组：基础必备、编辑器与 Shell、开发工具、网络与下载、影音与文档、进阶与玩法；支持搜索，点一下即可安装。
- **导入包名**：支持手动输入、TXT 文件、JSON 文件，可导出 TXT / JSON 清单，方便备份或分享给他人。

### 与官方 Termux 共存

- 独立包名 `com.violet` + 自签名证书，桌面名称显示为「Termux 中文版」（英文环境为「Termux CN」），可与官方 Termux（`com.termux`）**同时安装、互不影响**。
- 数据目录独立（`/data/data/com.violet`）：官方版中已装的软件包、会话与配置**不会自动迁移**；首次启动会重新初始化并自动配置国内源。
- 官方 Termux 插件（如 Termux:API、Termux:Float）按包名绑定官方版，与中文版**不互通**。

## 安装与共存

### 获取 APK

- **预编译 APK**：如有发布，会附在本仓库的 [Releases](https://github.com/Guan-Blip/termux-cn-source/releases) 页面。当前以源码构建为主，见[从源码构建](#从源码构建)。
- **源码**：直接克隆本仓库即可。

### 共存与签名说明

> 本 APK 的包名（applicationId）为 `com.violet`，使用自签名证书（非官方签名），与官方 Termux（`com.termux`）互不冲突、可同时安装。数据目录独立（`/data/data/com.violet`），旧版 `com.termux` 中的配置与已装软件包不会自动迁移，首次启动会重新初始化并自动配置国内源。

- 从官方 Termux 升级到同包名版本时，由于签名不同，混装会报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`，需先卸载再安装；操作前建议参考 [Backing up Termux](https://wiki.termux.com/wiki/Backing_up_Termux) 做好备份。
- 后续版本升级只要沿用同一签名密钥，即可直接覆盖安装。

## 从源码构建

### 环境要求

| 项目 | 版本 / 说明 |
| --- | --- |
| JDK | 17 |
| Android SDK | compileSdk 36、build-tools 36.0.0 |
| NDK | 29 |
| 环境变量 | `ANDROID_HOME` |
| 设备架构 | 仅打包 `arm64-v8a` |

### 准备 bootstrap（必须）

官方仓库通过 `.gitignore` 排除了 `app/src/main/cpp/bootstrap-*.zip`，本仓库同样不附带。请先从官方 Termux 0.118 源码中取得 4 个 bootstrap 压缩包，放入 `app/src/main/cpp/`，再在仓库根目录执行：

```bash
bash patch-bootstrap.sh
```

脚本会把 bootstrap 内硬编码的包名路径 `com.termux` 等长替换为 `com.violet`（两者同为 10 个字符，等长字节替换不破坏二进制结构），这样新包名下的 `$PREFIX`（`/data/data/com.violet/files/usr`）才能正确运行。

### Debug 构建

```bash
export ANDROID_HOME=/opt/android-sdk
TERMUX_APP_VERSION_NAME="0.118.0-cn" TERMUX_APK_VERSION_TAG="cn" \
  ./gradlew assembleDebug --no-daemon
```

产物位于 `app/build/outputs/apk/debug/`。示例版本名可自行改为 `0.118.0-cnN`。

### Release 构建

使用签名密钥 `app/keystore_violet.jks`（仓库不附带维护者的密钥，请自行放入，别名 `violet`；`minifyEnabled false`）：

```bash
export ANDROID_HOME=/opt/android-sdk
TERMUX_SPLIT_APKS_FOR_RELEASE_BUILDS=1 \
TERMUX_APP_VERSION_NAME="0.118.0-cn" TERMUX_APK_VERSION_TAG="cn" \
  ./gradlew assembleRelease --no-daemon
```

产物位于 `app/build/outputs/apk/release/`（如 `termux-app_cn_arm64-v8a.apk`）。

> 仓库不附带签名密钥（维护者的密钥不公开）。自行构建时：请自备 keystore 放入 `app/` 并修改 `app/build.gradle` 中的签名配置，或直接使用 debug 构建（testkey 签名，仅供测试）。

## 常见问题

**能和官方 Termux 一起装吗？会覆盖我的数据吗？**
可以一起装。中文版使用独立包名 `com.violet` 和独立数据目录，不会覆盖官方版。反过来，官方版的软件包、会话与配置也不会自动迁移过来，第一次启动会重新初始化。

**安装时提示 `INSTALL_FAILED_UPDATE_INCOMPATIBLE` 怎么办？**
这是签名不一致导致的：设备上已有另一个签名的同包名版本。先备份（参考 [Backing up Termux](https://wiki.termux.com/wiki/Backing_up_Termux)），卸载旧版本后再安装。

**为什么测速结果一会儿没变化？**
测速带频率保护：3 分钟内最多发出 20 次真实测速请求，超出后会静默复用该源上次的结果，界面上不做额外提示。稍等一会儿再测即可得到新结果。

**构建时报找不到 bootstrap 文件？**
本仓库不包含 `bootstrap-*.zip`（上游 `.gitignore` 排除）。请按[准备 bootstrap](#准备-bootstrap必须)的步骤放入 4 个压缩包并执行 `bash patch-bootstrap.sh`。

**支持哪些设备？**
最低 Android 5.0（API 21），当前构建仅包含 `arm64-v8a` 架构。

**官方 Termux 的插件能用吗？**
不能。Termux:API、Termux:Float 等官方插件按包名 `com.termux` 配对，与 `com.violet` 不互通。

## 中文优化相关文件

| 路径 | 说明 |
| --- | --- |
| `app/src/main/java/com/termux/app/Cn*.java` | 主题、背景、显示风格、面板、初始化等自研模块 |
| `app/src/main/res/raw/cn_*.sh`、`cn_motd*.txt` | 初始化脚本、欢迎页 / 提示符 / 命令计时脚本 |
| `app/src/main/assets/CN_LICENSE.txt` | GPLv3 协议全文（应用内查看） |
| `app/src/main/assets/CN_TERMUX_SHARED_LICENSE.txt` | termux-shared 许可证（MIT + 例外声明） |
| `app/src/main/assets/CN_APACHE_LICENSE.txt` | Apache 2.0 声明与协议全文（Android-Terminal-Emulator 相关代码） |
| `patch-bootstrap.sh` | 将官方 bootstrap 内的包名路径替换为 `com.violet` 的脚本 |
| 签名密钥 | 维护者不公开；自行构建请自备 keystore 并修改 `app/build.gradle`（与官方共存、可覆盖升级） |
| `app/src/main/res/values-zh-rCN/` | 简体中文字符串 |
| `app/src/main/res/drawable/cn_*.xml` | 自绘卡片、输入框、按钮样式 |
| `docs/screenshots/` | 界面截图（README 预览所用） |

## 开发说明

- **需求与设计**：一株紫罗兰
- **代码实现**：由 AI 编程助手协助完成（AI 辅助开发）
- **测试与验收**：一株紫罗兰
- 上游 Termux 源码版权归原作者 Fredrik Fornwall 及贡献者所有；本版本依 GPLv3 保留署名与协议，并如实标注修改者与开发方式。

## 协议与署名

- 上游 `termux/termux-app` 采用 **GPLv3 only**；`terminal-view`、`terminal-emulator` 中来自 Android-Terminal-Emulator 的部分采用 Apache 2.0（见 [`terminal-view/LICENSE.md`](terminal-view/LICENSE.md)、[`terminal-emulator/LICENSE.md`](terminal-emulator/LICENSE.md)），`termux-shared` 采用 MIT 并带例外声明（见 [`termux-shared/LICENSE.md`](termux-shared/LICENSE.md)）。
- 以上协议全文均随源码提供（`app/src/main/assets/CN_*.txt`），可在应用内「设置 → 关于」直接打开查看；GPLv3 全文亦见根目录 [`LICENSE`](LICENSE)。
- 再分发时请保留原作者 Fredrik Fornwall 及贡献者署名、GPLv3 声明与全文；继续修改请标注你的修改与署名，并以 GPLv3 开源对应源码。详见 [`LICENSE.md`](LICENSE.md)。

---

<p align="center"><sub>基于 Termux 修改 · 原作者 Fredrik Fornwall 及贡献者 · 中文版维护 一株紫罗兰 · GPLv3</sub></p>
