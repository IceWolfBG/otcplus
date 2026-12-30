package com.icewolf.otcplus;

import com.icewolf.otcplus.cash.CashRegister;
import com.icewolf.otcplus.item.OtcPlusItems;
import com.icewolf.otcplus.seat.SeatNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(OtcPlus.MOD_ID)
public final class OtcPlus {
    public static final String MOD_ID = "otcplus";
    public static final Logger LOGGER = LogManager.getLogger("OtcPlus");

    public OtcPlus() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        com.icewolf.otcplus.review.ReviewConfig.register();
        CashRegister.register(modBus);
        cn.breezeth.ordertocook.api.OrderLifecycleApi.register(
                new net.minecraft.resources.ResourceLocation(MOD_ID, "service"), 0,
                com.icewolf.otcplus.review.Reviews::lifecycle);
        OtcPlusItems.ITEMS.register(modBus);
        modBus.addListener(this::setup);
        if (FMLEnvironment.dist == Dist.CLIENT && ModList.get().isLoaded("curios")) {
            com.icewolf.otcplus.compat.CuriosRendererCompat.init(modBus);
        }
    }

    private void setup(final FMLCommonSetupEvent event) {
        SeatNetwork.register();
        if (ModList.get().isLoaded("curios")) {
            event.enqueueWork(() -> {
                com.icewolf.otcplus.compat.CuriosCompat.register();
                com.icewolf.otcplus.review.GogglesWorn.setExtra(
                        com.icewolf.otcplus.compat.CuriosCompat::isWearing);
            });
        }
        // The appearance-swapping module is retired: replacing an OTC chair with a foreign block
        // turns that chair into a free source of that block. Seats are now granted, not lent.
        LOGGER.debug("[OtcPlus] setup complete (seat tags and cash register)");
    }
}
