package dev.craftov;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.fml.loading.LoadingModList;

public final class RaidCoverCheck {
    private static final int SEEDS = 12;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        var yard = RaidLayoutCheck.loadFootprints();
        var cinder = RaidLayoutCheck.loadFootprints("cinder_layout");
        for (var destination : RaidDestination.values()) {
            var models = models(destination);
            int min = Integer.MAX_VALUE;
            int max = 0;
            var types = new HashSet<RaidCover.Model>();
            for (int i = 0; i < SEEDS; i++) {
                long seed = (i % 2 == 0 ? i : -i) * 0x9E3779B97F4A7C15L;
                var layout = switch (destination) {
                    case YARD -> RaidLayout.generate(seed, yard);
                    case CINDER -> CinderLayout.generate(seed, cinder);
                    case SNOW -> SnowLayout.generate(seed);
                };
                var placements = RaidCover.plan(destination, layout, seed, models);
                if (i == 0) require(placements.equals(RaidCover.plan(destination, layout, seed, models)), "Unstable seed");
                for (var place : placements) {
                    checkPlacement(layout, place);
                    types.add(place.model());
                }
                if (destination == RaidDestination.SNOW) {
                    int[] districts = new int[3];
                    for (var place : placements) {
                        var bounds = place.bounds();
                        int x = (bounds.minX() + bounds.maxX()) / 2;
                        int z = (bounds.minZ() + bounds.maxZ()) / 2;
                        districts[layout.snow().region(x, z)]++;
                    }
                    require(districts[0] >= 90 && districts[1] >= 115 && districts[2] >= 75,
                            "Missing Frostfield cover in one or more regions");
                }
                var occupied = new HashSet<RaidLayout.Point>();
                for (var place : placements) {
                    var bounds = place.bounds();
                    for (int z = bounds.minZ(); z < bounds.maxZ(); z++) {
                        for (int x = bounds.minX(); x < bounds.maxX(); x++) {
                            require(occupied.add(new RaidLayout.Point(x, z)), "Cover footprints overlap");
                        }
                    }
                }
                min = Math.min(min, placements.size());
                max = Math.max(max, placements.size());
            }
            int low = switch (destination) { case YARD -> 150; case CINDER -> 130; case SNOW -> 280; };
            int high = switch (destination) { case YARD -> 190; case CINDER -> 170; case SNOW -> 295; };
            require(min >= low && max <= high, destination + " placement range " + min + "–" + max);
            require(types.size() == 12, destination + " did not use all twelve templates");
            System.out.printf("%s: %d seeds, %d–%d field cover placements per seed, clear road buffers.%n",
                    destination, SEEDS, min, max);
        }
    }

    private static List<RaidCover.Model> models(RaidDestination destination) throws Exception {
        String map = destination.dimension.location().getPath();
        var source = Path.of("tools", "cover_templates", map);
        var models = new ArrayList<RaidCover.Model>();
        try (var files = Files.walk(source)) {
            for (var template : files.filter(file -> file.toString().endsWith(".nbt")).sorted().toList()) {
                String resource = "cover/" + map + "/" + source.relativize(template).toString().replace('\\', '/');
                try (var stream = RaidCoverCheck.class.getResourceAsStream("/data/craftov/structure/" + resource)) {
                    require(stream != null, "Resource not packaged: " + resource);
                    var nbt = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
                    var size = nbt.getList("size", Tag.TAG_INT);
                    var footprint = new RaidLayout.Footprint(size.getInt(0), size.getInt(2));
                    checkBlocks(nbt, footprint, resource);
                    var id = Craftov.id(resource.substring(0, resource.length() - 4));
                    models.add(new RaidCover.Model(id, footprint, resource.contains("/natural/")));
                }
            }
        }
        require(models.size() == 12, "Expected twelve templates for " + map);
        return List.copyOf(models);
    }

    private static void checkBlocks(CompoundTag template, RaidLayout.Footprint size, String resource) {
        var palette = template.getList("palette", Tag.TAG_COMPOUND);
        var states = new boolean[2][size.width()][size.depth()];
        for (Tag tag : template.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) tag;
            var position = block.getList("pos", Tag.TAG_INT);
            var local = new BlockPos(position.getInt(0), position.getInt(1), position.getInt(2));
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(block.getInt("state")));
            require(!state.isAir() && !state.hasBlockEntity(), "Unsuitable state in " + resource);
            int y = local.getY();
            if (y == 1 || y == 2) {
                var collision = state.getCollisionShape(EmptyBlockGetter.INSTANCE, local);
                var required = y == 1 ? Shapes.block() : Shapes.box(0, 0, 0, 1, 0.5, 1);
                states[y - 1][local.getX()][local.getZ()] = !Shapes.joinIsNotEmpty(required, collision, BooleanOp.ONLY_FIRST);
            }
            for (var facing : RaidLayout.Facing.values()) {
                var rotation = ArenaWorld.rotation(facing);
                var origin = StructureTemplate.getZeroPositionWithTransform(BlockPos.ZERO, Mirror.NONE, rotation, size.width(), size.depth());
                var pos = StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
                int width = facing.dx == 0 ? size.width() : size.depth();
                int depth = facing.dx == 0 ? size.depth() : size.width();
                require(pos.getX() >= 0 && pos.getX() < width && pos.getZ() >= 0 && pos.getZ() < depth,
                        "Rotated block outside footprint: " + resource);
            }
        }
        for (int x = 0; x < size.width(); x++) {
            for (int z = 0; z < size.depth(); z++) {
                if (solid(states, x, z) && (x + 1 < size.width() && solid(states, x + 1, z)
                        || z + 1 < size.depth() && solid(states, x, z + 1))) return;
            }
        }
        throw new AssertionError("No two adjacent 1.5-block-high solid columns in " + resource);
    }

    private static boolean solid(boolean[][][] states, int x, int z) {
        return states[0][x][z] && states[1][x][z];
    }

    private static void checkPlacement(RaidLayout.Layout layout, RaidCover.Placement place) {
        var checked = place.bounds().expand(RaidCover.ROAD_BUFFER);
        for (int z = checked.minZ(); z < checked.maxZ(); z++) {
            for (int x = checked.minX(); x < checked.maxX(); x++) {
                boolean road = layout.snow() == null ? layout.terrain().road(x, z) : layout.snow().road(x, z);
                if (road) throw new AssertionError("Cover approaches or blocks a road: " + place);
                if (!place.bounds().contains(x, z)) continue;
                var snow = layout.snow();
                if (snow != null) {
                    require(snow.ridgeHeight(x, z) == 0 && snow.apron(x, z) == 0 && snow.waterfront(x, z) == 0,
                            "Cover overlaps a Frostfield ridge or facility ground: " + place);
                }
                int ground = layout.walkingFloor(x, z);
                require(place.y() >= ground && place.y() - ground <= 1, "Unsupported cover foundation: " + place);
            }
        }
        for (var crossing : layout.crossings()) {
            require(!place.bounds().overlaps(RaidLayout.Rect.between(crossing.west(), crossing.east()).expand(16)), "Blocked bridge");
        }
    }

    private static void require(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }
}
