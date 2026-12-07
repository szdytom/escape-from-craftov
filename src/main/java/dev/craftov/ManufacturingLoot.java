package dev.craftov;

import static dev.craftov.Manufacturing.Source;

import dev.searchablecrates.SearchableCrates;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

final class ManufacturingLoot {
    record Supplies(List<ItemStack> reserved, Component title) {}

    private static final Map<RaidDevelopments.Kind, RaidDevelopments.Kind> PARCEL_FALLBACKS = Map.of(
            RaidDevelopments.Kind.MOTOR_POOL, RaidDevelopments.Kind.SERVICE_ROW,
            RaidDevelopments.Kind.ALLOTMENTS, RaidDevelopments.Kind.SERVICE_ROW,
            RaidDevelopments.Kind.TANK_FARM, RaidDevelopments.Kind.DISTRIBUTION,
            RaidDevelopments.Kind.UTILITIES, RaidDevelopments.Kind.SECURITY_YARD);

    private final List<Manufacturing.Recipe> recipes;
    private final List<Manufacturing.Recipe> archiveRecipes;
    private final RaidDestination destination;
    private final Set<String> pendingObjectives;
    private final Random random;
    private final EnumMap<Source, Source> parcelSources = new EnumMap<>(Source.class);
    private final EnumSet<Source> visited = EnumSet.noneOf(Source.class);
    private final List<RaidMap.Site> markers = new ArrayList<>();
    private boolean randomBookPlaced;

    ManufacturingLoot(Manufacturing manufacturing, TeamData team, RaidDestination destination,
                      RaidLayout.Layout layout, long seed, Set<String> pendingObjectives) {
        var allRecipes = manufacturing.recipes();
        recipes = allRecipes.stream()
                .filter(recipe -> recipe.available(team) && !team.learnedRecipes.contains(recipe.id()))
                .filter(recipe -> recipe.source().destination == destination
                        || recipe.random() && recipe.source() == Source.BASE).toList();
        archiveRecipes = archiveRecipes(allRecipes, team);
        this.destination = destination;
        this.pendingObjectives = pendingObjectives;
        random = new Random(seed ^ 0xaefc7259c23d4637L);
        if (destination == RaidDestination.YARD) {
            for (var kind : RaidDevelopments.Kind.values()) {
                parcelSources.put(Source.valueOf(kind.name()), Source.valueOf(parcelDestination(layout, kind).name()));
            }
        }
    }

    static List<Manufacturing.Recipe> archiveRecipes(List<Manufacturing.Recipe> recipes, TeamData team) {
        return recipes.stream().filter(recipe -> recipe.source() == Source.ARCHIVES || recipe.source() == Source.ATTACHMENT_ARCHIVES)
                .filter(recipe -> recipe.available(team) && !recipe.learned(team)).toList();
    }

    List<Manufacturing.Recipe> archiveRecipes() {
        return archiveRecipes;
    }

    static Source building(RaidDestination destination, RaidLayout.Role role, RaidConfig.Module module) {
        if (role == RaidLayout.Role.HIGH) return destination == RaidDestination.YARD ? Source.ARMORY : Source.CITADEL;
        if (destination != RaidDestination.CINDER) return null;
        String path = module.structure().getPath();
        return switch (path.substring(path.lastIndexOf('/') + 1)) {
            case "ash_kilns" -> Source.ASH_KILNS;
            case "magma_foundry" -> Source.MAGMA_FOUNDRY;
            case "quartz_works" -> Source.QUARTZ_WORKS;
            case "obsidian_docks" -> Source.OBSIDIAN_DOCKS;
            case "iron_redoubt" -> Source.IRON_REDOUBT;
            default -> null;
        };
    }

    static Source parcel(RaidLayout.Layout layout, RaidDevelopments.Parcel parcel) {
        return designatedParcel(layout, parcel) ? Source.valueOf(parcel.kind().name()) : null;
    }

    static boolean designatedParcel(RaidLayout.Layout layout, RaidDevelopments.Parcel parcel) {
        var selected = layout.parcels().stream().filter(other -> other.kind() == parcel.kind())
                .min(Comparator.comparingInt((RaidDevelopments.Parcel other) -> other.gate().z())
                        .thenComparingInt(other -> other.gate().x())).orElseThrow();
        return selected.equals(parcel);
    }

    static RaidDevelopments.Kind parcelDestination(RaidLayout.Layout layout, RaidDevelopments.Kind kind) {
        var fallback = fallbackParcel(kind);
        if (fallback != null && layout.parcels().stream().noneMatch(parcel -> parcel.kind() == kind)) return fallback;
        return kind;
    }

    static RaidDevelopments.Kind fallbackParcel(RaidDevelopments.Kind kind) {
        return PARCEL_FALLBACKS.get(kind);
    }

    Supplies forCrate(Source source, RaidLayout.Role district, BlockState block, BlockPos pos) {
        var contents = new ArrayList<ItemStack>();
        Component title = null;
        if (source != null && visited.add(source)) {
            var manuscripts = recipes.stream()
                    .filter(recipe -> parcelSources.getOrDefault(recipe.source(), recipe.source()) == source).toList();
            for (var manuscript : manuscripts) {
                contents.add(manuscript.book());
                if (manuscript.objective() != null && pendingObjectives.contains(manuscript.objective())) {
                    var point = new RaidLayout.Point(pos.getX(), pos.getZ());
                    markers.add(new RaidMap.Site(RaidMap.Kind.OBJECTIVE, RaidLayout.Rect.between(point, point),
                            point, manuscript.objective()));
                }
            }
            if (!manuscripts.isEmpty()) title = source.cache();
            addSupplies(source, contents);
        }
        if (district != RaidLayout.Role.START && block.is(SearchableCrates.MATERIAL_CRATE.get())
                && !randomBookPlaced && random.nextInt(100) < 2) {
            var choices = recipes.stream().filter(Manufacturing.Recipe::random).toList();
            if (!choices.isEmpty()) {
                contents.add(choices.get(random.nextInt(choices.size())).book());
                randomBookPlaced = true;
            }
        }
        return new Supplies(contents, title);
    }

    private void addSupplies(Source source, List<ItemStack> contents) {
        if (destination == RaidDestination.YARD) {
            switch (source) {
                case ALLOTMENTS -> contents.add(new ItemStack(Items.GLISTERING_MELON_SLICE, 2));
                case MOTOR_POOL -> contents.add(new ItemStack(Items.GUNPOWDER, 2));
                case DISTRIBUTION -> contents.add(new ItemStack(Items.GLASS_BOTTLE, 3));
                case SECURITY_YARD, ARMORY -> contents.add(new ItemStack(Craftov.REFINED_ALLOY.get(), 1));
                default -> { }
            }
        } else {
            switch (source) {
                case MAGMA_FOUNDRY, ASH_KILNS -> contents.add(new ItemStack(Craftov.HEAT_CATALYST.get(), 1));
                case QUARTZ_WORKS -> contents.add(new ItemStack(Items.GLOWSTONE_DUST, 2));
                case OBSIDIAN_DOCKS -> contents.add(new ItemStack(Items.MAGMA_CREAM, 2));
                case IRON_REDOUBT -> contents.add(new ItemStack(Craftov.REFINED_ALLOY.get(), 2));
                default -> { }
            }
        }
    }

    List<RaidMap.Site> markers() {
        return List.copyOf(markers);
    }
}
