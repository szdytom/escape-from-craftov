# Searchable Crates

Searchable Crates adds a map-maker loot crate to Minecraft 1.21.1 for NeoForge 21.1.268. Install the JAR on the host and all clients. It also works with a singleplayer or LAN host. NeoForge is the only mod dependency.

Right-click a crate to start searching. Items appear one slot at a time and can be taken as they appear. Each player has their own search progress, and everyone takes items from the same inventory. Completed slots remain revealed for that player while the crate stays loaded. The crate can be placed with commands, structure templates, or a mod. It cannot be mined in Survival or emptied by hoppers.

## Place a crate

```mcfunction
setblock ~ ~ ~2 searchable_crates:loot_crate{LootTable:"minecraft:chests/simple_dungeon",SearchTicks:14}
setblock ~ ~ ~4 searchable_crates:loot_crate{Items:[{Slot:0b,id:"minecraft:diamond",count:1}],CustomName:'{"text":"Supply Cache"}'}
```

| Block entity field | Use |
|---|---|
| `LootTable` | Optional ID of a chest loot table. The first player to open the crate rolls one shared inventory, with room for up to 27 stacks. |
| `LootTableSeed` | Optional nonzero seed for a repeatable roll. |
| `Items` | Fixed stacks in vanilla container NBT format. Use slots 0 through 26 in order for a compact search. |
| `SearchTicks` | Ticks per slot, from 1 to 200. The default is 14. |
| `CustomName` | Optional JSON text component for the menu title. |

Java mods can place `SearchableCrates.LOOT_CRATE` and call `LootCrate.setLoot(stacks, title)` on the server thread. Store a placed crate in a structure template to reuse it in a datapack.

Build from the Craftov checkout with `./gradlew :searchable-crates:build`, or run `gradle build` from this directory with Java 21 and Gradle 8.14.3. The binary and sources JARs go to `build/libs/`.

[MIT license](LICENSE)
