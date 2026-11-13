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

`LobbyTrackingOption` 使用原 Mod 的大厅开关注册函数。定位栏选项为世界级配置，通过原大厅权限检查和选项变更事件工作；客户端根据服务端同步的开关决定是否显示目标信息。

`LobbyManhuntOption` 在原大厅“游戏模式”面板注册“猎人游戏”入口，与 `/manhunt lobby` 共用模式切换逻辑。切换复用当前大厅，不创建新世界；首次切换生成卡片、更新大厅菜单并清除准备状态，再次进入只打开配置界面。附属 Mod 不再注册主菜单入口或挂接 Bingo 的世界创建服务。

两张卡片按猎人、猎物顺序处理。猎人任务触发的封印先于同 tick 的猎物计分；猎人的任务连线只触发封印，不能产生 Bingo 胜利。猎物已完成但被封印的格子保留记录，暂不参与有效连线计算。

## 保存与依赖边界

- `bingo-manhunt.json` 位于游戏世界目录，保存模式开关、定位栏设置、难度、阵营名单及规则快照。
- `run/`、`build/`、`.gradle/` 和 IDE 文件由 `.gitignore` 排除；工具链与依赖缓存存放在仓库外。
- 仓库保留整合包中必要依赖的版本、来源和哈希，不上传整个整合包、原 Bingo JAR、Minecraft 文件或本地世界。
- 原 Mod 公共 API 无法覆盖全部玩法，因此当前依赖内部实现；元数据严格固定 Bingo 版本，升级时需复核注入点与 JVM 签名。

## 验证边界

规则测试通过不代表 Fabric 编译、Mixin 注入、资源加载或联机行为通过。实际状态见 [验证记录](VALIDATION.md)，待办顺序见 [后续工作](ROADMAP.md)。
