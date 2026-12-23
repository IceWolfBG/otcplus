package com.icewolf.otcplus.review;

/** Stable network IDs and existing save keys are independent of the order in the manual. */
enum Offer {
    COMFORT(0, "comfort"), REGULAR(1, "regular"), TEA(2, "tea", 0, 5),
    BRAND(3, "brand"), SERVICE(4, "service"), BANQUET(5, "banquet"), REPUTATION(6, "reputation"),
    CHEF(7, "chef", 0, 20), CARE(8, "care", 150, 0), TREND(9, "trend", 300, 0),
    WELCOME(10, "maidWelcome"), STEPS(11, "maidSteps"), GRATUITY(12, "maidGratuity"), SAVING(13, "maidSaving");

    boolean maid() {
        return this == WELCOME || this == STEPS || this == GRATUITY || this == SAVING;
    }

    static final int DURATION = 10 * 60 * 20;
    private static final int[] COST = {100, 300, 800, 2000, 5000};
    static final int CAP = COST.length;
    static final Offer[] ALL = values();
    final int id;
    final String key;
    final boolean timed;
    private final int coins, points;

    Offer(int id, String key) { this(id, key, -1, -1); }
    Offer(int id, String key, int coins, int points) {
        this.id = id;
        this.key = key;
        this.coins = coins;
        this.points = points;
        timed = coins >= 0;
    }

    static Offer find(int action) {
        for (Offer offer : ALL) if (offer.id == action) return offer;
        return null;
    }

    int coins(int level) {
        if (timed) return coins;
        return level >= 0 && level < CAP ? COST[level] : 0;
    }

    int points(int level) { return timed ? points : coins(level) / 10; }
}
