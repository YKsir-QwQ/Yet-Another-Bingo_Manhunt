<p align="center">
  <img src="src/main/resources/assets/bingo_manhunt/icon.png" width="144" alt="Yet Another Bingo Manhunt">
</p>

<h1 align="center">Yet Another Bingo: Manhunt</h1>

<p align="center">
  猎物只差一格就能连线。猎人是继续追，还是先封住那一格？
</p>

<p align="center">
  <strong><a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack">下载整合包</a></strong>
  · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest">单独下载模组</a>
  · <a href="docs/GAMEPLAY.md">玩法指南</a>
  · <a href="CHANGELOG.md">更新记录</a>
  · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/issues">反馈问题</a>
</p>

<p align="center">
  <a href="CONTRIBUTORS.md"><strong>贡献者</strong></a>&nbsp;
  <a href="https://github.com/YKsir-QwQ"><img src="https://avatars.githubusercontent.com/u/174067757?s=64&amp;v=4" width="28" height="28" align="middle" alt=""> YKsir-QwQ</a>
  · <a href="https://github.com/codex"><img src="https://avatars.githubusercontent.com/u/267193182?s=64&amp;v=4" width="28" height="28" align="middle" alt=""> OpenAI Codex</a>
</p>

**Manhunt** 是 [Yet Another Bingo](https://horrific.dev/bingo/) 的 Fabric 附属模组。两队各有一张 5×5 棋盘，在同一个世界里追逃。支持局域网和专用服务器。

| 🔴 猎人 | 🔵 猎物 |
| --- | --- |
| 右键第九格的指南针选择追踪目标。按 <kbd>Y</kbd> 对照双方的棋盘，找出最值得封印的一格。 | 按 <kbd>Y</kbd> 看自己的棋盘，选好路线。遇到红色封印，悬停查看剩余时间。 |
| 淘汰全部猎物，或拖到时限结束。默认可以重生。 | 在被淘汰前完成 Bingo。默认只需连成一条横线、竖线或对角线，每人只有一条命。 |

**封印能截断一条快要完成的路线。** 假如猎物第一行只差最右一格，猎人完成自己棋盘右上角的任务，就能封住猎物的右上角 5 分钟。猎人连成一线，还能封住对应的整条线。已经完成的格子会保留进度，解封后重新计入连线。

## 安装

想和朋友直接开局，下载 [Yet Another Bingo：Manhunt 整合包](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack)，在启动器中[导入 .mrpack](docs/MODPACK.md)。它基于 [Ultimate 3.0.1 的 GitLab 源码](https://gitlab.com/horrific-tweaks/bingo-modpack/-/tree/9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d/fabric)，使用 Minecraft **26.4.1**，默认加入 Manhunt、Bingo Spectator、IMBlocker 和局域网联机模组 mcwifipnp。

自行安装时，客户端和服务端使用 **Java 25**、[Fabric Loader 0.20.1](https://fabricmc.net/use/installer/)、对应版本的 [Fabric API](https://modrinth.com/mod/fabric-api) 和 [Yet Another Bingo 3.0.1 及其依赖](https://modrinth.com/mod/mHeNceaH/version/9aCJxZ4U)。在[最新发布](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)中选择需要的文件，放入两端的 `mods` 文件夹。

| 文件 | 用途 |
| --- | --- |
| `yet-another-bingo-manhunt-…jar` | 猎人游戏本体。单独装这个附属模组时，出局玩家回到大厅等待。 |
| `bingo-spectator-…jar` | 可选的[独立观战模组](spectator/README.md)，提供自由观察、第一人称跟随和只读背包。也能在没有 Bingo 的世界使用。 |

两份 JAR 各自兼容 **26.4 和 26.4.1**。文件名中的 `mc26.4.1` 标记构建版本。升级时请移除旧版同名模组。

## 开始一局

1. 从 **BINGO!** 进入大厅，点击 **猎人游戏**。左边是猎人，右边是猎物。悬停在加入按钮上可以查看队友。
2. 每队至少一人。想给新手一点优势，可以单独降低他们那一队的任务难度，或在阵营配置里调整装备和复活规则。
3. 在中间设置时限，点击 **开始**。安装 Simple Voice Chat 后，Bingo 会自动处理语音组。[两人单挑时默认共用一个语音组](docs/GAMEPLAY.md#语音聊天)。

## 换个玩法

- **眩晕模式**会定时打乱棋盘，任务、进度和封印一起移动。
- **团队传送与宝箱**方便队友分头搜集物资。传送会封印己方随机一格 10 分钟，全队共用 5 分钟冷却。
- **极限模式**让双方每人都只有一条命。全员淘汰时按棋盘完成度结算。

## 贡献者与致谢

- [YKsir-QwQ](https://github.com/YKsir-QwQ) 负责玩法设计、维护与发布。
- [OpenAI Codex](https://github.com/codex) 作为 AI 编程助手参与代码实现、测试与文档整理。

感谢 [horrificdev 与 Yet Another Bingo 贡献者](https://gitlab.com/horrificdev/bingo) 提供大厅、棋盘与任务系统，感谢 [fennifith 及 Ultimate 贡献者](https://gitlab.com/horrific-tweaks/bingo-modpack) 维护整合包。图标来源和许可见[图标说明](src/main/resources/assets/bingo_manhunt/ICON-NOTICE.txt)。

Credits:<br>
Vanilla Tweaks: https://vanillatweaks.net/

[贡献者名单](CONTRIBUTORS.md) · [开发与构建](docs/DEVELOPMENT.md) · [工程结构](docs/ARCHITECTURE.md) · [验证记录](docs/VALIDATION.md) · [开发记录](docs/WORKLOG.md)
