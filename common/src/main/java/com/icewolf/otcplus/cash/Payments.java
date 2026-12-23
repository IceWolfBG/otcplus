package com.icewolf.otcplus.cash;

import com.mojang.logging.LogUtils;
import cn.breezeth.ordertocook.util.CoinUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

public final class Payments {
    public static final String PAY = "Lcn/breezeth/ordertocook/util/CoinUtils;giveCoins(Lnet/minecraft/world/entity/player/Player;I)V";
    public static final String ID = "order_machine.id";
    static final int[] VALUES = {1,5,20,100,10000};

    static Item coin(int face) {
        return Currency.resolve("ordertocook:chef_coin_" + face);
    }

    public static boolean receipt(ServerLevel level, CompoundTag order, int coins, boolean maid) {
        int id = order.getInt(ID);
        if (id <= 0 || coins <= 0) return false;
        var shop = Ledger.get(level).lookup(id);
        if (shop == null || shop.terminal == null) return false;
        var currency = Currency.current();
        if (currency == null) return false;
        long previous = shop.lastSale;
        shop.receive(currency.key(),coins,maid,order.getString("OrderId"),order.getInt("Prestige"));
        if (previous != shop.lastSale) shop.refresh(level);
        return true;
    }

    public static void route(ServerLevel level, int id, Player player, int coins, boolean bonus) {
        if (coins <= 0) return;
        Ledger.Shop shop = id > 0 ? Ledger.get(level).lookup(id) : null;
        if (shop != null && shop.terminal != null) {
            Currency currency = Currency.current();
            if (currency != null) {
                shop.credit(currency.key(),coins,bonus);
                if (!bonus) shop.refresh(level);
                return;
            }
        }
        CoinUtils.giveCoins(player, coins);
    }

    static String transact(ServerPlayer player, Ledger.Shop shop, int action, String expected, boolean stackClick) {
        Ledger.Account a = shop.people.get(player.getUUID());
        if (a == null) return "没有可领取的分红";
        Currency currency = Currency.current();
        if (currency == null) return "无法读取下单了的货币设置";
        if (!currency.key().equals(expected)) return "币种已变更，请确认后重试";
        // SDM 钱包（virtual）也支持面额按钮；实物自定义货币仍不支持兑换面额
        if (action > 0 && !currency.standard() && !currency.virtual()) return "当前货币不支持兑换面额";
        long available = a.balance(expected) / 100;
        if (action != -1 && available == 0) return "不足一单位，零头会保留";
        if (action == -1 && a.retired && !shop.owner.equals(player.getUUID()))
            return "已停止分红，只能领取旧款";
        if (currency.virtual())
            return action > 0 ? withdrawFace(player, shop, a, currency, action, stackClick)
                    : transferWallet(player, shop, a, currency, action == -1);
        var inv = player.getInventory();
        long total = 0;
        if (action == -1) {
            for (int i = 0; i < inv.items.size(); i++) {
                ItemStack stack = inv.items.get(i);
                if (stack.isEmpty() || !Currency.same(stack, new ItemStack(stack.getItem()))) continue;
                int value = 0;
                if (currency.standard()) {
                    for (int face : VALUES) if (stack.is(coin(face))) { value = face; break; }
                } else if (stack.is(currency.item())) value = 1;
                if (value == 0) continue;
                long units = (long)value * stack.getCount();
                if (units > (Long.MAX_VALUE - a.balance(expected))/100) continue;
                a.add(expected,units*100);
                total += units;
                inv.setItem(i, ItemStack.EMPTY);
                sync(player,i);
            }
            if (total == 0) return "背包中没有可存入的普通货币";
        } else {
            if (currency.standard()) {
                for (int i = VALUES.length-1; i >= 0; i--) {
                    int face = VALUES[i];
                    if (action != 0 && action != face) continue;
                    long count = Transfers.coinCount(available-total,face,action == 0,stackClick);
                    total += insert(player, coin(face), count, action != 0) * face;
                }
            } else {
                total = insert(player, currency.item(), available, false);
            }
            if (total == 0) return available < action ? "余额不足所选面额" : "背包没有足够空间";
            a.add(expected,-total*100);
        }
        shop.changed();
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        if (action != -1) effects(player);
        return (action == -1 ? "已存入 " : "已取出 ") + total + (currency.standard() ? " 币" : " 个");
    }

