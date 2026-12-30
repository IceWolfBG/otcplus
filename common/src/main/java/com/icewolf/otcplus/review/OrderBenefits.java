package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.config.ConfigManager;
import cn.breezeth.ordertocook.core.ModConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Adjust only the settlement copy. The plate retains the base used for the maid bonus. */
public final class OrderBenefits {
    private OrderBenefits() {}

    private static ReviewBook.Visit visit(ServerLevel world, CompoundTag order) {
        if (order == null || order.getBoolean(ModConstants.NBT_DELIVERY)) return null;
        String id = order.getString(ModConstants.NBT_ORDER_ID);
        if (id.isBlank()) return null;
        var v = ReviewData.get(world).book.order(id);
        int shop = order.getInt(ModConstants.NBT_MACHINE_ID);
        return v == null || v.locked != 0 || shop > 0 && shop != v.shop ? null : v;
    }

    public static CompoundTag meal(ServerLevel world, CompoundTag order) {
        var v = visit(world, order);
        if (v == null) return order;
        int base = order.getInt(ModConstants.NBT_PRESTIGE);
        int adjusted = base;
        if (v.benefits.meal() != 0 || v.benefits.banquet() != 0) {
            int portions = v.time.portions();
            if (v.benefits.banquet() != 0) {
                int total = Reviews.portions(order);
                if (total > 0) portions = total;
            }
            var cfg = ConfigManager.get();
            int maxTip = cfg == null ? 0 : Math.max(Math.max(cfg.tipMax, cfg.tipMin), Math.max(cfg.rainTipMax, cfg.rainTipMin));
            adjusted = v.benefits.adjusted(base, portions, maxTip);
        }
        if (base == adjusted && order.getInt(ModConstants.NBT_MACHINE_ID) == v.shop) return order;
        CompoundTag copy = order.copy();
        copy.putInt(ModConstants.NBT_PRESTIGE, adjusted);
        copy.putInt(ModConstants.NBT_MACHINE_ID, v.shop);
        return copy;
    }

    public static double chance(ServerLevel world, CompoundTag order, double original) {
        var v = visit(world, order);
        if (v == null) return original;
        int stars = v.benefits.service() == 0 ? 0 : v.time.stars(world.getGameTime());
        return Reviews.marketQualityChance(world, v.shop, v.benefits.chance(original, stars));
    }

    // The two optional settlement paths each roll their own tip outside TakeoutBagItem.
    public static int rollTip(ServerLevel world, CompoundTag order, boolean urgent, boolean raining) {
        var cfg = ConfigManager.get();
        if (cfg == null) return 0;
        double rate = chance(world, order, urgent ? cfg.tipUrgentChance : cfg.tipNormalChance);
        if (world.random.nextDouble() >= rate) return 0;
        int min = raining ? cfg.rainTipMin : cfg.tipMin;
        int max = raining ? cfg.rainTipMax : cfg.tipMax;
        int tip = min + world.random.nextInt(Math.max(1, max - min + 1));
        var v = visit(world, order);
        return v == null ? tip : v.benefits.bonusTip(tip);
    }

    // TakeoutBagItem rolls its tip directly from ModConfig min/max; scale those bounds by
    // the guest's warmth bonus so the rolled amount, chat report and receipt all agree.
    public static int tipBound(ServerLevel world, CompoundTag order, int bound) {
        var v = visit(world, order);
        return v == null ? bound : v.benefits.bonusTip(bound);
    }
}
