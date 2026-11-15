# 工程结构与适配说明

## 目录

| 路径 | 用途 |
| --- | --- |
| `src/main/java/dev/yksir/bingomanhunt/core/` | 不依赖 Minecraft 的阵营、死亡、任务封印、连线和快照规则 |
| `src/main/java/dev/yksir/bingomanhunt/` | 服务端生命周期、命令、状态保存、网络消息和 Bingo 适配 |
| `src/main/java/dev/yksir/bingomanhunt/mixin/` | 原任务检测、计分、阵营、大厅与指南针操作的注入点 |
| `src/client/java/dev/yksir/bingomanhunt/client/` | 大厅与目标选择界面、定位栏和封印显示 |
| `src/client/java/dev/yksir/bingomanhunt/mixin/` | 原 Bingo 客户端界面与卡片渲染适配 |
| `src/main/resources/` | Fabric 元数据、Mixin 清单、物品定义及语言资源 |
| `src/test/java/dev/yksir/bingomanhunt/core/` | 可脱离游戏运行的 27 项规则测试 |
| `scripts/` | 独立规则测试、云环境工具准备与 Gradle 调用 |
| `gradle/` | 固定发行包校验值的 Gradle Wrapper |
| `docs/` | 版本基线、验证结果与后续工作 |

## 职责

`ManhuntMatch` 管理规则状态，不读取客户端提交的完成进度。`ManhuntRuntime` 负责玩家状态、指南针、消息同步和世界文件。`BingoBridge` 将原 Mod 的任务结果映射到规则层，并复用原结算过程。`BingoAccess` 集中处理 Kotlin 内部方法的 JVM 名称与反射访问。

`LobbyManhuntOption` 添加名称固定的模式按钮。`NativeLobbyUi.branchWhole` 保留原实体及生命周期回调，`LobbyNativePages` 在同一大厅面板中切换双方设置和数量自定义页；不会自动打开客户端配置窗口。物品编辑复用原 Bingo 容器工厂，物品保存使用原版 ItemStack codec 保留组件。

`ManhuntYaclConfig` 提供附属 Mod 独立 YACL 页，包含附属规则、出生范围与两队独立设置；删除对上游配置页的注入。大厅、命令和 Mod Menu 共享服务端权限与配置校验。S/A/B/C/D 数量按阵营保存在世界文件，预设优先级与自定义覆盖关系明确。

`ManhuntSpawns` 按阵营选择出生维度，沿用原安全出生搜索、区块票据及预加载。`ManhuntLoadout` 支持旧文本物品与原版 JSON 编码，使用原自动装备流程。`ManhuntKeepItems` 为实际发放的物品写入专属 custom_data 标记，死亡掉落前暂取出并放回死者存档，重生复制剩余物品；每局发放名单随世界保存，避免复活或重连补满。

`ManhuntTracking` 每次格式化时读取当前猎人与选中猎物坐标。可选 `CoordsHudMixin` 在原坐标/朝向/时间消息完成占位符替换后追加距离，保留个人 HUD 开关；不存在 CoordsHUD 时使用动作栏。不会向原 Bingo 的历史信息窗口写入追踪文字。

`ManhuntCards` 兼容 Kotlin 队伍键的 String/装箱形式。`CardOverlayMixin` 在原任务背景之后、图标之前绘制红色；`SealTooltipMixin` 只修改本次渲染的提示列表，避免缓存倒计时；`SealRefreshMixin` 在封印位图变化时标记原卡片缓存失效，覆盖 HUD 与 GUI 两个缓冲区。

当前大厅修改合并为一个受服务端权限校验的请求，一次验证并应用所有修改，避免保存多项时触发限流而丢失部分设置。加入阵营沿用原权限，通过 TeamService 同步更新计分板与 Bingo 名单；开局核对在线玩家原生队伍，避免异步命令带来的空名单。追踪信息始终开启。原版定位栏由特殊设置直接修改原版游戏规则，随世界保存。

Bingo 2.15.1 的 `GameState` 是带小写 identifier 的类，不是大写枚举。`BingoBridge.phaseOf` 按真实 identifier 规范化状态，单元测试直接加载原 Mod 嵌套 API JAR 中的状态类覆盖八个生命周期状态。

两张卡片按猎人、猎物顺序处理。猎人任务触发的封印先于同 tick 的猎物计分；猎人的任务连线只触发封印，不能产生 Bingo 胜利。猎物已完成但被封印的格子保留记录，暂不参与有效连线计算。

`SpawnRing` 按所选预设生成有界搜索范围，默认 200–400 格；固定 500 格使用整点圆并单独验证列的安全地形，同地点使用猎物维度与出生点。队伍间距通过服务层与界面权限一起锁定。

