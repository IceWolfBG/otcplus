package com.icewolf.otcplus.seat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Physical seat-surface corrections for Yuushya Townscape furniture. */
final class YuushyaSeatProvider {
    private YuushyaSeatProvider() {}

    static Float surface(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null) return null;

        Float override = com.icewolf.otcplus.review.ReviewConfig.seatSurfaceOverride(id.toString());
        if (override != null) return override;

        if (!(id.getNamespace().equals("yuushya")
                || id.getNamespace().equals("yuushya_townscape"))) return null;

        String path = id.getPath().toLowerCase(java.util.Locale.ROOT);
        // These are the physical seat tops measured from the model seat boards.  The values are
        // deliberately separate from Yuushya's sit_pos because that value belongs to its tiny
        // invisible ChairEntity and is not the top of the visible collision model.
        if (path.equals("bar_stool") || path.startsWith("bar_stool_")) return 1.1875F;
        if (path.equals("office_chair") || path.startsWith("office_chair_")) return 0.6875F;
        if (path.equals("classroom_chair") || path.startsWith("classroom_chair_")
                || path.equals("class_chair") || path.startsWith("class_chair_")) return 0.625F;
        if (path.equals("gaming_chair") || path.startsWith("gaming_chair_")) return 0.625F;
        if (path.equals("chair6") || path.startsWith("chair6_")) return 0.625F;
        if (path.equals("monobloc") || path.startsWith("monobloc_")) return 0.6875F;
        if (path.equals("park_stool") || path.startsWith("park_stool_")) return 0.6875F;
        if (path.equals("park_bench") || path.startsWith("park_bench_")
                || path.equals("bench") || path.startsWith("bench_")) return 0.75F;
        if (path.equals("seat") || path.startsWith("seat_")) return 0.625F;
        if (path.equals("chair") || path.startsWith("chair_")) return 0.6875F;
        if (path.equals("couch") || path.startsWith("couch_")) return 0.625F;
        return null;
    }
}
