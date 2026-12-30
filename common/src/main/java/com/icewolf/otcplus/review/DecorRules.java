package com.icewolf.otcplus.review;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generic furniture / decoration vocabulary that maps third-party block ids onto the five
 * atmosphere dimensions.
 *
 * <p>Nothing here names a specific mod: a block is classified by the words in its registry path
 * ("oak_sofa", "brass_pendant_lamp", "dining_table"). Data-pack group tags, config keyword
 * additions and config group assignments stay available for anything the vocabulary misses or
 * to force a block into a specific group.
 *
 * <p>Counts are bucketed per semantic group, not per block id: eleven wood variants of the
 * same chair or sixteen colours of the same lamp form one group and share its diminishing
 * returns. A single block may hit up to three groups: the main hit at full weight, the second
 * at 0.2 and the third at 0.1.
 */
final class DecorRules {
    static final int COMFORT = 0, BEAUTY = 1, WARMTH = 2, ENTERTAINMENT = 3, LUXURY = 4;
    static final int DIMENSIONS = 5;

    /** Raw score after which a dimension is considered full; the visible score is this scaled to 0..100. */
    static final float RAW_CAP = 150f;

    /** Stack weights for the first, second and third group a single block hits. */
    private static final float[] STACK = {1.0f, 0.2f, 0.1f};
    static final int MAX_HITS = STACK.length;

    /** Share of a group's score that lands in the group's primary dimension. */
    private static final float PRIMARY = 1.0f;
    /** Share of a group's score that lands in the group's secondary dimension. */
    private static final float SECONDARY = 0.5f;
    /** Small trinkets (single flowers, plates, incense) are worth less than furniture. */
    private static final float ACCENT = 0.4f;

    enum Tier { MAIN, ACCENT }

    record Group(String name, int primary, int secondary, Tier tier, List<String> keywords) {
        float factor(int dim) {
            float base = dim == primary ? PRIMARY : dim == secondary ? SECONDARY : 0f;
            return tier == Tier.ACCENT ? base * ACCENT : base;
        }
    }

    private static Group main(String name, int primary, int secondary, String... keywords) {
        return new Group(name, primary, secondary, Tier.MAIN, List.of(keywords));
    }

    private static Group accent(String name, int primary, int secondary, String... keywords) {
        return new Group(name, primary, secondary, Tier.ACCENT, List.of(keywords));
    }

    private static final List<Group> VOCABULARY = List.of(
            main("sofa", COMFORT, -1, "sofa", "couch", "settee", "armchair", "loveseat", "chaise", "beanbag", "ottoman", "pouf", "futon"),
            main("table", COMFORT, -1, "table", "desk", "counter", "vanity"),
            main("cabinet", COMFORT, -1, "cabinet", "cupboard", "drawer", "dresser", "wardrobe", "closet", "sideboard", "credenza"),
            main("rug", COMFORT, -1, "carpet", "rug", "mat", "tatami", "doormat", "cushion"),
            main("curtain", BEAUTY, COMFORT, "curtain", "drape", "blind", "blindwall", "shutter", "valance", "awning"),
            main("light", WARMTH, -1, "lamp", "lantern", "light", "lights", "lighting", "pendant", "sconce", "candle", "candlestick", "candelabra", "bulb", "neon"),
            main("chandelier", LUXURY, WARMTH, "chandelier", "crystal_lamp", "ceiling_lamp"),
            main("hearth", WARMTH, -1, "fireplace", "hearth", "chimney", "stove", "oven", "grill", "bbq", "smoker", "campfire", "brazier", "kitchen", "cooking", "fridge", "cooler"),
            accent("flora", BEAUTY, -1, "flower", "plant", "vase", "potted", "flowerpot", "planter", "bouquet", "bonsai", "fern", "succulent", "ivy", "vine", "hedge", "cactus", "bush"),
            main("wallart", BEAUTY, LUXURY, "painting", "picture", "poster", "mural", "tapestry", "mirror", "photo", "frame"),
            main("ornament", BEAUTY, -1, "statue", "sculpture", "bust", "figurine", "ornament", "curio", "trinket"),
            main("reading", ENTERTAINMENT, BEAUTY, "book", "bookshelf", "bookcase", "library", "magazine", "shelf", "shelves", "comic"),
            main("clock", LUXURY, BEAUTY, "clock", "hourglass", "antique", "grandfather"),
            main("music", ENTERTAINMENT, -1, "jukebox", "record", "vinyl", "gramophone", "phonograph", "radio", "speaker", "stereo", "music", "piano", "guitar", "violin", "cello", "drum", "organ", "harp", "sax", "trumpet", "flute", "audio"),
            main("screen", ENTERTAINMENT, -1, "tv", "television", "arcade", "console", "chess", "billiard", "dart", "pinball", "trampoline", "game", "games", "monitor"),
            main("aquatic", ENTERTAINMENT, LUXURY, "aquarium", "fish_tank", "fishbowl", "terrarium", "paludarium"),
            main("bar", ENTERTAINMENT, LUXURY, "bar", "wine", "bottle", "keg", "goblet", "chalice", "glassware", "shaker", "cocktail", "cellar", "brewery"),
            accent("bakery", WARMTH, -1, "tea", "coffee", "kettle", "teapot", "cake", "cupcake", "bread", "pastry", "croissant", "cookie", "dessert", "fruit", "plate", "platter", "bakery", "bakeries", "pudding", "pie", "basket"),
            main("showcase", LUXURY, -1, "trophy", "medal", "award", "showcase", "display_cabinet", "display_case", "vitrine", "throne", "podium", "crown"),
            accent("incense", WARMTH, BEAUTY, "incense", "aroma", "diffuser", "scent", "potpourri"),
            main("precious", LUXURY, -1, "gold", "gilded", "silver", "platinum", "brass", "crystal", "marble", "jade", "diamond", "emerald", "ruby", "amethyst", "onyx", "ivory", "ornate", "royal", "imperial", "luxury", "fancy", "porcelain"),
            accent("bath", COMFORT, -1, "bath", "bathtub", "basin", "toilet", "shower", "towel", "soap")
    );

