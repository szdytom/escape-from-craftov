package dev.craftov;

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

        require(GunRepair.quote(half, 1_200, 100, 64).equals(new GunRepair.Quote(12, 500)), "exact fill");
        require(GunRepair.quote(half, 1_200, 100, 9).equals(new GunRepair.Quote(9, 375)), "partial fill");
        require(GunRepair.quote(half, 1_200, 900, 1).equals(new GunRepair.Quote(1, 375)), "ingot equivalence");
        require(GunRepair.quote(half, 1_200, 8_100, 64).equals(new GunRepair.Quote(1, 500)), "block capped at full");
        require(GunRepair.quote(full, 1_200, 100, 1).equals(GunRepair.Quote.EMPTY), "full gun cannot be repaired");
        require(GunRepair.quote(stopped, 200_000, 100, 3).equals(GunRepair.Quote.EMPTY), "underfunded repair");
        require(GunRepair.quote(stopped, 200_000, 100, 4).equals(new GunRepair.Quote(4, 1)), "exactly one point");
    }

    private static void require(boolean success, String description) {
        if (!success) throw new AssertionError(description);
    }
}
