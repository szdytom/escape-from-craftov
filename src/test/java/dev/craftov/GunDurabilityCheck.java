package dev.craftov;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

final class GunDurabilityCheck {
    public static void main(String[] args) {
        var half = new GunDurability.Condition(1_000, 500);
        var full = new GunDurability.Condition(1_000, 1_000);
        var stopped = new GunDurability.Condition(1_000, 1);
        require(!half.worn() && new GunDurability.Condition(1_000, 499).worn(), "strict half durability threshold");
        require(stopped.blocked() && !new GunDurability.Condition(1_000, 2).blocked(), "one point stop");
        require(new GunDurability.Condition(101, 101).minimumSalvage() == 21, "salvage lower bound rounds up");
        require(half.resalePrice(1_200) == 720 && full.resalePrice(1_200) == 1_200, "resale price");
        require(stopped.resalePrice(1_200) == 240 && stopped.resalePrice(1) == 1, "resale floor");
        require(half.resalePrice(Integer.MAX_VALUE) == 1_288_490_188, "wide resale arithmetic");

        require(AnvilRepair.quoteGun(half, 1_200, 100, 64).equals(new AnvilRepair.Quote(12, 500)), "exact fill");
        require(AnvilRepair.quoteGun(half, 1_200, 100, 9).equals(new AnvilRepair.Quote(9, 375)), "partial fill");
        require(AnvilRepair.quoteGun(half, 1_200, 900, 1).equals(new AnvilRepair.Quote(1, 375)), "ingot equivalence");
        require(AnvilRepair.quoteGun(half, 1_200, 8_100, 64).equals(new AnvilRepair.Quote(1, 500)), "block capped at full");
        require(AnvilRepair.quoteGun(full, 1_200, 100, 1).equals(AnvilRepair.Quote.EMPTY), "full gun cannot be repaired");
        require(AnvilRepair.quoteGun(stopped, 200_000, 100, 3).equals(AnvilRepair.Quote.EMPTY), "underfunded repair");
        require(AnvilRepair.quoteGun(stopped, 200_000, 100, 4).equals(new AnvilRepair.Quote(4, 1)), "exactly one point");

        var capped = loadLegacy(1_000, 900);
        require(capped.equals(new GunDurability.Condition(666, 666)), "legacy durability capped at new maximum");
        require(loadLegacy(1_000, 500).equals(new GunDurability.Condition(666, 500)), "legacy wear kept in points");
        require(loadLegacy(3_000, 2_000).equals(new GunDurability.Condition(2_000, 2_000)), "legacy durability at cap");
        require(loadLegacy(2, 1).equals(new GunDurability.Condition(2, 1)), "minimum maximum remains usable");
        var codec = GunDurability.Condition.CODEC;
        var saved = codec.encodeStart(NbtOps.INSTANCE, capped).getOrThrow();
        require(codec.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(capped), "migration applies only once");
    }

    private static GunDurability.Condition loadLegacy(int maximum, int remaining) {
        var saved = new CompoundTag();
        saved.putInt("maximum", maximum);
        saved.putInt("remaining", remaining);
        return GunDurability.Condition.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    private static void require(boolean success, String description) {
        if (!success) throw new AssertionError(description);
    }
}
