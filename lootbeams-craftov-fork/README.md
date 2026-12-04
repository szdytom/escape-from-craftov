# Lootbeams: Craftov Fork

面向 Minecraft Java 1.21.1 和 NeoForge 21.1.268 的客户端模组。安装到游戏实例的 `mods/`。它读取物品堆栈的 `ItemStack#getRarity()`，在 Craftov 中会自动使用 Craftov Rarity Overrider 已同步的分级，包括不同 TaCZ 枪型和弹药。单独安装时使用当前游戏的物品稀有度。

默认在稀有及以上的落地物品上显示短光柱和贴地光晕。准星对着附近符合条件的物品时显示名称、数量和稀有度。颜色沿用稀有度定义。

可在 NeoForge 模组列表中打开配置，也可以编辑实例中的 `config/lootbeams_craftov-client.toml`。`beam`、`groundGlow`、`label` 和 `sound` 可独立开关。拾取前的靠近提示音默认关闭。`range` 和 `labelRange` 设置显示距离，`height` 和 `width` 设置光柱尺寸，`minimumRarity` 设置显示门槛。`include` 和 `exclude` 接受物品 ID 或 `#` 开头的物品标签，排除规则优先。

效果参考 [Loot Beams: Refork](https://github.com/TUsama/Loot-Beams-Refork)。本模组使用 Minecraft 和 NeoForge 自带的渲染及配置接口。

在仓库根目录运行 `./gradlew :lootbeams-craftov-fork:build`。二进制和源码 JAR 位于 `lootbeams-craftov-fork/build/libs/`。[MIT 许可证](LICENSE)
