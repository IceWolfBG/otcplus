package com.icewolf.otcplus.review;

import net.minecraft.nbt.CompoundTag;
import java.util.concurrent.ThreadLocalRandom;

/** A guest keeps these terms through greeting, service and departure, including across saves. */
record Benefits(int meal, int banquet, int service, int care, boolean gold, boolean trend, int remainderRoll,
                int tipBonus) {
    static final Benefits NONE = new Benefits(0, 0, 0, 0, false, false, 0, 0);

    static Benefits capture(ReviewBook.History h, long now) {
        return capture(h, now, DecorSnapshot.NONE);
    }

    static Benefits capture(ReviewBook.History h, long now, DecorSnapshot decor) {
        int meal = h.level(Offer.BRAND)*5 + (h.active(Offer.CHEF, now) ? 20 : 0)
                + decor.mealBonus();
        int banquet = h.level(Offer.BANQUET), service = h.level(Offer.SERVICE)*3;
        int care = h.active(Offer.CARE, now) ? 20 : 0;
        int tipBonus = decor.tipBonus();
        boolean trend = h.active(Offer.TREND, now);
        int reputation = h.level(Offer.REPUTATION);
        if (meal == 0 && banquet == 0 && service == 0 && care == 0 && reputation == 0 && tipBonus == 0 && !trend)
            return NONE;
        var random = ThreadLocalRandom.current();
        boolean gold = reputation > 0 && random.nextInt(100) < reputation*10;
        int roll = meal != 0 || banquet != 0 ? random.nextInt(100) : 0;
        return new Benefits(meal, banquet, service, care, gold, trend, roll, tipBonus);
    }

    int percent(int portions) {
        int tier = portions <= 6 ? 0 : portions <= 12 ? 1 : portions <= 18 ? 2 : portions <= 24 ? 3 : 4;
        return Math.min(ReviewConfig.mealCap(), meal + tier*2*banquet);
    }

    // Round fractional coins with a roll saved per visit. Small orders benefit too.
    int adjusted(int base, int portions, int tipHeadroom) {
        int rate = percent(portions);
        if (base <= 0 || rate <= 0) return base;
        long bonus = ((long)base * rate + remainderRoll) / 100;
        return (int)Math.max(base, Math.min(base + bonus, Integer.MAX_VALUE - Math.max(0, tipHeadroom)));
    }

    double chance(double base, int stars) {
        int extra = care + (stars >= 4 ? service : 0);
        return extra == 0 ? base : Math.min(1, base + extra/100.0);
    }

    // Warmth raises the tip amount (not its chance): +tipBonus% rounded to the nearest coin.
    int bonusTip(int amount) {
        if (amount <= 0 || tipBonus <= 0) return amount;
        return (int)Math.max(amount, Math.round(amount * (100 + tipBonus) / 100.0));
    }

    int extraPoints(int stars) { return stars == 5 ? (gold ? 1 : 0) + (trend ? 1 : 0) : 0; }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("meal", meal);
        tag.putInt("banquet", banquet);
        tag.putInt("service", service);
        tag.putInt("care", care);
        tag.putBoolean("gold", gold);
        tag.putBoolean("trend", trend);
        tag.putInt("roll", remainderRoll);
        tag.putInt("tipBonus", tipBonus);
        return tag;
    }

    static Benefits read(CompoundTag tag) {
        return new Benefits(tag.getInt("meal"), tag.getInt("banquet"), tag.getInt("service"),
                tag.getInt("care"), tag.getBoolean("gold"), tag.getBoolean("trend"), tag.getInt("roll"),
                tag.getInt("tipBonus"));
    }
}
