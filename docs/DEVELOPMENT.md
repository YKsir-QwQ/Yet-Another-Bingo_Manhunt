# 开发与构建

[返回首页](../README.md) · [工程结构](ARCHITECTURE.md) · [安装说明](MODPACK.md) · [验证范围](VALIDATION.md) · [开发记录](WORKLOG.md)

## 本地构建

使用 **JDK 25**，设置 `JAVA_HOME` 并使用仓库中的 Gradle Wrapper。两个模组分别构建。Windows 在仓库根目录执行以下命令，其他系统将 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
.\gradlew.bat build coreTest
.\gradlew.bat -p spectator build
```

默认目标是 Minecraft 26.4.1。Manhunt 产物在 `build/libs/`，Bingo Spectator 在 `spectator/build/libs/`。安装时选择不带 `-sources` 的 JAR。

| Minecraft | Fabric API | Fabric Loader | Yet Another Bingo（仅 Manhunt） |
| --- | --- | --- | --- |
| 26.4.1 | 0.170.1+26.4.1 | 0.20.1 | 3.0.1 |
| 26.4 | 0.169.4+26.4 | 0.20.1 | 3.0.1 |
| 26.3 | 0.167.0+26.3 | 0.20.1 | 3.0.1 |
| 26.2 | 0.157.0+26.2 | 0.20.1 | 3.0.1 |
| 26.1.2 | 0.150.0+26.1.2 | 0.20.1 | 3.0.1 |

对两个工程传入同一参数，例如 `"-Pminecraft_version=26.3"`。26.4 与 26.4.1 仍分别构建，校验字节码一致后共用 26.4.1 的发行文件。

## 构建整合包

26.1.2、26.2、26.3 先分别构建两个模组，再执行 `python scripts/pack-ultimate.py --mc 26.3 --verify-downloads`，将版本号替换为目标版本。输出目录为 `build/compat-packs/`。脚本按 GitLab 提交和清单哈希核对官方包，再选用对应的 Bingo 3.0.1、IMBlocker 与 mcwifipnp。`--check-only` 只检查上游版本与依赖，不生成追猎包。

26.4.1 构建两个模组后，使用 Python 3.11 或更高版本运行 `python scripts/pack-manhunt.py --release`。输出目录为 `build/pack-work/`。[上游 Fabric 工程](https://gitlab.com/horrific-tweaks/bingo-modpack/-/tree/9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d/fabric) 的版本与文件校验值见 [pack-baseline.json](pack-baseline.json)。

<details>
<summary>使用已下载的 JAR 或生成 packwiz 工程</summary>

指定两份发行文件可跳过编译。

```powershell
python scripts/pack-manhunt.py --release --jar "yet-another-bingo-manhunt-1.4.1+mc26.4.1.jar" --spectator "bingo-spectator-1.1.1+mc26.4.1.jar"
```

省略 `--release` 可保留上游本地配置。用 `--packwiz` 生成可编辑工程，另加 `--base <官方整合包.mrpack>` 可使用本地整合包。

```powershell
git clone https://gitlab.com/horrific-tweaks/bingo-modpack.git build/pack-work/upstream
git -C build/pack-work/upstream checkout --detach 9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d
python scripts/pack-manhunt.py --packwiz build/pack-work/upstream/fabric
```

修改前请将 `build/pack-work/packwiz-3.0.1-manhunt.1.4.1/fabric/` 复制到构建目录外，以免重新生成时覆盖。

</details>

## 回归检查

使用 Python 3.11 或更高版本。下列命令在五个目标上执行 JUnit、核心规则测试、Fabric 加载和独立观战客户端检查。

```powershell
foreach ($mc in '26.1.2', '26.2', '26.3', '26.4', '26.4.1') {
    .\gradlew.bat "-Pminecraft_version=$mc" build coreTest
    .\gradlew.bat -p spectator "-Pminecraft_version=$mc" build
    python scripts/probe-render.py "--mc=$mc" --server
    python scripts/probe-render.py "--mc=$mc"
    python spectator/scripts/probe-client.py "--mc=$mc"
    .\gradlew.bat -p spectator "-Pminecraft_version=$mc" runServer --args=--initSettings
}
python scripts/verify-release.py
```

无界面检查使用临时入口，在所有模组完成通用初始化后，调用 `Commands.createVanilla` 构建并检查实际的命令树，然后在打开游戏窗口或创建世界前退出。主工程探针临时写入 `run/mods/`，请将开发实例和游玩实例分开。日志位于 `build/probes/` 与 `spectator/build/probe/`。JUnit 报告位于两个工程各自的 `build/reports/tests/test/`。

## 管理员测试指令

管理员可在 Bingo 初始化后输入 `/manhunt test` 查看帮助。整个分支要求 Minecraft 的 `LEVEL_ADMINS` 权限，普通玩家和只有大厅配置权限的玩家无法使用。用 `ManhuntTestCommandsTest` 检查权限边界和封印预览隔离，用客户端与服务端探针检查命令树能否生成。

| 指令 | 参数与检查内容 | 影响范围 |
| --- | --- | --- |
| `/manhunt test status` | 查看当前模式、单格与整线开关、两项时长、极限模式和离线时限 | 仅读取 |
| `/manhunt test seal <范围>` | `single` 模拟完成中心格，`line` 模拟依次完成第三行，`full` 模拟填满棋盘 | 仅执行者收到临时棋盘，不计入比赛 |
| `/manhunt test panel <页面>` | `root` 主面板，`options` 更多功能，`hunter` 猎人配置，`prey` 猎物配置 | 启用追猎模式，切换赛前共享面板 |
| `/manhunt test mode <玩法> <开关>` | `inventory` 持有模式，`hidden` 隐藏任务，`consume` 消耗。开关填 `on` 或 `off` | 赛前修改并保存双方棋盘选项 |

### 预览封印

在默认规则下依次执行下列指令。预览用 ■ 表示封印，□ 表示可用，三次预期分别为 1、5、25 个封印格。预览展示模拟结束时的剩余秒数。

```text
/manhunt test status
/manhunt test seal single
/manhunt test seal line
/manhunt test seal full
```

要单独复查整盘时长，在「更多功能 → 封印规则」关闭单格和整线，再运行 `/manhunt test seal full`。若同时触发多种封印，每格取最晚到期时间。例如单格 10 分钟、整盘 5 分钟时，整盘封印不会缩短已生效的单格封印。

### 检查大厅联动

在独立测试大厅中依次执行以下指令。开启消耗后，两张棋盘都应关闭持有模式，隐藏任务仍开启。完成后按需恢复原设置。

```text
/manhunt test panel options
/manhunt test mode inventory on
/manhunt test mode hidden on
/manhunt test mode consume on
/manhunt test status
```

<details>
<summary>游戏内复查</summary>

| 场景 | 预期结果 |
| --- | --- |
| 进入追猎模式，分别打开两队设置 | 猎人页显示无限棋盘规则，猎物页可调目标和张数。「更多功能」只显示本模式可用的选项。 |
| 按 Y 查看双方棋盘，再切回普通 Bingo 复查 | 追猎模式中显示「猎人」「猎物」，普通 Bingo 沿用原队名。猎物看不到猎人棋盘。 |
| 分别切换两项大厅时长，再用配置页设为 125 秒和 930 秒 | 大厅预设依次为 5、10、15、20 分钟。自定义秒数保存后可从状态指令读取。 |
| 关闭单格和整线封印，整盘改为 5 分钟，连续完成三张猎人棋盘 | 每次填满 25 格时，猎物整盘封印 5 分钟，猎人自动拿到新棋盘。猎物的旧进度在解封后重新计分。 |
| 在持有模式下丢弃、重新拾取同一任务物品 | 任务随持有状态失效或恢复，同一格和同一条线不会再次发放封印。 |
| 极限模式下猎人先全灭，猎物随后超时或全灭 | 两种情况均由猎人获胜。若猎物及时达标，猎物获胜。 |
| 观察参赛者离线与重连 | 只累计比赛运行时间，默认连续离线 15 分钟视为死亡，提前重连重置计时。 |
| 只安装 Manhunt 及其依赖，让一名玩家死亡出局并重连 | 出局玩家留在当前世界自由旁观。再让最后一名猎物出局，确认结算时重生也留在本局世界。 |
| 双端加装 Bingo Spectator | 从大厅「更多功能」和 Mod Menu 都能打开「观战设置」。普通玩家可调整自己的附身显示，房主或有游戏管理权限的玩家可修改全服模式。 |

</details>

## 发布

在两个工程各自的 `gradle.properties` 中维护版本。功能介绍写入 `docs/releases/<版本号>.md`，保留整合包直链和资源署名。版本变更写入 [CHANGELOG](../CHANGELOG.md)。

[GitHub Actions](../.github/workflows/build-mod.yml) 在主分支和 `v*` 标签上构建和测试。推送匹配主模组版本的标签时，工作流会发布四份整合包和两组各四份 JAR。
