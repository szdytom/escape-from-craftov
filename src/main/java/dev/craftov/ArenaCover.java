package dev.craftov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class ArenaCover {
    record Catalog(Map<RaidCover.Model, List<StructureTemplate.StructureBlockInfo>> templates) {
        List<RaidCover.Model> models() { return List.copyOf(templates.keySet()); }
    }

    private record Foundation(int x, int z, int ground, int floor) {}

    private static final class ChunkCover {
        final List<Foundation> foundations = new ArrayList<>();
        final List<StructureTemplate.StructureBlockInfo> blocks = new ArrayList<>();
    }

    private final Map<Long, ChunkCover> chunks = new HashMap<>();

    static Catalog load(ServerLevel level, RaidDestination destination) {
        var folder = "structure/cover/" + destination.dimension.location().getPath();
        var resources = level.getServer().getResourceManager().listResources(folder,
                id -> id.getNamespace().equals(Craftov.ID) && id.getPath().endsWith(".nbt"));
        var templates = new LinkedHashMap<RaidCover.Model, List<StructureTemplate.StructureBlockInfo>>();
        for (var resource : resources.keySet().stream().sorted().toList()) {
            String path = resource.getPath();
            var id = Craftov.id(path.substring("structure/".length(), path.length() - ".nbt".length()));
            var template = level.getStructureManager().get(id)
                    .orElseThrow(() -> new IllegalStateException("Missing field cover " + id));
            var size = template.getSize();
            if (size.getX() < 1 || size.getX() > 5 || size.getY() < 2 || size.getY() > 3 || size.getZ() < 1 || size.getZ() > 5) {
                throw new IllegalStateException("Invalid field cover size for " + id + ": " + size);
            }
            var model = new RaidCover.Model(id, new RaidLayout.Footprint(size.getX(), size.getZ()), path.contains("/natural/"));
            var saved = template.save(new CompoundTag());
            var palette = saved.getList("palette", Tag.TAG_COMPOUND);
            if (palette.isEmpty() || !saved.getList("entities", Tag.TAG_COMPOUND).isEmpty()) {
                throw new IllegalStateException("Field cover must have one palette and no entities: " + id);
            }
            var states = new ArrayList<StructureTemplate.StructureBlockInfo>();
            for (Tag entry : saved.getList("blocks", Tag.TAG_COMPOUND)) {
                var block = (CompoundTag) entry;
                var pos = block.getList("pos", Tag.TAG_INT);
                var local = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
                var state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(block.getInt("state")));
                if (state.isAir() || state.hasBlockEntity() || block.contains("nbt")
                        || local.getX() < 0 || local.getX() >= size.getX() || local.getY() < 0 || local.getY() >= size.getY()
                        || local.getZ() < 0 || local.getZ() >= size.getZ()) {
                    throw new IllegalStateException("Invalid field cover block in " + id + " at " + local);
                }
                states.add(new StructureTemplate.StructureBlockInfo(local, state, null));
            }
            templates.put(model, List.copyOf(states));
        }
        return new Catalog(Collections.unmodifiableMap(templates));
    }

    ArenaCover(RaidLayout.Layout layout, Catalog catalog, List<RaidCover.Placement> placements) {
        for (var placement : placements) {
            var bounds = placement.bounds();
            for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
                for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                    chunk(x, z).foundations.add(new Foundation(x, z, layout.walkingFloor(x, z), placement.y()));
                }
            }
            var rotation = ArenaWorld.rotation(placement.facing());
            var size = placement.model().size();
            var corner = new BlockPos(bounds.minX(), placement.y(), bounds.minZ());
            var origin = StructureTemplate.getZeroPositionWithTransform(corner, Mirror.NONE, rotation, size.width(), size.depth());
            for (var block : catalog.templates.get(placement.model())) {
                var pos = StructureTemplate.transform(block.pos(), Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
                chunk(pos.getX(), pos.getZ()).blocks.add(new StructureTemplate.StructureBlockInfo(pos, block.state().rotate(rotation), null));
            }
        }
    }

    private ChunkCover chunk(int x, int z) {
        return chunks.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), unused -> new ChunkCover());
    }

    void paint(LevelChunk chunk) {
        var cover = chunks.get(chunk.getPos().toLong());
        if (cover == null) return;
        for (var base : cover.foundations) {
            if (base.ground < base.floor) {
                var crust = chunk.getBlockState(new BlockPos(base.x, base.ground, base.z));
                ArenaSurface.set(chunk, base.x, base.floor, base.z, crust);
            }
            // Clear the small patch of grass, roots or snow layers before placing the template on its ground.
            ArenaSurface.set(chunk, base.x, base.floor + 1, base.z, Blocks.AIR.defaultBlockState());
        }
        for (var block : cover.blocks) {
            var pos = block.pos();
            ArenaSurface.set(chunk, pos.getX(), pos.getY(), pos.getZ(), block.state());
        }
    }
}
