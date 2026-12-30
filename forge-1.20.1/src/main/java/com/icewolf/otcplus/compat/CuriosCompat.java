package com.icewolf.otcplus.compat;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.icewolf.otcplus.item.OtcPlusItems;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.UUID;

/** Optional 1.20.1 Curios bridge: lets the goggles sit in the head curio slot and keep their +2 armor. */
public final class CuriosCompat {
    private CuriosCompat() {}

    public static void register() {
        CuriosApi.registerCurio(OtcPlusItems.ATMOSPHERE_GOGGLES.get(), new ICurioItem() {
            @Override
            public Multimap<Attribute, AttributeModifier> getAttributeModifiers(
                    SlotContext slotContext, UUID uuid, ItemStack stack) {
                Multimap<Attribute, AttributeModifier> modifiers = HashMultimap.create();
                if ("head".equals(slotContext.identifier())) {
                    modifiers.put(Attributes.ARMOR, new AttributeModifier(uuid,
                            "otcplus:atmosphere_goggles_armor", 2.0D, AttributeModifier.Operation.ADDITION));
                }
                return modifiers;
            }
        });
    }

    public static boolean isWearing(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(handler -> handler.isEquipped(OtcPlusItems.ATMOSPHERE_GOGGLES.get()))
                .orElse(false);
    }
}