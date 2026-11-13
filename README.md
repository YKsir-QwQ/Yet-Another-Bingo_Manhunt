# Yet Another Bingo_Manhunt

为 [Yet Another Bingo](https://gitlab.com/horrificdev/bingo) 添加猎人游戏的 Fabric 附属 Mod。当前为开发测试版，已通过完整 Gradle 构建和 27 项规则测试，**尚未完成游戏内联机验证**。

版本基线来自所提供的 `Yet Another Bingo_ Ultimate-2.15.1.mrpack`：Minecraft **26.3**、Fabric Loader **0.19.5**、Fabric API **0.165.0+26.3**、Bingo **2.15.1+mc26.3**、Java **25**。清单与校验值见 [pack-baseline.json](docs/pack-baseline.json)。附属 Mod 需要同时安装在服务端和客户端；不捆绑原 Mod 或整合包。

文档导航：[工程结构](docs/ARCHITECTURE.md) · [验证记录](docs/VALIDATION.md) · [后续工作](docs/ROADMAP.md) · [更新记录](CHANGELOG.md)

## 本局规则

- 红队为猎人，蓝队为猎物；各阵营共享各自的 5×5 卡片，任务和难度分别生成。默认均为 easy，目标为一条完整横线、竖线或对角线。
- 猎物每人一条生命，死亡后进入旁观。**所有猎物都死亡，猎人阵营才获胜**；任意存活猎物所在阵营完成 Bingo，猎物阵营获胜。断线不算死亡，重连保留淘汰状态。
- 猎人完成单个任务，会封印猎物卡片上相同索引的格子 120 秒。猎人完成一条新连线，会把猎物卡片上对应整条线的五格全部封印 120 秒。猎人完成 Bingo 本身不会获胜。
- 整线封印将相关格子的期限刷新至触发后 120 秒，不累加时长；同一个已完成任务或连线不会每 tick 重复触发。
- 被封印格不能新增完成记录。封印前已完成的格子保留进度，但封印期间不参与任何连线，解封后恢复。未完成目标在解封后由原 Bingo 任务检测重新判定；封印期间的瞬时事件不保证能补领。
- 同一 tick 的猎人任务先处理，因此同 tick 的封印先于猎物获胜判定。两分钟按运行中的游戏 tick 计时，服务器停机和暂停不消耗时间。

## 指南针与定位栏

猎人获得独立注册的 `bingo_manhunt:tracking_compass`，默认位于快捷栏第九格。右键打开指定猎物选择列表，指南针以磁石目标组件指向选定猎物；死亡目标会从列表移除。距离按同维度直线距离显示，异维度和离线目标明确显示对应状态。

指南针不能作为掉落物被丢弃，普通物品栏点击禁止移动该格；服务端会修复副手交换等路径造成的位置变化。若第九格被其他物品占用，会先将原物品移入空格；物品栏完全满时提示腾出空间，避免覆盖玩家物品。猎人死亡后重新发放，结算后移除。

**Bingo 游戏大厅 → 游戏目标 → 更多… → 得分信息 → 显示定位栏**。此处使用与原 Mod 其他大厅选项一致的原生开关，默认开启，由具有大厅配置权限的玩家调整，作为世界级选项统一作用于本局所有玩家。状态保存在世界目录的 `bingo-manhunt.json`，切换会沿用原 Mod 的选项变更流程，重置准备状态，并立即同步客户端。关闭会隐藏快捷栏上方的目标信息以及附属 Mod 添加到 Bingo 信息面板的追踪文字；指南针功能和封印显示不受影响。整合包的坐标 HUD 属于另一个 Mod，本项目的定位栏显示在其附近，不修改它的设置。

猎物卡片上的封印以红色覆盖和剩余秒数显示。猎人连线仅作为封印触发条件，原 Bingo 分数中的猎人连线数保持为零，以避免原胜利判定触发。

## 进入与配置

1. 通过原 Mod 的 `BINGO!` 入口进入原 Bingo 大厅。
2. 点击大厅“游戏模式”面板中的“猎人游戏”，或由房主/管理员执行 `/manhunt lobby`，将当前大厅切换为猎人模式并打开专属大厅界面。在该界面选择阵营，也可用 `/manhunt join hunter` 或 `/manhunt join prey`，分别映射到原 Bingo 红、蓝队。
3. 房主或管理员通过大厅按钮或命令分别修改难度；支持 `easy`、`medium`、`hard`、`extreme`、`impossible`。修改难度会重新生成双方卡片。
4. 按原 Bingo 的准备流程开始，或使用原 Mod 的开始命令。两个阵营均需有人；其他队伍的玩家应转为旁观。局中锁定阵营，不能通过换队或加入旁观规避淘汰规则。

该入口使用原大厅的配置权限检查；游戏开始后不能切换模式。再次点击已启用的“猎人游戏”会打开专属大厅界面，不会重新生成卡片或重置配置。专属服务器也可使用 `/manhunt lobby`，随后按原 Bingo 流程开局。

```text
/manhunt difficulty hunter medium
/manhunt difficulty prey hard
```

局内名单、死亡记录、封印剩余 tick、目标选择和难度保存在世界目录的 `bingo-manhunt.json`。新一局清除上一局的封印、进度和死亡记录。

## 构建与测试

GitHub 自动构建入口：[Build Manhunt Mod](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/actions/workflows/build-mod.yml)。推送 `main` 或手动运行流程后，将依次编译、运行规则测试、检查 JAR 结构，再将成功产物上传到 Actions 附件和 [开发预发行版本](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases)。失败的构建只保留日志，不发布 JAR。开发预发行构建不代表完成游戏内验收。

已有 Java 25 时：

```sh
./gradlew build
./gradlew runClient
```

受代理管理的 Linux x86_64 云环境可使用：

```sh
bash scripts/cloud-build.sh build
bash scripts/cloud-build.sh runClient
```

该脚本将工具下载至 `/workspace/toolchains`，校验官方 SHA-256，沿用环境代理和系统 Java CA 信任库；不会将代理配置或凭据写入仓库。Gradle Wrapper 也固定了发行包 SHA-256。开发运行依赖指定的 Bingo Modrinth 版本，不会将其打入附属 Mod JAR。构建产物应为 `build/libs/yet-another-bingo-manhunt-0.1.1+mc26.3.jar`。

不需要 Minecraft 依赖的规则测试：

```sh
bash scripts/test-core.sh
```

已执行 **27 项规则测试，全部通过**，并完成主端、客户端编译与 JAR 打包。Gradle 默认 `test` 任务包含规则测试入口和大厅 Mixin 二进制签名检查；也可以单独执行 `coreTest` 或上述脚本运行规则测试。Fabric 服务端基础启动及 10 个服务端目标类加载检查通过，但这不等于实际大厅界面或多人玩法已验证。详见 [验证记录](docs/VALIDATION.md)。

## 适配范围

原 Bingo 公共 API 没有提供取消任务计分、临时屏蔽连线和创建专属入口所需的全部扩展点，因此通过 Mixin 与集中在 `BingoAccess` / `BingoBridge` 的 Kotlin JVM 反射适配实现。版本严格限定为提供的 Bingo 版本；上游升级时需重新检查方法签名、卡片数据与网络协议，不能直接放宽版本限制。
