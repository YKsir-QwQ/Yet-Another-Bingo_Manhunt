<p align="center">
  <img src="src/main/resources/assets/bingo_spectator/icon.png" width="128" alt="Bingo Spectator">
</p>

<h1 align="center">Bingo Spectator</h1>

独立的 Fabric 观战模组。按 **O** 选择玩家，自由观察或跟随对方的第一人称视角。可单独使用，无需安装 Yet Another Bingo 或 Manhunt。

## 安装

客户端和服务端都需要 Java 25、Fabric Loader 0.20.1 或更高版本。将同一版本的 `bingo-spectator` 和对应的 Fabric API 放入两端的 `mods` 目录。

| Minecraft | Fabric API 构建版本 |
| --- | --- |
| 26.4.1 | `0.170.1+26.4.1` |
| 26.4 | `0.169.4+26.4` |

## 观战设置

在 **Mod Menu → Bingo Spectator** 打开独立面板。进入服务器后，房主或管理员可以切换全服观战模式。每位玩家都能调整本机的附身显示，未进入世界时也可以设置。选择后自动保存。

和 Manhunt 一起使用时，猎人大厅的 **更多功能 → 团队与工具 → 观战设置** 也会打开这个面板。普通 Bingo 可以从游戏特色的**更多功能**进入。

## 玩家怎么用

在普通世界中，先由管理员用 `/gamemode spectator <玩家>` 授予旁观者模式。观战命令不会让生存玩家自行进入旁观者模式。

- 按 **O** 打开目标列表，或用 `/bingospectator watch <玩家>` 选择目标。用 `/bingospectator status` 查看服务器当前模式。
- 按 **O** 点击「附身显示」，可切换「纯净视野」「仅手臂」「手臂和状态栏」（默认）和「全部显示」。偏好保存在本机的 `config/bingo-spectator-client.json`。
- 附身时选用「全部显示」，按背包键（默认 **E**）可查看目标的只读背包，无法移动或取出物品。

## 服主怎么设置

具有原版游戏管理命令权限的管理员可切换全服模式。设置立即生效，保存到 `config/bingo-spectator.properties`。

| 命令 | 选择目标后的行为 |
| --- | --- |
| `/bingospectator mode normal` | **自由观察（默认）**。移动到目标身后，可自由飞行。 |
| `/bingospectator mode attached` | **锁定附身**。自动跟随可观战的玩家，只能切换目标。无人可选时原地等待。 |
| `/bingospectator mode hybrid` | **混合模式**。附身后按潜行键或输入 `/bingospectator leave` 返回自由观察。 |

允许附身时，观战者可以自行开启背包查看。若希望隐藏背包内容，请使用 `normal`。

## 与 Manhunt 一起使用

Manhunt 自身提供出局后的原版自由观战，重连或进入结算时仍可留在本局世界。Bingo Spectator 提供额外的目标菜单、镜头和只读背包。默认使用 `normal` 模式，出局时不会自动附身。没有参加本局的玩家仍按大厅规则处理。

已淘汰的队员只能选择存活队友。全队淘汰后才能选择其他队伍，队友离线仍算存活。无队伍的旁观者可以选择任一存活参赛者。**这些限制只约束目标选择和附身**，需要禁止自由飞行时请使用 `attached`。

## 从源码构建

使用 JDK 25，在仓库根目录运行 `./gradlew -p spectator build`（Windows 使用 `.\gradlew.bat -p spectator build`）。默认构建 26.4.1，构建 26.4 时追加 `-Pminecraft_version=26.4`。安装 `spectator/build/libs/` 中不带 `-sources` 的 JAR。
