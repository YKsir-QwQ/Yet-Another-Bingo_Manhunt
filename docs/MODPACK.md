<p align="center"><img src="../src/main/resources/assets/bingo_manhunt/icon.png" width="128" alt="Manhunt"></p>

# Yet Another Bingo：Manhunt

**[直接下载整合包（.mrpack）](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack)** · [全部发行文件](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)

基于 [horrific-tweaks/bingo-modpack 的 Fabric 工程](https://gitlab.com/horrific-tweaks/bingo-modpack/-/tree/9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d/fabric) 修改。对应上游发布版 [Yet Another Bingo: Ultimate 3.0.1](https://modrinth.com/modpack/yet-another-bingo-ultimate/version/ExJX9ZVm)，使用 Minecraft **26.4.1**、Fabric Loader **0.20.1**、Fabric API **0.170.1+26.4.1**、Yet Another Bingo **3.0.1** 和 Java 25。

## 导入与联机

在支持 Modrinth 整合包的启动器中选择「从文件导入」，打开 `Yet-Another-Bingo-Manhunt.mrpack` 创建新实例。首次导入需要联网。启动后从 **BINGO! → 猎人游戏** 进入，按[玩法指南](GAMEPLAY.md)选队。包中已有两份 JAR，无需重复安装。

**已有 1.1.0 实例**　先退出游戏，在客户端和服务器的 `mods` 文件夹里把 Manhunt 和 Bingo Spectator 一起换成最新版本。两款旧模组都会影响世界命令注册。无需删除存档或重置配置。

**图标**与 Manhunt 一致，随包写入 `icon.png`。部分启动器需要在实例设置里手动选择同目录的 [icon.png](../src/main/resources/assets/bingo_manhunt/icon.png)。

| 默认新增 | 客户端 | 专用服务器 | 用途 |
| --- | :---: | :---: | --- |
| [Manhunt 1.2.0](../README.md) | ✓ | ✓ | 追猎、封印、团队宝箱自动提交和出局后自由观战 |
| [Bingo Spectator 1.0.1](../spectator/README.md) | ✓ | ✓ | 按 **O** 选择观战目标，默认自由观察 |
| [IMBlocker 7.3.4](https://modrinth.com/mod/imblocker-original/version/ItyT6CSP) | ✓ | — | 处理聊天和游戏操作之间的输入法切换 |
| [mcwifipnp 2.1.4](https://modrinth.com/mod/mcwifipnp/version/hAJhOsYv) | ✓ | ✓ | 局域网联机设置 |

发行版保留上游的模组清单和四个 Vanilla Tweaks 资源包。客户端预设启用按键说话、语音小组图标和计分板样式。Simple Update Checker 显示本包名称，默认关闭指向 Ultimate 的整合包更新检查。联机配置沿用模组默认值。搭建专用服务器时依照整合包清单中的 `server` 标记安装依赖，并保留 `overrides/mods` 下的两个 JAR。不要把客户端专用的 IMBlocker 等文件复制到专用服务器。

Credits:<br>
Vanilla Tweaks: https://vanillatweaks.net/

资源包使用说明见 [Vanilla Tweaks 条款](https://vanillatweaks.net/terms/)。

## 自行生成

本仓库提供整合包构建脚本与[上游版本及文件校验信息](pack-baseline.json)。发行版根据经校验的 GitLab 清单生成下载索引，第三方模组由启动器从 Modrinth 下载。包内附带本项目的两个模组、图标、独立生成的游戏预设和已署名的资源包。

安装 JDK 25、Python 3.11 或更高版本，在仓库根目录执行以下命令。macOS 和 Linux 将 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
.\gradlew.bat build
.\gradlew.bat -p spectator build
python scripts/pack-manhunt.py --release
```

如果已经从[最新发布](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)下载两个 JAR，可跳过编译，直接运行下列命令并改成文件的实际路径。

```powershell
python scripts/pack-manhunt.py --release --jar "yet-another-bingo-manhunt-1.2.0+mc26.4.1.jar" --spectator "bingo-spectator-1.0.1+mc26.4.1.jar"
```

脚本从指定 GitLab 提交读取 `fabric/pack.toml` 和 `index.toml`，逐项校验源文件。官方导出的 `.mrpack` 用于核对清单、文件大小和哈希。输出位于 `build/pack-work/`，包含整合包和图标。

## 继续修改 packwiz 工程

省略 `--release` 时，脚本会保留原包的完整本地配置，生成本地定制版。下面的命令也会生成可继续编辑的 packwiz 工程。

```powershell
git clone https://gitlab.com/horrific-tweaks/bingo-modpack.git build/pack-work/upstream
git -C build/pack-work/upstream checkout --detach 9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d
python scripts/pack-manhunt.py --packwiz build/pack-work/upstream/fabric
```

使用 `--packwiz` 时会同时生成 `build/pack-work/packwiz-3.0.1-manhunt.1.2.0/fabric/`，保留上游检出目录。再传入 `--base <官方整合包.mrpack>` 即可用本地文件完成打包。继续编辑前请将生成的工程复制到 `build` 之外，以免再次生成或清理构建目录时丢失修改。
