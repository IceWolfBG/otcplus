package com.icewolf.otcplus.chairskin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * Server-authoritative storage of chair bindings, keyed by dimension + block pos.
 * Key format in NBT: "dimNamespace:dimPath#posLong" (distinct from network keys).
 */
public class ChairSkinData extends SavedData {
    private static final String DATA_NAME = "otcplus_chair_skins";
    private static final String KEY_SEP = "#";

    private final Map<String, ChairSkinEntry> bindings = new HashMap<>();

    public static ChairSkinData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                ChairSkinData::load, ChairSkinData::new, DATA_NAME);
    }

    private ChairSkinData() {}

    private static ChairSkinData load(CompoundTag tag) {
        ChairSkinData data = new ChairSkinData();
        ListTag list = tag.getList("bindings", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            String key = e.getString("key");
            ResourceLocation blockId = ResourceLocation.tryParse(e.getString("block"));
            if (key.isEmpty() || blockId == null) continue;
            data.bindings.put(key, new ChairSkinEntry(blockId, e.getInt("yaw")).normalizeOffset());
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<String, ChairSkinEntry> e : bindings.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("key", e.getKey());
            entry.putString("block", e.getValue().blockId().toString());
            entry.putInt("yaw", e.getValue().yawOffset());
            list.add(entry);
        }
        tag.put("bindings", list);
        return tag;
    }

    private static String key(String dimKey, BlockPos pos) {
        return dimKey + KEY_SEP + pos.asLong();
    }

    public ChairSkinEntry get(Level level, BlockPos pos) {
        return bindings.get(key(dimKey(level), pos));
    }

    public void set(Level level, BlockPos pos, ChairSkinEntry entry) {
        bindings.put(key(dimKey(level), pos), entry.normalizeOffset());
        setDirty();
    }

    public void clear(Level level, BlockPos pos) {
        if (bindings.remove(key(dimKey(level), pos)) != null) {
            setDirty();
        }
    }

    /** Drops every binding in a dimension, used on dimension unload cleanup if needed. */
    public void clearDimension(String dimKey) {
        bindings.keySet().removeIf(k -> k.startsWith(dimKey + KEY_SEP));
        setDirty();
    }

    public Map<String, ChairSkinEntry> all() {
        return bindings;
    }

    public static String dimKey(Level level) {
        ResourceLocation id = level.dimension().location();
        return id.getNamespace() + ":" + id.getPath();
    }

    /** Parses a stored key back into dimension key and pos, for full sync packets. */
    public static ParsedKey parseKey(String key) {
        int sep = key.lastIndexOf(KEY_SEP);
        if (sep < 0) return null;
        String dim = key.substring(0, sep);
        try {
            long posLong = Long.parseLong(key.substring(sep + 1));
            return new ParsedKey(dim, BlockPos.of(posLong));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public record ParsedKey(String dimKey, BlockPos pos) {}
}
