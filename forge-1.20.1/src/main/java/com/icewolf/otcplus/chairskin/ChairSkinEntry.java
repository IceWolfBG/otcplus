package com.icewolf.otcplus.chairskin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** One chair skin binding: which block to mimic and how its facing is offset. */
public record ChairSkinEntry(ResourceLocation blockId, int yawOffset) {
    public static final int[] YAW_STEPS = {0, 90, 180, 270};

    public ChairSkinEntry normalizeOffset() {
        int o = ((yawOffset % 360) + 360) % 360;
        if (o != yawOffset) {
            return new ChairSkinEntry(blockId, o);
        }
        return this;
    }

    public boolean blockExists() {
        return BuiltInRegistries.BLOCK.containsKey(blockId);
    }
}
