<p align="center">
  <img src="src/main/resources/assets/bingo_manhunt/icon.png" width="128" alt="Yet Another Bingo Manhunt">
</p>

<h1 align="center">Yet Another Bingo: Manhunt</h1>

<p align="center">
  猎物只差一格就能连线。猎人是继续追，还是先封住那一格？
</p>

<p align="center">
  <strong><a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest">下载最新版</a></strong>
  · <a href="docs/GAMEPLAY.md">玩法指南</a>
  · <a href="CHANGELOG.md">更新记录</a>
  · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/issues">反馈问题</a>
</p>

[Yet Another Bingo](https://horrific.dev/bingo/) 的 Fabric 附属 Mod。两队各有一张 5×5 棋盘，一边完成任务，一边在同一个世界里追逃。支持局域网和专用服务器。

| 阵营 | 怎么赢 | 开局先做什么 |
| --- | --- | --- |
| 🔴 **猎人** | 淘汰全部猎物，或阻止猎物在时限内达成目标 | 右键第九格的追踪指南针选择猎物。按 **Y** 查看双方棋盘，找出最值得封印的一格。 |
| 🔵 **猎物** | 在被淘汰前完成 Bingo，默认连成一条横线、竖线或对角线 | 按 **Y** 看自己的棋盘，选好路线。遇到红色封印，悬停查看剩余时间。 |

**封印会改变比赛的走向。** 猎人完成一个任务，猎物棋盘上的同一格就会被封印 5 分钟。猎人连成一线，整条线都会被封印。已完成的格子保留进度，解封后重新参与连线。

## 开始一局

1. 客户端和服务端都安装 Java 25、Fabric Loader、Fabric API、Yet Another Bingo 和本附属 Mod。按下表选取匹配的版本，两端使用同一份附属 JAR。
2. 从 **BINGO!** 进入大厅，点击 **猎人游戏**。左边是猎人，右边是猎物，每队至少一人。
3. 在中间设置时限并开始游戏。想换规则时，点 **玩法设置**。双方的任务难度、出生维度、棋盘目标与装备可在各自的阵营面板修改。

| Minecraft | Yet Another Bingo | Fabric API |
| --- | --- | --- |
| 26.4.1 | [3.0.1](https://modrinth.com/mod/mHeNceaH/version/9aCJxZ4U) | 0.170.1+26.4.1 |
| 26.4 | [3.0.1](https://modrinth.com/mod/mHeNceaH/version/9aCJxZ4U) | 0.169.4+26.4 |
| 26.3 | [2.15.1](https://modrinth.com/mod/mHeNceaH/version/2tozmqV3) | 0.165.0+26.3 |

[Fabric Loader](https://fabricmc.net/use/installer/) 在 26.4 系列使用 0.20.1，26.3 使用 0.19.5。请同时安装上游版本页所列的必要依赖。搭配 [Mod Menu](https://modrinth.com/mod/modmenu) 和 [YACL](https://modrinth.com/mod/yacl) 可打开附属配置页。

## 试试其他玩法

- **眩晕模式**会定时打乱棋盘。任务、完成进度和封印一起移动，刚才还差一格的路线可能已经变了。
- **团队传送与宝箱**让你和队友分头搜集物资。传送会封印己方随机一格 10 分钟，全队共用 5 分钟冷却。
- **极限模式**让双方每人都只有一条命。全员淘汰时按棋盘完成度结算。

## 贡献者与致谢

- [YKsir-QwQ](https://github.com/YKsir-QwQ) 负责项目设计、维护与发布。
- **OpenAI Codex** 作为 AI 助手参与代码实现、测试与文档整理。

感谢 [horrificdev 与 Yet Another Bingo 贡献者](https://gitlab.com/horrificdev/bingo) 提供大厅、棋盘与任务系统。图标来源和许可见[图标说明](src/main/resources/assets/bingo_manhunt/ICON-NOTICE.txt)。

[开发与构建](docs/DEVELOPMENT.md) · [工程结构](docs/ARCHITECTURE.md) · [验证记录](docs/VALIDATION.md)
