package dev.craftovlootbeams;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = LootBeams.ID, value = Dist.CLIENT)
final class LootBeamSound {
    private static final Set<ItemEntity> HEARD = Collections.newSetFromMap(new WeakHashMap<>());

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        HEARD.clear();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!LootBeamsConfig.SPEC.isLoaded() || !LootBeamsConfig.SOUND.get()) return;
        var client = Minecraft.getInstance();
        var level = client.level;
        var player = client.player;
        if (level == null || player == null || client.isPaused()) return;

        int range = Math.min(LootBeamsConfig.RANGE.get(), 8);
        ItemEntity nearest = null;
        double nearestDistance = range * range;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
                AABB.ofSize(player.position(), 2 * range, 2 * range, 2 * range), LootBeamRenderer::settled)) {
            double distance = player.distanceToSqr(item);
            var stack = item.getItem();
            if (distance > range * range || HEARD.contains(item) || stack.isEmpty()
                    || !LootBeamsConfig.shows(stack, stack.getRarity())) continue;
            HEARD.add(item);
            if (nearest == null || distance < nearestDistance) {
                nearest = item;
                nearestDistance = distance;
            }
        }
        if (nearest != null) {
            level.playLocalSound(nearest, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.5F, 1.1F);
        }
    }
}
