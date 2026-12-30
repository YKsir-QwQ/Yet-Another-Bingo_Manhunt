<p align="center">
  <img src="src/main/resources/assets/bingo_spectator/icon.png" width="96" alt="Bingo Spectator">
</p>

<h1 align="center">Bingo Spectator</h1>

<p align="center">
  独立的 Fabric 观战模组 · 无需安装 Bingo · <a href="README.en.md">English</a>
</p>

<p align="center">
  <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest">下载模组</a>
  · <a href="../docs/MODPACK.md#手动安装">安装说明</a>
  · <a href="../docs/VERSIONS.md">版本选择</a>
  · <a href="#观战指令">观战指令</a>
  · <a href="../README.md">追猎模式</a>
</p>

**按 O 选择一名玩家**，飞到对方身边或跟随第一人称视角。跟随时可以查看对方的手持物品、生命值、快捷栏和只读背包。房主决定全服采用哪种观战模式，每位旁观者自行选择显示内容。

## 安装与下载

[Yet Another Bingo：Manhunt 整合包](../docs/MODPACK.md) 已包含本模组。单独安装请使用 **Java 25**，按 Minecraft 版本下载一份 JAR，放入客户端和服务端各自的 `mods` 目录。下表给出独立安装时验证过的依赖组合。

| Minecraft | Fabric Loader | Fabric API | 下载 Bingo Spectator 1.1.1 |
| --- | --- | --- | --- |
| 26.4 / 26.4.1 | 0.20.1 | 0.169.4+26.4 / 0.170.1+26.4.1 | [26.4 / 26.4.1](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.4.1.jar) |
| 26.3 | 0.20.1 | 0.167.0+26.3 | [26.3](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.3.jar) |
| 26.2 | 0.19.3 | 0.157.0+26.2 | [26.2](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.2.jar) |
| 26.1.2 | 0.19.2 | 0.150.0+26.1.2 | [26.1.2](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/bingo-spectator-1.1.1%2Bmc26.1.2.jar) |

Minecraft 26.4 和 26.4.1 共用文件名含 `mc26.4.1` 的观战模组，Fabric API 仍应匹配各自的游戏版本。升级前移除旧版观战模组。

## 开始观战

1. **在普通世界中**，管理员可用 `/gamemode spectator Steve` 让玩家 Steve 进入旁观者模式。**在追猎模式中**，死亡出局的玩家重生后即可留在本局世界观战。
2. 旁观者按 **O** 打开 **选择观战目标**，点击在线玩家的名字。再次按 **O** 可以换人。
3. 如果房主启用了锁定附身或混合模式，选择目标后会跟随对方的第一人称视角。想查看背包，在选择面板将 **附身显示** 切换到 **全部显示**，然后按背包键，默认 **E**。

只安装 Manhunt 的玩家出局后也可以自由飞行。本模组提供目标选择、第一人称跟随和背包查看功能。

## 观战设置

在 **Mod Menu → Bingo Spectator** 中打开设置。使用 Manhunt 时，也可以从大厅的 **更多功能 → 团队与工具 → 观战设置** 进入同一面板。

### 全服观战模式

房主或具有相应命令权限的管理员可以更改全服模式，普通玩家可查看当前设置。从主菜单打开 Mod Menu 时，选择的模式会作为本机下次开局的默认值。

| 模式 | 选择玩家后 | 如何离开 |
| --- | --- | --- |
| 自由观察（默认） | 移动到目标身后，可自行飞行 | 直接飞走或按 **O** 选择另一人 |
| 锁定附身 | 自动跟随可观战玩家的第一人称视角 | 可以换人，无法主动退出跟随。没有可用目标时等待玩家上线或重生 |
| 混合模式 | 选中玩家后进入第一人称跟随 | 按潜行键或在选择面板点 **退出附身**，恢复自由飞行 |

### 个人附身显示

点击 **附身显示** 可切换以下四档。设置只影响自己的画面，其他旁观者可以保留不同的偏好。

| 选项 | 画面内容 |
| --- | --- |
| 纯净视野 | 只看目标视野 |
| 仅手臂 | 显示双手和手持物品 |
| 手臂和状态栏（默认） | 额外显示快捷栏、生命、饥饿、护甲、经验和氧气 |
| 全部显示 | 在上一档基础上开放 **目标背包**，可以查看物品，无法移动或取出 |

查看背包需要正在跟随一名玩家。自由观察时即使选了 **全部显示**，也没有可查看的目标背包。

## 追猎模式中的目标限制

- 出局后，列表优先显示本队在线且存活的玩家。只要还有队友未出局，就只能选择本队玩家。
- 队友暂时离线仍保留参赛资格。若其余队友均已出局，此时列表可能为空。等队友上线，或等到离线超时判定死亡后，列表会更新。
- 己方全员出局后，可选择其他队伍中仍存活的玩家。以上规则适用于目标列表和观战指令，自由观察时仍可自行飞行。

这些限制在比赛进行中生效。大厅、倒计时和赛后结算期间不会锁定视角。[查看追猎模式出局规则](../docs/GAMEPLAY.md#出局以后)

## 观战指令

| 指令 | 适用玩家 | 用途 |
| --- | --- | --- |
| `/bingospectator` 或 `/bingospectator status` | 所有人 | 查看当前观战模式 |
| `/bingospectator mode normal` | 管理员 | 全服使用自由观察 |
| `/bingospectator mode attached` | 管理员 | 全服使用锁定附身 |
| `/bingospectator mode hybrid` | 管理员 | 全服使用混合模式 |
| `/bingospectator watch <玩家>` | 旁观者 | 选择可观战的在线玩家，例如 `/bingospectator watch Alex` |
| `/bingospectator leave` | 旁观者 | 在混合模式下退出跟随 |

例如，在普通世界中让 Steve 跟随 Alex，管理员先执行 `/gamemode spectator Steve` 和 `/bingospectator mode hybrid`。Steve 再执行 `/bingospectator watch Alex`，即可看到 Alex 的第一人称视角。按潜行键可随时结束跟随。

## 配置与按键

- **全服模式**保存在服务端的 `config/bingo-spectator.properties`。可填写 `mode=normal`、`mode=attached` 或 `mode=hybrid`。游戏内调整会同步给在线玩家，手动编辑文件后重启服务端读取。
- **个人偏好**保存在客户端的 `config/bingo-spectator-client.json`。设置页显示「仅查看」时，仍可修改个人附身显示。
- **按键冲突**可在游戏按键设置的旁观者分类中查找「选择观战目标与显示内容」，将 **O** 改绑到其他键。背包和潜行沿用游戏当前的按键绑定。
