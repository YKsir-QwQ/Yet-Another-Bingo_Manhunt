# Yet Another Bingo：Manhunt 安装与联机

**下载整合包**　[26.4.1](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack) · [26.3](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-mc26.3.mrpack) · [26.2](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-mc26.2.mrpack) · [26.1.2](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-mc26.1.2.mrpack)

[模组版本对照](VERSIONS.md) · [单独下载模组](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest) · [玩法与指令](GAMEPLAY.md)

## 选择下载文件

| 文件 | 适合的场景 | 安装位置 |
| --- | --- | --- |
| `Yet-Another-Bingo-Manhunt.mrpack` | 和朋友直接开一局，使用 Minecraft 26.4.1 | 在启动器中导入为新实例 |
| `Yet-Another-Bingo-Manhunt-mc26.3.mrpack` | 以 26.3 为例，26.2 和 26.1.2 请下载各自的文件 | 在启动器中导入为新实例 |
| `yet-another-bingo-manhunt-…jar` | 为已有的 Yet Another Bingo 3.0.1 添加追猎模式 | 客户端和服务端的 `mods` 目录 |
| `bingo-spectator-…jar` | 为普通世界或 Bingo 比赛增加第一人称观战和只读背包 | 客户端和服务端的 `mods` 目录 |

整合包已含两份 JAR。手动安装时，**26.4 和 26.4.1** 共用 `mc26.4.1` 文件，26.3、26.2 和 26.1.2 各用与游戏版本对应的 JAR。同一局的房主与玩家请使用相同的游戏和模组版本。

## 导入整合包

1. 下载上方的 `.mrpack`，在支持 Modrinth 整合包的启动器中选择 **导入整合包**，选中下载的文件。直接导入即可，无需解压。
2. 等待启动器下载清单中的模组。为这个实例选择 **Java 25**。启动器会自动安装所选 Minecraft 版本和 **Fabric Loader 0.20.1**。
3. 启动 **Yet Another Bingo：Manhunt**。房主从 **BINGO!** 进入大厅并选择 **追猎模式**。加入已有对局的玩家从 **多人游戏** 连接房主。

