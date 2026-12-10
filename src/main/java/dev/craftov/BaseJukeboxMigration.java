package dev.craftov;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.IOUtilities;

final class BaseJukeboxMigration {
    private BaseJukeboxMigration() {}

    static void run(ServerLevel level, RaidConfig.Base base, TeamData team) throws IOException {
        if (team.jukeboxesToRemove() == null) {
            if (!team.basePlaced) {
                team.finishJukeboxRemoval();
                return;
            }
            var existingBase = BaseLayout.redesigned(base) && !team.baseRedesigned ? BaseLayout.legacy(base) : base;
            team.refundJukeboxes(findPlacedJukeboxes(level, existingBase, team.storageGalleryColumns));
        }
        var positions = team.jukeboxesToRemove();
        if (positions.isEmpty()) return;

        // Save the refund and removal list together before touching any chunks.
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
        var saved = TeamData.load(level.getDataStorage().readTagFromDisk(TeamData.DATA_ID, null, version)
                .getCompound("data"), level.registryAccess());
        if (saved.funds != team.funds || !positions.equals(saved.jukeboxesToRemove())) {
            throw new IOException("Could not save the base jukebox refund");
        }

        for (var pos : positions) {
            if (level.getBlockState(pos).is(Blocks.JUKEBOX) && !level.removeBlock(pos, false)) {
                throw new IOException("Could not remove the base jukebox at " + pos);
            }
        }
        level.save(null, true, false);
        IOUtilities.waitUntilIOWorkerComplete();
        verifyRemoval(level, positions);
        team.finishJukeboxRemoval();
        Craftov.LOG.info("Retired {} placed base jukeboxes", positions.size());
    }

    private static List<BlockPos> findPlacedJukeboxes(ServerLevel level, RaidConfig.Base base, int columns) {
        var template = level.getStructureManager().get(base.structure()).orElseThrow();
        var placement = new StructurePlaceSettings().setRandom(RandomSource.create(1L));
        var stock = template.filterBlocks(base.origin(), placement, Blocks.JUKEBOX).stream()
                .filter(info -> !BaseBedroom.isFurniture(info.nbt()))
                .map(StructureTemplate.StructureBlockInfo::pos).collect(Collectors.toSet());
        var positions = new LinkedHashSet<BlockPos>();
        collect(level, BaseLayout.interior(base), stock, positions);
        if (columns > 0) collect(level, BaseStorage.galleryBounds(base, columns), stock, positions);
        return List.copyOf(positions);
    }

    private static void collect(ServerLevel level, BoundingBox bounds, Set<BlockPos> stock, Set<BlockPos> positions) {
        for (var pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            if (!stock.contains(pos) && level.getBlockState(pos).is(Blocks.JUKEBOX)
                    && !BaseBedroom.isFurniture(level.getBlockEntity(pos))) positions.add(pos.immutable());
        }
    }

    private static void verifyRemoval(ServerLevel level, List<BlockPos> positions) throws IOException {
        var byChunk = positions.stream().collect(Collectors.groupingBy(ChunkPos::new, Collectors.toSet()));
        for (var entry : byChunk.entrySet()) {
            var chunk = level.getChunkSource().chunkMap.read(entry.getKey()).join()
                    .orElseThrow(() -> new IOException("Could not read saved base chunk " + entry.getKey()));
            for (var tag : chunk.getList("block_entities", Tag.TAG_COMPOUND)) {
                var block = (CompoundTag) tag;
                var pos = new BlockPos(block.getInt("x"), block.getInt("y"), block.getInt("z"));
                if (entry.getValue().contains(pos) && block.getString("id").equals("minecraft:jukebox")) {
                    throw new IOException("The base jukebox remains in the saved chunk at " + pos);
                }
            }
        }
    }
}
