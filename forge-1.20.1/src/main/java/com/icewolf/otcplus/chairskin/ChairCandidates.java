package com.icewolf.otcplus.chairskin;

import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Builds the cached list of candidate blocks whose id/name suggests a chair. */
public final class ChairCandidates {
    private ChairCandidates() {}

    private static final String[] KEYWORDS = {"chair", "椅", "stool", "bench", "seat"};
    private static List<ResourceLocation> CACHE;

    public static List<ResourceLocation> get() {
        if (CACHE != null) return CACHE;
        List<ResourceLocation> out = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet()) {
            if (matches(id)) out.add(id);
        }
        out.sort(Comparator.comparing(ResourceLocation::toString));
        CACHE = out;
        return CACHE;
    }

    private static boolean matches(ResourceLocation id) {
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block instanceof ChairBlock) return false; // exclude OTC's own chair
        String path = id.getPath().toLowerCase(Locale.ROOT);
        String namespace = id.getNamespace().toLowerCase(Locale.ROOT);
        String name;
        try {
            name = I18n.get(block.getDescriptionId()).toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            name = "";
        }
        for (String kw : KEYWORDS) {
            if (path.contains(kw) || namespace.contains(kw) || name.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    public static String displayName(ResourceLocation id) {
        Block block = BuiltInRegistries.BLOCK.get(id);
        try {
            return I18n.get(block.getDescriptionId());
        } catch (Exception e) {
            return id.getPath();
        }
    }
}
