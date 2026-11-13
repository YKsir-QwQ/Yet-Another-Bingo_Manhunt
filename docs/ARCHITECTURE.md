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

`LobbyManhuntOption` 添加可切换的模式按钮；`NativeLobbyUi.branch` 保留普通子面板，并按当前模式显示普通或猎人控件。原大厅仅难度栏与选队栏切换为双方配置入口及两队选择，不重建整个菜单。`/manhunt lobby` 始终打开配置，`enable` / `disable` 明确切换模式。

`YaclIntegrationMixin` 在原 builder 追加三个分类，保留全部已有分类。`ManhuntYaclConfig` 提供模式、定位栏、双方独立的当前配置与新世界默认值。大厅在没有活动 Screen 时传入有效 PauseScreen 返回页，避免原 Kotlin 入口拒绝 null；客户端界面就绪后按分类名称选择目标。Mod Menu 使用同一个入口。

`ManhuntSpawns` 按阵营分组使用原安全出生点搜索，给各队正确维度的区块添加票据，并预加载两个所选维度。传送、出生点查询和票据更新均按阵营取维度。`ManhuntLoadout` 使用原版物品/组件解析器校验配置，再通过原 Bingo 自动装备接口发放，沿用初始物品不计分规则。猎人模式关闭后恢复原物资包开关。

当前大厅修改合并为一个受服务端权限校验的请求，一次验证并应用所有修改，避免保存多项时触发限流而丢失部分设置。加入阵营沿用原权限，通过 TeamService 同步更新计分板与 Bingo 名单；开局核对在线玩家原生队伍，避免异步命令带来的空名单。追踪信息开关为世界级配置，由服务端同步到客户端。

Bingo 2.15.1 的 `GameState` 是带小写 identifier 的类，不是大写枚举。`BingoBridge.phaseOf` 按真实 identifier 规范化状态，单元测试直接加载原 Mod 嵌套 API JAR 中的状态类覆盖八个生命周期状态。

两张卡片按猎人、猎物顺序处理。猎人任务触发的封印先于同 tick 的猎物计分；猎人的任务连线只触发封印，不能产生 Bingo 胜利。猎物已完成但被封印的格子保留记录，暂不参与有效连线计算。

## 保存与依赖边界

- `bingo-manhunt.json` 位于游戏世界目录，保存模式开关、普通模式配置快照、定位栏设置、双方难度/维度/初始物品、阵营名单及规则快照。
- `config/bingo-manhunt.json` 保存本机新世界默认值；读取已有世界存档后，以该世界自己的设置为准。
- `run/`、`build/`、`.gradle/` 和 IDE 文件由 `.gitignore` 排除；工具链与依赖缓存存放在仓库外。
- 仓库保留整合包中必要依赖的版本、来源和哈希，不上传整个整合包、原 Bingo JAR、Minecraft 文件或本地世界。
- 原 Mod 公共 API 无法覆盖全部玩法，因此当前依赖内部实现；元数据严格固定 Bingo 版本，升级时需复核注入点与 JVM 签名。

## 验证边界

规则测试通过不代表 Fabric 编译、Mixin 注入、资源加载或联机行为通过。实际状态见 [验证记录](VALIDATION.md)，待办顺序见 [后续工作](ROADMAP.md)。
