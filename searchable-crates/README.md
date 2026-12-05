# Searchable Crates

Searchable Crates adds six map-maker loot crates, a searchable barrel, and entity loot bags to Minecraft 1.21.1 for NeoForge 21.1.268. Install the JAR on the host and all clients. It also works with a singleplayer or LAN host. NeoForge is the only mod dependency.

Right-click a crate to start searching. Items appear one slot at a time and can be taken as they appear. The crate saves its search progress and shares it with all players. When several players search the same crate, it advances at the fastest active player's rate. You can place items in revealed slots and in empty slots after the search area. Deposited items stay visible when anyone reopens the crate. Shift-click moves stacks in either direction. The crate can be placed with commands, structure templates, or a mod. It cannot be mined in Survival or emptied by hoppers.

Each stack's effective rarity multiplies the base search time by 0.75 for common, 1 for uncommon, 1.5 for rare, or 2.25 for epic. Other rarities and empty slots inside the search area take the base time. Players viewing the crate hear a single note for rare loot, two rising notes for epic loot, and a click for other loot as the item appears.

## Loot bags

Right-click a bag to search it. When TaCZ is installed, its firearm interaction key (default `O`) also opens the bag while holding a gun. Bags and crates share the same search controls and progress behavior. Bags use the standard crate search time and hold up to 54 stacks. A bag disappears after its last viewer closes it with all items removed.

Java mods can call `SearchableCrates.spawnLootBag(level, position, title, stacks)` on the server thread. It copies the contents into a bag and returns whether the items were handled. An empty input needs no entity. If the contents cannot fit or the entity cannot spawn, the supplied stacks remain available to the caller.

## Place a crate

| Block ID | Model |
|---|---|
| `searchable_crates:loot_crate` | Mixed supply crate with two straps. This ID also loads crates placed in earlier versions. |
| `searchable_crates:tactical_crate` | Low-profile hard case with two latches. |
| `searchable_crates:material_crate` | Wooden shipping crate with corner posts and slats. |
| `searchable_crates:ammo_crate` | Narrow ammunition box with a carry handle. |
| `searchable_crates:food_crate` | Shallow orange crate with a white lid and label. |
| `searchable_crates:archive_crate` | Green file crate with copper slats. |
| `searchable_crates:loot_barrel` | Full-size wooden barrel with the vanilla barrel model. |

All container types share the same inventory and search menu. Choose a loot table or fixed inventory for each placement. The `facing` block state supports four horizontal directions on crates and all six directions on barrels.

```mcfunction
setblock ~ ~ ~2 searchable_crates:tactical_crate[facing=south]{LootTable:"minecraft:chests/simple_dungeon",SearchTicks:14}
setblock ~ ~ ~4 searchable_crates:loot_crate{Items:[{Slot:0b,id:"minecraft:diamond",count:1}],CustomName:'{"text":"Supply Cache"}'}
setblock ~ ~ ~6 searchable_crates:loot_barrel[facing=up]{LootTable:"minecraft:chests/village/village_fisher"}
```

| Block entity field | Use |
|---|---|
| `LootTable` | Optional ID of a chest loot table. The first player to open the crate rolls one shared inventory, with room for up to 27 stacks. |
| `LootTableSeed` | Optional nonzero seed for a repeatable roll. |
| `Items` | Fixed stacks in vanilla container NBT format. Use slots 0 through 26 in order for a compact search. |
| `SearchTicks` | Base ticks per slot, from 1 to 200. Crates default to 14 ticks and barrels default to 8. |
| `CustomName` | Optional JSON text component for the menu title. |

Java mods can place `SearchableCrates.LOOT_CRATE`, `TACTICAL_CRATE`, `MATERIAL_CRATE`, `AMMO_CRATE`, `FOOD_CRATE`, `ARCHIVE_CRATE`, or `LOOT_BARREL` and call `LootCrate.setLoot(stacks, title)` on the server thread. Store a placed container in a structure template to reuse it in a datapack.

Build from the Craftov checkout with `./gradlew :searchable-crates:build`, or run `gradle build` from this directory with Java 21 and Gradle 8.14.3. The binary and sources JARs go to `build/libs/`.

[MIT license](LICENSE)
