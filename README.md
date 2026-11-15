<p align="center">
  <img src="src/main/resources/assets/bingo_manhunt/icon.png" width="160" alt="Yet Another Bingo Manhunt">
</p>

<h1 align="center">Yet Another Bingo_Manhunt</h1>

<p align="center">在完成 Bingo 之前，先躲过猎人的追捕。</p>

[![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-62B47A)](https://www.minecraft.net/)
[![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4)](https://fabricmc.net/)
[![正式版](https://img.shields.io/github/v/release/YKsir-QwQ/Yet-Another-Bingo_Manhunt?label=Release)](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)
[![Build](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/actions/workflows/build-mod.yml/badge.svg)](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/actions/workflows/build-mod.yml)

为 [Yet Another Bingo](https://gitlab.com/horrificdev/bingo) 添加 **Manhunt 猎人游戏** 的 Fabric 附属 Mod，支持专用服务器与局域网联机。

玩家分为猎人和猎物：猎物一边逃生，一边完成自己的 Bingo；猎人用追踪指南针寻找目标，也能通过完成自己的任务封印猎物的棋盘。继续追击，还是先封住即将完成的连线，由你的队伍决定。

**[下载正式版](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)** · [完整玩法与设置](docs/GAMEPLAY.md) · [更新记录](CHANGELOG.md) · [反馈问题](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/issues)

## 如何获胜？

| 阵营 | 本局目标 |
| --- | --- |
| **猎人** | 淘汰所有猎物，或在时限结束前阻止猎物完成 Bingo。完成自己的棋盘会推进挑战并触发封印，不会直接赢得整局。 |
| **猎物** | 躲避追杀，完成设置要求的 Bingo 棋盘。默认每人只有一条生命；只要仍有猎物存活，就有机会继续挑战。 |

默认猎人有 **2 张棋盘**，每张目标为整张完成；猎物有 **1 张棋盘**，目标为完成一条横线、竖线或对角线。双方的棋盘数量、通关目标和难度均可分别调整。

## 玩法特色

### 追踪与反制

猎人的专用指南针默认位于快捷栏第九格，右键选择猎物，指针指向目标。距离信息会显示方块距离与高低箭头，并区分离线、跨维度状态。安装 Coords HUD 后，信息会追加到坐标、朝向和时间栏。

猎人每完成一项任务，会封印猎物棋盘上的对应格子；完成新连线，则封印对应整条线。默认持续 **5 分钟**。封印格显示红底，按 **Y** 悬浮查看剩余时间；已有完成记录保留，封印期间不参与连线。

### 各自独立的 Bingo

两边使用不同的任务和难度，可分别设置 S、A、B、C、D 级任务数量、初始装备、出生维度和多张棋盘。猎人按 **Y** 可以查看两边的棋盘，点击选择后保持界面打开，取消后左上角保留所选棋盘。

猎物看不到猎人的任务、完成通知或历史，只能通过自己棋盘上的封印判断猎人是否正在挑战 Bingo。

### 𖦹 眩晕模式

猎人玩法中的抢占模式由眩晕模式代替。默认每 **10 分钟** 将现有 25 个任务重新排列，间隔可配置。任务、完成状态、部分进度和封印一起移动，已完成的任务不会丢失；也可与隐藏任务等玩法组合。

### 团队协作

在游戏特色中启用 **团队TP** 或 **团队宝箱**，按 Y 使用。成功传送至队友后，本队随机一格被封印 **10 分钟**，且全队共享 **5 分钟**团队TP冷却，期间所有队员都不能再传送；失败不扣冷却。团队宝箱支持 **9 / 18 / 27 格**，同队成员可同时存取，本局共享。

可选适配 [Simple Voice Chat](https://github.com/henkelmax/simple-voice-chat)：开局自动加入以队伍命名的语音群组，淘汰者继续与队友沟通，外部观战者使用观战群组，结束后解散临时群组。

### 极限模式与观战

**极限模式**让所有参赛者只有一条生命。全队淘汰后可以选择其他队伍观战，棋盘成绩仍保留。所有参赛者均淘汰时立即结算，沿用 Bingo 完成度排序（已完成棋盘、连线、任务数），完全并列为平局；其余情况保留猎人游戏原胜负规则。

大厅选择观战、倒计时结束未选队或首次中途加入的玩家，可以观战本局存活玩家；参赛者在离线期限内重连保留原身份。在大厅或配置页选择 **观察模式（默认）／附身模式／混合模式**。观察模式自由飞行，选人后移动到目标身边；附身模式持续使用允许观战玩家的第一人称；混合模式可左键或通过 Y 附身，按潜行退出并自由飞行，再次选择目标即可重新附身。附身沿用原版观察者相机，仍可能受网络延迟和掉帧影响，保留眩晕提示。

附身后可在 Mod Menu → 本附属 Mod 配置 → **本地观战显示** 中选择：

| 显示档位 | 可见内容 |
| --- | --- |
| 无遮掩 | 隐藏手臂和目标状态栏 |
| 仅手臂 | 目标皮肤手臂、主副手物品及攻击／挖掘挥手动作 |
| **仅手臂+物品栏（默认）** | 再显示目标快捷栏、生命、饥饿、护甲、经验和氧气 |
| 全部显示 | 再可按 **E**（背包键）或从 **Y → 目标背包** 查看背包、护甲与副手；只读，无法移动或取出物品 |

显示档位仅影响自己的客户端；比赛的观战模式默认是观察模式。

本局参赛者连续离线达到 **5 分钟**时按死亡处理，时长可在配置页调整为 1–1440 分钟。期限内重连保留状态；淘汰者重连观战，允许复活者重连时按正常死亡、复活流程处理。计时只在比赛运行时推进。

### 留在原大厅设置

通过原 Bingo 的 **BINGO!** 入口进入大厅，点击 **猎人游戏**，选择阵营即可准备开局。点击棋盘目标或猎人／猎物配置，会直接打开该阵营设置，无需切换到单独大厅。

规则会记忆保留。初始物品有独立标记，不计入物品及背包类成就任务；死亡时保留实际剩余数量、附魔和组件，消耗掉的部分不会补发。双方默认装备及完整规则见 [玩法说明](docs/GAMEPLAY.md)。

## 安装

**客户端和服务端都需要安装本附属 Mod 及必要依赖。** 两端使用相同版本的 JAR。

| 必要依赖 | 版本 |
| --- | --- |
| Minecraft | **26.3** |
| Java | **25 或更新版本** |
| Fabric Loader | **0.19.5 或更新版本** |
| Fabric API | **0.165.0+26.3** |
| Yet Another Bingo | **2.15.1+mc26.3** |

1. 安装对应 Minecraft 版本的 Fabric，将必要依赖放入 `mods` 文件夹。
2. 从 [正式发布页](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest) 下载本附属 Mod，并替换旧版 JAR。
3. 启动游戏进入 Bingo 大厅，启用猎人游戏，配置双方规则、选队并开始。

推荐客户端安装 [Mod Menu](https://github.com/TerraformersMC/ModMenu) **21.0.0** 与 [YACL](https://github.com/isXander/YetAnotherConfigLib) **3.9.7+26.3-fabric**，打开附属 Mod 独立配置页；大厅设置仍可直接使用。可选语音适配版本为 Simple Voice Chat Fabric **2.6.27+26.3**，距离栏适配 Coords HUD **1.2.8+mc26.1**。专用服务器不需要 Mod Menu 或 YACL。

## 常用指令

| 指令 | 用途 |
| --- | --- |
| `/manhunt lobby` | 返回原大厅的猎人游戏设置入口 |
| `/manhunt enable` / `/manhunt disable` | 启用或关闭猎人游戏 |
| `/manhunt join hunter` / `/manhunt join prey` | 加入猎人或猎物阵营 |
| `/manhunt difficulty hunter medium` | 设置猎人难度；阵营和预设可替换 |

设置指令仍受管理员／原 Bingo 配置权限限制，选队在赛前进行。原 Bingo 指令和功能继续沿用；关闭猎人游戏后恢复普通 Bingo 配置。

## 致谢与开发

本项目基于 [horrificdev / Yet Another Bingo](https://gitlab.com/horrificdev/bingo) 的 Bingo 玩法、原生大厅与任务系统，图标在原 Bingo 标识基础上加入 Manhunt 标识。感谢 Fabric、Mod Menu、YACL、Simple Voice Chat 和 Coords HUD 项目。

[源码](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt) · [开发与构建](docs/DEVELOPMENT.md) · [工程结构](docs/ARCHITECTURE.md) · [验证记录](docs/VALIDATION.md)
