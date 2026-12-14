# 配置参考

本文面向专服房主和整合包作者，说明玩法、负重和稀有度规则的覆盖入口。数据包安装方式见[数据包指南](data-packs.md)，玩家规则不在此重复展开。

## 基地与货单

场景包的 `settlement_layout.json` 用 `base.trader` 指定基地补给村民的位置，坐标相对基地原点。

方块标签 `craftov:base_souvenirs` 定义允许玩家在基地摆放和挖回的纪念品。新增纪念品时，把对应方块加入 `data/craftov/tags/block/base_souvenirs.json`，并为其提供方块物品和回收掉落。双格高纪念品按下半部分的掉落表回收。

玩法包的 `vendors.armorer` 和 `vendors.quartermaster` 接受现有货单格式，两个货单合并显示在同一个交易页。货单的 `gate` 可另要求 `CINDER_UNLOCKED` 或 `SNOW_EXTRACTED`。货单内容和解锁的玩家说明见[经济与商店](economy.md)。

货运园区的 `data/craftov/craftov/yard_archives.json` 按建筑模板列出资料箱候选点。三个区域当局生成的候选点须等量。资料箱的普通物资由 `data/craftov/loot_table/yard/archive_crate.json` 控制，存储盘概率由 Core 控制。

烬火裂谷的建筑内资料箱候选点在 `data/craftov/craftov/cinder_archives.json`，堡垒桥房间的点位随家具一起布置。普通掉落在 `data/craftov/loot_table/cinder/archive_crate.json`。铁弹药盒的容器加抽由 `data/craftov/loot_table/ammo_box/` 下的表控制，类型为 `ammo` 或 `tactical`，区域编号 `0` 到 `2` 对应 R1 到 R3。

寒原实验区的资料箱候选点在 `data/craftov/craftov/snow_archives.json`，坐标按各建筑的地面高度偏移。普通掉落在 `data/craftov/loot_table/snow/archive_crate.json`。

## 地区规则

玩法包的 `data/craftov/craftov/district_rules.json` 控制各地区行动规则：

