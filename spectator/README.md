<p align="center">
  <img src="src/main/resources/assets/bingo_spectator/icon.png" width="96" alt="Bingo Spectator">
</p>

<h1 align="center">Bingo Spectator</h1>

<p align="center">
  独立的 Fabric 观战模组 · Minecraft 26.4 / 26.4.1 · 无需安装 Bingo
</p>

<p align="center">
  <a href="https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest">下载模组</a> · <a href="../docs/MODPACK.md#手动安装">安装说明</a>
</p>

进入旁观者模式后，按 **O** 选择目标。第一人称跟随时，将「附身显示」设为「全部显示」，按 **E** 可查看目标的只读背包。

## 观战设置

从 **Mod Menu → Bingo Spectator** 或猎人大厅的 **更多功能 → 团队与工具 → 观战设置** 打开。房主或管理员设置全服模式，玩家自行调整视角显示。

| 模式 | 选择目标后 |
| --- | --- |
| 自由观察（默认） | 移动到目标身后，可自由飞行 |
| 锁定附身 | 跟随目标的第一人称视角，只能切换目标 |
| 混合模式 | 先跟随目标，按潜行键恢复自由飞行 |

在 Manhunt 中，出局玩家只能选存活队友。全队出局后可选其他队伍。此限制只影响目标选择。

<details>
<summary>指令与配置文件</summary>

| 指令 | 用途 |
| --- | --- |
| `/gamemode spectator <玩家>` | 管理员将玩家切换为旁观者 |
| `/bingospectator mode <normal\|attached\|hybrid>` | 依次对应自由观察、锁定附身、混合模式 |
| `/bingospectator watch <玩家>` | 选择目标 |
| `/bingospectator leave` | 在混合模式下解除跟随 |
| `/bingospectator status` | 查看当前模式 |

全服设置保存在 `config/bingo-spectator.properties`，个人显示偏好保存在 `config/bingo-spectator-client.json`。

</details>
