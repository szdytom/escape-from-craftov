# Craftov Rarity Overrider

面向 Minecraft Java 1.21.1 和 NeoForge 21.1.268 的独立模组。单人安装到客户端，联机时服务端和客户端都安装。服务端在玩家加入和执行 `/reload` 时同步当前世界的规则。

打开背包或容器时，罕见、稀有和史诗物品分别显示黄色、青色和淡紫色边框。搜索箱的物品格在揭示后显示彩边。

## 数据包配置

在 Minecraft 1.21.1 的数据包里创建 `data/<命名空间>/rarity_overrides/<文件名>.json`。例如，在 `data/mypack/rarity_overrides/equipment.json` 写入以下内容，把剑设为水蓝、钻石剑设为淡紫。

```json
{
  "rules": [
    {"targets": ["#minecraft:swords"], "rarity": "rare"},
    {"targets": ["minecraft:diamond_sword"], "rarity": "epic", "priority": 10}
  ]
}
```

`targets` 至少包含一个物品 ID 或以 `#` 开头的物品标签，列表中的任意目标匹配即可。`rarity` 使用 `common`、`uncommon`、`rare` 或 `epic`。`priority` 是可选整数，默认为 `0`，允许负数。

开启数据包后使用 `/reload`。多条规则同时匹配时，依次比较以下条件。

1. `priority` 更大的规则优先。ID 和标签使用同一套比较规则。
2. 同优先级时，优先使用加载顺序中较高的数据包。
3. 同一数据包中，按完整资源 ID 的字典顺序取较后的文件。同一文件中，取 `rules` 数组位置较后的规则。

多个数据包提供同一命名空间和路径时，按 Minecraft 的资源覆盖规则选取优先级最高的数据包里的整个文件。自定义规则用自己的命名空间和文件名，就能与其他文件里的规则一起参与上述比较。没有命中规则时，原版组件决定基础稀有度。匹配得到的基础稀有度也照常参与原版附魔变色。

## Craftov 物品变体

Craftov Core 自带的行动物品表优先级为 `-100`。修改表里的单个条目时，可以在自己的数据包中使用默认优先级 `0`。普通 ID 匹配物品注册表。共有一个物品 ID 的不同变体可以用 `selector` 指定匹配的 ID 类型。

```json
{
  "rules": [
    {"selector": "craftov:gun", "targets": ["tacz:m4a1"], "rarity": "epic"}
  ]
}
```

| 选择器 | `targets` 中的 ID |
|---|---|
| `craftov:gun`、`craftov:ammo`、`craftov:attachment` | TaCZ 枪型、弹药或配件 ID |
| `craftov:potion` | 药剂 ID，例如 `minecraft:strong_healing` |
| `craftov:recipe_book` | 制造配方 ID，例如 `craftov:ammo_9mm` |
| `craftov:ornament` | `craftov:ornament_tier_1`、`craftov:ornament_tier_2`、`craftov:ornament_tier_3` |
| `craftov:task_item` | `craftov:field_document`，匹配带有现场任务标记的物品 |

其他模组可在两端初始化时调用 `RarityOverrider.registerSelector(id, lookup)` 注册自己的变体选择器。`lookup` 接收 `ItemStack`，返回变体 ID，或者返回 `null` 表示该堆栈不匹配。标签用于没有 `selector` 的物品规则。

## 构建

在仓库根目录运行 `./gradlew :craftov-rarity-overrider:build`。独立 JAR 和源码 JAR 位于 `craftov-rarity-overrider/build/libs/`。

本模组按 [GPL-3.0-only](../LICENSE) 发布。
