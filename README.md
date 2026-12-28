<p align="center">
  <img src="src/main/resources/assets/bingo_manhunt/icon.png" width="128" alt="Yet Another Bingo Manhunt">
</p>

<h1 align="center">Yet Another Bingo: Manhunt</h1>

<p align="center">
  猎物只差一格就能连线。猎人是继续追，还是抢先封住那一格？
</p>

<p align="center">
  <strong><a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack">下载整合包 · 26.4.1</a></strong>
  · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest">单独下载模组</a>
  · <a href="docs/GAMEPLAY.md">玩法指南</a>
  · <a href="CHANGELOG.md">更新记录</a>
  · <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/issues">反馈问题</a>
</p>

**Manhunt** 给 [Yet Another Bingo](https://horrific.dev/bingo/) 加入了双阵营追逃玩法。两队各有一张 5×5 棋盘。猎物要抢在被淘汰前连线，猎人既能追人，也能做任务封住对手的路线。

| | 🔴 猎人 | 🔵 猎物 |
| --- | --- | --- |
| 怎么赢 | 淘汰全部猎物，或守到时间耗尽 | 横、竖或对角连成一线 |
| 能看到什么 | 按 <kbd>Y</kbd> 对照双方棋盘，右键指南针追踪猎物 | 按 <kbd>Y</kbd> 查看己方棋盘，悬停查看封印倒计时 |
| 死亡后 | 默认可以复活 | 默认只有一条命，出局后留在本局自由观战 |

**封印怎么用？** 假设猎物第一行只差右上角。猎人完成自己棋盘右上角的任务，就能封住对方同一格 5 分钟。猎人连成一线，还能封住对方对应的整条线。封印期间保留已有进度，解封后重新计入连线。

## 和朋友开一局

1. **安装**　[下载整合包](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack)，用支持 Modrinth 的启动器导入 `.mrpack`。包内已配好两个模组和联机工具。[导入与联机说明](docs/MODPACK.md)
2. **选队**　从 **BINGO! → 猎人游戏** 进入大厅。左边加入猎人，右边加入猎物。悬停在加入按钮上可以查看队友。
3. **开局**　每队至少一人。房主在中间设置时限，点击 **开始**。两队的任务难度、出生装备和复活规则可以分开调整。

## 组队技巧

- **分头找物资**　开启团队宝箱后，把本队需要的物品放进去就能自动提交。背包满了也不用叫队友回来取。[宝箱与传送](docs/GAMEPLAY.md#团队协作)
- **临时救队友**　团队传送能让你赶到队友身边，代价是本队随机一格被封印 10 分钟。全队共用 5 分钟冷却。
- **出局后看队友**　对局仍在继续时，可以留在原世界自由飞行。整合包还带有 [Bingo Spectator](spectator/README.md)，按 <kbd>O</kbd> 选择观战目标。

想换个玩法？在 **玩法设置 → 追猎规则** 里开启眩晕模式，棋盘会定时打乱。开启极限模式后，猎人也只有一条命。[规则与胜负](docs/GAMEPLAY.md#目标与胜负) · [语音分组](docs/GAMEPLAY.md#语音聊天)

## 已有 Fabric 实例

两个模组都支持 **Minecraft 26.4 和 26.4.1**。使用 Java 25、[Fabric Loader 0.20.1](https://fabricmc.net/use/installer/) 和对应版本的 [Fabric API](https://modrinth.com/mod/fabric-api)。从[最新发行版](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)下载所需的 JAR，放入客户端和服务端的 `mods` 文件夹，升级时移除旧版同名文件。

| 模组 | 何时安装 |
| --- | --- |
| **Manhunt** | 想玩追猎和封印。需要 [Yet Another Bingo 3.0.1 及其依赖](https://modrinth.com/mod/mHeNceaH/version/9aCJxZ4U)。 |
| **Bingo Spectator** | 想用目标菜单、第一人称跟随或只读背包。可以独立安装，无需 Bingo。 |

## 贡献者与致谢

[OpenAI Codex](https://github.com/codex) 作为 AI 编程助手参与代码实现、测试与文档整理。

感谢 [horrificdev 与 Yet Another Bingo 贡献者](https://gitlab.com/horrificdev/bingo) 提供大厅、棋盘与任务系统，感谢 [fennifith 及 Ultimate 贡献者](https://gitlab.com/horrific-tweaks/bingo-modpack) 维护整合包。[图标来源和许可](src/main/resources/assets/bingo_manhunt/ICON-NOTICE.txt)

Credits:<br>
Vanilla Tweaks: https://vanillatweaks.net/

[贡献者名单](CONTRIBUTORS.md) · [开发与构建](docs/DEVELOPMENT.md) · [工程结构](docs/ARCHITECTURE.md) · [验证记录](docs/VALIDATION.md) · [开发记录](docs/WORKLOG.md)
