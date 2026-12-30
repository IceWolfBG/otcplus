package com.icewolf.otcplus.review;

/**
 * The decoration state experienced by one customer when they spawn.
 * Scores are normalized to 0..100 and are deliberately immutable so a visit
 * keeps the same environment bonus after the customer walks to a seat.
 */
record DecorSnapshot(int comfort, int beauty, int warmth, int entertainment, int luxury,
                     int patienceBonus, int moodBonus, int tipBonus,
                     int decayReduction, int mealBonus) {
    static final DecorSnapshot NONE = new DecorSnapshot(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    static DecorSnapshot fromScores(int comfort, int beauty, int warmth, int entertainment, int luxury) {
        comfort = clamp(comfort);
        beauty = clamp(beauty);
        warmth = clamp(warmth);
        entertainment = clamp(entertainment);
        luxury = clamp(luxury);

        boolean complete = countAtLeast(comfort, beauty, warmth, entertainment, luxury, 50) >= 3;
        if (complete) {
            comfort = clamp(comfort + 3);
            beauty = clamp(beauty + 3);
            warmth = clamp(warmth + 3);
            entertainment = clamp(entertainment + 3);
            luxury = clamp(luxury + 3);
        }

        int patience = scale(comfort, 15);
        int mood = scale(beauty, 8);
        int tip = scale(warmth, 15);
        int decay = scale(entertainment, 15);
        int meal = scale(luxury, 25);

        // Small, category-based combinations. They are applied once per visit
        // and remain subject to the existing global benefit caps.
        if (comfort >= 40 && warmth >= 30) {
            patience += 2;
            tip += 2;
        }
        if (beauty >= 40 && luxury >= 30) {
            mood += 2;
            meal += 3;
        }
        if (warmth >= 40 && entertainment >= 30) decay += 3;
        return new DecorSnapshot(comfort, beauty, warmth, entertainment, luxury,
                Math.max(0, patience), Math.max(0, mood), Math.max(0, tip),
                Math.min(50, Math.max(0, decay)), Math.max(0, meal));
    }

    private static int scale(int score, int max) { return score * max / 100; }
    private static int clamp(int score) { return Math.max(0, Math.min(100, score)); }
    private static int countAtLeast(int a, int b, int c, int d, int e, int threshold) {
        int count = 0;
        if (a >= threshold) count++;
        if (b >= threshold) count++;
        if (c >= threshold) count++;
        if (d >= threshold) count++;
        if (e >= threshold) count++;
        return count;
    }
}
