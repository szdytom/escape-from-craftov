package dev.craftov;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

final class ManufacturingBook extends Item {
    ManufacturingBook(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var book = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer && !Craftov.readManufacturingBook(serverPlayer, book)) {
            return InteractionResultHolder.fail(book);
        }
        return InteractionResultHolder.sidedSuccess(book, level.isClientSide());
    }
}
