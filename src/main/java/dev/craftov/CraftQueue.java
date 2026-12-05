package dev.craftov;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class CraftQueue {
    static final int MAX_PENDING = 8;
    static final int MAX_ORDERS_PER_PLAYER = 16;
    private final EnumMap<Manufacturing.Station, List<Order>> orders = new EnumMap<>(Manufacturing.Station.class);

    record Order(UUID id, UUID owner, String playerName, ItemStack result, Component name, int count,
                 int batches, int ticksLeft) {
        Order tick() {
            return new Order(id, owner, playerName, result, name, count, batches, ticksLeft - 1);
        }
    }

    List<Order> orders(Manufacturing.Station station) {
        return orders.getOrDefault(station, List.of());
    }

    boolean hasRoom(Manufacturing.Station station, UUID player) {
        var queue = orders(station);
        return queue.stream().filter(order -> order.owner().equals(player)).count() < MAX_ORDERS_PER_PLAYER
                && queue.stream().filter(order -> order.ticksLeft() > 0).count() < MAX_PENDING;
    }

    void add(Manufacturing.Station station, Order order) {
        orders.computeIfAbsent(station, ignored -> new ArrayList<>()).add(order);
    }

    void claim(Manufacturing.Station station, Order order, int count) {
        var queue = orders(station);
        if (count == order.count()) {
            queue.remove(order);
        } else {
            queue.set(queue.indexOf(order), new Order(order.id(), order.owner(), order.playerName(),
                    order.result(), order.name(), order.count() - count, order.batches(), 0));
        }
    }

    boolean tick() {
        boolean changed = false;
        for (var queue : orders.values()) {
            for (int i = 0; i < queue.size(); i++) {
                if (queue.get(i).ticksLeft() == 0) continue;
                queue.set(i, queue.get(i).tick());
                changed = true;
                break;
            }
        }
        return changed;
    }

    ListTag save(HolderLookup.Provider registries) {
        var result = new ListTag();
        orders.forEach((station, queue) -> {
            for (var order : queue) {
                var tag = new CompoundTag();
                tag.putString("station", station.name());
                tag.putUUID("id", order.id());
                tag.putUUID("owner", order.owner());
                tag.putString("player", order.playerName());
                tag.put("result", order.result().save(registries));
                tag.putString("name", Component.Serializer.toJson(order.name(), registries));
                tag.putInt("count", order.count());
                tag.putInt("batches", order.batches());
                tag.putInt("ticks", order.ticksLeft());
                result.add(tag);
            }
        });
        return result;
    }

    void load(ListTag source, HolderLookup.Provider registries) {
        for (Tag entry : source) {
            var tag = (CompoundTag) entry;
            var station = Manufacturing.Station.valueOf(tag.getString("station"));
            var result = ItemStack.parse(registries, tag.get("result")).orElseThrow();
            var name = tag.contains("name") ? Component.Serializer.fromJson(tag.getString("name"), registries) : null;
            add(station, new Order(tag.getUUID("id"), tag.getUUID("owner"), tag.getString("player"), result,
                    name == null ? result.getHoverName() : name, tag.getInt("count"), tag.getInt("batches"), tag.getInt("ticks")));
        }
    }

    static int powderRequired(int batches, int fuel) {
        return Math.ceilDiv(Math.max(0, batches - fuel), Manufacturing.FUEL_BATCHES);
    }
}
