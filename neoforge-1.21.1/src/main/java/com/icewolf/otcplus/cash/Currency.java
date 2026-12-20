package com.icewolf.otcplus.cash;

import net.minecraft.resources.ResourceLocation;
import cn.breezeth.ordertocook.config.ConfigManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;

// The key, not the display name, identifies a ledger and its hundredths in saved data.
record Currency(String key, Item item) {
    static final String OTC = "otc";
    private static final Currency COINS = new Currency(OTC, null);
    boolean virtual() { return key.startsWith("sdm:"); }
    boolean standard() { return OTC.equals(key); }
    String sdmKey() { return key.substring(4); }

    static boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a,b); }

    static Item resolve(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        Item item = location == null ? null : BuiltInRegistries.ITEM.get(location);
        return item == Items.AIR ? null : item;
    }

    // Match CoinUtils.giveCoins: SDM overrides a custom item. Invalid item ids use oTc.
    static Currency current() {
        try {
            var config = ConfigManager.get();
            if (config == null) return null;
            if (config.sdmShopCurrencyCompat) {
                String key = config.sdmShopCurrencyKey;
                return new Currency("sdm:" + (key == null || key.isBlank() ? "basic_money" : key.trim()), null);
            }
            String id = config.customCurrencyItem;
            Item custom = id == null || id.isBlank() ? null : resolve(id);
            return custom == null ? COINS : new Currency("item:" + BuiltInRegistries.ITEM.getKey(custom), custom);
        } catch (LinkageError e) {
            // Do not guess a denomination when running against a different configuration API.
            return null;
        }
    }
}