    private static void sync(ServerPlayer player,int slot) {
        // The till has no player slots. Address inventory indices directly even while it is open.
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(
                -2, 0, slot, player.getInventory().items.get(slot)));
    }

    private static long insert(ServerPlayer player, Item item, long count, boolean oneStack) {
        if (item == null || item == Items.AIR || count <= 0) return 0;
        var inv = player.getInventory();
        ItemStack template = new ItemStack(item);
        int limit = Math.min(inv.getMaxStackSize(),template.getMaxStackSize());
        return Transfers.insert(new Transfers.Slots() {
            public int size() { return inv.items.size(); }
            public int count(int slot) {
                var stack = inv.items.get(slot);
                if (stack.isEmpty()) return 0;
                return Currency.same(stack,template) ? stack.getCount() : -1;
            }
            public void put(int slot, int n) {
                var stack = inv.items.get(slot);
                if (stack.isEmpty()) inv.setItem(slot, new ItemStack(item,n));
                else stack.setCount(n);
                sync(player,slot);
            }
        }, count, limit, oneStack);
    }

    /** 面额按钮：从收银机个人余额领取整枚面额（Shift + 单击最多 64 枚）到 SDM 钱包。 */
    private static String withdrawFace(ServerPlayer player, Ledger.Shop shop, Ledger.Account a,
                                       Currency currency, int face, boolean stackClick) {
        String key = currency.key();
        if (a.unconfirmed.containsKey(key)) return "上次钱包转账待核对，请联系管理员";
        long available = a.balance(key) / 100;
        long amount = Math.min((long)face * (stackClick ? 64L : 1L), available / face * face);
        if (amount < face) return "余额不足所选面额";
        Transfers.Wallet wallet;
        long before;
        try {
            wallet = SdmWallet.open(player,currency.sdmKey());
            before = wallet.balance();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LogUtils.getLogger().debug("无法读取 SDM 钱包 {}",key,e);
            return "钱包不可用，余额未变";
        }
        // 钱包上限可能小于所选面额：只领能装下的整枚面额
        amount = Math.min(amount, (wallet.limit() - before) / face * face);
        if (amount <= 0) return "钱包余额已达上限";
        return commitWallet(player, shop, a, currency, wallet, before, -amount);
    }

    private static String transferWallet(ServerPlayer player, Ledger.Shop shop, Ledger.Account a,
                                         Currency currency, boolean deposit) {
        String key = currency.key();
        if (a.unconfirmed.containsKey(key)) return "上次钱包转账待核对，请联系管理员";
        Transfers.Wallet wallet;
        long before;
        try {
            wallet = SdmWallet.open(player,currency.sdmKey());
            before = wallet.balance();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LogUtils.getLogger().debug("无法读取 SDM 钱包 {}",key,e);
            return "钱包不可用，余额未变";
        }
        long request = Transfers.request(before, wallet.limit(), a.balance(key), deposit);
        if (request == 0) return deposit ? "钱包为空或收银机已满" : "钱包余额已达上限";
        if (before > wallet.limit()) return "余额超过钱包接口上限";
        return commitWallet(player, shop, a, currency, wallet, before, request);
    }

    private static String commitWallet(ServerPlayer player, Ledger.Shop shop, Ledger.Account a,
                                       Currency currency, Transfers.Wallet wallet, long before, long request) {
        String key = currency.key();
        long actual;
        try {
            actual = Transfers.apply(wallet, before, request);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            a.unconfirmed.put(key,new long[]{before,request});
            shop.changed();
            LogUtils.getLogger().error("SDM 待核对：店铺 {} 玩家 {} 币种 {} 钱包原额 {} 存入收银机(负数为取出) {}",
                    shop.id,player.getUUID(),key,before,request,e);
            return "转账待核对，已暂停该币种存取";
        }
        if (actual == 0) return "钱包余额未变化，未记账";
        a.add(key,actual*100);
        shop.changed();
        if (actual < 0) effects(player);
        return actual > 0 ? "已从钱包存入 " + actual : "钱包已到账 " + (-actual);
    }

    private static void effects(ServerPlayer player) {
        var pos = player.blockPosition();
        var level = player.serverLevel();
        level.playSound(null,pos,SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.BLOCKS,.85f,1.3f);
        level.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1f,1.6f);
    }
}
