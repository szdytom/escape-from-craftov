package dev.craftov;

import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.storage.SerializableStorage;
import com.refinedmods.refinedstorage.common.api.storage.StorageContainerItem;
import com.refinedmods.refinedstorage.common.api.storage.StorageContainerItemHelper;
import com.refinedmods.refinedstorage.common.api.storage.StorageInfo;
import com.refinedmods.refinedstorage.common.api.storage.StorageRepository;
import com.refinedmods.refinedstorage.common.content.DataComponents;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

final class StorageDisk extends Item implements StorageContainerItem {
    static final int SMALL_SLOTS = 27;
    static final int LARGE_SLOTS = 54;
    static final ResourceLocation SMALL = Craftov.id("27_slot_storage_disk");
    static final ResourceLocation LARGE = Craftov.id("54_slot_storage_disk");
    static final ResourceLocation NATIVE = ResourceLocation.fromNamespaceAndPath("refinedstorage", "1k_storage_disk");
    private final long capacity;
    private final StorageContainerItemHelper helper = RefinedStorageApi.INSTANCE.getStorageContainerItemHelper();

    StorageDisk(int capacity, Rarity rarity) {
        super(new Properties().stacksTo(1).fireResistant().rarity(rarity));
        this.capacity = capacity;
    }

    @Override
    public Optional<SerializableStorage> resolve(StorageRepository repository, ItemStack stack) {
        // A player can insert a disk straight from their cursor before its first inventory tick.
        if (!stack.has(diskId())) {
            UUID id = UUID.randomUUID();
            repository.set(id, createStorage(repository));
            stack.set(diskId(), id);
        }
        return helper.resolveStorage(repository, stack);
    }

    @Override
    public Optional<StorageInfo> getInfo(StorageRepository repository, ItemStack stack) {
        return helper.getInfo(repository, stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        helper.loadStorageIfNecessary(stack, level, entity, this::createStorage);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var repository = RefinedStorageApi.INSTANCE.getClientStorageRepository();
        long used = getInfo(repository, stack).map(StorageInfo::stored).orElse(0L);
        tooltip.add(Component.translatable("tooltip.craftov.storage_disk_slots", used, capacity));
    }

    long capacity() {
        return capacity;
    }

    private SerializableStorage createStorage(StorageRepository repository) {
        return StackDiskStorage.TYPE.create(capacity, repository::markAsChanged);
    }

    static boolean isDisk(ItemStack stack) {
        return stack.getItem() instanceof StorageContainerItem;
    }

    static boolean emptyForSubmission(ServerLevel level, ItemStack stack) {
        UUID id = stack.get(diskId());
        if (id == null) return true;
        var repository = RefinedStorageApi.INSTANCE.getStorageRepository(level);
        return repository.get(id).filter(storage -> storage.getStored() == 0).isPresent();
    }

    static DataComponentType<UUID> diskId() {
        return DataComponents.INSTANCE.getStorageReference();
    }
}
