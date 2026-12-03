package dev.craftov;

import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class ContainerAmmoReturn {
    private static final ThreadLocal<ContainerAmmoReturn> ACTIVE = new ThreadLocal<>();

    private final ServerPlayer player;
    private final List<Slot> slots;
    private final IItemHandler boxes;

    private ContainerAmmoReturn(ServerPlayer player, List<Slot> slots) {
        this.player = player;
        this.slots = slots;
        var boxStacks = NonNullList.<ItemStack>create();
        for (var slot : slots) {
            var stack = slot.getItem();
            if (stack.getItem() instanceof IAmmoBox && slot.mayPlace(stack)) boxStacks.add(stack);
        }
        // TaCZ fills ammo boxes through their live stacks. The gun's slot marks the shared container dirty.
        boxes = new ItemStackHandler(boxStacks);
    }

    static int unload(ServerPlayer player, AbstractContainerMenu menu, Slot source, ItemStack stack, AbstractGunItem gun) {
        var slots = menu.slots.stream()
                .filter(slot -> slot != source && slot.isSameInventory(source)
                        && slot.isActive() && !slot.isFake() && slot.mayPickup(player))
                .toList();
        // Only this call to TaCZ should route ammo to the open container.
        var previous = ACTIVE.get();
        ACTIVE.set(new ContainerAmmoReturn(player, slots));
        try {
            return gun.unloadAmmo(stack, player, true, -1);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static IItemHandler boxesFor(Entity shooter) {
        var destination = ACTIVE.get();
        return destination != null && destination.player == shooter ? destination.boxes : null;
    }

    public static boolean returnToContainer(Player player, ItemStack ammo) {
        var destination = ACTIVE.get();
        if (destination == null || destination.player != player) return false;
        var remainder = destination.insert(ammo, false);
        remainder = destination.insert(remainder, true);
        if (!remainder.isEmpty()) {
            var drop = new ItemEntity(player.level(), player.getX(), player.getY() + 0.25, player.getZ(), remainder);
            drop.setDefaultPickUpDelay();
            drop.setDeltaMovement(Vec3.ZERO);
            player.level().addFreshEntity(drop);
        }
        return true;
    }

    private ItemStack insert(ItemStack ammo, boolean emptySlots) {
        for (var slot : slots) {
            if (ammo.isEmpty()) break;
            var existing = slot.getItem();
            if (existing.isEmpty() == emptySlots && existing.getCount() < slot.getMaxStackSize(ammo)) {
                ammo = slot.safeInsert(ammo);
            }
        }
        return ammo;
    }
}
