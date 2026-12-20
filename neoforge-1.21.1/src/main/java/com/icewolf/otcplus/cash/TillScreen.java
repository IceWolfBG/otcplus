package com.icewolf.otcplus.cash;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class TillScreen extends TillPanel {
    TillScreen(TillMenu menu, Inventory inv, Component title) {
        super(menu,inv,title,ResourceLocation.fromNamespaceAndPath(CashRegister.MOD_ID,"textures/gui/till.png"));
    }
}
