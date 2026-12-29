<p align="center">
  <img src="src/main/resources/assets/bingo_manhunt/icon.png" width="128" alt="Yet Another Bingo Manhunt">
</p>

<h1 align="center">Yet Another Bingo：Manhunt</h1>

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

**Manhunt** 是 [Yet Another Bingo](https://horrific.dev/bingo/) 的双阵营追逃模组。猎人和猎物各有一张 5×5 棋盘。同一位置可能是完全不同的任务，却能决定同一场追逐的结果。

| 默认规则 | 🔴 猎人 | 🔵 猎物 |
| --- | --- | --- |
| 怎么赢 | 淘汰全部猎物，或守到时间耗尽 | 限时内横、竖或对角连成一线 |
| 怎么看棋盘 | 按 <kbd>Y</kbd> 对照双方任务，右键指南针选择追踪目标 | 按 <kbd>Y</kbd> 查看己方任务，悬停查看封印倒计时 |
| 死亡后 | 可以重生，继续追踪 | 出局，留在本局自由观战 |

## 猎人如何截断连线

假设猎物已经完成第一行的前四格，正准备提交最后一件物品。猎人有三种方法拦住他们。

| 猎人完成的任务 | 猎物受到的影响 |
| --- | --- |
| 右上角一格 | 右上角暂时不能提交，默认持续 **10 分钟**。 |
| 第一行的五格 | 整行被封印，默认持续 **10 分钟**。先前完成的四格仍保留进度。 |
| 整张棋盘的 25 格 | **全盘封印 10 分钟**。猎人立即拿到下一张棋盘，可以继续做任务。 |

**猎人棋盘没有张数上限。** 填满棋盘不会直接获胜。猎物解封后能接着原来的进度完成任务。哪怕房主关闭了单格和整线封印，填满 25 格依然能触发整盘封印。

## 和朋友开一局

1. [下载整合包](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest/download/Yet-Another-Bingo-Manhunt.mrpack)，在支持 Modrinth 的启动器里导入 `.mrpack`。[导入与联机说明](docs/MODPACK.md)
2. 从 **BINGO! → 猎人游戏** 进入大厅。左边加入猎人，右边加入猎物，每队至少一人。悬停在加入按钮上可以查看队友。
3. 房主在中间设置时限，点击**开始**。双方可以分别调整难度和装备。想让猎物多连几条线，或连续完成多张棋盘，在**猎物配置**里调整目标。

## 更多功能

| 大厅面板 | 能做什么 |
| --- | --- |
| **追猎规则** | 设置封印时长，开启定时打乱棋盘的眩晕模式，或让双方都只有一条命的极限模式。 |
| **世界规则** | 调整玩家间伤害、鞘翅等本局可用的规则。 |
| **团队与工具** | 开启团队宝箱和传送，重新抽取棋盘。装有独立观战模组时，还能进入**观战设置**。 |

**团队宝箱**会自动提交本队需要的物品。队友分头找齐材料，放进宝箱即可。**团队传送**可以让你赶到队友身边，代价是本队随机一格被封印 10 分钟，全队共享 5 分钟冷却。[团队协作](docs/GAMEPLAY.md#团队协作) · [语音分组](docs/GAMEPLAY.md#语音聊天)

## 出局后还能看比赛吗？

可以。**只装 Manhunt 和它的依赖，就能在本局世界自由观战。** 死亡出局后，重生时优先回到死亡地点，用原版旁观者模式飞行。即使最后一名猎物的死亡触发结算，也能留在本局世界。

整合包还带有 [Bingo Spectator](spectator/README.md)。按 <kbd>O</kbd> 选择观战目标。房主可以在 **更多功能 → 团队与工具 → 观战设置** 中选择自由观察、锁定附身或混合模式。也可以从 **Mod Menu → Bingo Spectator** 打开同一个面板，调整个人视角显示。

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
