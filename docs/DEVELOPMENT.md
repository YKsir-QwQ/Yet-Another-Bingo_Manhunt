# 开发与构建

[返回首页](../README.md) · [工程结构](ARCHITECTURE.md) · [整合包](MODPACK.md) · [验证范围](VALIDATION.md)

## 本地构建

使用 **JDK 25**，设置 `JAVA_HOME` 并使用仓库中的 Gradle Wrapper。两个模组分别构建。Windows 在仓库根目录执行以下命令，其他系统将 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
.\gradlew.bat build coreTest
.\gradlew.bat -p spectator build
```

默认目标是 Minecraft 26.4.1。Manhunt 产物在 `build/libs/`，Bingo Spectator 在 `spectator/build/libs/`。安装时选择不带 `-sources` 的 JAR。Manhunt 自带出局后的原版自由旁观，观战设置面板、附身和只读背包由独立的 Bingo Spectator 提供。

| Minecraft | Fabric API | Fabric Loader | Yet Another Bingo（仅 Manhunt） |
| --- | --- | --- | --- |
| 26.4.1 | 0.170.1+26.4.1 | 0.20.1 | 3.0.1 |
| 26.4 | 0.169.4+26.4 | 0.20.1 | 3.0.1 |

26.3 的 Manhunt 兼容源码可用 `-Pminecraft_version=26.3` 单独构建，依赖 Bingo 2.15.1。该目标不包含在当前发行文件中。

## 回归检查

使用 Python 3.11 或更高版本。下列命令在两个目标上执行 JUnit、核心规则测试、Fabric 加载和独立观战客户端检查。

```powershell
foreach ($mc in '26.4', '26.4.1') {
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

### 游戏内复查

| 场景 | 预期结果 |
| --- | --- |
| 进入猎人游戏，分别打开两队设置 | 猎人页显示无限棋盘规则，猎物页可调目标和张数。「更多功能」只显示本模式可用的选项。 |
| 关闭单格和连线封印，连续完成三张猎人棋盘 | 每次从 24 格到 25 格时，猎物整盘封印 10 分钟，猎人自动拿到新棋盘。猎物的旧进度在解封后重新计分。 |
| 只安装 Manhunt 及其依赖，让一名玩家死亡出局并重连 | 出局玩家留在当前世界自由旁观。再让最后一名猎物出局，确认结算时重生也留在本局世界。 |
| 双端加装 Bingo Spectator | 从大厅「更多功能」和 Mod Menu 都能打开「观战设置」。普通玩家可调整自己的附身显示，房主或有游戏管理权限的玩家可修改全服模式。 |

## 发布

1. 在两个工程各自的 `gradle.properties` 维护版本，并核对整合包依赖清单。版本变更写入 [CHANGELOG](../CHANGELOG.md)。GitHub 发行页读取 `docs/releases/<Manhunt 版本号>.md`，正文介绍模组功能，保留整合包下载链接和资源署名。
2. 运行回归检查。`verify-release.py` 校验入口、Mixin、图标、模组依赖、版本范围和两个目标的字节码一致性，并输出 SHA-256。
3. [GitHub Actions](../.github/workflows/build-mod.yml) 在主分支和发布标签上构建两个工程。与主版本相符的 `v*` 标签会执行 `python scripts/pack-manhunt.py --release`，把整合包和两个独立 JAR 放进同一条 Release。复现步骤见[打包说明](MODPACK.md)。
