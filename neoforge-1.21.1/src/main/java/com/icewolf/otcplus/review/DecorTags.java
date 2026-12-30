package com.icewolf.otcplus.review;

import com.icewolf.otcplus.OtcPlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Data-pack extension points for third-party furniture mods. */
final class DecorTags {
    static final TagKey<Block> COMFORT = tag("comfort");
    static final TagKey<Block> BEAUTY = tag("beauty");
    static final TagKey<Block> WARMTH = tag("warmth");
    static final TagKey<Block> ENTERTAINMENT = tag("entertainment");
    static final TagKey<Block> LUXURY = tag("luxury");

    /** One tag per semantic group: {@code #otcplus:decor/group/<name>}. */
    private static final TagKey<Block>[] GROUPS = buildGroups();

    private DecorTags() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "decor/" + path));
    }

    @SuppressWarnings("unchecked")
    private static TagKey<Block>[] buildGroups() {
        List<String> names = DecorRules.groupNames();
        TagKey<Block>[] tags = new TagKey[names.size()];
        for (int i = 0; i < tags.length; i++) tags[i] = tag("group/" + names.get(i));
        return tags;
    }

    static TagKey<Block> group(int index) {
        return GROUPS[index];
    }

    static int groupTagCount() {
        return GROUPS.length;
    }
}