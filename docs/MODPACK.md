# 安装与联机

## 整合包 · 26.4.1

**[下载 Yet Another Bingo：Manhunt（.mrpack）](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack)**

用支持 Modrinth 的启动器导入文件，选择 Java 25。启动后进入 **BINGO! → 猎人游戏**。

整合包基于 [Ultimate 3.0.1](https://modrinth.com/modpack/yet-another-bingo-ultimate/version/ExJX9ZVm)，已包含 Manhunt、[Bingo Spectator](../spectator/README.md)、[IMBlocker](https://modrinth.com/mod/imblocker-original/version/ItyT6CSP) 和 [mcwifipnp](https://modrinth.com/mod/mcwifipnp/version/hAJhOsYv)。

## 手动安装

支持 **Minecraft 26.4 / 26.4.1**。客户端和服务端均需 Java 25、[Fabric Loader 0.20.1](https://fabricmc.net/use/installer/) 和对应版本的 [Fabric API](https://modrinth.com/mod/fabric-api)。

从[发行页](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)下载所需的 JAR，放入两端的 `mods` 文件夹。同一模组只保留一个版本。

| 模组 | 功能 | 额外依赖 |
| --- | --- | --- |
| Manhunt | 猎人游戏 | [Yet Another Bingo 3.0.1 及其依赖](https://modrinth.com/mod/mHeNceaH/version/9aCJxZ4U) |
| Bingo Spectator | 第一人称跟随、只读背包 | 无，可独立安装 |

<details>
<summary>专用服务器</summary>

按整合包清单的 `server` 标记安装服务端依赖，并将 `overrides/mods` 中的两份 JAR 放入 `mods`。IMBlocker 仅用于客户端。

</details>

[玩法速查](GAMEPLAY.md) · [构建整合包](DEVELOPMENT.md#构建整合包)

Credits:<br>
Vanilla Tweaks: https://vanillatweaks.net/
