package dev.craftov;

import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

final class FishingLoot {
    private record Table(List<RaidConfig.Stack> common, List<RaidConfig.Stack> supply, List<RaidConfig.Stack> rare) {
        ItemStack catchItem(RandomSource random, float luck) {
            int rareChance = 3 + 2 * Math.clamp((int) luck, 0, 3);
            int roll = random.nextInt(100);
            var pool = roll < rareChance ? rare : roll < rareChance + 30 ? supply : common;
            var entry = pool.get(random.nextInt(pool.size()));
            var item = entry.create();
            if (entry.kind() == RaidConfig.Kind.AMMO) item.getItem().verifyComponentsAfterLoad(item);
            return item;
        }
    }

    private final Map<RaidDestination, Table> tables;

    private FishingLoot(Map<RaidDestination, Table> tables) {
        this.tables = Map.copyOf(tables);
    }

    static FishingLoot load(MinecraftServer server) throws IOException {
        var data = RaidConfig.read(server, "fishing");
        var tables = new EnumMap<RaidDestination, Table>(RaidDestination.class);
        for (var destination : RaidDestination.values()) {
            var table = data.getAsJsonObject(destination.dimension.location().getPath());
            tables.put(destination, new Table(RaidConfig.stacks(table, "common"), RaidConfig.stacks(table, "supply"),
                    RaidConfig.stacks(table, "rare")));
        }
        return new FishingLoot(tables);
    }

    ItemStack catchItem(RaidDestination destination, RandomSource random, float luck) {
        return tables.get(destination).catchItem(random, luck);
    }
}
