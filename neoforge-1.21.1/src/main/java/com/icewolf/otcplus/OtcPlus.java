package com.icewolf.otcplus;

import cn.breezeth.ordertocook.api.PhysicalRestaurantCompatApi;
import com.icewolf.otcplus.cash.CashRegister;
import com.icewolf.otcplus.item.OtcPlusItems;
import com.icewolf.otcplus.seat.SableCompat;
import com.icewolf.otcplus.seat.SableSeats;
import com.icewolf.otcplus.seat.SeatNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(OtcPlus.MOD_ID)
public final class OtcPlus {
    public static final String MOD_ID = "otcplus";
    public static final Logger LOGGER = LoggerFactory.getLogger("OtcPlus");

    public OtcPlus(IEventBus modBus) {
        CashRegister.register(modBus);
        cn.breezeth.ordertocook.api.OrderLifecycleApi.register(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MOD_ID, "service"), 0,
                com.icewolf.otcplus.review.Reviews::lifecycle);
        OtcPlusItems.ITEMS.register(modBus);
        modBus.addListener(SeatNetwork::register);

        // Sable is optional: only touch its classes when it is actually present.
        SableSeats.init();
        if (SableSeats.available()) {
            PhysicalRestaurantCompatApi.register(new SableCompat());
        }

        LOGGER.debug("[OtcPlus] seat compat ready (sable: {})", SableSeats.available());
    }
}
