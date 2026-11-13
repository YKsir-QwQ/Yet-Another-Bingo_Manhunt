# 当前验证记录

当前版本 **0.1.4**，基线为用户整合包、Bingo `2.15.1+mc26.3`、CoordsHUD `1.2.8+mc26.1` 与 Placeholder API `3.2.0+26.3`。

| 检查 | 结果 |
| --- | --- |
| 工具与构建 | Java 25、Gradle 9.7.1、Loom 1.18.4；主端/客户端编译、资源、JUnit、JAR 打包通过 |
| 规则 | 原有 27 个独立规则场景通过 |
| JUnit | 共 17 个测试方法全部通过，包含原规则入口与以下集成/回归检查 |
| 队伍与配置 | 真实 Bingo 队伍服务同步选队/换队、开局名单核对、配置恢复与分维度出生点回调 |
| 原地面板生命周期 | 使用真实 MenuComponent 验证普通/猎人子页清理，保留原回调 |
| 自定义数量 | 两队独立 S/A/B/C/D 数量写入真实 BingoCardOptions；校验总数、负数、预设恢复与空白格规则 |
| 距离 | 三维直线方块距离、移动变化、离线与异维度状态 |
| 用户崩溃复现 | 真实 ClientCard JVM getter 返回 String；兼容字符串及装箱键，覆盖上传报告的 String.getId 路径 |
| 封印回归 | 红色背景、悬浮计时不污染缓存、开始/解封刷新原缓冲区、缺失网络状态保护 |
| Fabric 真实渲染探针 | 实际执行注入后的 ClientCardBufferRenderer.drawCard 与 ClientCardRenderer.drawTooltip，普通 HUD / Y 的 GUI 模式均通过红色背景、计时行、缓存和过期恢复检查 |
| 服务端加载 | 新大厅、出生点与 CoordsHUD 目标类成功应用 Mixin；`--initSettings` 正常结束 |
| 完整图形客户端 | 当前云机没有显示设备，SDL `No available video device`，未完成 |

真实渲染探针使用原 Bingo 业务类与实际 Fabric/Mixin，绘图调用由记录服务接收，不使用真实 GPU、字体或窗口。它验证了用户崩溃所在代码路径与封印背景/提示调用，但不等于已验证游戏画面或 Windows 图形驱动。探针源码在 `src/probe/`，不包含于产品 JAR。

```sh
bash scripts/cloud-build.sh build
python3 scripts/probe-render.py
python3 scripts/probe-render.py --server
```

探针日志写入 `build/probes/`，临时 probe Mod 在退出时移除。客户端为显示初始化之前的检查跳过资源下载，只有渲染完成标记齐全且后续错误确为无显示设备时，脚本才报告渲染探针通过，并单独说明完整客户端未启动。

## 本次诊断依据

上传的 0.1.3 崩溃报告显示：

```text
Description: Rendering screen
IllegalStateException: Unsupported Bingo method: java.lang.String.getId
  BingoAccess.call
  ManhuntClient.seals
  ClientCardBufferRenderer.drawCard
```

对应版本中 `ClientCard.getTeamKey-fzvlhXk()` 的 JVM 返回值是 `String`。旧代码将其当作装箱 BingoTeamKey 调用 getId；现在统一规范化两种形式，并改在原槽位背景与提示流程中处理封印。历史信息窗口的追踪注入已删除；坐标/朝向/时间来自整合包 CoordsHUD，现在直接追加该消息。

## 待执行的实景验收

1. 点击“猎人游戏”时按钮仅显示名称，不弹配置屏；双方设置在原地面板切换，返回/关闭后原控件完整保留。
2. 分别调整 S/A/B/C/D 数量、预设与维度；重启世界后仍保留，编辑物品容器及主手物品添加正确。
3. 选队后正常开始；指南针切换猎物，坐标信息末尾显示当前猎人的实时方块距离，离线和跨维度提示正确。
4. 触发单格/整线封印，检查 HUD 与 Y 界面红色背景、物品可见、悬浮剩余时间及解除后背景/计分恢复；反复开关 Y 界面。
5. 多人权限、配置锁定、出生/猎人重生、指南针保护、全体猎物死亡胜利，以及断线和下一局重置。

以上实景步骤仍待执行，不能将记录绘图调用的探针视为完整多人游戏验收。
