package com.icewolf.otcplus.item;

import cn.breezeth.ordertocook.registry.ModItemGroups;
import com.icewolf.otcplus.OtcPlus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item registry for OtcPlus. */
public final class OtcPlusItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(OtcPlus.MOD_ID);

    /**
     * Non-stacking on purpose: one tag is enough, and stacking tempts players into thinking it
     * gets used up when they mark a chair.
     */
    public static final DeferredItem<Item> SEAT_MARKER = ITEMS.register("seat_marker",
            () -> new SeatMarkerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> ATMOSPHERE_GOGGLES = ITEMS.register("atmosphere_goggles",
            () -> new AtmosphereGogglesItem(new Item.Properties().attributes(
                    ItemAttributeModifiers.builder()
                            .add(Attributes.ARMOR,
                                    new AttributeModifier(ResourceLocation.fromNamespaceAndPath(
                                            OtcPlus.MOD_ID, "atmosphere_goggles_armor"),
                                            2.0D, AttributeModifier.Operation.ADD_VALUE),
                                    EquipmentSlotGroup.HEAD)
                            .build())));

    private OtcPlusItems() {}

    /**
     * Goes straight into Order To Cook's own creative tab: the tag only makes sense next to the
     * chairs it can be applied to.
     */
    @EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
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
