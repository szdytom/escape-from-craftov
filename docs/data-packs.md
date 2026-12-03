# 数据包指南

两个数据包均由项目自研。客户端房主通过 **Escape from Craftov** 世界类型加载内置内容；专用服务器可使用独立 ZIP。模组安装见[安装与联机](installation.md)。

| 数据包 | 文件 | 内容 |
|---|---|---|
| 场景包 | [craftov_world.zip](../dist/craftov_world.zip) | 基地、货运园区、烬火裂谷和寒原实验区三个行动维度、建筑模板、五种可搜索箱及可搜索木桶、敌人岗点 |
| 玩法包 | [craftov_gameplay.zip](../dist/craftov_gameplay.zip) | 分区及分箱型掉落、食品箱和木桶掉落、配件回收价、贵重品堆叠上限、可破拆材料、出生点补给、商人货单、制造配方、行动饥饿消耗、四类枪手 |

## 单人或局域网

创建世界时，在「世界 → 世界类型」选择 **Escape from Craftov**。地图和玩法均由 Core 提供，不要把独立 ZIP 再复制到该存档。具体操作见[安装与联机](installation.md#单人和局域网)。

## 专用服务器

把两个 ZIP **原样**放进新存档的 `<level-name>/datapacks/`，默认目录为 `world/datapacks/`，无需解压。服务端仍需安装完整[模组清单](mods.md)。

看到专服日志中的 `Craftov ready.` 后，即可进入基地。修改数据后重启专服应用更新。基地事务由 Core 提供给 Odyssey Quests，随 Core 更新，不在独立玩法包中维护。

## 更新与存档

- 重构后的地图需要新存档；普通规则修改可在重启后应用到已有存档。
- 寒原更新应同时更新 Core 和场景包并重启，已有 Craftov 存档沿用队伍任务进度。
- 重启时若有一局尚未完成，该局作废，队伍从基地开始下一局。
- 队伍余额、箱子购买次数、任务、训练、配方和地区解锁的保存位置见[配置参考](configuration.md#存档数据)。

需要修改掉落、货单、行动消耗或基地设施时，继续阅读[配置参考](configuration.md)；从源码生成 ZIP 的方法见[构建与发布](development.md)。
