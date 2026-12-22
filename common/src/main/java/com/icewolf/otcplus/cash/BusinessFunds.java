package com.icewolf.otcplus.cash;

import cn.breezeth.ordertocook.util.CoinUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The ledger uses hundredths. Inventory items always represent whole units. */
public final class BusinessFunds {
    private BusinessFunds() {}

    public record Split(int fund, int personal, int items) {}

    // Keep any sub-unit remainder on the ledger, using the fund first even for
    // split cents. Bound each contribution before adding very large balances.
    public static Split split(int price, long fund, long personal) {
        int cost = Math.multiplyExact(price, 100);
        int first = (int)Math.min(cost, fund);
        int second = (int)Math.min(cost - first, personal);
        int usable = (first + second) / 100 * 100;
        int fromFund = Math.min(first, usable);
        return new Split(fromFund, usable - fromFund, (cost - usable) / 100);
    }

    private static Ledger.Shop active(ServerPlayer player, int id) {
        var shop = Ledger.get(player.serverLevel()).lookup(id);
        return shop != null && shop.terminal != null && shop.owner.equals(player.getUUID()) ? shop : null;
    }

    private static long personal(Ledger.Shop shop, String key) {
        var boss = shop.people.get(shop.owner);
        return boss.unconfirmed.containsKey(key) ? 0 : boss.balance(key);
    }

    public static void describe(ServerPlayer player, int id, CompoundTag data) {
        Currency c = Currency.current();
        if (c == null) return;
        data.putString("currency", c.key());
        data.putString("unit", c.standard() ? "OTC" : c.virtual() ? c.sdmKey() : c.item().getDescriptionId());
        var shop = active(player, id);
        if (shop != null) {
            data.putLong("fund", shop.fund.balance(c.key()));
            data.putLong("personal", personal(shop, c.key()));
        }
        if (!c.virtual()) data.putLong("items", c.standard() ? CoinUtils.countCoins(player) : count(player, c));
    }

    private static long count(ServerPlayer player, Currency c) {
        var plain = new ItemStack(c.item());
        long available = 0;
        for (var stack : player.getInventory().items)
            if (!stack.isEmpty() && Currency.same(plain, stack)) available += stack.getCount();
        return available;
    }

    private static boolean take(ServerPlayer player, Currency c, int price) {
        if (c.virtual()) return false;
        if (c.standard()) return CoinUtils.tryConsumeWithChange(player, price);
        if (count(player, c) < price) return false;
        var plain = new ItemStack(c.item());
        for (var stack : player.getInventory().items) {
            if (stack.isEmpty() || !Currency.same(plain, stack)) continue;
            int take = Math.min(price, stack.getCount());
            stack.shrink(take);
            price -= take;
            if (price == 0) break;
        }
        player.getInventory().setChanged();
        return true;
    }

    public static boolean pay(ServerPlayer player, int id, String key, int price, int fund, int personal) {
        Currency c = Currency.current();
        if (c == null || !c.key().equals(key) || price <= 0) return false;
        return settle(active(player, id), key, price, fund, personal, units -> take(player, c, units));
    }

    static boolean settle(Ledger.Shop shop, String key, int price, int fund, int personal,
                          java.util.function.IntPredicate takeItems) {
        boolean linked = shop != null && shop.terminal != null;
        Split plan = split(price, linked ? shop.fund.balance(key) : 0, linked ? personal(shop, key) : 0);
        // Recompute on the server. A changed split must be confirmed again.
        if (plan.fund != fund || plan.personal != personal) return false;
        // The only fallible debit runs first, after all ledger checks, on the server thread.
        if (plan.items > 0 && !takeItems.test(plan.items)) return false;
        if (linked && (fund > 0 || personal > 0)) {
            if (fund > 0) shop.fund.add(key, -fund);
            if (personal > 0) shop.people.get(shop.owner).add(key, -personal);
            shop.changed();
        }
        return true;
    }
}
