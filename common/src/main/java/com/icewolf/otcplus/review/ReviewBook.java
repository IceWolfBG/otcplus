package com.icewolf.otcplus.review;

import java.util.*;
import net.minecraft.nbt.*;

/** One book per dimension. An open visit, never a cash payment, is the right to rate once. */
final class ReviewBook {
    static final class History {
        private final Deque<Integer> recent = new ArrayDeque<>();
        private int recentSum;
        long positive, points;
        private final long[] values = new long[Offer.ALL.length];

        long value(Offer offer) { return values[offer.ordinal()]; }
        int level(Offer offer) { return (int)value(offer); }
        boolean active(Offer offer, long now) { return offer.timed && value(offer) > now; }

        boolean buy(int action, long expected, long now, java.util.function.IntPredicate pay) {
            Offer offer = Offer.find(action);
            if (offer == null || value(offer) != expected || active(offer, now)) return false;
            if (!offer.timed && expected >= Offer.CAP) return false;
            int coins = offer.coins(level(offer)), required = offer.points(level(offer));
            if (points < required || (coins > 0 && !pay.test(coins))) return false;
            points -= required;
            values[offer.ordinal()] = offer.timed ? now + Offer.DURATION : expected + 1;
            return true;
        }

        ServiceTime onArrival(ServiceTime t) {
            return new ServiceTime(t.arrival(), t.greeted(), t.deadline(), t.portions(), t.urgent(),
                    5 * level(Offer.COMFORT) + (active(Offer.TEA, t.arrival()) ? 15 : 0),
                    ServiceTime.GOODWILL_STEP * level(Offer.REGULAR));
        }

        void describe(CompoundTag tag) {
            for (Offer offer : Offer.ALL) {
                if (offer.timed) tag.putLong(offer.key, value(offer));
                else tag.putInt(offer.key, level(offer));
            }
            tag.putLong("positive", positive);
            tag.putLong("points", points);
        }

        void add(int stars, boolean delivered, int extra) {
            if (recent.size() == 30) recentSum -= recent.removeFirst();
            recentSum += stars;
            recent.addLast(stars);
            if (!delivered) return;
            if (stars >= 4 && positive < Long.MAX_VALUE) positive++;
            int earned = Math.max(0, stars - 2) + extra;
            points = Math.min(points, Long.MAX_VALUE - earned) + earned;
        }

        double average() {
            // Three neutral reviews are displaced as the window fills.
            int seed = Math.min(3, 30 - recent.size());
            return (recentSum + 3.0 * seed) / (recent.size() + seed);
        }

        String summary() {
            return String.format(Locale.ROOT, "餐厅 %.1f ★  ·  近 %d 单  ·  累计好评 %d  ·  好评点 %d",
                    average(), recent.size(), positive, points);
        }
    }

    static final class Visit {
        final UUID guest;
        final int shop;
        final boolean walkIn;
        String order;
        ServiceTime time;
        int locked;
        long served;
        boolean interrupted;
        // Transient fallback only. A newly loaded visit gets one early retry.
        private long nextRetry;
        boolean retryDue(long now) {
            if (now < nextRetry) return false;
            nextRetry = now + 600;
            return true;
        }
        Benefits benefits = Benefits.NONE;

        Visit(UUID guest, int shop, String order, ServiceTime time) {
            this(guest, shop, order, time, order.isEmpty());
        }

        private Visit(UUID guest, int shop, String order, ServiceTime time, boolean walkIn) {
            this.walkIn = walkIn;
            this.guest = guest;
            this.shop = shop;
            this.order = order;
            this.time = time;
        }
    }

    private final Map<Integer, History> ratings = new HashMap<>();
    private final Map<UUID, Visit> guests = new HashMap<>();
    private final Map<String, Visit> orders = new HashMap<>();

    int level(int shop, Offer offer) {
        History h = ratings.get(shop);
        return h == null ? 0 : h.level(offer);
    }

    History history(int shop) {
        History h = ratings.get(shop);
        return h == null ? new History() : h;
    }

    boolean adjustPoints(int shop, int delta) {
        if (shop <= 0 || delta == 0) return false;
        History h = history(shop);
        if (delta < 0 ? h.points < -(long)delta : h.points > Long.MAX_VALUE - delta) return false;
        h.points += delta;
        ratings.put(shop, h);
        return true;
    }

    boolean buy(int shop, int action, long expected, long now, java.util.function.IntPredicate pay) {
        if (shop <= 0) return false;
        History h = history(shop);
        if (!h.buy(action, expected, now, pay)) return false;
        // Currency-only boosts can be a new restaurant's first saved activity.
        ratings.put(shop, h);
        return true;
    }
    Visit guest(UUID id) { return guests.get(id); }
    Visit order(String id) { return orders.get(id); }
    Collection<Visit> visits() { return guests.values(); }