`GoalOptionsMixin` 记录修改所属阵营的目标，`ManhuntGoals` 独立应用双方目标，保留时限与获胜条件；服务层拒绝修改结束、僵局与原队伍间距。超时通过原结束流程生成猎人获胜记录，避免按普通计分领先者结算。

`BingoPrivacy` 在 CardViewService、GameMessageService 和 ScoreUpdateService 创建/发送数据前限制猎物访问猎人数据，包含预览、淘汰旁观和历史补发路径。猎物计分板只列自身成绩，隐藏猎人领先信息。猎人可接收猎物卡片，按 Y 查看完成与有效连线；服务端同步计数，客户端原生卡片标题及提示显示。

眩晕模式用无固定点的随机排列重排每张卡的 entries；保留卡片 ID、seed、ticks、options，以及原 objective 对象和进度映射。规则数组采用同一排列同步，封印按猎物任务移动。通过原 CardViewService 更新卡片并触发 CardShuffledEvent；不调用会重新生成任务的原 shuffleCard。时钟复用持久化的 active ticks，按可配置分钟数 × 1200 tick 触发，默认 12000 tick。

`ManhuntUiText` 使用自带 bitmap 字体；字体提供器类型必须使用原版枚举名 `bitmap` / `reference`，不能添加 `minecraft:` 前缀。Fabric 探针通过完整 FontManager 字体定义解析，再使用实际 PNG 位图加载器验证字形，另核对文字序列化保留字体。Mod 图标及来源说明随 JAR 打包。

## 保存与依赖边界

- `bingo-manhunt.json` 位于游戏世界目录，保存模式开关、普通模式配置快照、眩晕开关、双方难度/S-A-B-C-D 数量/维度/初始物品、阵营名单及规则快照。
- `config/bingo-manhunt.json` 保存本机默认值；没有规则记忆时用于初始化。
- `config/bingo-manhunt-rules.json` 只保存最后选择的规则，不包含玩家、卡片 ID、死亡和封印。原 OptionsService 变更、赛前周期检查及开始游戏前自动记忆；退出模式前也保存。新大厅按记忆初始化，BingoState.reset 后恢复完整原生选项；卡片重新生成时复制原有卡片模式/筛选并应用各阵营难度。
- 附属世界状态在 SERVER_STOPPING 保存，SERVER_STOPPED 只清理引用，避免 Bingo 删除临时存档后又创建其目录。每局世界重建与旧地形关闭/删除继续由原 Bingo 实现管理。
- 默认初始物品的版本号用于一次性迁移旧空配置；之后玩家可主动清空。非空自定义装备不被默认装备覆盖。
- `run/`、`build/`、`.gradle/` 和 IDE 文件由 `.gitignore` 排除；工具链与依赖缓存存放在仓库外。
- 仓库保留整合包中必要依赖的版本、来源和哈希，不上传整个整合包、原 Bingo JAR、Minecraft 文件或本地世界。
- 原 Mod 公共 API 无法覆盖全部玩法，因此当前依赖内部实现；元数据严格固定 Bingo 版本，升级时需复核注入点与 JVM 签名。

## 验证边界

规则测试通过不代表 Fabric 编译、Mixin 注入、资源加载或联机行为通过。实际状态见 [验证记录](VALIDATION.md)，待办顺序见 [后续工作](ROADMAP.md)。

## 0.1.8 团队功能

- `BingoBridge` 接受下一轮准备阶段；阵营完成记录复用原 TeamCompletedCard，独立生成/替换自己的当前棋盘，保留另一阵营的卡片和封印。猎人达到份额后继续留在最后一张，不能被判为 Bingo 获胜者。
- `ManhuntMatch` 分别保存双方封印，任务检测与替换会阻止两方被封印的槽位；快照兼容旧版缺失的猎人封印数组。TP 仅在服务端校验同阵营、在线、存活后执行，成功才产生 600 秒随机槽位封印。
- `ManhuntTeamChests` 每队共享一份 SimpleContainer，物品变化通过真实 ItemStack codec 写入当前回合保存。`TeamChestMenu` 以原三行箱子协议展示，服务端 Slot 与点击/快速移动双重锁定禁用格，客户端也识别屏障标记以避免预测拿取。回合 UUID/队伍/身份变化使旧菜单失效。
- 倒计时结束进入 PLAYING 时锁定参赛 UUID；赛前选择观战、未选队与首次中途加入者属于外部观战，重连按已保存名单延续身份。淘汰者由相机、移动包与客户端输入共同限制，只能附身存活队友；原版玩家观战菜单与 Y 选择器同步过滤。
- `ManhuntRespawn` 在死亡重生回调结束后异步寻找目标维度内的 400–600 格安全位置，完成时重新验证回合、玩家实体和猎物当前位置；不改初始出生设置或队伍出生票据。
- `VoicechatIntegration` 使用可选 voicechat 插件入口；主路径通过 `ManhuntVoiceChat` 隔离 API 类加载。`VoiceGroupSession` 创建一次性的原生语音群组，连接/重连时分配，结束后清理；不把语音依赖装入 JAR。
- 规则记忆使用 Settings 字段白名单，排除宝箱内容、参赛名单、死亡与完成记录，避免复制局内物品并减少周期配置比较的开销。

