package dev.craftov;

enum RaidStaffing {
    SOLO(new Sites(16, 26, 32, 10), new Sites(92, 85, 101, 42), 3),
    DUO(new Sites(21, 30, 35, 10), new Sites(115, 100, 123, 52), 4),
    TRIO(new Sites(22, 32, 36, 10), new Sites(135, 122, 135, 58), 4),
    FULL(new Sites(23, 34, 37, 10), new Sites(150, 135, 150, 65), 4);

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
}
