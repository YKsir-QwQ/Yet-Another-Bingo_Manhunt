# 工程结构与运行机制

[返回首页](../README.md) · [玩法说明](GAMEPLAY.md) · [开发与构建](DEVELOPMENT.md) · [验证记录](VALIDATION.md)

Yet Another Bingo 负责大厅、任务检测、棋盘生成和最终结算。附属 Mod 在服务端管理追猎规则、阵营进度与团队功能，客户端负责提交操作和展示结果。

## 从哪里读代码

Java 包名为 `dev.yksir.bingomanhunt`。下表中的目录相对于各源码集的包根目录。

| 源码集与目录 | 主要入口 | 职责 |
| --- | --- | --- |
| `src/main/java` 下的 `core/` | `ManhuntMatch`、`BingoDifficulty`、`SpawnRing`、`OfflineDeathClock` | 独立于 Minecraft 的计分、封印、难度、出生距离与离线计时规则 |
| `src/main/java` | `ManhuntMod`、`ManhuntRuntime` | 注册 Fabric 事件和命令，处理玩家请求、对局状态与存档 |
| `src/main/java` 及其 `mixin/` | `BingoBridge`、`BingoAccess` | 接入上游生命周期、菜单、任务和计分服务，集中处理 Kotlin 内部方法的反射访问 |
| `src/client/java` 下的 `client/`、`mixin/` | `ManhuntClient`、`ManhuntCards`、`BingoScreenActions` | 接收状态，显示棋盘、目标选择与团队操作 |
| `src/test/java` | 规则、集成与接口测试 | 检查规则计算、存档恢复、界面布局与上游方法签名 |

Fabric 元数据、Mixin 清单、物品定义、字体和翻译位于 `src/main/resources/`。构建与运行脚本位于 `scripts/`。

## 大厅和配置

普通 Bingo 保留原面板比例。`LobbyManhuntOption` 提供切换入口。启用猎人游戏时，`ManhuntRuntime` 先保存普通模式的选项，关闭时恢复这些选项并清理猎人指南针。

`LobbyNativePages` 在同一大厅内切换猎人游戏首页、玩法设置和两个阵营的设置页。首页用于选队和查看本局规则。阵营页分别设置棋盘目标、张数、难度、出生维度和初始装备。`LobbyLayout` 同步调整附属面板的显示位置与点击区域。

Mod Menu 使用独立的附属配置页。修改本局设置时，服务端检查大厅阶段和配置权限，再由 `ManhuntRuntime.configure` 校验整批字段。选队单独检查加入权限，通过上游队伍服务更新名单。

## 一局游戏如何运行

1. **开局**　进入 `PLAYING` 时，`BingoBridge` 按本局 ID 和玩家 UUID 锁定参赛名单。重连沿用本局身份。`ManhuntRuntime.ensureMatch` 仅在本局 ID 和双方名单都匹配时恢复规则快照。
2. **任务检测**　上游检测任务，`BingoBridge` 将结果交给 `ManhuntMatch`。同一 tick 内先处理猎人棋盘，再计算猎物得分。客户端不能提交任务完成记录。
3. **计分与封印**　猎人完成任务或新连线时，可以封印猎物棋盘的对应格或整条线，默认持续 300 秒。封印保留已有完成记录，暂时排除对应格的任务数和连线贡献。客户端在格子背景绘制红色遮罩，悬浮提示显示剩余时间。
4. **换卡**　完成一张棋盘后，上游记录成绩。需要继续挑战时，附属只替换该阵营的棋盘。猎人完成最后一张后保留当前棋盘，猎物完成规定张数后触发胜利。
5. **结算**　猎物全部淘汰，或时限结束时猎物尚未获胜，猎人获胜。极限模式在同一 tick 内优先检查全员淘汰。若非空参赛名单已全部淘汰，则按上游完成度排名结算，最高分并列为平局。

### 棋盘规则

- `ManhuntGoals` 分别保存每张棋盘的任务数目标 `items:N` 或连线目标 `lines:N`。默认猎人挑战两张 `items:25`，猎物挑战一张 `lines:1`。
- 难度按 S、A、B、C、D 五档分配任务，总数最多 25。手动分配覆盖当前阵营的预设，重新选择预设会清除该阵营的手动分配。
- 眩晕模式默认每 12,000 个游戏 tick 重排任务。每张棋盘独立打乱，任务对象、部分进度、完成记录和封印一起移动，棋盘 ID 与种子保留。
- `BingoPrivacy` 在服务端过滤棋盘、计分与历史消息。猎人可以查看双方棋盘，猎物只能看到自己的任务与成绩。

