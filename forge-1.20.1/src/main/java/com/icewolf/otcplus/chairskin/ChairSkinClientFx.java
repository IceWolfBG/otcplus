package com.icewolf.otcplus.chairskin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** Client-only chunk re-render helper. Keeps dedicated-server classloading safe. */
public final class ChairSkinClientFx {
    private ChairSkinClientFx() {}

    /** Mark the section around pos dirty so vanilla and Embeddium/Sodium rebuild it. */
    public static void markChunkDirty(Level level, BlockPos pos) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            Minecraft mc = Minecraft.getInstance();
            Level clientLevel = mc.level;
            if (clientLevel == null) return;
            if (level != null && !clientLevel.dimension().equals(level.dimension())) return;
            mc.levelRenderer.setBlocksDirty(
                    pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1,
                    pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
        });
    }
}
