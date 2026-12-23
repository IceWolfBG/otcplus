package com.icewolf.otcplus.cash;

import cn.breezeth.ordertocook.util.CoinUtils;
import com.mojang.logging.LogUtils;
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
        if (c.virtual()) data.putLong("items", walletBalance(player, c));
        else data.putLong("items", c.standard() ? CoinUtils.countCoins(player) : count(player, c));
    }

    // SDM 钱包余额（整单位）。钱包不可用时按 0 处理，升级费用会提示余额不足。
    private static long walletBalance(ServerPlayer player, Currency c) {
        try {
            return Math.max(0, SdmWallet.open(player, c.sdmKey()).balance());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LogUtils.getLogger().debug("无法读取 SDM 钱包 {}", c.key(), e);
            return 0;
        }
    }

    private static long count(ServerPlayer player, Currency c) {
        var plain = new ItemStack(c.item());
        long available = 0;
        for (var stack : player.getInventory().items)
            if (!stack.isEmpty() && Currency.same(plain, stack)) available += stack.getCount();
        return available;
    }

    private static boolean take(ServerPlayer player, Currency c, int price) {
        if (c.virtual()) return takeFromWallet(player, c, price);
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

    // 与实体 oTc 币扣款等价：从玩家 SDM 钱包扣除升级费用里收银机余额没覆盖的部分。
    private static boolean takeFromWallet(ServerPlayer player, Currency c, int units) {
        SdmWallet wallet;
        long before;
        try {
            wallet = SdmWallet.open(player, c.sdmKey());
            before = wallet.balance();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LogUtils.getLogger().debug("无法读取 SDM 钱包 {}", c.key(), e);
            return false;
        }
        if (before < units) return false;
        long after;
        try {
            wallet.set(before - units);
            after = wallet.balance();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            try {
                after = wallet.balance();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e2) {
                LogUtils.getLogger().error("SDM 升级扣款结果未知，未完成升级：玩家 {} 币种 {} 原余额 {} 应扣 {}",
                        player.getUUID(), c.key(), before, units, e);
                return false;
            }
        }
        long paid = before - after;
        if (paid == units) return true;
        if (paid == 0) return false;
        if (paid > 0) {
            // 只扣了部分/多扣：恢复原余额后取消失败，避免已扣款却未升级
            try {
                wallet.set(before);
                LogUtils.getLogger().warn("SDM 升级扣款异常，已恢复原余额：玩家 {} 币种 {} 原余额 {} 现余额 {} 应扣 {}",
                        player.getUUID(), c.key(), before, after, units);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                LogUtils.getLogger().error("SDM 升级扣款异常且恢复失败：玩家 {} 币种 {} 原余额 {} 现余额 {} 应扣 {}",
                        player.getUUID(), c.key(), before, after, units, e);
            }
        } else {
            LogUtils.getLogger().error("SDM 升级扣款异常：玩家 {} 币种 {} 原余额 {} 现余额 {} 应扣 {}",
                    player.getUUID(), c.key(), before, after, units);
        }
        return false;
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
