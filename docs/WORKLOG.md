# 1.1.0 开发记录

[返回首页](../README.md) · [版本变更](../CHANGELOG.md) · [验证记录](VALIDATION.md)

| 阶段 | 保存的工作 |
| --- | --- |
| 清理旧功能 | 从 Manhunt 移除观战接口、镜头控制、背包同步和旧设置。保留出局判定和大厅等待。 |
| 上游迁移 | 以 Bingo 3.0.1 重新接入任务进度、棋盘、客户端交互。将旧版兼容源码分开编译。 |
| 大厅 | 重排猎人、猎物、计时和开局操作。分别设置两队规则，退出后恢复普通 Bingo。 |
| 语音 | 验证 Bingo 的队伍分组行为，移除附属模组重复的 Simple Voice Chat 注册与群组管理。 |
| 独立观战 | 建立独立 Fabric 工程、模组 ID、命令、配置、图标和按键。为跨维度跟随加入回归检查。 |
| 整合包 | 锁定 GitLab 提交 `9f7d2fd` 和 Ultimate 3.0.1，保留原有模组，默认加入四项新增内容。沿用 Manhunt 图标。 |
| 发布 | 按 26.4 和 26.4.1 分别构建并比对编译类。发布流程按模组提供各一份安装文件，首页统一链接到最新发布。 |
| 发布后检查 | [v1.1.0 构建](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/actions/runs/52252890138)通过。回下载两个 JAR，在独立目录复测整合包双端加载。归档旧版下载，保留原有标签和提交历史。 |
| 整合包发行 | 以发布版 JAR 和上游模组清单生成可直接导入的 `.mrpack`，加入 Vanilla Tweaks 署名，移除不存在的 Unique Dyes 引用和旧 REI 配置。重新检查双端加载与观战、语音联动。 |

详细变更可查阅[提交历史](https://github.com/YKsir-QwQ/Yet-Another-Bingo_Manhunt/commits/main/)。