- `bullet_resistance` 按地图设置基础子弹减伤，范围为 `0` 至 `1`。`YARD`、`CINDER`、`SNOW` 分别对应货运园区（M1）、烬火裂谷（M2）和寒原实验区（M3），默认配置为 `{"YARD": 0.60, "CINDER": 0.50, "SNOW": 0.40}`。多人行动会按人数缩放这项基础减伤，具体系数见[行动手册](gameplay.md#敌人与阵营)。可以只填写需要覆盖的地图，其余地图使用各自的默认值。旧数据包中的单个数值继续应用于所有地图。防御 I 和 II 分别将各地图的剩余子弹伤害降低 10% 和 20%。
- `raid_exhaustion_per_minute`：每分钟行动时间额外累积的原版消耗值（exhaustion），默认 `4.0`；设为 `0` 可关闭基础消耗。
- `starter`、`repeat_starter`：分别指定队伍首次货运园区撤离前后的安全屋补给。
- `loot`：每个地区的默认掉落；`variants` 可按箱子方块 ID 覆盖。
- `vendors` 配置基地商店货品。Trade UI 的 256 项总容量包含军械商、军需商、可购买配方、铁料兑换、鱼竿和饰品抽取。
- `sell`、`attachment_sell`、`gun_sell`、`ammo_sell`、`potion_sell`：按 ID 设置回收价。
- `arrow_sell`：按药水 ID 设置药箭的单支回收价，飘浮之箭使用 `craftov:levitation_arrow`。
- 铁粒、铁锭和铁块的基地兑换单价固定为 100、900 和 8,100，优先于数据包中的商店和回收报价。
- 可选的 `gun_max_durability` 按完整 TaCZ 枪械 ID 覆盖满耐久，取值为 2 至 1,000,000 的整数。例如 `"gun_max_durability": {"tacz:glock_17": 800}` 将未记录耐久的 Glock 17 的上限设为 800 点。重启后，已记录耐久的枪沿用各自上限，其他枪按配置或枪种默认值计算。

基础消耗只在玩家参与行动时累积，并与移动和负重等消耗相加。每累积约 4 点消耗值，原版会扣 1 点饱和度；饱和度耗尽后再扣 1 点饥饿值（半个鸡腿图标）。

每个 `pools` 条目设定 `rolls` 次保底抽取和百分制的 `extra_chance`，池内每项最多抽中一次。价格与均值的口径见[经济与商店](economy.md)和[容器与击杀掉落](loot.md)。

玩法包的方块标签 `data/craftov/tags/block/allotment_crops.json` 指定冒险模式下可采收的作物。可采收的范围包括货运园区菜圃，以及寒原中心实验室的小麦房、胡萝卜房和马铃薯房里各自种植的作物。采收要求 `CropBlock` 已成熟且直接种在耕地上，使用方块自身的掉落表。

## 爆炸保护与破拆任务

`data/craftov/tags/block/unbreachable.json` 定义行动区内免受爆炸破坏的方块类型。默认保护基岩、隐形光源、各类储物箱、木桶、潜影盒、漏斗、发射器、投掷器、熔炉、高炉、烟熏炉和酿造台。撤离区、任务目标和可搜索容器也受保护。

`data/craftov/tags/block/breachable.json` 定义「破拆掩体并从东侧撤离」任务认可的材料。任务要求由队伍炸毁保税区内高于地表的对应方块。

## NPC 价值物

`npc_value_loot` 的 `quality.region_bases` 按地图填写 R1 到 R3 的三个基准，NPC 和陶罐共用。NPC 的中心由出生地基准乘 `npc_factors` 得出。雇佣兵使用 `mercenary_center`。陶罐使用 `plain_pot_factor` 或 `decorated_pot_factor`。`npc_width` 和 `pot_width` 分别控制两类掉落抽档的高斯宽度。旧玩法包省略 `quality` 时使用内置参数。 [默认参数](../tools/npc_value_loot.json)

`pools` 配置各档内的物品。条目可用 `destinations` 指定适用地图，取值为 `YARD`、`CINDER`、`SNOW`。省略时适用全部地图。设 `npc_only` 为 `true` 可将条目限于玩家击杀 NPC 时的抽取。 [档位、条目和理论统计](loot.md#npc-价值池) · [武器和弹药掉落](enemies.md)

## 食品与木桶

货运园区的食品箱使用 `data/craftov/loot_table/food_crate.json`，烬火裂谷和寒原实验区使用 `data/craftov/loot_table/late_food_crate.json`。每箱按参与人数抽 k+1 次，1–6 人对应 2–7 次，每次按表中的单次权重独立判定；普通食物每次出 1–3 份，金胡萝卜和紫颂果每次出 1 个，蜂蜜每次出 2 瓶，治疗 I、治疗 II、再生 I、延长再生 I 和再生 II 五种药水各占 1 点权重。覆盖该表时请保留 `rolls: 1`，抽取次数由行动人数决定。

可搜索木桶使用 `loot_table/yard/*_barrel.json` 和 `loot_table/cinder/*_barrel.json` 按区域掉落，外层抽取为每只桶独立设置 50% 的空桶概率。

Core 把食物默认堆叠上限压至 4，曲奇和干海带设为 16，以容纳原版配方一次产出的数量。已有超额堆叠会在转移时按新上限分开。容器放置与 `LootTable` NBT 接口见 [Searchable Crates](../searchable-crates/README.md)。

## 制造配置

构建时从 [tools/manufacturing.json](../tools/manufacturing.json) 生成 `data/craftov/craftov/manufacturing.json`。制造界面按 `station` 分类，`seconds_per_batch` 指定每批耗时，省略或设为 0 即时完成。改动配方 ID 会影响已有队伍的登记记录。

`source` 为 `ARCHIVES` 的配方进入三张地图共用的资料箱配方池。可用 `requires_recipe` 填写前置配方 ID，等队伍登记该配方后再开放获取渠道。

`source` 为 `FIELD_TRADER` 的配方在开放后每次货运园区行动上架一本，按 `field_price` 以铁锭计价，登记后停止供应。`requires` 为 `brewing_installed` 时，从队伍在基地安装酿造台后的下一次货运园区行动起上架。

`source` 为 `ATTACHMENT_ARCHIVES` 的配方进入独立的配件配方池。三张地图在行动开始时都从已开放、尚未登记的配件配方中等概率抽取最多两本不同的配方，每本独立随机选一只资料箱。烬火裂谷若没有抽中任何资料箱位置，且配件池里还有配方，就额外选一个候选点放箱，并往这只箱里放一本配件配方。铁弹药盒、延长夜视药水和进阶迅捷药水配方按 `ARCHIVES` 池的概率另抽一本，可以与配件配方同箱。

| `requires` | 配方开放时机 | 配件 |
|---|---|---|
| `cinder_permit` | 解锁 M2 | 游骑兵重型握把、OKP-7、气旋 D2、552 全息、重型一级扩容、ELCAN 4x |
| `warden_cache_opened` | 队伍首次用有效的炉监钥匙打开 M2 堡垒侧室物资箱 | PO-2「白面鸮」、Cobra 握把、小型镭射、扼流器 |
| `cinder_reopened` | 解锁 M3 | RK-0、獒犬、HAMR、CTR 重型枪托、重型二级扩容、12 号口径消音器 |

钥匙箱开启时立即记录队伍进度。旧档若已提交过侧室供货单，同样视为已打开。新开放的配方从下一局起加入掉落，配方任务只在开放后显示资料箱提示。

自定义基地可以用 `stations.workbench` 指定制造入口相对基地原点的坐标。旧的 `index`、`brewing` 和 `gunsmith` 坐标用于迁移既有基地设施。配方解锁与使用方式见[基地与成长](progression.md#制造)。

## 负重配置

物品重量、移动速度和负重阈值由 Craftov Weight 提供。将 `data/craftov_weight/weight_rules.json` 放进启用的数据包，即可为当前世界覆盖默认值；主机向联机玩家同步规则。

默认文件、字段含义、TaCZ 枪包权重、训练属性和完整约束均维护在 [Craftov Weight 配置文档](../craftov-weight/README.md#整合包配置)，不要在本文复制第二份字段表。

## 保险箱配置

`config/craftov-server.toml` 中的 `baseSafeSlots` 控制玩家未经训练时背包可访问的末影箱格数，范围为 1–4，默认 1。保险升级每级加 1 格，总容量以 4 格为上限。服务器同步基础格数和每名玩家自己的训练等级。

## 稀有度配置

Craftov Rarity Overrider 从 `data/<命名空间>/rarity_overrides/` 读取当前世界的物品分级规则。可按物品 ID、物品标签或 Craftov 变体选择器覆盖默认表，修改后执行 `/reload`。[规则格式与优先级](../craftov-rarity-overrider/README.md#数据包配置)

## 存档数据

队伍余额、27 格盘购买次数、主支线进度、按玩家保存的训练进度及烬火裂谷解锁状态保存在 `data/craftov_team.dat`。配方、工作站和剩余酿造燃料也保存在该文件。

仓库盘内容保存在 `data/refinedstorage_storages.dat`，驱动器和随身物品由世界存档保存。升级中断时保留 `data/craftov_warehouse_migration.dat`，Core 下次启动时从中恢复。重启时若有一局尚未完成，该局作废，队伍从基地开始下一局。安装或升级数据包前请备份整个存档。

升级后，旧枪首次从存档载入时会按原上限的三分之二更新耐久上限，向下取整且最低为 2 点。超过新上限的剩余耐久按满耐久计，其余保留原有点数。
