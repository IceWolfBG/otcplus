package com.icewolf.otcplus.seat;

import cn.breezeth.ordertocook.api.PhysicalRestaurantCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.Set;
import java.util.UUID;

/**
 * Tells Order To Cook how to translate positions that live inside a Sable physical structure.
 * Without this the restaurant tries to walk customers to plot coordinates, which do not exist in
 * the visible world once the structure has moved.
 */
public final class SableCompat implements PhysicalRestaurantCompat {
    @Override
    public boolean isAvailable() {
        return ModList.get().isLoaded("sable");
    }

    @Override
    public BlockPos toWorldPosition(Level level, BlockPos pos) {
        return SableSeatBridge.toWorldPosition(level, pos);
    }

    @Override
    public UUID getStructureId(Level level, BlockPos pos) {
        return SableSeatBridge.structureId(level, pos);
    }

    @Override
    public Set<UUID> getConnectedStructureIds(Level level, BlockPos pos) {
        return SableSeatBridge.connectedStructureIds(level, pos);
    }
}
