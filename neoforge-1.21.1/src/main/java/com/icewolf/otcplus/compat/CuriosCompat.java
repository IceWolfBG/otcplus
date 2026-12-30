package com.icewolf.otcplus.compat;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.icewolf.otcplus.item.OtcPlusItems;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.UUID;

/** Optional Curios bridge: lets the goggles sit in the head curio slot and keep their +2 armor. */
public final class CuriosCompat {
    private static final ResourceLocation ARMOR_ID =
            ResourceLocation.fromNamespaceAndPath("otcplus", "atmosphere_goggles_armor");

    private CuriosCompat() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(CuriosCompat::setup);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> CuriosApi.registerCurio(OtcPlusItems.ATMOSPHERE_GOGGLES.get(),
                new ICurioItem() {
                    @Override
                    public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
                            SlotContext slotContext, ResourceLocation id, ItemStack stack) {
                        return armorModifiers(slotContext, id);
                    }

                    @Override
                    public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
                            SlotContext slotContext, UUID uuid, ItemStack stack) {
                        return armorModifiers(slotContext, ARMOR_ID);
                    }
                }));
    }

    private static Multimap<Holder<Attribute>, AttributeModifier> armorModifiers(
            SlotContext slotContext, ResourceLocation id) {
        Multimap<Holder<Attribute>, AttributeModifier> modifiers = HashMultimap.create();
        if ("head".equals(slotContext.identifier())) {
            modifiers.put(Attributes.ARMOR, new AttributeModifier(id, 2.0D,
                    AttributeModifier.Operation.ADD_VALUE));
        }
        return modifiers;
    }

    public static boolean isWearing(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(handler -> handler.isEquipped(OtcPlusItems.ATMOSPHERE_GOGGLES.get()))
                .orElse(false);
    }
}