package com.icewolf.otcplus.item;

import cn.breezeth.ordertocook.registry.ModItemGroups;
import com.icewolf.otcplus.OtcPlus;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Item registry for OtcPlus. */
public final class OtcPlusItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, OtcPlus.MOD_ID);

    /**
     * Non-stacking on purpose: one tag is enough, and stacking tempts players into thinking it
     * gets used up when they mark a chair.
     */
    public static final RegistryObject<Item> SEAT_MARKER = ITEMS.register("seat_marker",
            () -> new SeatMarkerItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> ATMOSPHERE_GOGGLES = ITEMS.register("atmosphere_goggles",
            () -> new ArmoredAtmosphereGogglesItem(new Item.Properties()));

    private OtcPlusItems() {}

    /**
     * Goes straight into Order To Cook's own creative tab: the tag only makes sense next to the
     * chairs it can be applied to, and a separate tab for a single item would be noise.
     */
    @Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD,
            value = {Dist.CLIENT, Dist.DEDICATED_SERVER})
    public static final class CreativeTabs {
        @SubscribeEvent
        public static void addToTabs(BuildCreativeModeTabContentsEvent event) {
            if (event.getTabKey().equals(ModItemGroups.ORDER_GROUP.getKey())) {
                event.accept(SEAT_MARKER.get(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                event.accept(ATMOSPHERE_GOGGLES.get(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
        }
    }
}
