# 在 Ultimate 里玩猎人游戏

本地整合版基于 [Yet Another Bingo: Ultimate 3.0.1](https://modrinth.com/modpack/yet-another-bingo-ultimate/version/ExJX9ZVm)，对应 [GitLab 的 Fabric 源码](https://gitlab.com/horrific-tweaks/bingo-modpack/-/tree/9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d/fabric)。它使用 Minecraft **26.4.1**、Fabric Loader **0.20.1**、Fabric API **0.170.1+26.4.1** 和 Yet Another Bingo **3.0.1**。

在支持 Modrinth 的启动器中将 `.mrpack` 导入为新实例，使用 Java 25。附属 JAR 已随整合包安装。首次安装需要联网下载清单中的模组。联机时服务端与所有玩家使用同一版本的 Manhunt。

如果你已经装好官方 Ultimate 3.0.1，也可以把[最新发布](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/releases/latest)中的 26.4.1 附属 JAR 放到实例的 `mods` 目录，替换旧版附属。进入 **BINGO! → 猎人游戏**，按[玩法指南](GAMEPLAY.md)分队。

## 从本仓库生成整合包

在项目根目录使用 Java 25 和 Python 3.11 或更高版本运行以下命令。Windows 使用 `.\gradlew.bat`，其他系统使用 `./gradlew`。

```powershell
.\gradlew.bat build
python scripts/pack-manhunt.py
```

脚本按 [版本清单](pack-baseline.json) 下载并校验官方包的 SHA-512，检查附属 JAR 的版本和入口类，然后将其放进 `overrides/mods/`。本地版保留原包的配置、资源包和署名，移除独立的服务端模组 Spectators Generate Loot。生成的文件位于 `build/pack-work/`，名称中带有 `manhunt`。

可用 `--base <官方包.mrpack>` 离线生成，或用 `--jar <附属.jar>` 指定发布版 JAR。上游将整合包标为 ARR，本仓库存放构建脚本与校验信息，生成的整合包仅供本地使用。

## 同时生成 packwiz 目录

需要继续修改整合包时，可将上游项目检出到独立目录。

```powershell
git clone https://gitlab.com/horrific-tweaks/bingo-modpack.git build/pack-work/upstream
git -C build/pack-work/upstream checkout --detach 9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d
python scripts/pack-manhunt.py --packwiz build/pack-work/upstream/fabric
```

脚本依次校验 `pack.toml`、`index.toml` 和索引中的源文件，在 `build/pack-work/packwiz-*/fabric/` 写出带附属 JAR 的副本并重新计算索引哈希。上游检出目录保持原样。执行 Gradle 的 `clean` 前，请将需要保留的整合包和本地修改另存到 `build` 之外。