整合包以[各版本对应的 Yet Another Bingo: Ultimate](VERSIONS.md) 为基础，使用上游的 [GitLab 工程](https://gitlab.com/horrific-tweaks/bingo-modpack) 制作，默认加入以下四个模组。

| 模组 | 使用场景 |
| --- | --- |
| [Manhunt](../README.md) | 在 Bingo 大厅开设追猎模式，分队追踪、完成任务、封印棋盘 |
| [Bingo Spectator](../spectator/README.md) | 出局后按 **O** 选择目标，支持自由观察、锁定附身与混合模式 |
| [IMBlocker](https://modrinth.com/mod/imblocker-original/version/ItyT6CSP) | 自动切换输入法，减少聊天后移动键被输入法占用的情况 |
| [mcwifipnp](https://modrinth.com/mod/mcwifipnp/version/hAJhOsYv) | 房主在局域网设置中选择端口、人数上限和 PvP 等选项 |

## 局域网联机

1. **房主**进入 Bingo 大厅，按 **Esc** 打开游戏菜单，选择 **对局域网开放**。在局域网设置中确认端口和人数上限。需要玩家互相攻击时，同时检查局域网和大厅的 PvP 设置。
2. **其他玩家**在同一局域网中打开 **多人游戏**。若列表没有自动发现房间，可选择 **直接连接**，填写房主的内网地址和开放时显示的端口，例如 `192.168.1.20:25565`。
3. 大家进入大厅后，左侧加入猎人，右侧加入猎物。每队至少一人。房主设置时限后点 **开始**。

房主也可以在聊天栏输入 `/manhunt lobby` 打开面板。玩家分别输入 `/manhunt join hunter` 或 `/manhunt join prey` 选队。开局后按 **Y** 看棋盘，猎人手持指南针右键选择追踪目标。

## 专用服务器

使用支持 Modrinth 服务端安装的工具导入整合包，或按以下步骤部署。

1. 安装 Java 25 和与客户端 Minecraft 版本一致的 Fabric Loader 0.20.1 服务端。
2. 在整合包的 `modrinth.index.json` 中，按每个文件的 `env.server` 标记安装依赖。下载标记为 `required` 的文件，放到清单中 `path` 指定的位置。跳过 `unsupported` 的文件，例如 IMBlocker 和 Mod Menu。
3. 将包内 `overrides/mods` 中的 Manhunt 和 Bingo Spectator 两份 JAR 放到服务端 `mods`。这两份文件随包提供，清单下载列表中没有它们。
4. 启动服务器，玩家用同一版整合包加入大厅。拥有大厅配置权限的玩家可以通过 `/manhunt lobby` 打开追猎模式，或用 `/manhunt disable` 返回普通 Bingo。

### 队伍语音

整合包自带 Simple Voice Chat。首次使用时先在语音设置中选择麦克风、解除静音并确认按键说话的绑定。开局后由 Bingo 自动分组，比赛结束后回到公共语音。

**1 对 1 默认共用一个语音组。** 如需分别通话，房主可将服务端 `config/yet-another-minecraft-bingo/voicechat.json` 内的 `useCombinedGroupForSingleplayerTeams` 改为 `false`，重启服务端后生效。[Bingo 语音集成说明](https://horrific.dev/bingo/mods/voice/)

## 手动安装

已有 Fabric 实例时，可按需组合两个模组。单人游戏只需安装到本机实例，多人游戏还需在服务端安装对应文件。

1. 使用 **Java 25**、[Fabric Loader 0.20.1](https://fabricmc.net/use/installer/) 和与游戏版本匹配的 [Fabric API](https://modrinth.com/mod/fabric-api)。[版本表](VERSIONS.md)列出了实际验证的依赖版本。
2. 要玩追猎模式，先安装 [对应版本的 Yet Another Bingo 3.0.1](VERSIONS.md) 及其依赖，再加入 Manhunt。只想在普通世界观战时，安装 Bingo Spectator 即可，无需 Bingo 或 Manhunt。
3. 从[发行页](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)下载所选 JAR，放入 `mods` 目录。更新时先退出游戏并关闭服务器，每个模组只保留一个版本。
4. 如需图形配置页，在客户端安装匹配版本的 [Mod Menu](https://modrinth.com/mod/modmenu)。Manhunt 的详细配置还需要 [Yet Another Config Lib](https://modrinth.com/mod/yacl)。整合包已包含两者。

### 调整对局规则

在 **大厅 → 更多功能 → 封印规则** 中，单格与整线共用时长，整盘单独设置。两项均默认 10 分钟，点击可切换 5、10、15、20 分钟。需要精确到秒时，打开 **Mod Menu → Manhunt · 追猎模式 → 追踪、封印与洗牌**。

已有存档请在赛前调整 **当前大厅**。主菜单中的 **新世界默认值** 用于之后创建的世界。观战选项在 **Mod Menu → Bingo Spectator** 中单独设置。

## 排查安装问题

- **找不到追猎模式**。先确认启动的是导入后的实例，并在模组列表中查找 Yet Another Bingo 和 Manhunt。只有 Bingo Spectator 时不会出现追猎模式入口。
- **卡在准备生成世界**。先记录所用的整合包版本和 Java 版本，查看实例内的 `logs/latest.log`。可在全新实例导入同一份整合包，创建测试世界，确认问题是否只出现在原存档。提交 [问题报告](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/issues) 时附上复现步骤和去除私人信息的相关日志。
- **能进服但没有观战面板**。检查客户端与服务端是否都装有 Bingo Spectator。只有 Manhunt 时，出局后仍可在本局世界自由飞行。

[完整玩法与指令](GAMEPLAY.md) · [构建整合包](DEVELOPMENT.md#构建整合包)

Credits:<br>
Vanilla Tweaks: https://vanillatweaks.net/
