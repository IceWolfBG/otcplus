package com.icewolf.otcplus.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * The only entry point for registering a foreign chair as a restaurant seat.
 *
 * <p>Deliberately a dedicated item rather than an existing OTC object: an order belongs to a
 * specific customer and expires, and coins are money. A tag is just a tag.
 *
 * <p>No {@code useOn} override — the interaction runs through an event so we can cancel the
 * block's own right-click before the player gets seated on the chair we are trying to configure.
 */
public class SeatMarkerItem extends Item {
    public SeatMarkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.otcplus.seat_marker.tip.use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.otcplus.seat_marker.tip.rotate").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.otcplus.seat_marker.tip.clear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
