package dev.craftov;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.limited.LimitedStorage;
import com.refinedmods.refinedstorage.common.api.storage.SerializableStorage;
import com.refinedmods.refinedstorage.common.api.storage.StorageType;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.common.support.resource.ResourceCodecs;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class StackDiskStorage implements SerializableStorage, LimitedStorage {
    private static final Codec<Long> COUNT_CODEC = Codec.LONG.validate(count -> count > 0
            ? DataResult.success(count) : DataResult.error(() -> "Invalid item count: " + count));
    private static final Codec<Long> CAPACITY_CODEC = Codec.LONG.validate(capacity -> validCapacity(capacity)
            ? DataResult.success(capacity) : DataResult.error(() -> "Invalid stack disk capacity: " + capacity));

    private record Entry(ItemResource item, long count) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceCodecs.ITEM_CODEC.fieldOf("item").forGetter(Entry::item),
                COUNT_CODEC.fieldOf("count").forGetter(Entry::count)
        ).apply(instance, Entry::new));
    }

    static final StorageType TYPE = new StorageType() {
        @Override
        public SerializableStorage create(Long capacity, Runnable listener) {
            if (capacity == null || !validCapacity(capacity)) {
                throw new IllegalArgumentException("Invalid stack disk capacity: " + capacity);
            }
            return new StackDiskStorage(capacity, listener, List.of());
        }

        @Override
        public MapCodec<SerializableStorage> getMapCodec(Runnable listener) {
            return RecordCodecBuilder.<StackDiskStorage>mapCodec(instance -> instance.group(
                    CAPACITY_CODEC.fieldOf("slots").forGetter(StackDiskStorage::getCapacity),
                    Entry.CODEC.listOf().fieldOf("contents").forGetter(StackDiskStorage::entries)
            ).apply(instance, (slots, contents) -> new StackDiskStorage(slots, listener, contents)))
                    .xmap(storage -> storage, storage -> (StackDiskStorage) storage);
        }

        @Override
        public boolean isAllowed(ResourceKey resource) {
            return resource instanceof ItemResource item && !item.toItemStack().isEmpty();
        }

        @Override
        public long getDiskInterfaceTransferQuota(boolean stackUpgrade) {
            return stackUpgrade ? 64 : 1;
        }
    };

    private final long capacity;
    private final Runnable listener;
    private final Map<ItemResource, Long> contents = new LinkedHashMap<>();
    private long usedSlots;

    private static boolean validCapacity(long capacity) {
        return capacity == StorageDisk.SMALL_SLOTS || capacity == StorageDisk.LARGE_SLOTS;
    }

    private StackDiskStorage(long capacity, Runnable listener, List<Entry> entries) {
        this.capacity = capacity;
        this.listener = listener;
        for (var entry : entries) {
            if (!TYPE.isAllowed(entry.item()) || contents.putIfAbsent(entry.item(), entry.count()) != null) {
                throw new IllegalArgumentException("Invalid stack disk entry: " + entry.item());
            }
            usedSlots = Math.addExact(usedSlots, slots(entry.item(), entry.count()));
        }
    }

    static int stackSize(ItemResource item) {
        return item.toItemStack().getMaxStackSize();
    }

    static long slots(ItemResource item, long amount) {
        return Math.ceilDiv(amount, stackSize(item));
    }

    private List<Entry> entries() {
        return contents.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList();
    }

    @Override
    public Collection<ResourceAmount> getAll() {
        return contents.entrySet().stream().map(entry -> new ResourceAmount(entry.getKey(), entry.getValue())).toList();
    }

    @Override
    public long getStored() {
        return usedSlots;
    }

    @Override
    public long getCapacity() {
        return capacity;
    }

    @Override
    public StorageType getType() {
        return TYPE;
    }

    @Override
    public long insert(ResourceKey resource, long amount, Action action, Actor actor) {
        if (amount <= 0 || !TYPE.isAllowed(resource)) return 0;
        var item = (ItemResource) resource;
        long previous = contents.getOrDefault(item, 0L);
        int limit = stackSize(item);
        long partial = (limit - previous % limit) % limit;
        long available = partial + Math.max(0, capacity - usedSlots) * limit;
        long inserted = Math.min(amount, available);
        if (inserted > 0 && action == Action.EXECUTE) update(item, previous, previous + inserted);
        return inserted;
    }

    @Override
    public long extract(ResourceKey resource, long amount, Action action, Actor actor) {
        if (amount <= 0 || !(resource instanceof ItemResource item)) return 0;
        long previous = contents.getOrDefault(item, 0L);
        long extracted = Math.min(amount, previous);
        if (extracted > 0 && action == Action.EXECUTE) update(item, previous, previous - extracted);
        return extracted;
    }

    private void update(ItemResource item, long previous, long next) {
        if (next == 0) contents.remove(item);
        else contents.put(item, next);
        usedSlots += slots(item, next) - slots(item, previous);
        listener.run();
    }
}
