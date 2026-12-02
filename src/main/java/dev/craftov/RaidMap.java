package dev.craftov;

import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record RaidMap(byte[] terrain, List<RaidMap.Site> sites, RaidDestination destination) implements CustomPacketPayload {
    static final Type<RaidMap> TYPE = new Type<>(Craftov.id("raid_map"));
    static final StreamCodec<FriendlyByteBuf, RaidMap> CODEC = StreamCodec.ofMember(RaidMap::write, RaidMap::read);
    static final RaidMap EMPTY = new RaidMap(new byte[0], List.of(), RaidDestination.YARD);
    static final int BLOCKS_PER_PIXEL = 2;
    static final int SIZE = RaidLayout.EDGE / BLOCKS_PER_PIXEL;
    static final int LAND_SHADES = 7;
    static final int WATER = LAND_SHADES * 3;
    static final int ROAD = WATER + 1;
    static final int BRIDGE = ROAD + 1;
    static final int CINDER_LAND = BRIDGE + 1;
    static final int LAVA = CINDER_LAND + 5 * LAND_SHADES;
    static final int FORTRESS = LAVA + 1;

    enum Kind {
        BUILDING, DEPLOYMENT, ARMORY, WEST_EXIT, EAST_EXIT,
        SERVICE_ROW, MOTOR_POOL, ALLOTMENTS, DISTRIBUTION, RAIL_TERMINAL, TANK_FARM, SECURITY_YARD, UTILITIES,
        CITADEL, FORTRESS_BRIDGE, OBJECTIVE, FIELD_TRADER;

        boolean extraction() {
            return this == WEST_EXIT || this == EAST_EXIT;
        }

        boolean landmark() {
            return extraction() || highValue() || this == DEPLOYMENT || this == OBJECTIVE || this == FIELD_TRADER;
        }

        boolean highValue() {
            return this == ARMORY || this == CITADEL;
        }
    }

    record Site(Kind kind, RaidLayout.Rect bounds, RaidLayout.Point anchor, String name) {}

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").optional()
                .playToClient(TYPE, CODEC, (map, context) -> RaidMapClient.receive(map))
                .playToClient(RaidMapPlayers.TYPE, RaidMapPlayers.CODEC, (players, context) -> RaidMapClient.receive(players));
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
    }

    RaidMap withObjectives(List<Site> objectives) {
        var combined = new ArrayList<>(objectives);
        combined.addAll(sites);
        return new RaidMap(terrain, List.copyOf(combined), destination);
    }

    RaidMap withServiceBridge(RaidTerrain raidTerrain, ServiceBridge bridge) {
        var raster = terrain.clone();
        var gap = bridge.gap();
        var bounds = gap.bounds();
        var missingDeck = bridge.damaged() ? gap : null;
        for (int z = bounds.minZ() / BLOCKS_PER_PIXEL; z <= (bounds.maxZ() - 1) / BLOCKS_PER_PIXEL; z++) {
            for (int x = bounds.minX() / BLOCKS_PER_PIXEL; x <= (bounds.maxX() - 1) / BLOCKS_PER_PIXEL; x++) {
                raster[z * SIZE + x] = tile(raidTerrain, x * BLOCKS_PER_PIXEL, z * BLOCKS_PER_PIXEL, missingDeck);
            }
        }
        return new RaidMap(raster, sites, destination);
    }

    static RaidMap create(RaidLayout.Layout layout, List<ArenaWorld.Exit> exits, RaidDestination destination,
                          RaidConfig.District district) {
        var raster = new byte[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                raster[z * SIZE + x] = tile(layout.terrain(), x * BLOCKS_PER_PIXEL, z * BLOCKS_PER_PIXEL, null);
            }
        }

        var sites = new ArrayList<Site>();
        for (var building : layout.buildings()) {
            var bounds = building.bounds();
            var kind = switch (building.role()) {
                case START -> Kind.DEPLOYMENT;
                case HIGH -> destination == RaidDestination.CINDER ? Kind.CITADEL : Kind.ARMORY;
                default -> Kind.BUILDING;
            };
            var anchor = center(bounds);
            if (building.role() == RaidLayout.Role.EXIT) {
                var lever = exits.stream().map(ArenaWorld.Exit::lever)
                        .filter(pos -> bounds.contains(pos.getX(), pos.getZ())).findFirst().orElseThrow();
                anchor = new RaidLayout.Point(lever.getX(), lever.getZ());
                kind = lever.getX() < RaidLayout.EDGE / 2 ? Kind.WEST_EXIT : Kind.EAST_EXIT;
            }
            String name = "";
            if (destination == RaidDestination.CINDER && kind == Kind.BUILDING) {
                String path = district.modules().get(building.role()).get(building.variant()).structure().getPath();
                name = path.substring(path.lastIndexOf('/') + 1);
            }
            sites.add(new Site(kind, bounds, anchor, name));
        }
        for (var parcel : layout.parcels()) {
            sites.add(new Site(Kind.valueOf(parcel.kind().name()), parcel.bounds(), center(parcel.bounds()), ""));
        }
        for (var fortress : CinderBridge.in(layout)) {
            var bounds = fortress.bounds();
            sites.add(new Site(Kind.FORTRESS_BRIDGE, bounds, center(bounds), ""));
        }
        var camp = layout.traderCamp();
        if (camp != null) sites.add(new Site(Kind.FIELD_TRADER, camp.bounds(), camp.trader(), ""));
        return new RaidMap(raster, List.copyOf(sites), destination);
    }

    private static RaidLayout.Point center(RaidLayout.Rect rect) {
        return new RaidLayout.Point((rect.minX() + rect.maxX()) / 2, (rect.minZ() + rect.maxZ()) / 2);
    }

    private static byte tile(RaidTerrain terrain, int x, int z, ServiceBridge.Gap missingDeck) {
        boolean road = false;
        boolean bridge = false;
        int ground = 0;
        // Retain narrow trails and bridge decks when several blocks share a pixel.
        for (int dz = 0; dz < BLOCKS_PER_PIXEL; dz++) {
            for (int dx = 0; dx < BLOCKS_PER_PIXEL; dx++) {
                ground += terrain.ground(x + dx, z + dz);
                if (missingDeck != null && missingDeck.contains(x + dx, z + dz)) continue;
                if (terrain.bridge(x + dx, z + dz)) {
                    if (terrain.bridgeKind(x + dx, z + dz) == RaidLayout.RoadKind.FORTRESS_BRIDGE) return FORTRESS;
                    bridge = true;
                }
                road |= terrain.road(x + dx, z + dz);
            }
        }
        if (bridge) return BRIDGE;
        if (road) return ROAD;
        ground /= BLOCKS_PER_PIXEL * BLOCKS_PER_PIXEL;
        if (terrain.cinder()) {
            if (ground < RaidTerrain.WATER) return LAVA;
            int cover = switch (terrain.surface(x, z)) {
                case CRIMSON -> 1;
                case WARPED -> 2;
                case BASALT -> 3;
                case SOUL -> 4;
                default -> 0;
            };
            int shade = Math.min(LAND_SHADES - 1, (ground - RaidTerrain.WATER) / 7);
            return (byte) (CINDER_LAND + cover * LAND_SHADES + shade);
        }
        if (ground < RaidTerrain.WATER) return WATER;
        int region = x < terrain.river(z) ? 0 : x < terrain.ridge(z) ? 1 : 2;
        int shade = Math.min(LAND_SHADES - 1, (ground - RaidTerrain.WATER) / 7);
        return (byte) (region * LAND_SHADES + shade);
    }

    @Override
    public Type<RaidMap> type() {
        return TYPE;
    }

    boolean isEmpty() {
        return terrain.length == 0;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeByteArray(terrain);
        if (isEmpty()) return;
        buffer.writeEnum(destination);
        buffer.writeVarInt(sites.size());
        for (var site : sites) {
            buffer.writeEnum(site.kind);
            buffer.writeShort(site.bounds.minX());
            buffer.writeShort(site.bounds.minZ());
            buffer.writeShort(site.bounds.maxX());
            buffer.writeShort(site.bounds.maxZ());
            buffer.writeShort(site.anchor.x());
            buffer.writeShort(site.anchor.z());
            buffer.writeUtf(site.name);
        }
    }

    private static RaidMap read(FriendlyByteBuf buffer) {
        var terrain = buffer.readByteArray(SIZE * SIZE);
        if (terrain.length == 0) return EMPTY;
        if (terrain.length != SIZE * SIZE) throw new DecoderException("Invalid Craftov map dimensions");
        var destination = buffer.readEnum(RaidDestination.class);
        int count = buffer.readVarInt();
        if (count < 0 || count > 64) throw new DecoderException("Invalid Craftov map site count");
        var sites = new ArrayList<Site>(count);
        for (int index = 0; index < count; index++) {
            var kind = buffer.readEnum(Kind.class);
            var bounds = new RaidLayout.Rect(buffer.readUnsignedShort(), buffer.readUnsignedShort(),
                    buffer.readUnsignedShort(), buffer.readUnsignedShort());
            var anchor = new RaidLayout.Point(buffer.readUnsignedShort(), buffer.readUnsignedShort());
            sites.add(new Site(kind, bounds, anchor, buffer.readUtf()));
        }
        return new RaidMap(terrain, List.copyOf(sites), destination);
    }
}
