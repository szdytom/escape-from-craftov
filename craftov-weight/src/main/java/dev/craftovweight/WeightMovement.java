package dev.craftovweight;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

public final class WeightMovement {
    private static final ResourceLocation SPEED = CraftovWeight.id("speed");
    private static final ResourceLocation SPEED_WITHOUT_SPRINT = CraftovWeight.id("speed_without_sprint");
    private static final ResourceLocation JUMP = CraftovWeight.id("jump");

    static boolean appliesTo(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    static void update(ServerPlayer player, WeightRules rules) {
        var stage = WeightRules.Stage.NORMAL;
        double exhaustion = 0;
        if (appliesTo(player)) {
            long carried = rules.carriedGrams(player);
            var thresholds = rules.thresholds(player);
            if (!CraftovWeight.isMovementExempt(player)) stage = thresholds.stage(carried);
            if (!CraftovWeight.isHungerExempt(player)) {
                exhaustion = rules.hungerExhaustionPerBlock() * Math.min(1, (double) carried / thresholds.immobile())
                        * player.getAttributeValue(WeightContent.LOAD_EXERTION);
            }
        }
        WeightHunger.update(player, exhaustion);
        var tier = rules.tier(stage);
        var movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
        setModifier(movement, SPEED, tier.sprint() ? tier.speed() - 1 : null);
        setModifier(movement, SPEED_WITHOUT_SPRINT, tier.sprint() ? null : tier.speed() - 1);
        setModifier(player.getAttribute(Attributes.JUMP_STRENGTH), JUMP, tier.jump() - 1);
        if (!tier.sprint() && player.isSprinting()) player.setSprinting(false);
        if (stage == WeightRules.Stage.IMMOBILE) {
            if (player.isPassenger()) player.stopRiding();
            if (player.isFallFlying()) player.stopFallFlying();
        }
    }

    private static void setModifier(AttributeInstance attribute, ResourceLocation id, Double amount) {
        var current = attribute.getModifier(id);
        // The no-sprint modifier also signals the sprint restriction when its speed penalty is zero.
        if (amount == null || (amount == 0 && !id.equals(SPEED_WITHOUT_SPRINT))) {
            if (current != null) attribute.removeModifier(id);
        } else if (current == null || current.amount() != amount) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static boolean canSprint(Player player) {
        return !appliesTo(player) || !player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SPEED_WITHOUT_SPRINT);
    }

    public static boolean canJump(Player player) {
        var modifier = player.getAttribute(Attributes.JUMP_STRENGTH).getModifier(JUMP);
        return !appliesTo(player) || modifier == null || modifier.amount() > -1;
    }

    static boolean isImmobilized(Player player) {
        var modifier = player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(SPEED_WITHOUT_SPRINT);
        return appliesTo(player) && modifier != null && modifier.amount() == -1;
    }
}