### 出生、追踪和离线

- `ManhuntSpawns` 按阵营选择维度并复用上游安全出生搜索。默认出生间距为 200–400 格。同地点预设使用猎物的维度和出生点。开启猎人就近重生后，`ManhuntRespawn` 在存活猎物周围 400–600 格寻找安全位置，传送前再次检查回合、维度和距离。
- `ManhuntLoadout` 读取初始装备，`BingoStarterItems` 标记实际发放的物品并将其排除在任务计数之外。`ManhuntKeepItems` 在重生时保留剩余数量和组件。正常获得的同种物品仍可计分。
- `ManhuntTracking` 根据猎人和目标的实时坐标计算距离与高低差，并区分离线和跨维度状态。安装 Coords HUD 时信息追加到坐标栏，否则显示在动作栏。
- `OfflineDeathClock` 只在 `PLAYING` 期间累计未淘汰参赛者的连续离线时间，默认 5 分钟。达到时限后，只有一条生命的玩家立即计入淘汰，允许重生的玩家在重连时执行死亡流程。

### 团队功能

| 功能 | 服务端处理 |
| --- | --- |
| 团队传送 | 核对双方同队、在线、存活及队伍冷却。成功后本队随机一格封印 10 分钟，全队共享 5 分钟冷却。失败不扣冷却。普通 Bingo 通过 `BingoTeamSeals` 按队伍、棋盘、任务和槽位隔离封印。 |
| 团队宝箱 | `ManhuntTeamChests` 为每队维护一份容器，`TeamChestMenu` 限制可用格数。`TeamChestScoring` 通过每队第一位在线且可参赛的成员把可用格交给 Bingo 检测，开启物品消耗时优先扣除箱内物品。换局、换队或失去使用资格后，旧菜单失效。 |
| 语音群组 | 上游 `VoiceGroupController` 根据 Bingo 队伍分配 Simple Voice Chat 群组。附属模组只维护参赛阵营，不注册语音插件。 |

## 独立观战模组

`ManhuntRuntime.roundStatus` 区分在赛玩家、已淘汰玩家和未参赛者。`ManhuntRespawn.observeRound` 在淘汰后授予原版旁观模式，重生时优先回到死亡位置，后续保留玩家的自由移动。`waitInLobby` 只处理未参赛者。摄像机、附身、背包快照、目标权限和网络包都在独立工程 [spectator](../spectator/README.md) 中。该工程只依赖 Minecraft、Fabric Loader 和 Fabric API。

两者同装时，观战模组通过 `SpectatorPlugin` 按需加载 `ManhuntWaitingMixin`，并从 `SpectatorRoster` 只读访问参赛名单。不安装观战模组也可以在出局后自由飞行。

## 数据保存与恢复

服务端先加载默认值，再应用最近一次保存的规则。已有世界存档时，以该世界的状态为准。

| 文件 | 保存内容 |
| --- | --- |
| `config/bingo-manhunt.json` | 初始化时使用的默认规则 |
| `config/bingo-manhunt-rules.json` | 最近选择的阵营设置、难度分配、上游游戏选项和定位栏设置 |
| `<世界目录>/bingo-manhunt.json` | 本局规则、普通模式选项快照、参赛名单、棋盘进度、封印、装备发放记录、离线计时、团队宝箱和传送冷却 |

`ManhuntRules` 只复制规则字段，防止宝箱物品、淘汰记录或冷却带入下一局。`SERVER_STOPPING` 保存规则和世界状态，`SERVER_STOPPED` 释放引用，避免重新创建已由上游移除的临时世界目录。

## 上游适配

当前发布基于 Minecraft 26.4 / 26.4.1 与 Yet Another Bingo 3.0.1。`src/modern` 和 `src/modernClient` 适配 3.x 任务与客户端接口，`src/legacy` 和 `src/legacyClient` 保留 26.3 与 Bingo 2.15.1 的单独构建路径。升级时应核对生命周期、权限、菜单回调、任务计分和网络消息，随后运行[验证流程](DEVELOPMENT.md)。待验证项目见[后续工作](ROADMAP.md)。
