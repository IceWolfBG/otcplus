package com.icewolf.otcplus.cash;

import cn.breezeth.ordertocook.registry.ModItemGroups;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import com.icewolf.otcplus.OtcPlus;
import com.icewolf.otcplus.item.OtcPlusItems;
import net.minecraftforge.registries.*;

public final class CashRegister {
    public static final String MOD_ID = OtcPlus.MOD_ID;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MOD_ID);
    static final RegistryObject<TillBlock> BLOCK = BLOCKS.register("cash_register", TillBlock::new);
    static final RegistryObject<Item> ITEM = OtcPlusItems.ITEMS.register("cash_register", () -> new BlockItem(BLOCK.get(),new Item.Properties()));
    static final RegistryObject<BlockEntityType<Till>> TILL = ENTITIES.register("cash_register", () -> BlockEntityType.Builder.of(Till::new, BLOCK.get()).build(null));
    static final RegistryObject<MenuType<TillMenu>> MENU = MENUS.register("cash_register", () -> IForgeMenuType.create((id,inv,buf) -> new TillMenu(id,buf.readNbt())));

    private CashRegister() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(CashRegister::tab);
        MinecraftForge.EVENT_BUS.addListener(CashRegister::remapLegacy);
        TillNetwork.init();
    }

    static final String LEGACY_ID = "order_cash_register";

    private static void remapLegacy(MissingMappingsEvent event) {
        remap(event, Registries.BLOCK, BLOCK.get());
        remap(event, Registries.ITEM, ITEM.get());
        remap(event, Registries.BLOCK_ENTITY_TYPE, TILL.get());
        remap(event, Registries.MENU, MENU.get());
    }

    private static <T> void remap(MissingMappingsEvent event,
            net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<T>> key, T target) {
        for (var mapping : event.getMappings(key, LEGACY_ID)) {
            if ("cash_register".equals(mapping.getKey().getPath())) mapping.remap(target);
        }
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey().equals(ModItemGroups.ORDER_GROUP.getKey()) || e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(ITEM);
        }
    }
}