    boolean start(Visit v) {
        if (!restore(v)) return false;
        History h = ratings.get(v.shop);
        if (h != null) {
            v.time = h.onArrival(v.time);
            v.benefits = Benefits.capture(h, v.time.arrival());
        }
        return true;
    }

    private boolean restore(Visit v) {
        if (v.shop <= 0 || guests.containsKey(v.guest) || (!v.order.isEmpty() && orders.containsKey(v.order))) return false;
        guests.put(v.guest, v);
        if (!v.order.isEmpty()) orders.put(v.order, v);
        return true;
    }

    boolean greet(Visit v, String order, long now, int portions, long expiry) {
        return greet(v, order, now, portions, expiry, false);
    }

    boolean greet(Visit v, String order, long now, int portions, long expiry, boolean byMaid) {
        if (v == null || !v.order.isEmpty() || order.isBlank() || orders.containsKey(order)) return false;
        v.order = order;
        // After greeting the clock only uses arrival for the fixed pre-service loss.
        // Encode the credited wait once so saves and existing clients see the same clock.
        long arrival = v.time.arrival();
        if (byMaid && v.walkIn) arrival += Math.max(0L, now-arrival) * level(v.shop, Offer.WELCOME) / 10;
        v.time = new ServiceTime(arrival, now, expiry, portions, true, v.time.patience(), v.time.goodwill());
        orders.put(order, v);
        return true;
    }

    boolean serve(Visit v, long now) {
        if (v == null || v.locked != 0 || v.order.isEmpty()) return false;
        v.locked = v.time.stars(now);
        v.served = now;
        return true;
    }

    int finish(Visit v, boolean expired) {
        if (v == null || !guests.remove(v.guest, v)) return 0;
        orders.remove(v.order, v);
        int stars = v.locked == 0 ? (expired ? v.time.timeout(v.walkIn) : 0)
                : Math.max(1, v.locked - (v.interrupted ? 1 : 0));
        if (stars > 0) {
            History h = ratings.computeIfAbsent(v.shop, k -> new History());
            h.add(stars, v.locked != 0, v.benefits.extraPoints(stars));
        }
        return stars;
    }

    CompoundTag save(CompoundTag tag) {
        ListTag shops = new ListTag(), open = new ListTag();
        ratings.forEach((id,h) -> {
            CompoundTag row = new CompoundTag();
            row.putInt("id", id);
            h.describe(row);
            row.putIntArray("recent", new ArrayList<>(h.recent));
            shops.add(row);
        });
        for (Visit v : guests.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("guest", v.guest);
            row.putInt("id", v.shop);
            row.putString("order", v.order);
            row.putBoolean("walkIn", v.walkIn);
            row.putLong("arrival", v.time.arrival());
            row.putLong("greeted", v.time.greeted());
            row.putLong("deadline", v.time.deadline());
            row.putInt("portions", v.time.portions());
            row.putBoolean("urgent", v.time.urgent());
            row.putInt("patience", v.time.patience());
            row.putInt("goodwill", v.time.goodwill());
            if (!v.benefits.equals(Benefits.NONE)) row.put("benefits", v.benefits.save());
            row.putInt("locked", v.locked);
            row.putLong("served", v.served);
            row.putBoolean("interrupted", v.interrupted);
            open.add(row);
        }
        tag.put("shops", shops);
        tag.put("open", open);
        return tag;
    }

    void read(CompoundTag tag) {
        for (Tag t : tag.getList("shops", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)t;
            History h = new History();
            for (int n : row.getIntArray("recent")) if (n >= 1 && n <= 5) h.add(n, false, 0);
            h.positive = row.getLong("positive");
            h.points = row.getLong("points");
            for (Offer offer : Offer.ALL) {
                h.values[offer.ordinal()] = offer.timed ? row.getLong(offer.key)
                        : Math.max(0, Math.min(Offer.CAP, row.getInt(offer.key)));
            }
            ratings.put(row.getInt("id"), h);
        }
        for (Tag t : tag.getList("open", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)t;
            if (!row.hasUUID("guest")) continue;
            boolean walkIn = row.contains("walkIn") ? row.getBoolean("walkIn")
                    : row.getString("order").isEmpty() || row.getLong("greeted") != row.getLong("arrival");
            Visit v = new Visit(row.getUUID("guest"), row.getInt("id"), row.getString("order"),
                    new ServiceTime(row.getLong("arrival"), row.getLong("greeted"), row.getLong("deadline"),
                            row.getInt("portions"), row.getBoolean("urgent"),
                            row.getInt("patience"), row.getInt("goodwill")), walkIn);
            if (row.contains("benefits")) v.benefits = Benefits.read(row.getCompound("benefits"));
            v.locked = row.getInt("locked");
            v.served = row.getLong("served");
            v.interrupted = row.getBoolean("interrupted");
            restore(v);
        }
    }
}
