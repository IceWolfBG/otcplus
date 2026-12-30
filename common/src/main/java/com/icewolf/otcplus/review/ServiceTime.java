package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.core.ModConstants;

/** All durations are game ticks. Never divide by a machine ticket's remaining time. */
public record ServiceTime(long arrival, long greeted, long deadline, int portions, boolean urgent,
                          int patience, int goodwill, int decorBeauty, int decorEntertainment) {
    public ServiceTime(long arrival, long greeted, long deadline, int portions, boolean urgent) {
        this(arrival, greeted, deadline, portions, urgent, 0, 0, 0, 0);
    }

    public ServiceTime(long arrival, long greeted, long deadline, int portions, boolean urgent,
                       int patience, int goodwill) {
        this(arrival, greeted, deadline, portions, urgent, patience, goodwill, 0, 0);
    }

    static final int GOODWILL_STEP = 2;
    static final int BASE_GOOD_THRESHOLD = 60;

    public ServiceTime {
        patience = Math.max(0, Math.min(ReviewConfig.patienceCap(), patience));
        goodwill = Math.max(0, Math.min(Offer.CAP * GOODWILL_STEP, goodwill));
        decorBeauty = Math.max(0, Math.min(20, decorBeauty));
        decorEntertainment = Math.max(0, Math.min(50, decorEntertainment));
    }

    int goodThreshold() { return BASE_GOOD_THRESHOLD - goodwill; }

    // Saved visits and network frames already carry the four-star reduction at arrival.
    int fiveThreshold() { return fiveThresholdForLevel(goodwill / GOODWILL_STEP); }
    static int fiveThresholdForLevel(int level) { return 80 - level; }

    public static final int WARNING = 60 * 20;
    static final int EXPRESS = ModConstants.URGENT_DURATION_TICKS;
    static final int NORMAL = ModConstants.NORMAL_DURATION_TICKS;

    public int best() {
        int work = (45 + 20 * Math.max(1, Math.min(36, portions))) * 20;
        return Math.min(work * (100 + patience) / 100, (urgent ? EXPRESS : NORMAL) * 4 / 5);
    }

    // A walk-in has no menu until greeted. Carry the wait into service as a fixed
    // loss so the bar cannot jump up (or down) when its random order is revealed.
    public double percent(long now) {
        return percent(now, true);
    }

    private double percent(long now, boolean includeBeauty) {
        long waiting = Math.max(0, (greeted < 0 ? now : Math.min(now, greeted)) - arrival);
        double loss = 100.0 * waiting / EXPRESS * 100 / (100 + patience);
        double decay = (100.0 - decorEntertainment) / 100.0;
        loss *= decay;
        if (greeted < 0) return Math.max(0, 100 - loss + (includeBeauty ? decorBeauty : 0));
        long service = Math.max(0, now - greeted);
        int best = best();
        double late = Math.max(0, service - best);
        double decline = 20.0 * Math.min(service, best) / best
                + 80.0 * late / Math.min(4 * best, (urgent ? EXPRESS : NORMAL) - best);
        double value = 100 - loss - decline * decay;
        if (includeBeauty) value += decorBeauty;
        return Math.max(0, value);
    }

    private int ratingAt(long now, boolean includeBeauty) {
        double mood = percent(now, includeBeauty);
        return mood >= fiveThreshold() ? 5 : mood >= goodThreshold() ? 4 : mood >= 35 ? 3 : 2;
    }

    public int stars(long now) {
        // Only a delivered large express order earns the four-star guarantee.
        int rating = ratingAt(now, true);
        return urgent && portions >= 22 ? Math.max(4, rating) : rating;
    }

    int timeout(boolean walkIn) {
        if (walkIn) return greeted < 0 ? 3 : 2;
        // A delayed cleanup must not change the result after the ticket expires.
        int rating = ratingAt(deadline, false);
        return rating >= 4 ? 0 : rating;
    }
}