## 0.1.9 原生界面与极限模式

- `BingoHudActionsMixin` 在原 `BingoHudScreen.init` 重建后安装原生九宫格纹理按钮，随 `updatePositions` 与侧栏动画重排并为历史消息预留空间；不再依赖一次性的 ScreenEvents.AFTER_INIT。打开容器、确认 TP/观战前关闭暂停棋盘。
- `LobbyFeatures` 统一注册 9 个文字控件，移除原按钮的钻石图案实体，保留选中底色、权限与 OptionsService 回调；`LobbyHardcoreMixin` 在队伍间距下方添加独立极限模式开关，附属控件不受共享设置的禁用规则误拦截。
- 普通 Bingo 的 `BingoTeamSeals` 按队伍、卡片 UUID、任务 ID 与槽位保存 TP 封印，以游戏 tick 计时；目标检测只还原被封印队伍的状态，其他队伍不受影响。
- 极限模式淘汰 UUID 属于当局进度，与规则文件分开。全队淘汰后冻结目标状态以保留库存模式等任务的已有成绩；普通 Bingo 超时允许原排名中的明确领先队伍获胜，猎人模式沿用原死亡/超时规则。
- `SpectatorPolicy` 统一普通/猎人模式的观战权限。原版相机包周期补发，`SpectatorCameraSync` 等待目标实体加载后再切换第一人称相机，处理远程追踪包的先后顺序；跨维度时同步观战者所在维度。
- 双方目标以 `items:N` / `lines:N` 独立保存；猎人默认 items:25，猎物默认 lines:1。修改、重生成、下一张卡与独立规则文件均保留所属阵营目标。

## 0.1.10 布局、观战方式与初始物品隔离

- `LobbyLayoutMixin` 在原 `MenuInstance.transformPos` 前统一变换本地实体坐标；`LobbyLayout` 同步将显示矩阵和交互实体宽高缩为 84%，原世界矩阵不变，因此不影响原 90/180 度朝向修正。两队目标控件留在原目标区域，避免压住 Timer 标题；长说明移入提示。
- `View.spectator` 独立于角色名称和瞬间原版模式；`PlayerSpectatorModeMixin` 在原异步模式/复活流程后维护名单身份。锁定名单前读取最终队伍，锁定后按 UUID 区分重连参赛者与外部观战者。
- `attachSpectating` 是默认关闭的独立规则，保存于 defaults/rules/当局文件并网络同步。关闭时不运行相机锁定、输入拦截或强制同步，目标选择改为传送到目标身边。选择范围继续按 SpectatorPolicy 过滤，比赛胜负和语音分组不变。
- `BingoStarterItems` 只标记具体初始堆栈（含嵌套内容），保留物品 ID、组件及普通同类任务。原生成器的 spawn-kit ID 排除在附属环境中停用，背包排除列表跳过已忽略堆栈；原 ItemObjectiveManager 的计数/扣除仍通过 bingo_ignore 区分普通物品。追踪指南针单独标记并从物品任务目录移除。

## 正式版附身与目标入口

`LobbyGoalMixin` 直接进入对应阵营配置，`LobbyNativePages` 只保留阵营设置、数量与难度子页，目标通过阵营设置内的原生数字控件即时修改。

`ManhuntSpectating.sendRotations` 在服务端 tick 结束时读取已由原版处理的玩家角度，只发送给开启附身、当前相机指向在线存活且可观战玩家、同维度并支持通道的观察者。原版左键与 Y 选人共用 `setCamera` 权限过滤；没有客户端角度上行通道，也不接受客户端提供的权威目标。

`ManhuntCameraPayload` 使用固定二进制字段，独立于大厅 JSON。`SpectatorRotation` 按本机接收时间保存有限样本，使用 50 ms 的一次线性过渡，跨 ±180° 走最短角度；不外推或指数追赶。超过 250 ms 停用该流，切换目标、原生相机切换、换世界和断开连接清理旧状态。

