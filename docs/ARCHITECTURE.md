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

`LobbyNativePages` 把选队区放在两侧，中间显示计时器、开始按钮和「更多功能」。`LobbyFeatures` 将本模式可用的选项分成「追猎规则」「世界规则」「团队与工具」三栏。`LobbyLayout` 同步调整显示位置与点击区域。

双方的难度、出生维度和初始装备可分别设置。猎人页说明集齐 25 格后如何换盘和封印对方。只有猎物页提供目标类型、目标数量和棋盘张数设置。

Mod Menu 使用独立的附属配置页。修改本局设置时，服务端检查大厅阶段和配置权限，再由 `ManhuntRuntime.configure` 校验整批字段。选队单独检查加入权限，通过上游队伍服务更新名单。

## 一局游戏如何运行

1. **开局**　进入 `PLAYING` 时，`BingoBridge` 按本局 ID 和玩家 UUID 锁定参赛名单。重连沿用本局身份。`ManhuntRuntime.ensureMatch` 仅在本局 ID 和双方名单都匹配时恢复规则快照。
2. **任务检测**　上游检测任务，`BingoBridge` 将结果交给 `ManhuntMatch`。同一 tick 内先处理猎人棋盘，再计算猎物得分。客户端不能提交任务完成记录。
3. **计分与封印**　猎人完成任务或新连线时，可分别封印猎物棋盘的对应格或整条线。两种封印共用时长，默认 600 秒。封印期间，被封格不能新增进度，原有进度保留，暂时不计入任务数和连线。客户端用红色遮罩和悬浮提示显示封印及剩余时间。
4. **满盘与换盘**　猎人的 25 格全部完成且均未被封印时，`BingoBridge.factionCardCompleted` 按棋盘 ID 记录一次成绩，立即封印猎物整盘 10 分钟。`ScoredItemCheck.postTickCards` 开始时，`advanceFactionCards` 只替换刚完成的棋盘。猎人可无限换盘，猎物完成规定张数后由 Bingo 判胜。
5. **结算**　猎物全部淘汰，或时限结束时猎物尚未获胜，猎人获胜。极限模式在同一 tick 内优先检查全员淘汰。若非空参赛名单已全部淘汰，则按上游完成度排名结算，最高分并列为平局。

### 棋盘规则

- `ManhuntGoals.HUNTER` 固定为 `items:25`。猎物可选任务数目标 `items:N` 或连线目标 `lines:N`，默认一张棋盘、连成一线。上游胜利条件中的张数只用于猎物。
- `ManhuntMatch.sealPreyBoard` 给每格施加 12,000 个游戏 tick 的封印，独立于单格和连线封印的开关及时长。同一格的多次封印取最晚到期时间。猎人换盘时保留猎物进度与封印，新棋盘仍排在猎物棋盘前面。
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

## 淘汰与观战

`ManhuntRuntime.roundStatus` 区分在赛玩家、已淘汰玩家和未参赛者。死亡出局后，玩家在本局世界以原版旁观者身份自由飞行，重连后继续旁观，无需安装观战模组。`waitInLobby` 只处理未参赛者。

`ObserverRespawnMixin` 在发送重生包前调用 `ManhuntRespawn.observerSpawn`，优先选择死亡位置。`EliminationMixin` 拦截后续的队伍重生回调。即使最后一次死亡触发了结算，`respawnStatus` 仍会在本局的 `POSTGAME` 阶段识别出局者。

[Bingo Spectator](../spectator/README.md) 单独实现目标选择、附身镜头、只读背包和相关网络包。它只依赖 Minecraft、Fabric Loader 和 Fabric API。两者同装时，`SpectatorPlugin` 按需加载 `ManhuntWaitingMixin`，`SpectatorRoster` 只读访问参赛名单。

`LobbyFeatures` 通过 Fabric 入口 `bingo:observer_settings` 查找观战面板。入口可用时，普通 Bingo 和猎人游戏的「更多功能」都显示「观战设置」。Mod Menu 也能打开同一面板。房主或有游戏管理权限的玩家可调整全服观战方式，每位玩家都能单独设置本机的附身显示。

## 数据保存与恢复

服务端先加载默认值，再应用最近一次保存的规则。已有世界存档时，以该世界的状态为准。

| 文件 | 保存内容 |
| --- | --- |
| `config/bingo-manhunt.json` | 初始化时使用的默认规则 |
| `config/bingo-manhunt-rules.json` | 最近选择的阵营设置、难度分配、上游游戏选项和定位栏设置 |
| `<世界目录>/bingo-manhunt.json` | 本局规则、普通模式选项快照、参赛名单、棋盘进度、封印、装备发放记录、离线计时、团队宝箱和传送冷却 |
| `config/bingo-spectator.properties` | 独立观战模组的服务器观战方式 |
| `config/bingo-spectator-client.json` | 独立观战模组的本机附身显示偏好 |

读取缺少 `sealDefaultsVersion` 的旧配置或存档时，服务端将原来的 300 秒封印时长迁移为 600 秒。迁移后仍可手动选择 300 秒。正在生效的封印按存档中的到期时间恢复。

`ManhuntRules` 只复制规则字段，防止宝箱物品、淘汰记录或冷却带入下一局。`SERVER_STOPPING` 保存规则和世界状态，`SERVER_STOPPED` 释放引用，避免重新创建已由上游移除的临时世界目录。

## 上游适配

当前发布基于 Minecraft 26.4 / 26.4.1 与 Yet Another Bingo 3.0.1。`src/modern` 和 `src/modernClient` 适配 3.x 任务与客户端接口，`src/legacy` 和 `src/legacyClient` 保留 26.3 与 Bingo 2.15.1 的单独构建路径。升级时应核对生命周期、权限、菜单回调、任务计分和网络消息，随后运行[验证流程](DEVELOPMENT.md)。待验证项目见[后续工作](ROADMAP.md)。
