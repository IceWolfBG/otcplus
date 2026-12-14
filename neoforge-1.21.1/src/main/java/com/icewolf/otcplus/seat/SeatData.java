package com.icewolf.otcplus.seat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Server-authoritative registry of seats, bucketed per dimension so the hot path (OTC scans tens
 * of thousands of positions per chair search) never builds a string key.
 */
public class SeatData extends SavedData {
    private static final String DATA_NAME = "otcplus_seats";

    /** Level -> data. Weak keys so unloaded levels can be collected. Main thread only. */
    private static final Map<ServerLevel, SeatData> CACHE = new WeakHashMap<>();

    private final Map<String, Map<Long, SeatRecord>> dims = new HashMap<>();
    /** Lazily rebuilt set of blocks that appear in any record; used as a cheap pre-filter. */
    private Set<Block> skinBlocks;

    public static SeatData of(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) return null;

        SeatData cached = CACHE.get(serverLevel);
        if (cached != null) return cached;

        SeatData created = serverLevel.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SeatData::new, SeatData::load, null), DATA_NAME);
        CACHE.put(serverLevel, created);
        return created;
    }

    private SeatData() {}

    private static SeatData load(CompoundTag tag, HolderLookup.Provider registries) {
        SeatData data = new SeatData();
        ListTag list = tag.getList("seats", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String dim = entry.getString("dim");
            long posLong = entry.getLong("pos");
            ResourceLocation skin = ResourceLocation.tryParse(entry.getString("skin"));
            if (dim.isEmpty() || skin == null) continue;

            Block block = BuiltInRegistries.BLOCK.containsKey(skin)
                    ? BuiltInRegistries.BLOCK.get(skin)
                    : null;
            int facing = entry.getInt("facing") & 3;
            float surface = entry.contains("surface")
                    ? entry.getFloat("surface")
                    : SeatRecord.DEFAULT_SURFACE;

            data.dims.computeIfAbsent(dim, d -> new HashMap<>())
                    .put(posLong, new SeatRecord(skin, block, facing, surface));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<String, Map<Long, SeatRecord>> dim : dims.entrySet()) {
            for (Map.Entry<Long, SeatRecord> e : dim.getValue().entrySet()) {
                SeatRecord record = e.getValue();
                CompoundTag entry = new CompoundTag();
                entry.putString("dim", dim.getKey());
                entry.putLong("pos", e.getKey());
                entry.putString("skin", record.skin().toString());
                entry.putInt("facing", record.normalizedFacing());
                entry.putFloat("surface", record.seatSurface());
                list.add(entry);
            }
        }
        tag.put("seats", list);
        return tag;
    }

    public static String dimKey(Level level) {
        ResourceLocation id = level.dimension().location();
        return id.getNamespace() + ":" + id.getPath();
    }

    public SeatRecord get(Level level, BlockPos pos) {
        Map<Long, SeatRecord> bucket = dims.get(dimKey(level));
        return bucket == null ? null : bucket.get(pos.asLong());
    }

    public void put(Level level, BlockPos pos, SeatRecord record) {
        dims.computeIfAbsent(dimKey(level), d -> new HashMap<>()).put(pos.asLong(), record);
        skinBlocks = null;
        setDirty();
    }

    public void remove(Level level, BlockPos pos) {
        Map<Long, SeatRecord> bucket = dims.get(dimKey(level));
        if (bucket != null && bucket.remove(pos.asLong()) != null) {
            skinBlocks = null;
            setDirty();
        }
    }

    /** Moves a record when Sable relocates the block it describes. */
    public void move(Level level, BlockPos from, BlockPos to) {
        Map<Long, SeatRecord> bucket = dims.get(dimKey(level));
        if (bucket == null) return;
        SeatRecord record = bucket.remove(from.asLong());
        if (record == null) return;
        bucket.put(to.asLong(), record);
        setDirty();
    }

    /**
     * Cheap pre-filter for OTC's scan loops: returns false for the overwhelming majority of
     * positions without touching the record map.
     */
    public boolean knowsBlock(Block block) {
        Set<Block> cached = skinBlocks;
        if (cached == null) {
            cached = new HashSet<>();
            for (Map<Long, SeatRecord> bucket : dims.values()) {
                for (SeatRecord record : bucket.values()) {
                    if (record.block() != null) cached.add(record.block());
                }
            }
            skinBlocks = cached;
        }
        return !cached.isEmpty() && cached.contains(block);
    }

    public boolean isEmpty() {
        for (Map<Long, SeatRecord> bucket : dims.values()) {
            if (!bucket.isEmpty()) return false;
        }
        return true;
    }

    /** Every record in a dimension, for load-time validation sweeps. */
    public Map<Long, SeatRecord> bucket(Level level) {
        Map<Long, SeatRecord> bucket = dims.get(dimKey(level));
        return bucket == null ? Map.of() : bucket;
    }
}
