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

record RaidMap(byte[] terrain, List<RaidMap.Site> sites) implements CustomPacketPayload {
    static final Type<RaidMap> TYPE = new Type<>(Craftov.id("raid_map"));
    static final StreamCodec<FriendlyByteBuf, RaidMap> CODEC = StreamCodec.ofMember(RaidMap::write, RaidMap::read);
    static final RaidMap EMPTY = new RaidMap(new byte[0], List.of());
    static final int BLOCKS_PER_PIXEL = 2;
    static final int SIZE = RaidLayout.EDGE / BLOCKS_PER_PIXEL;
    static final int LAND_SHADES = 7;
    static final int WATER = LAND_SHADES * 3;
    static final int ROAD = WATER + 1;
    static final int BRIDGE = ROAD + 1;

    enum Kind {
        BUILDING, DEPLOYMENT, ARMORY, WEST_EXIT, EAST_EXIT,
        SERVICE_ROW, MOTOR_POOL, ALLOTMENTS, DISTRIBUTION, RAIL_TERMINAL, TANK_FARM, SECURITY_YARD, UTILITIES;

        boolean extraction() {
            return this == WEST_EXIT || this == EAST_EXIT;
        }

        boolean landmark() {
            return extraction() || this == ARMORY || this == DEPLOYMENT;
        }
    }

    record Site(Kind kind, RaidLayout.Rect bounds, RaidLayout.Point anchor) {}

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional()
                .playToClient(TYPE, CODEC, (map, context) -> RaidMapClient.receive(map))
                .playToClient(RaidMapPlayers.TYPE, RaidMapPlayers.CODEC, (players, context) -> RaidMapClient.receive(players));
    }

    void sendTo(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
    }

    static RaidMap create(RaidLayout.Layout layout, List<ArenaWorld.Exit> exits) {
        var raster = new byte[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                raster[z * SIZE + x] = tile(layout.terrain(), x * BLOCKS_PER_PIXEL, z * BLOCKS_PER_PIXEL);
            }
        }

        var sites = new ArrayList<Site>();
        for (var building : layout.buildings()) {
            var bounds = building.bounds();
            var kind = switch (building.role()) {
                case START -> Kind.DEPLOYMENT;
                case HIGH -> Kind.ARMORY;
                default -> Kind.BUILDING;
            };
            var anchor = center(bounds);
            if (building.role() == RaidLayout.Role.EXIT) {
                var lever = exits.stream().map(ArenaWorld.Exit::lever)
                        .filter(pos -> bounds.contains(pos.getX(), pos.getZ())).findFirst().orElseThrow();
                anchor = new RaidLayout.Point(lever.getX(), lever.getZ());
                kind = lever.getX() < RaidLayout.EDGE / 2 ? Kind.WEST_EXIT : Kind.EAST_EXIT;
            }
            sites.add(new Site(kind, bounds, anchor));
        }
        for (var parcel : layout.parcels()) {
            sites.add(new Site(Kind.valueOf(parcel.kind().name()), parcel.bounds(), center(parcel.bounds())));
        }
        return new RaidMap(raster, List.copyOf(sites));
    }

    private static RaidLayout.Point center(RaidLayout.Rect rect) {
        return new RaidLayout.Point((rect.minX() + rect.maxX()) / 2, (rect.minZ() + rect.maxZ()) / 2);
    }

    private static byte tile(RaidTerrain terrain, int x, int z) {
        boolean road = false;
        int ground = 0;
        // Retain narrow trails and bridge decks when several blocks share a pixel.
        for (int dz = 0; dz < BLOCKS_PER_PIXEL; dz++) {
            for (int dx = 0; dx < BLOCKS_PER_PIXEL; dx++) {
                if (terrain.bridge(x + dx, z + dz)) return BRIDGE;
                road |= terrain.road(x + dx, z + dz);
                ground += terrain.ground(x + dx, z + dz);
            }
        }
        if (road) return ROAD;
        ground /= BLOCKS_PER_PIXEL * BLOCKS_PER_PIXEL;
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
        buffer.writeVarInt(sites.size());
        for (var site : sites) {
            buffer.writeEnum(site.kind);
            buffer.writeShort(site.bounds.minX());
            buffer.writeShort(site.bounds.minZ());
            buffer.writeShort(site.bounds.maxX());
            buffer.writeShort(site.bounds.maxZ());
            buffer.writeShort(site.anchor.x());
            buffer.writeShort(site.anchor.z());
        }
    }

    private static RaidMap read(FriendlyByteBuf buffer) {
        var terrain = buffer.readByteArray(SIZE * SIZE);
        if (terrain.length == 0) return EMPTY;
        if (terrain.length != SIZE * SIZE) throw new DecoderException("Invalid Craftov map dimensions");
        int count = buffer.readVarInt();
        if (count < 0 || count > 64) throw new DecoderException("Invalid Craftov map site count");
        var sites = new ArrayList<Site>(count);
        for (int index = 0; index < count; index++) {
            var kind = buffer.readEnum(Kind.class);
            var bounds = new RaidLayout.Rect(buffer.readUnsignedShort(), buffer.readUnsignedShort(),
                    buffer.readUnsignedShort(), buffer.readUnsignedShort());
            var anchor = new RaidLayout.Point(buffer.readUnsignedShort(), buffer.readUnsignedShort());
            sites.add(new Site(kind, bounds, anchor));
        }
        return new RaidMap(terrain, List.copyOf(sites));
    }
}
