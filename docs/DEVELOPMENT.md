# 开发与构建

[返回首页](../README.md) · [工程结构](ARCHITECTURE.md) · [验证记录](VALIDATION.md)

固定基线为 Minecraft 26.3、Java 25、Fabric Loader 0.19.5、Fabric API 0.165.0+26.3、Yet Another Bingo 2.15.1+mc26.3。升级依赖时需要重新核对 Mixin 签名及原生菜单和网络行为。

## 本地构建

```sh
./gradlew build
./gradlew runClient
```

受代理管理的 Linux x86_64 云环境可使用已提供的工具准备脚本：

```sh
bash scripts/cloud-build.sh build
bash scripts/cloud-build.sh runClient
```

脚本将工具放在 `/workspace/toolchains`，校验官方 SHA-256，沿用环境代理和系统 Java CA 信任库；不会将凭据写入仓库。Gradle Wrapper 固定发行包校验值。构建产物为 `build/libs/yet-another-bingo-manhunt-1.0.2+mc26.3.jar`，不捆绑 Bingo、Fabric API、YACL、Mod Menu 或语音 Mod。

## 验证

```sh
bash scripts/test-core.sh
python3 scripts/probe-render.py
python3 scripts/probe-render.py --server
```

`build` 包含完整 JUnit。独立脚本执行 27 项核心玩法场景；Fabric 探针加载原 Mod 业务类、实际 Mixin 和字体/渲染调用，记录结果到 `build/probes/`，临时探针 Mod 会自动移除。无显示设备时，客户端探针只验证显示初始化之前的业务和绘图调用，不等于已打开完整游戏窗口。具体范围见验证记录。

## 发布

GitHub Actions 对 `main` 和 `v*` 标签构建并检查 JAR，保存产物和 SHA-256。只有与 `mod_version` 一致的正式标签（例如 `v1.0.2`）创建正式 GitHub Release；日常提交保留 Actions 构建产物，不自动覆盖正式版。正式包与相应标签的源码对应，客户端和服务端使用同一个 JAR。
