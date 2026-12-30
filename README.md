<p align="center">
  <img src="src/main/resources/assets/bingo_manhunt/icon.png" width="96" alt="Manhunt">
</p>

<h1 align="center">Yet Another Bingo：Manhunt</h1>

<p align="center">
  <a href="https://horrific.dev/bingo/">Yet Another Bingo</a> 的 Fabric 追猎附属模组 · <a href="README.en.md">English</a>
</p>

<p align="center">
  <strong>Fabric 整合包</strong>　<a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack">26.4.1</a> · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-mc26.3.mrpack">26.3</a> · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-mc26.2.mrpack">26.2</a> · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt-mc26.1.2.mrpack">26.1.2</a>
  <br>
  <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest">单独下载模组（含 26.4）</a>
  · <a href="docs/MODPACK.md">安装与联机</a>
  · <a href="docs/VERSIONS.md">版本选择</a>
  · <a href="docs/GAMEPLAY.md">完整规则</a>
  · <a href="#常用指令">常用指令</a>
</p>

https://github.com/user-attachments/assets/0e8bbfa7-602c-4072-9ded-81e5f7fc9243

猎物还差右上角一格就能连线。猎人可以沿着指南针追上去，也可以抢先完成自己棋盘右上角的任务，封住猎物的最后一格。双方的任务可以不同，**决定封印位置的是格子在棋盘上的坐标**。

## 开始第一局

