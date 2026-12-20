package com.icewolf.otcplus.cash;

/** All amounts here are whole units. The ledger alone stores hundredths. */
final class Transfers {
    private Transfers() {}

    interface Slots {
        int size();
        // -1 for an incompatible stack, 0 for an empty slot.
        int count(int slot);
        void put(int slot, int count);
    }

    static long coinCount(long units, int face, boolean all, boolean stackClick) {
        long count = units / face;
        // The inventory adapter applies the actual item stack limit for Shift-click.
        return all || stackClick ? count : Math.min(1L, count);
    }

    static long insert(Slots slots, long requested, int limit, boolean oneStack) {
        long remaining = oneStack ? Math.min(requested, limit) : requested;
        long initial = remaining;
        // Top up compatible stacks before using any empty hotbar or main inventory slot.
        for (int pass = 0; pass < 2 && remaining > 0; pass++) {
            for (int i = 0; i < slots.size() && remaining > 0; i++) {
                int current = slots.count(i);
                if (current < 0 || current >= limit || (current == 0) != (pass == 1)) continue;
                int n = (int)Math.min(remaining, limit - current);
                slots.put(i, current + n);
                remaining -= n;
            }
        }
        return initial - remaining;
    }

    interface Wallet {
        long balance() throws ReflectiveOperationException;
        long limit();
        void set(long target) throws ReflectiveOperationException;
    }

    // A provider can throw after committing. The post-write read decides what to book.
    static long apply(Wallet wallet, long before, long request) throws ReflectiveOperationException {
        try {
            wallet.set(before - request);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            System.getLogger(Transfers.class.getName()).log(System.Logger.Level.DEBUG,
                    "SDM transaction reported an error, verifying the balance", error);
        }
        return settle(before, wallet.balance(), request);
    }

    // Signed change to the ledger, verified against the actual balance after the write.
    static long settle(long before, long after, long requested) {
        long delta = before - after;
        if (after < 0 || delta < Math.min(0, requested) || delta > Math.max(0, requested))
            throw new IllegalStateException("Unexpected SDM balance change");
        return delta;
    }

    static long request(long before, long max, long cents, boolean deposit) {
        return deposit ? Math.min(before, (Long.MAX_VALUE - cents) / 100)
                : -Math.min(cents / 100, Math.max(0, max - before));
    }
}
