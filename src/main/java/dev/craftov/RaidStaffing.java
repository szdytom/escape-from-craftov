package dev.craftov;

enum RaidStaffing {
    SOLO(new Sites(16, 26, 32, 10), new Sites(36, 28, 22, 34), 3),
    DUO(new Sites(21, 30, 35, 10), new Sites(47, 35, 28, 36), 4),
    TRIO(new Sites(22, 32, 36, 10), new Sites(50, 38, 30, 38), 4),
    FULL(new Sites(23, 34, 37, 10), new Sites(53, 41, 32, 40), 4);

    private static final Sites NO_REINFORCEMENTS = new Sites(0, 0, 0, 0);

    record Sites(int outer, int middle, int deep, int interior) {
        int forRole(RaidLayout.Role role) {
            return switch (role) {
                case SERVICE -> outer;
                case FREIGHT -> middle;
                case BONDED -> deep;
                case HIGH -> interior;
                default -> throw new IllegalArgumentException("Cannot place enemies in " + role);
            };
        }
    }

    final Sites yardSites;
    final Sites snowSites;
    final int cinderWestGuards;

    RaidStaffing(Sites yardSites, Sites snowSites, int cinderWestGuards) {
        this.yardSites = yardSites;
        this.snowSites = snowSites;
        this.cinderWestGuards = cinderWestGuards;
    }

    static RaidStaffing forSquad(int size) {
        return switch (size) {
            case 1 -> SOLO;
            case 2 -> DUO;
            case 3 -> TRIO;
            case 4 -> FULL;
            default -> throw new IllegalArgumentException("Invalid raid squad size: " + size);
        };
    }

    Sites reinforcements(RaidDestination destination) {
        if (this != FULL) return NO_REINFORCEMENTS;
        return switch (destination) {
            case YARD -> new Sites(0, 8, 6, 0);
            case CINDER -> new Sites(0, 4, 4, 0);
            case SNOW -> new Sites(0, 6, 4, 4);
        };
    }
}
