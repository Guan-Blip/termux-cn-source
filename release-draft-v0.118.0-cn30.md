# Termux 中文版 0.118.0-cn30

> ⚠️ 目前处于 Beta 调试版
> **此版本为 Beta 调试版**：核心功能已可用并经自测，但界面、功能与默认参数仍可能在后续更新中变动。欢迎通过 [Issues](https://github.com/Guan-Blip/termux-cn-source/issues) 反馈问题与建议——Beta 阶段尤其需要你的反馈。

## 安装

1. 下载下方 APK（arm64-v8a，Android 5.0+）
2. **安装前先卸载设备上已有的官方 Termux**（本版本已恢复与官方 `com.termux` 同包名，用自签名证书，不同签名会报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`；如直接覆盖安装需要换签名，请保留官方版本）
3. 直接安装中文版——与官方 Termux **可正常共存**（同包名同签名，直接覆盖升级即可）
4. 首次启动自动配置国内镜像源

> 注：本版本签名密钥为开发者私钥，不在仓库中；后续版本沿用同一签名，可直接覆盖升级。官方版插件（Termux:API、Termux:Float 等）与本中文版正常配合。

## 本次更新

- **包名恢复 `com.termux`**：此前为 `com.violet` 的构建存在安装与共存问题，本次已改回，与官方 Termux 同包名，可直接覆盖升级。
- **签名密钥不入库**：`app/keystore_violet.jks` 不出现在源码仓库中（签名由构建时注入）。
- **修复废弃脚本**：`patch-bootstrap.sh` 已废弃（源码包名已是 `com.termux`，不再需要）。
- **README 双语同步**：中英文共存段落、安装说明均已统一为 `com.termux` 共存模式。

## 常见问题

**提示 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`？**
包名相同但签名不同，先卸载旧版本再安装。

**官方 Termux 插件能用吗？**
能。同一包名 `com.termux`，插件按包名配对，与本中文版正常配合。

**Beta 版有什么要注意的？**
功能可能随更新变动；如遇崩溃、闪退或异常，欢迎直接提 Issue，会优先修复。源码与协议见仓库主页（GPLv3）。