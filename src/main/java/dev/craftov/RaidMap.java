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

record RaidMap(byte[] terrain, byte[] elevations, List<RaidMap.Site> sites, RaidDestination destination)
        implements CustomPacketPayload {
    static final Type<RaidMap> TYPE = new Type<>(Craftov.id("raid_map_v2"));
    static final StreamCodec<FriendlyByteBuf, RaidMap> CODEC =
            StreamCodec.of((buffer, map) -> map.write(buffer, true), buffer -> read(buffer, true));
    private static final byte[] NO_ELEVATIONS = new byte[0];
    static final RaidMap EMPTY = new RaidMap(new byte[0], NO_ELEVATIONS, List.of(), RaidDestination.YARD);
    static final int BLOCKS_PER_PIXEL = 2;
    static final int SIZE = RaidLayout.EDGE / BLOCKS_PER_PIXEL;
    static final int LAND_SHADES = 7;
    static final int WATER = LAND_SHADES * 3;
    static final int ROAD = WATER + 1;
    static final int BRIDGE = ROAD + 1;
    static final int CINDER_LAND = BRIDGE + 1;
    static final int LAVA = CINDER_LAND + 5 * LAND_SHADES;
    static final int FORTRESS = LAVA + 1;
    static final int SNOW = FORTRESS + 1;
    static final int SNOW_HIGH = SNOW + 1;
    static final int ICE = SNOW_HIGH + 1;
    static final int SNOW_ROAD = ICE + 1;
    static final int SNOW_WALL = SNOW_ROAD + 1;
    static final int TRAIL = SNOW_WALL + 1;
    static final int YARD_FOREST = TRAIL + 1;
    static final int YARD_ROCK = YARD_FOREST + 3;

    record Legacy(RaidMap map) implements CustomPacketPayload {
        static final Type<Legacy> TYPE = new Type<>(Craftov.id("raid_map"));
        static final StreamCodec<FriendlyByteBuf, Legacy> CODEC =
                StreamCodec.of((buffer, legacy) -> legacy.map.write(buffer, false), buffer -> new Legacy(read(buffer, false)));

        @Override
        public Type<Legacy> type() {
            return TYPE;
        }
    }

    enum Kind {
        BUILDING, DEPLOYMENT, ARMORY, WEST_EXIT, EAST_EXIT,
        SERVICE_ROW, MOTOR_POOL, ALLOTMENTS, DISTRIBUTION, RAIL_TERMINAL, TANK_FARM, SECURITY_YARD, UTILITIES,
        CITADEL, FORTRESS_BRIDGE, OBJECTIVE, FIELD_TRADER, LAB, METRO, FROZEN_LAKE, SNOW_PEAK;

        boolean extraction() {
            return this == WEST_EXIT || this == EAST_EXIT;
        }

        boolean landmark() {
            return extraction() || highValue() || this == DEPLOYMENT || this == OBJECTIVE || this == FIELD_TRADER
                    || this == METRO || this == FROZEN_LAKE || this == SNOW_PEAK;
        }

        boolean highValue() {
            return this == ARMORY || this == CITADEL || this == LAB;
        }
    }

    record Site(Kind kind, RaidLayout.Rect bounds, RaidLayout.Point anchor, String name) {}

    static void register(RegisterPayloadHandlersEvent event, RaidServer game) {
        event.registrar("4").optional()
                .playToClient(TYPE, CODEC, (map, context) -> RaidMapClient.receive(map))
                .playToClient(Legacy.TYPE, Legacy.CODEC, (legacy, context) -> RaidMapClient.receive(legacy.map()))
                .playToClient(RaidMapPlayers.TYPE, RaidMapPlayers.CODEC, (players, context) -> RaidMapClient.receive(players))
                .playToClient(RaidMapPlayers.Legacy.TYPE, RaidMapPlayers.Legacy.CODEC,
                        (legacy, context) -> RaidMapClient.receive(legacy.players()))
                .playToServer(RaidTotem.Hold.TYPE, RaidTotem.Hold.CODEC, (hold, context) -> {
                    if (context.player() instanceof ServerPlayer player) game.holdTotem(player, hold.held());
                });
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
        else if (player.connection.hasChannel(Legacy.TYPE)) PacketDistributor.sendToPlayer(player, new Legacy(this));
    }

    RaidMap withObjectives(List<Site> objectives) {
        var combined = new ArrayList<>(objectives);
        combined.addAll(sites);
        return new RaidMap(terrain, elevations, List.copyOf(combined), destination);
    }

    RaidMap withServiceBridge(RaidTerrain raidTerrain, ServiceBridge bridge) {
        var raster = terrain.clone();
        var gap = bridge.gap();
        var bounds = gap.bounds();
        var missingDeck = bridge.damaged() ? gap : null;
        for (int z = bounds.minZ() / BLOCKS_PER_PIXEL; z <= (bounds.maxZ() - 1) / BLOCKS_PER_PIXEL; z++) {
            for (int x = bounds.minX() / BLOCKS_PER_PIXEL; x <= (bounds.maxX() - 1) / BLOCKS_PER_PIXEL; x++) {
                int index = z * SIZE + x;
                raster[index] = tile(raidTerrain, x * BLOCKS_PER_PIXEL, z * BLOCKS_PER_PIXEL,
                        Byte.toUnsignedInt(elevations[index]), missingDeck);
            }
        }
        return new RaidMap(raster, elevations, sites, destination);
    }

    static RaidMap create(RaidLayout.Layout layout, List<ArenaWorld.Exit> exits, RaidDestination destination,
                          RaidConfig.District district) {
        if (destination == RaidDestination.SNOW) return snow(layout.snow(), exits);
        var raster = new byte[SIZE * SIZE];
        var elevations = new byte[raster.length];
        var terrain = layout.terrain();
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int xx = x * BLOCKS_PER_PIXEL;
                int zz = z * BLOCKS_PER_PIXEL;
                int height = averageGround(terrain, xx, zz);
                int index = z * SIZE + x;
                elevations[index] = (byte) height;
                raster[index] = tile(terrain, xx, zz, height, null);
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
        return new RaidMap(raster, elevations, List.copyOf(sites), destination);
    }

    private static RaidMap snow(SnowLayout snow, List<ArenaWorld.Exit> exits) {
        int size = SnowLayout.EDGE / BLOCKS_PER_PIXEL;
        var raster = new byte[size * size];
        var elevations = new byte[raster.length];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int xx = x * BLOCKS_PER_PIXEL;
                int zz = z * BLOCKS_PER_PIXEL;
                boolean road = snow.road(xx, zz) || snow.road(xx + 1, zz)
                        || snow.road(xx, zz + 1) || snow.road(xx + 1, zz + 1);
                int wall = snow.wall(xx, zz);
                int index = z * size + x;
                raster[index] = (byte) (wall != 0 && wall != SnowRings.PORTAL ? SNOW_WALL
                        : road ? SNOW_ROAD : snow.peak(xx, zz) ? SNOW_HIGH
                        : snow.lake(xx, zz) ? ICE : SNOW);
                elevations[index] = (byte) snow.ground(xx, zz);
            }
        }
        var sites = new ArrayList<Site>();
        var start = snow.deployment.bounds();
        sites.add(new Site(Kind.DEPLOYMENT, start, center(start), ""));
        for (int index = 0; index < exits.size(); index++) {
            var area = snow.extractions.get(index).bounds();
            var lever = exits.get(index).lever();
            sites.add(new Site(index == 0 ? Kind.WEST_EXIT : Kind.EAST_EXIT, area,
                    new RaidLayout.Point(lever.getX(), lever.getZ()), ""));
        }
        sites.add(new Site(Kind.LAB, snow.labBounds, snow.lab, ""));
        for (var module : java.util.stream.Stream.concat(snow.outposts.stream(), snow.service.stream()).toList()) {
            sites.add(new Site(Kind.BUILDING, module.bounds(), center(module.bounds()),
                    snow.siteName(module)));
        }
        String[] stationNames = {"snow_lake_station", "snow_field_station", "snow_lab_station"};
        for (int index = 0; index < snow.stations.size(); index++) {
            var area = snow.stations.get(index).headhouse().bounds();
            sites.add(new Site(Kind.METRO, area, center(area), stationNames[index]));
        }
        var lake = snow.lakeCenter();
        sites.add(new Site(Kind.FROZEN_LAKE, RaidLayout.Rect.between(lake, lake), lake, ""));
        var paddock = snow.iceTrack.entrance();
        sites.add(new Site(Kind.BUILDING, paddock, center(paddock), "snow_ice_track"));
        for (var peak : snow.peaks) {
            sites.add(new Site(Kind.SNOW_PEAK, RaidLayout.Rect.between(peak.center(), peak.center()),
                    peak.center(), ""));
        }
        return new RaidMap(raster, elevations, List.copyOf(sites), RaidDestination.SNOW);
    }

    int size() { return destination.edge / BLOCKS_PER_PIXEL; }

    private static RaidLayout.Point center(RaidLayout.Rect rect) {
        return new RaidLayout.Point((rect.minX() + rect.maxX()) / 2, (rect.minZ() + rect.maxZ()) / 2);
    }

    private static int averageGround(RaidTerrain terrain, int x, int z) {
        int ground = 0;
        for (int dz = 0; dz < BLOCKS_PER_PIXEL; dz++) {
            for (int dx = 0; dx < BLOCKS_PER_PIXEL; dx++) {
                ground += terrain.ground(x + dx, z + dz);
            }
        }
        return ground / (BLOCKS_PER_PIXEL * BLOCKS_PER_PIXEL);
    }

    private static byte tile(RaidTerrain terrain, int x, int z, int ground, ServiceBridge.Gap missingDeck) {
        int route = 0;
        // Retain narrow trails and bridge decks when several blocks share a pixel.
        for (int dz = 0; dz < BLOCKS_PER_PIXEL; dz++) {
            for (int dx = 0; dx < BLOCKS_PER_PIXEL; dx++) {
                if (missingDeck != null && missingDeck.contains(x + dx, z + dz)) continue;
                var kind = terrain.roadKind(x + dx, z + dz);
                if (kind != null) route = Math.max(route, switch (kind) {
                    case TRAIL, TRACK, DRIVE -> 1;
                    case PAVED, HIGHWAY -> 2;
                    case FOOTBRIDGE, SERVICE_BRIDGE, HIGHWAY_BRIDGE -> 3;
                    case FORTRESS_BRIDGE -> 4;
                });
            }
        }
        if (route != 0) return (byte) switch (route) {
            case 1 -> TRAIL;
            case 2 -> ROAD;
            case 3 -> BRIDGE;
            default -> FORTRESS;
        };
        if (terrain.cinder()) {
            if (ground < RaidTerrain.WATER) return LAVA;
            int cover = switch (terrain.surface(x, z)) {
                case CRIMSON -> 1;
                case WARPED -> 2;
                case BASALT -> 3;
                case SOUL -> 4;
                default -> 0;
            };
            return (byte) (CINDER_LAND + cover * LAND_SHADES + shade(ground));
        }
        if (ground < RaidTerrain.WATER) return WATER;
        int region = x < terrain.river(z) ? 0 : x < terrain.ridge(z) ? 1 : 2;
        return (byte) switch (terrain.surface(x, z)) {
            case FOREST -> YARD_FOREST + region;
            case ROCK, GRAVEL, SILT -> YARD_ROCK + region;
            default -> region * LAND_SHADES + shade(ground);
        };
    }

    private static int shade(int ground) {
        return Math.min(LAND_SHADES - 1, (ground - RaidTerrain.WATER) / 7);
    }

    @Override
    public Type<RaidMap> type() {
        return TYPE;
    }

    boolean isEmpty() {
        return terrain.length == 0;
    }

    private void write(FriendlyByteBuf buffer, boolean relief) {
        buffer.writeByteArray(relief ? terrain : legacyTerrain());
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
        if (relief) buffer.writeByteArray(elevations);
    }

    private byte[] legacyTerrain() {
        if (elevations.length == 0) return terrain;
        var legacy = terrain.clone();
        for (int i = 0; i < legacy.length; i++) {
            int tile = Byte.toUnsignedInt(legacy[i]);
            if (tile == TRAIL) legacy[i] = ROAD;
            if (tile >= YARD_FOREST) {
                int region = tile >= YARD_ROCK ? tile - YARD_ROCK : tile - YARD_FOREST;
                legacy[i] = (byte) (region * LAND_SHADES + shade(Byte.toUnsignedInt(elevations[i])));
            }
        }
        return legacy;
    }

    private static RaidMap read(FriendlyByteBuf buffer, boolean relief) {
        var terrain = buffer.readByteArray(SnowLayout.EDGE * SnowLayout.EDGE / (BLOCKS_PER_PIXEL * BLOCKS_PER_PIXEL));
        if (terrain.length == 0) return EMPTY;
        var destination = buffer.readEnum(RaidDestination.class);
        int size = destination.edge / BLOCKS_PER_PIXEL;
        if (terrain.length != size * size) throw new DecoderException("Invalid Craftov map dimensions");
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
        var elevations = relief ? buffer.readByteArray(terrain.length) : NO_ELEVATIONS;
        if (relief && elevations.length != terrain.length) throw new DecoderException("Invalid Craftov map elevations");
        return new RaidMap(terrain, elevations, List.copyOf(sites), destination);
    }
}