1. 所有人用支持 Modrinth 的启动器导入[同一版本的整合包](docs/VERSIONS.md)，使用 **Java 25** 启动。已有 Fabric 实例也可[手动安装](docs/MODPACK.md#手动安装)。
2. 房主从 **BINGO!** 进入大厅，选择 **追猎模式**。一起玩的朋友可以通过[局域网或专用服务器](docs/MODPACK.md#局域网联机)加入。
3. 在左侧加入**猎人**，或在右侧加入**猎物**。悬停在加入按钮上可查看队友。每队至少一人，房主在中间设置时限，点击 **开始**。
4. 按 **Y** 查看 5×5 棋盘。队友共享进度，猎人能看双方棋盘，猎物只看己方棋盘。猎物棋盘上的「8 格 1 线」表示完成了 8 格，当前有 1 条有效连线。猎人手持快捷栏第 9 格的指南针，右键选择或更换追踪目标。

## 胜负与出局

| 阵营 | 获胜条件 | 默认死亡规则 |
| --- | --- | --- |
| **猎物** | 限时内完成目标。默认在一张棋盘上连成一行、一列或一条对角线 | 死亡即出局，存活队友继续比赛 |
| **猎人** | 淘汰全部猎物，或守到时间耗尽且猎物未达标 | 可反复重生 |

在 **猎物配置** 中，可以把每张棋盘的目标改为 **1–12 条连线**或 **1–25 个任务**，再指定获胜所需的棋盘张数。例如，设为每张 1 条线、共 2 张，猎物第一次连线后会换盘，第二次连线才获胜。

- **极限模式**下双方都只有一条命。猎人全灭后比赛继续，猎物仍需在限时内达标。猎物超时未达标或双方全灭，均由猎人获胜。
- **连续离线满 15 分钟**默认按死亡处理。只计算比赛运行时间，提前重连会重置计时。房主可在配置页修改时长。
- **出局后**重生即可在本局世界自由飞行观战。整合包还带有独立的 [Bingo Spectator](spectator/README.md)，支持第一人称跟随和只读背包。

## 追踪与封印

同一维度内，指南针会提示目标的距离和高低方向。目标离线或切换维度时，猎人可以改追其他人，也可以转去完成棋盘任务。

| 猎人完成 | 猎物被封印的范围 | 默认时长 |
| --- | --- | --- |
| 一个任务 | 对应位置的一格 | 10 分钟 |
| 一条新连线 | 对应的整行、整列或对角线 | 10 分钟 |
| 全部 25 格 | 整张棋盘 | 10 分钟 |

**猎人的棋盘不限张数。** 填满后立即换盘，比赛继续。被封印的格子暂时无法提交任务，也不计入有效连线。已有进度会保留，解封后重新计分。按 **Y** 将鼠标悬停在红色格子上，可查看剩余时间。

在 **更多功能 → 封印规则** 中，分别点击 **单格与整线**、**整盘**，可在 **5、10、15、20 分钟**之间切换。单格和整线可以分别关闭，整盘封印始终生效。要自定义到秒，在 **Mod Menu → Manhunt · 追猎模式 → 追踪、封印与洗牌** 中分别填写 **1–3600 秒**。

## 赛前设置

**猎人配置**和**猎物配置**可以分别调整难度、出生维度和初始装备。双方默认使用简单难度，猎人默认在距离猎物出生点 200–400 格处出生。详见[任务分布、出生与装备](docs/GAMEPLAY.md#阵营设置)。

猎物的棋盘不会出现必须死亡才能完成的任务，例如「被监守者杀死」。开启**极限模式**后，普通 Bingo 和追猎模式的所有队伍都不会抽到与玩家死亡有关的任务，包括「不被苦力怕杀死」这类挑战。

在 **更多功能 → 特殊玩法** 中，点击带图标的选项即可为双方切换玩法。抢夺模式仅限普通 Bingo。

| 玩法 | 规则 |
| --- | --- |
| 持有模式 | 队伍需要保留任务物品。所有队员的背包和团队宝箱都没有该物品时，对应格子失效。 |
| 隐藏任务模式 | 发现或完成任务后才显示详情，可与持有模式或消耗模式搭配。 |
| 消耗模式 | 完成物品任务会扣除所需物品。与持有模式互斥。 |
| 眩晕模式 | 默认每 10 分钟打乱双方棋盘，任务、进度和封印一起移动。 |
| 极限模式 | 猎人和猎物都只有一条命。[查看胜负判定](docs/GAMEPLAY.md#极限模式) |

## 团队协作

房主可在 **更多功能 → 团队与工具** 中开启团队宝箱和团队 TP，两项默认关闭。

- **团队宝箱**　按 **Y** 打开。宝箱内符合本队任务的物品会自动提交。默认 9 格，可扩至 18 或 27 格。
- **团队 TP**　按 **Y → TP 队友** 选择目标。成功后己方随机一格封印 10 分钟，全队共享 5 分钟冷却。
- **语音聊天**　整合包内的 Simple Voice Chat 由 Bingo 自动分组，双人单挑默认共用一个语音组。[语音分组设置](docs/GAMEPLAY.md#语音聊天)

## 常用指令

在游戏聊天栏输入。选队由玩家本人操作，切换模式和调整难度需要大厅配置权限。

| 指令 | 用途 |
| --- | --- |
| `/manhunt` | 查看指令帮助 |
| `/manhunt lobby` | 启用追猎模式并打开大厅面板 |
| `/manhunt enable` | 启用追猎模式 |
| `/manhunt disable` | 返回普通 Bingo，恢复此前的棋盘和开局设置 |
| `/manhunt join hunter` 或 `/manhunt join prey` | 加入猎人或猎物 |
| `/manhunt difficulty <阵营> <难度>` | 赛前修改一队的难度，并重新生成双方棋盘 |

阵营填 `hunter` 或 `prey`。难度从低到高依次为 `easy`、`medium`、`hard`、`extreme`、`impossible`。例如，输入 `/manhunt difficulty hunter hard` 可将猎人设为困难难度。

**管理员测试**　输入 `/manhunt test` 查看帮助。用 `/manhunt test status` 检查规则，或用 `/manhunt test seal line` 预览整线封印。预览只发给执行者。切换面板和玩法会修改共享大厅，限赛前使用。[完整测试指令](docs/GAMEPLAY.md#管理员测试)

安装 Bingo Spectator 后，旁观者按 **O** 选择目标，也可输入 `/bingospectator watch Alex` 观战名为 Alex 的玩家。房主可在 **更多功能 → 团队与工具 → 观战设置** 中切换观战模式。[观战指令与显示设置](spectator/README.md)

---

贡献者　[OpenAI Codex](https://github.com/codex)（AI 编程助手） · [项目与资源致谢](CONTRIBUTORS.md)

Credits:<br>
Vanilla Tweaks: https://vanillatweaks.net/
