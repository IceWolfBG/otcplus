package com.icewolf.otcplus.review;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

final class ReviewData extends SavedData {
    final ReviewBook book = new ReviewBook();
    // GENERATED is synchronous, immediately before tagNpc for both players and maids.
    final java.util.Map<String,Integer> generated = new java.util.HashMap<>();
    long generatedTick = -1;

    static ReviewData get(ServerLevel world) {
        return world.getDataStorage().computeIfAbsent(new SavedData.Factory<>(ReviewData::new, (tag, provider) -> load(tag), null), "otcplus_reviews");
    }

    private static ReviewData load(CompoundTag tag) {
        ReviewData data = new ReviewData();
        data.book.read(tag);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        return book.save(tag);
    }
}
