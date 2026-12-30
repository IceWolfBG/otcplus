package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.block.ChairBlock;
import com.icewolf.otcplus.seat.SeatClientCache;
import com.icewolf.otcplus.seat.SeatData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Local decoration scan around a customer seat.
 *
 * <p>Classification of a block comes from four layers, in order of precedence: config group
 * assignments, then the shipped vocabulary plus data-pack group tags and config keyword
 * additions, then the dimension tags and per-dimension config overrides (which can add the
 * block to an explicit bucket or remove it from a dimension), and finally the global exclusion
 * list. A single block may hit up to three vocabulary groups: main at full weight, second at
 * 0.2, third at 0.1.
 *
 * <p>Scoring is bucketed per semantic group: variants of the same kind of furniture (wood
 * types, colours) share one group's diminishing returns. Each dimension's raw score is capped
 * at {@link DecorRules#RAW_CAP} and then scaled down to 0..100, so one or two groups no longer
 * fill a dimension on their own.
 *
 * <p>Each 16x16x16 chunk section caches the compact list of its decor-contributing blocks
 * (position + class), reused by every seat whose window touches that section. The cache lives
 * on the section itself (see {@link DecorSectionHolder}) and is dropped by a mixin whenever a
 * block state in the section changes, so a scan is a short walk over a handful of lists
 * instead of a sweep over the whole 3D volume.
 */
final class DecorScanner {
    private static final String[] CATEGORIES = {"comfort", "beauty", "warmth", "entertainment", "luxury"};

    /** Per-block classification: up to three vocabulary hits (weighted) plus per-dimension overrides. */
    private static final class DecorClass {
        final int[] groups = new int[DecorRules.MAX_HITS];
        float[] weights = new float[DecorRules.MAX_HITS];
        int hits;
        final boolean[] explicit = new boolean[DecorRules.DIMENSIONS];
        final boolean[] blocked = new boolean[DecorRules.DIMENSIONS];

        /** Per-dimension bucket list: which group buckets this block feeds and with which weight. */
        final int[][] dimGroups = new int[DecorRules.DIMENSIONS][];
        final float[][] dimWeights = new float[DecorRules.DIMENSIONS][];

        /** Flattened non-zero (dimension, group, weight) entries used by the hot scan loop. */
        int flatCount;
        int[] flatDims = EMPTY_GROUPS;
        int[] flatGroups = EMPTY_GROUPS;
        float[] flatWeights = EMPTY_WEIGHTS;

        void addGroup(int group) {
            if (group < 0 || hits >= DecorRules.MAX_HITS) return;
            for (int i = 0; i < hits; i++) if (groups[i] == group) return;
            groups[hits] = group;
            weights[hits] = DecorRules.stackWeight(hits);
            hits++;
        }

        void remove(int dim) {
            blocked[dim] = true;
            explicit[dim] = false;
        }

        boolean isEmpty() {
            return flatCount == 0;
        }

        /** Bakes the per-dimension bucket additions once so scanning stays a tight loop. */
        void resolve() {
            for (int dim = 0; dim < DecorRules.DIMENSIONS; dim++) {
                if (blocked[dim]) {
                    dimGroups[dim] = EMPTY_GROUPS;
                    dimWeights[dim] = EMPTY_WEIGHTS;
                    continue;
                }
                float best = 0f;
                for (int i = 0; i < hits; i++) best = Math.max(best, DecorRules.factor(groups[i], dim));
                // A tag/config addition only pulls the block out of its vocabulary bucket when the
                // vocabulary alone gave it less than a full share of this dimension.
                if (explicit[dim] && best < 1.0f) {
                    dimGroups[dim] = new int[]{DecorRules.explicitGroup(dim)};
                    dimWeights[dim] = ONE;
                    continue;
                }
                int n = 0;
                for (int i = 0; i < hits; i++) if (DecorRules.factor(groups[i], dim) > 0f) n++;
                int[] gs = new int[n];
                float[] ws = new float[n];
                int k = 0;
                for (int i = 0; i < hits; i++) {
                    if (DecorRules.factor(groups[i], dim) <= 0f) continue;
                    gs[k] = groups[i];
                    ws[k] = weights[i];
                    k++;
                }
                dimGroups[dim] = gs;
                dimWeights[dim] = ws;
            }
            int total = 0;
            for (int dim = 0; dim < DecorRules.DIMENSIONS; dim++) total += dimGroups[dim].length;
            if (total == 0) {
                flatCount = 0;
                flatDims = EMPTY_GROUPS;
                flatGroups = EMPTY_GROUPS;
                flatWeights = EMPTY_WEIGHTS;
                return;
            }
            int[] dims = new int[total];
            int[] groups = new int[total];
            float[] weights = new float[total];
            int k = 0;
            for (int dim = 0; dim < DecorRules.DIMENSIONS; dim++) {
                int[] gs = dimGroups[dim];
                float[] ws = dimWeights[dim];
                for (int i = 0; i < gs.length; i++) {
                    dims[k] = dim;
                    groups[k] = gs[i];
                    weights[k] = ws[i];
                    k++;
                }
            }
            flatCount = k;
            flatDims = dims;
            flatGroups = groups;
            flatWeights = weights;
        }
    }

    private static final int[] EMPTY_GROUPS = new int[0];
    private static final float[] EMPTY_WEIGHTS = new float[0];
    private static final float[] ONE = {1.0f};

    /** Decor blocks of one chunk section, local position packed as {@code x | y << 4 | z << 8}. */
    private static final class SectionDecor {
        final int generation;
        final int revision;
        final int[] positions;
        final DecorClass[] classes;
        final int size;

        SectionDecor(int generation, int revision, int[] positions, DecorClass[] classes, int size) {
            this.generation = generation;
            this.revision = revision;
            this.positions = positions;
            this.classes = classes;
            this.size = size;
        }
    }

    // Which decor categories a block belongs to is a property of the block type (tags are
    // block-level and the config lists are id-based), so classify each block once instead of
    // running tags, vocabulary and config lookups for every scanned position.  Cleared
    // whenever the config reloads.
    private static final Map<Block, DecorClass> CLASSES = new ConcurrentHashMap<>();

    /** Palette-level pre-filter: sections without a single decor-contributing block are skipped whole. */
    private static final Predicate<BlockState> HAS_DECOR = state -> !classify(state).isEmpty();

    /** Bumped on config reload so cached section lists are rebuilt with the new rules. */
    private static volatile int generation;

    /** Server customers read a short-lived per-seat snapshot instead of scanning on every spawn. */
    private static final long SERVER_REFRESH_TICKS = 20L;
    private static final int SERVER_CACHE_LIMIT = 2048;

    private record ServerSnapshot(int generation, long refreshedAt, DecorSnapshot snapshot) {}

    private static final Map<ServerLevel, Map<Long, ServerSnapshot>> SERVER_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private DecorScanner() {}

    /** Drops the cached block classification after the review config was reloaded. */
    static void clearCache() {
        CLASSES.clear();
        generation++;
        DecorCacheRevisions.bump();
        SERVER_CACHE.clear();
    }

    /** Server-side capture anchored on the seat the customer actually occupies. */
    static DecorSnapshot capture(ServerLevel world, BlockPos seat) {
        long now = world.getGameTime();
        long key = seat.asLong();
        int gen = generation;
        Map<Long, ServerSnapshot> cache;
        synchronized (SERVER_CACHE) {
            cache = SERVER_CACHE.computeIfAbsent(world, level -> new HashMap<>());
        }
        synchronized (cache) {
            ServerSnapshot cached = cache.get(key);
            if (cached != null && cached.generation == gen
                    && now >= cached.refreshedAt && now - cached.refreshedAt < SERVER_REFRESH_TICKS) {
                return cached.snapshot;
            }
            SeatData seats = SeatData.of(world);
            Map<Long, ?> bucket = seats == null ? Map.of() : seats.bucket(world);
            DecorSnapshot snapshot = capture(world, seat, bucket);
            if (cache.size() >= SERVER_CACHE_LIMIT && !cache.containsKey(key)) cache.clear();
            cache.put(key, new ServerSnapshot(gen, now, snapshot));
            return snapshot;
        }
    }

    /**
     * Captures the same local decoration snapshot used for a real customer, from an arbitrary
     * seat anchor.  The client-side atmosphere glasses use this only for a visual preview.
     */
    static DecorSnapshot capture(Level world, BlockPos center) {
        String dimension = world.dimension().location().toString();
        return capture(world, center, SeatClientCache.entries(dimension));
    }

    private static DecorSnapshot capture(Level world, BlockPos center, Map<Long, ?> registeredSeats) {
        int horizontal = ReviewConfig.decorRadiusHorizontal();
        int down = ReviewConfig.decorRadiusDown();
        int up = ReviewConfig.decorRadiusUp();
        float[][] counts = new float[DecorRules.DIMENSIONS][DecorRules.groupCount()];
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();
        int minY = cy - down, maxY = cy + up;
        int radiusSqr = horizontal * horizontal;
        boolean checkSeats = !registeredSeats.isEmpty();

        for (int secX = (cx - horizontal) >> 4; secX <= (cx + horizontal) >> 4; secX++) {
            for (int secZ = (cz - horizontal) >> 4; secZ <= (cz + horizontal) >> 4; secZ++) {
                if (!world.hasChunk(secX, secZ)) continue;
                LevelChunk chunk = (LevelChunk) world.getChunk(secX, secZ);
                LevelChunkSection[] sections = chunk.getSections();
                int baseX = secX << 4, baseZ = secZ << 4;
                for (int secY = minY >> 4; secY <= maxY >> 4; secY++) {
                    int index = chunk.getSectionIndex(secY << 4);
                    if (index < 0 || index >= sections.length) continue;
                    LevelChunkSection section = sections[index];
                    if (section == null || section.hasOnlyAir()) continue;
                    SectionDecor decor = sectionDecor(section);
                    int baseY = secY << 4;
                    for (int i = 0; i < decor.size; i++) {
                        int local = decor.positions[i];
                        int y = baseY + ((local >> 4) & 15);
                        if (y < minY || y > maxY) continue;
                        int x = baseX + (local & 15);
                        int dx = x - cx;
                        if (dx < -horizontal || dx > horizontal) continue;
                        int z = baseZ + ((local >> 8) & 15);
                        int dz = z - cz;
                        if (dz < -horizontal || dz > horizontal) continue;
                        if (dx * dx + dz * dz > radiusSqr) continue;
                        // Registered seats are measurement points, not decoration.
                        if (checkSeats && registeredSeats.containsKey(BlockPos.asLong(x, y, z))) continue;
                        DecorClass type = decor.classes[i];
                        int[] dims = type.flatDims;
                        int[] groups = type.flatGroups;
                        float[] weights = type.flatWeights;
                        for (int k = 0, n = type.flatCount; k < n; k++) {
                            counts[dims[k]][groups[k]] += weights[k];
                        }
                    }
                }
            }
        }
        int[] scores = new int[DecorRules.DIMENSIONS];
        for (int dim = 0; dim < DecorRules.DIMENSIONS; dim++) scores[dim] = score(counts[dim], dim);
        return DecorSnapshot.fromScores(scores[DecorRules.COMFORT], scores[DecorRules.BEAUTY],
                scores[DecorRules.WARMTH], scores[DecorRules.ENTERTAINMENT], scores[DecorRules.LUXURY]);
    }

    /**
     * Signature of the cached sections covering {@code center}'s scan window.  Unchanged
     * signature means no block inside the window changed since the last scan, so the client
     * can skip recomputing that seat entirely.
     */
    static int loadedChunkMask(Level world, BlockPos center) {
        int horizontal = ReviewConfig.decorRadiusHorizontal();
        int minX = (center.getX() - horizontal) >> 4, maxX = (center.getX() + horizontal) >> 4;
        int minZ = (center.getZ() - horizontal) >> 4, maxZ = (center.getZ() + horizontal) >> 4;
        int mask = 0, bit = 0;
        for (int secX = minX; secX <= maxX; secX++) {
            for (int secZ = minZ; secZ <= maxZ; secZ++) {
                if (world.hasChunk(secX, secZ)) mask |= 1 << bit;
                bit++;
            }
        }
        return mask;
    }

    static long windowSignature(Level world, BlockPos center) {
        int horizontal = ReviewConfig.decorRadiusHorizontal();
        int minY = center.getY() - ReviewConfig.decorRadiusDown();
        int maxY = center.getY() + ReviewConfig.decorRadiusUp();
        int cx = center.getX(), cz = center.getZ();
        long signature = 17L;
        for (int secX = (cx - horizontal) >> 4; secX <= (cx + horizontal) >> 4; secX++) {
            for (int secZ = (cz - horizontal) >> 4; secZ <= (cz + horizontal) >> 4; secZ++) {
                if (!world.hasChunk(secX, secZ)) continue;
                LevelChunk chunk = (LevelChunk) world.getChunk(secX, secZ);
                LevelChunkSection[] sections = chunk.getSections();
                for (int secY = minY >> 4; secY <= maxY >> 4; secY++) {
                    int index = chunk.getSectionIndex(secY << 4);
                    if (index < 0 || index >= sections.length) continue;
                    LevelChunkSection section = sections[index];
                    if (section == null || section.hasOnlyAir()) continue;
                    signature = signature * 31L + sectionDecor(section).revision;
                }
            }
        }
        return signature;
    }

    private static SectionDecor sectionDecor(LevelChunkSection section) {
        int gen = generation;
        Object cached = ((DecorSectionHolder) section).otcplus$decorCache();
        if (cached instanceof SectionDecor decor && decor.generation == gen) return decor;
        SectionDecor built = buildSection(section, gen);
        ((DecorSectionHolder) section).otcplus$setDecorCache(built);
        return built;
    }

    /** Builds the compact decor list for a section once; empty sections cost only a palette check. */
    private static SectionDecor buildSection(LevelChunkSection section, int gen) {
        int revision = DecorCacheRevisions.current();
        if (section.hasOnlyAir() || !section.maybeHas(HAS_DECOR)) {
            return new SectionDecor(gen, revision, new int[0], new DecorClass[0], 0);
        }
        int[] positions = new int[32];
        DecorClass[] classes = new DecorClass[32];
        int size = 0;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = section.getBlockState(x, y, z);
                    if (state.isAir()) continue;
                    DecorClass type = classify(state);
                    if (type.isEmpty()) continue;
                    // Native OTC chairs are seats, never decoration.
                    if (state.getBlock() instanceof ChairBlock) continue;
                    if (size == positions.length) {
                        positions = Arrays.copyOf(positions, size * 2);
                        classes = Arrays.copyOf(classes, size * 2);
                    }
                    positions[size] = x | (y << 4) | (z << 8);
                    classes[size] = type;
                    size++;
                }
            }
        }
        return new SectionDecor(gen, revision, positions, classes, size);
    }

    private static DecorClass classify(BlockState state) {
        Block block = state.getBlock();
        DecorClass cached = CLASSES.get(block);
        if (cached != null) return cached;

        DecorClass type = new DecorClass();
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        if (!ReviewConfig.decorExcluded(id)) {
            // Config assignments win over everything, including the blacklist.
            int[] assigned = DecorRules.assignedGroups(id);
            if (assigned != null) {
                for (int group : assigned) type.addGroup(group);
            } else if (!DecorRules.blacklisted(id)) {
                // Data-pack group tags first (explicit author intent), then keyword vocabulary.
                for (int g = 0; g < DecorTags.groupTagCount(); g++) {
                    if (state.is(DecorTags.group(g))) type.addGroup(g);
                }
                List<Integer> matched = DecorRules.matchingGroups(id);
                for (int i = 0; i < matched.size(); i++) type.addGroup(matched.get(i));
            }
            boolean[] tagged = {
                    state.is(DecorTags.COMFORT), state.is(DecorTags.BEAUTY), state.is(DecorTags.WARMTH),
                    state.is(DecorTags.ENTERTAINMENT), state.is(DecorTags.LUXURY)
            };
            for (int dim = 0; dim < DecorRules.DIMENSIONS; dim++) {
                int override = ReviewConfig.decorOverride(CATEGORIES[dim], id);
                if (override < 0) type.remove(dim);
                else if (tagged[dim] || override > 0) type.explicit[dim] = true;
            }
        }
        type.resolve();
        CLASSES.put(block, type);
        return type;
    }

    /** Raw weighted counts -> per-dimension raw score (capped at RAW_CAP) -> scaled 0..100 score. */
    private static int score(float[] counts, int dim) {
        float raw = 0f;
        for (int group = 0; group < counts.length; group++) {
            float n = counts[group];
            if (n <= 0f) continue;
            float factor = DecorRules.factor(group, dim);
            if (factor <= 0f) continue;
            float first = Math.min(3f, n) * 10f;
            float second = Math.min(3f, Math.max(0f, n - 3f)) * 5f;
            float third = Math.min(4f, Math.max(0f, n - 6f)) * 2f;
            raw += (first + second + third) * factor;
        }
        float capped = Math.min(DecorRules.RAW_CAP, raw);
        int scaled = Math.round(capped * 100f / DecorRules.RAW_CAP);
        return Math.max(0, Math.min(100, scaled));
    }
}