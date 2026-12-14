package dev.craftov;

enum RaidStaffing {
    SOLO(new Sites(16, 26, 32, 10), new Sites(20, 28, 34, 10), new Sites(92, 85, 101, 42), 3, 1.00, 1.00, 1.00),
    DUO(new Sites(21, 30, 35, 10), new Sites(21, 30, 35, 10), new Sites(115, 100, 123, 52), 4, 1.00, 1.00, 1.00),
    TRIO(new Sites(22, 32, 36, 10), new Sites(22, 32, 36, 10), new Sites(135, 122, 135, 58), 4, 1.05, 1.05, 0.97),
    FULL(new Sites(26, 37, 39, 10), new Sites(26, 37, 39, 10), new Sites(159, 143, 158, 65), 4, 1.10, 1.15, 0.92),
    FIVE(new Sites(29, 41, 42, 10), new Sites(29, 41, 42, 10), new Sites(179, 160, 175, 71), 4, 1.20, 1.25, 0.84),
    SIX(new Sites(32, 45, 45, 10), new Sites(32, 45, 45, 10), new Sites(197, 175, 194, 74), 4, 1.30, 1.35, 0.76);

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
    final Sites cinderSites;
    final Sites snowSites;
    final int cinderWestGuards;
    final double npcHealthScale;
    final double directFireScale;
    final double playerBulletResistanceScale;

    RaidStaffing(Sites yardSites, Sites cinderSites, Sites snowSites, int cinderWestGuards,
                 double npcHealthScale, double directFireScale, double playerBulletResistanceScale) {
        this.yardSites = yardSites;
        this.cinderSites = cinderSites;
        this.snowSites = snowSites;
        this.cinderWestGuards = cinderWestGuards;
        this.npcHealthScale = npcHealthScale;
        this.directFireScale = directFireScale;
        this.playerBulletResistanceScale = playerBulletResistanceScale;
    }

    static RaidStaffing forSquad(int size) {
        return switch (size) {
            case 1 -> SOLO;
            case 2 -> DUO;
            case 3 -> TRIO;
            case 4 -> FULL;
            case 5 -> FIVE;
            case 6 -> SIX;
            default -> throw new IllegalArgumentException("Invalid raid squad size: " + size);
        };
    }
}