`SpectatorRotationMixin` 在原 Camera.alignWithEntity 返回后、视锥和渲染状态生成前，仅为附身的第一人称相机覆盖角度；原实体的位置、碰撞、移动和动画不变。`SpectatorCameraPacketMixin` 跳过相同相机的重复通知，真正换目标时清理角度。客户端重试目标实体加载时优先使用新角度流与已到达的原生相机，避免较慢的界面快照造成来回切换。

正式版由与 `mod_version` 一致的 `v*` 标签触发构建和 Release，`main` 日常构建保留产物与校验值。面向玩家的首页与完整规则、开发说明分开维护。


## 1.0.1 附身显示

`LevelExtractor.extractPlayerState` 后建立独立的 `SpectatorPlayerRenderState`，按原生帧缓冲缓存目标 `AvatarRenderState`，使用目标皮肤、袖子、主手偏好与原版 currentSwing/swingAnimation。`SpectatorHands` 适配远端玩家的双手模型、使用状态与地图数据；原版远端装备和挥手包继续提供数据。只在第一人称手部绘制调用中绕过旁观者的手部隐藏判断，实际游戏模式、玩家实体与观察者原渲染状态不变。

`SpectatorPreferences` 本地保存四档显示偏好。上行 `ManhuntSpectatorOptionsPayload` 只有模式编号，不接受目标、背包或状态。服务端 `ManhuntSpectatorInventory` 复用 `rotationTarget` 的身份、队伍、局内、存活和维度检查；仅向实际获准附身者单向发送目标快捷栏与状态，“全部显示”才包含 36 格背包。快照按目标复用，检查间隔为 4 tick，仅发送变更槽位、状态变化及每秒保活；新目标或档位先发完整可见快照。物品采用原版带组件 StreamCodec，最多 41 格，离线清理服务端缓存。

客户端只读镜像不写入实际 Inventory。原相机切换、换世界、退出附身、断线清除镜像；数据超过 3 秒不显示，缺失完整快照时重新请求当前本地偏好以补发。`SpectatorHudMixin` 只在目标镜像有效且原版选人菜单未打开时绘制目标快捷栏和状态，F1 继续由原 HUD 控制。`SpectatorBackpackScreen` 是无容器的普通 Screen，仅“全部显示”可用，背包键与 Y 侧栏共用入口，没有槽位点击、移动或取物协议。


`SpectatorMode` 将观战规则分为 normal / attached / hybrid；新设置优先，旧 attachSpectating 布尔配置仍可迁移。服务端 attached 对所有观战者维持允许范围内的相机，hybrid 允许原版潜行解除相机及自由移动；客户端沿用服务端下发的 cameraLocked / attachSpectating，不从显示偏好推导权限。观战规则记忆与本地显示文件独立。

极限模式在死亡登记后及 tick 结束检查已锁定的本局参赛名单，只有非空名单全部被淘汰才提前结算；离线期限内不改淘汰集合。使用原 ScoreService 的完成度比较并为唯一领先者设置 Finished，通过原 GameService.end 的非弃赛原因结束；不虚构完成棋盘或触发猎物多棋盘推进，完全并列由原结算处理为平局。猎物死亡的猎人胜利在极限模式下延至当 tick 结束，保证同 tick 双方最后一人死亡时优先判断全员淘汰。全员淘汰标记仅属于本局进度，不进入规则记忆，新局名单建立时清理。

`OfflineDeathClock` 只在 PLAYING 的服务器 tick 推进，使用已锁定参赛集合并排除在线、已淘汰与外部观战者；默认 6000 tick，可配 1–1440 分钟。计数与待处理死亡持久化在当局进度，规则记忆只保存时限。超时复用 `registerDeath(UUID)` 立即结算一命规则；无生命限制者的死亡待重连后通过原版 kill 流程处理。新局清理计数、缓存名称和待死亡名单。


## 1.0.2 团队TP共享冷却

`ManhuntRuntime.performTeamTeleport` 在服务端串行校验队伍冷却、执行传送、记录成功后的 6000 tick 截止时间，再产生原 10 分钟随机格封印；失败或传送异常不扣费。目标仍由原队伍、存活、在线与观察者限制校验。冷却以服务端队伍 ID 为键，不以玩家或棋盘为键，防止队员轮流及换卡绕过。

`Saved.teamTeleportReadyAt` 保存当局截止时刻，复用 `BingoTeamSeals` 的 utilityTicks 运行时钟；`checkRound` 在新游戏统一清空，暂停不推进，保存重启可恢复，不进入 `ManhuntRules` 的默认/记忆规则。服务端每秒的 View 增加本队剩余秒数，Y 侧栏和队友选择页只展示该同步值并禁用点击；服务端仍在请求入口独立校验，不依赖客户端状态。
