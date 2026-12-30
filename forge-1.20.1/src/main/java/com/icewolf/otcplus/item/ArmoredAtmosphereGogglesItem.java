package com.icewolf.otcplus.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;

import java.util.UUID;

/** Forge 1.20.1 variant: the goggles grant armor only while worn on the head, without durability. */
final class ArmoredAtmosphereGogglesItem extends AtmosphereGogglesItem {
    private static final UUID ARMOR_UUID = UUID.fromString("3f6f2d36-0e5f-4b4c-9f8d-2f0c1a7b6e21");

    ArmoredAtmosphereGogglesItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        Multimap<Attribute, AttributeModifier> base = super.getDefaultAttributeModifiers(slot);
        if (slot != EquipmentSlot.HEAD) return base;
        return ImmutableMultimap.<Attribute, AttributeModifier>builder()
                .putAll(base)
                .put(Attributes.ARMOR, new AttributeModifier(ARMOR_UUID, "otcplus:atmosphere_goggles_armor",
                        2.0D, AttributeModifier.Operation.ADDITION))
                .build();
    }
}