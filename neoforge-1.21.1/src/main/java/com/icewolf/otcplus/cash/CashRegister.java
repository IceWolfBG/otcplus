package com.icewolf.otcplus.cash;

import cn.breezeth.ordertocook.registry.ModItemGroups;
import com.icewolf.otcplus.OtcPlus;
import com.icewolf.otcplus.item.OtcPlusItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;

public final class CashRegister {
    static final String MOD_ID = OtcPlus.MOD_ID;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);
    static final Supplier<TillBlock> BLOCK = BLOCKS.register("cash_register", TillBlock::new);
    static final Supplier<BlockItem> ITEM = OtcPlusItems.ITEMS.register("cash_register", () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final Supplier<BlockEntityType<Till>> TILL = ENTITIES.register("cash_register", () -> BlockEntityType.Builder.of(Till::new, BLOCK.get()).build(null));
    static final Supplier<MenuType<TillMenu>> MENU = MENUS.register("cash_register", () -> IMenuTypeExtension.create((id,inv,buf) -> new TillMenu(id,buf.readNbt())));

    private CashRegister() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(CashRegister::tab);
        bus.addListener(TillNetwork::register);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey().equals(ModItemGroups.ORDER_GROUP.getKey()) || e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(ITEM.get());
        }
    }
}