    private static final Map<String, Integer> GROUP_INDEX = buildIndex();

    private static Map<String, Integer> buildIndex() {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < VOCABULARY.size(); i++) map.put(VOCABULARY.get(i).name(), i);
        return Map.copyOf(map);
    }

    /**
     * Tokens that must never feed the vocabulary. Seats are left out on purpose (the seat itself
     * is the measurement point, not decoration), as are functional blocks and building parts
     * whose ids happen to contain a furniture word ("crafting_table", "smithing_table", ...).
     */
    private static final List<String> EXCLUDED = List.of(
            "chair", "chairs", "stool", "stools", "bench", "benches", "seat", "seats", "seating", "sittable",
            "chest", "chests", "barrel", "barrels", "crate", "crates", "shulker", "hopper", "dispenser", "dropper",
            "crafting", "enchanting", "smithing", "fletching", "cartography", "furnace", "anvil", "grindstone",
            "stonecutter", "brewing", "loom", "composter", "cauldron", "lightning",
            "machine", "generator", "cable", "pipe", "terminal", "controller",
            "door", "trapdoor", "fence", "gate", "sign", "button", "lever", "rail", "pane", "bars"
    );

    /** Extra keywords per group from config, merged with the built-in keyword list. */
    private static volatile Map<Integer, List<String>> extraKeywords = Map.of();

    private record Assignment(String pattern, int[] groups) {}

    /** Config group assignments: first matching pattern decides the block's groups. */
    private static volatile List<Assignment> assignments = List.of();

    private DecorRules() {}

    /** Number of vocabulary groups; explicit (tag/config) groups follow at {@link #explicitGroup}. */
    static int vocabularySize() { return VOCABULARY.size(); }

    static int explicitGroup(int dim) { return VOCABULARY.size() + dim; }

    static int groupCount() { return VOCABULARY.size() + DIMENSIONS; }

    static List<String> groupNames() {
        List<String> names = new ArrayList<>(VOCABULARY.size());
        for (Group group : VOCABULARY) names.add(group.name());
        return names;
    }

    static int groupIndex(String name) {
        Integer index = GROUP_INDEX.get(name.toLowerCase(Locale.ROOT));
        return index == null ? -1 : index;
    }

    static float stackWeight(int hit) {
        return hit >= 0 && hit < STACK.length ? STACK[hit] : 0f;
    }

    static float factor(int group, int dim) {
        if (group < 0) return 0f;
        if (group < VOCABULARY.size()) return VOCABULARY.get(group).factor(dim);
        return group - VOCABULARY.size() == dim ? 1.0f : 0f;
    }

    /** Whole-block exclusion from the vocabulary, independent of config or data packs. */
    static boolean blacklisted(String id) {
        for (String token : tokens(id)) {
            for (String word : EXCLUDED) {
                if (token.equals(word) || (word.length() >= 4 && token.startsWith(word))) return true;
            }
        }
        return false;
    }

    /**
     * Parses the two config extension lists. Keyword entries look like {@code group=word1,word2}
     * and append keywords to an existing group; assignment entries look like
     * {@code block_pattern=group1,group2} and override keyword matching for matching blocks.
     */
    static void configure(List<String> keywordSpecs, List<String> assignmentSpecs) {
        Map<Integer, List<String>> keywords = new HashMap<>();
        if (keywordSpecs != null) {
            for (String spec : keywordSpecs) {
                if (spec == null) continue;
                int split = spec.indexOf('=');
                if (split <= 0 || split >= spec.length() - 1) continue;
                int group = groupIndex(spec.substring(0, split).trim());
                if (group < 0) continue;
                List<String> words = keywords.computeIfAbsent(group, g -> new ArrayList<>());
                for (String raw : spec.substring(split + 1).split(",")) {
                    String word = raw.trim().toLowerCase(Locale.ROOT);
                    if (!word.isEmpty()) words.add(word);
                }
            }
        }
        extraKeywords = keywords.isEmpty() ? Map.of() : Map.copyOf(keywords);

        List<Assignment> parsed = new ArrayList<>();
        if (assignmentSpecs != null) {
            for (String spec : assignmentSpecs) {
                if (spec == null) continue;
                int split = spec.indexOf('=');
                if (split <= 0 || split >= spec.length() - 1) continue;
                String pattern = spec.substring(0, split).trim();
                if (pattern.isEmpty()) continue;
                List<Integer> groups = new ArrayList<>();
                for (String raw : spec.substring(split + 1).split(",")) {
                    int group = groupIndex(raw.trim());
                    if (group >= 0 && !groups.contains(group) && groups.size() < MAX_HITS) groups.add(group);
                }
                if (groups.isEmpty()) continue;
                int[] array = new int[groups.size()];
                for (int i = 0; i < array.length; i++) array[i] = groups.get(i);
                parsed.add(new Assignment(pattern, array));
            }
        }
        assignments = parsed.isEmpty() ? List.of() : List.copyOf(parsed);
    }

    /** Config-assigned groups for this block id in listed order, or null when no pattern matches. */
    static int[] assignedGroups(String id) {
        List<Assignment> current = assignments;
        if (current.isEmpty()) return null;
        for (Assignment assignment : current) {
            if (glob(assignment.pattern(), id)) return assignment.groups();
        }
        return null;
    }

    /** Vocabulary groups whose keywords match the block id, in declaration order. */
    static List<Integer> matchingGroups(String id) {
        List<String> tokens = tokens(id);
        List<Integer> result = new ArrayList<>();
        Map<Integer, List<String>> extra = extraKeywords;
        for (int i = 0; i < VOCABULARY.size(); i++) {
            Group group = VOCABULARY.get(i);
            if (matchesAny(tokens, group.keywords()) || matchesAny(tokens, extra.get(i))) result.add(i);
        }
        return result;
    }

    private static List<String> tokens(String id) {
        int split = id.indexOf(':');
        String path = split >= 0 ? id.substring(split + 1) : id;
        String[] parts = path.toLowerCase(Locale.ROOT).split("_");
        List<String> tokens = new ArrayList<>(parts.length);
        for (String part : parts) if (!part.isEmpty()) tokens.add(part);
        return tokens;
    }

    private static boolean matchesAny(List<String> tokens, List<String> keywords) {
        if (keywords == null) return false;
        for (String keyword : keywords) {
            if (containsPhrase(tokens, keyword.split("_"))) return true;
        }
        return false;
    }

    private static boolean containsPhrase(List<String> tokens, String[] phrase) {
        outer:
        for (int start = 0; start + phrase.length <= tokens.size(); start++) {
            for (int i = 0; i < phrase.length; i++) {
                if (!tokenMatches(tokens.get(start + i), phrase[i])) continue outer;
            }
            return true;
        }
        return false;
    }

    /**
     * Whole-token match, with prefix/suffix tolerance for words of four letters or more so
     * "lamp" catches "lamps" and "flower" catches "sunflower", while "pot" or "mat" stay exact.
     */
    private static boolean tokenMatches(String token, String keyword) {
        if (token.equals(keyword)) return true;
        if (keyword.length() < 4) return false;
        return token.startsWith(keyword) || token.endsWith(keyword);
    }

    // ------------------------------------------------------------------ config pattern lists

    /** Case-sensitive glob match supporting {@code *} wildcards. */
    static boolean glob(String pattern, String id) {
        int p = 0, i = 0, star = -1, mark = 0;
        while (i < id.length()) {
            if (p < pattern.length() && (pattern.charAt(p) == '?' || pattern.charAt(p) == id.charAt(i))) {
                p++;
                i++;
            } else if (p < pattern.length() && pattern.charAt(p) == '*') {
                star = p++;
                mark = i;
            } else if (star >= 0) {
                p = star + 1;
                i = ++mark;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') p++;
        return p == pattern.length();
    }

    /**
     * Evaluates a config list of exact ids / glob patterns. A leading {@code !} removes the block
     * from that dimension and wins over any positive entry.
     *
     * @return +1 added, -1 removed, 0 not mentioned
     */
    static int override(List<String> patterns, String id) {
        if (patterns == null || patterns.isEmpty()) return 0;
        int result = 0;
        for (String raw : patterns) {
            if (raw == null || raw.isEmpty()) continue;
            if (raw.charAt(0) == '!') {
                if (glob(raw.substring(1), id)) return -1;
            } else if (glob(raw, id)) {
                result = 1;
            }
        }
        return result;
    }

    /** Whether any pattern in the list matches the block id (used for the global exclusion list). */
    static boolean any(List<String> patterns, String id) {
        if (patterns == null || patterns.isEmpty()) return false;
        for (String raw : patterns) {
            if (raw != null && !raw.isEmpty() && glob(raw, id)) return true;
        }
        return false;
    }
}