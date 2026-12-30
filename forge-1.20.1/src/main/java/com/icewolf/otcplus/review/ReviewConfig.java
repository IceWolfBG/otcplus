package com.icewolf.otcplus.review;

import com.icewolf.otcplus.OtcPlus;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;

import java.util.LinkedHashSet;
import java.util.List;

/** Common server settings, split by feature under config/otcplus/. */
@Mod.EventBusSubscriber(modid = OtcPlus.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ReviewConfig {
    private static final ForgeConfigSpec.Builder REVIEW_BUILDER = new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.Builder DECOR_BUILDER = new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.Builder SEAT_BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec REVIEW_SPEC;
    public static final ForgeConfigSpec DECOR_SPEC;
    public static final ForgeConfigSpec SEAT_SPEC;

    // review.toml
    private static final ForgeConfigSpec.IntValue MEAL_CAP;
    private static final ForgeConfigSpec.IntValue PATIENCE_CAP;

    // decor.toml
    private static final ForgeConfigSpec.IntValue DECOR_RADIUS_HORIZONTAL;
    private static final ForgeConfigSpec.IntValue DECOR_RADIUS_DOWN;
    private static final ForgeConfigSpec.IntValue DECOR_RADIUS_UP;
    private static final ForgeConfigSpec.IntValue DECOR_TRAFFIC_CAP;
    private static final ForgeConfigSpec.IntValue DECOR_SAMPLE_WINDOW;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_EXCLUDED_BLOCKS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_COMFORT_BLOCKS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_BEAUTY_BLOCKS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_WARMTH_BLOCKS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_ENTERTAINMENT_BLOCKS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_LUXURY_BLOCKS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_VOCABULARY_KEYWORDS;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> DECOR_GROUP_ASSIGNMENTS;

    // seat.toml
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> SEAT_SURFACE_OVERRIDES;

    private static volatile int mealCap = 150;
    private static volatile int patienceCap = 50;
    private static volatile int decorRadiusHorizontal = 6;
    private static volatile int decorRadiusDown = 3;
    private static volatile int decorRadiusUp = 5;
    private static volatile int decorTrafficCap = 10;
    private static volatile int decorSampleWindow = 64;
    private static volatile List<String> decorExcludedBlocks = List.of();
    private static volatile List<String> decorComfortBlocks = List.of();
    private static volatile List<String> decorBeautyBlocks = List.of();
    private static volatile List<String> decorWarmthBlocks = List.of();
    private static volatile List<String> decorEntertainmentBlocks = List.of();
    private static volatile List<String> decorLuxuryBlocks = List.of();
    private static volatile List<String> decorVocabularyKeywords = List.of();
    private static volatile List<String> decorGroupAssignments = List.of();
    private static volatile java.util.Map<String, Float> seatSurfaceOverrides = java.util.Map.of();

    static {
        // ---- review.toml: restaurant review and income benefit caps ----
        REVIEW_BUILDER.comment("餐厅评价与收益上限").push("review");
        MEAL_CAP = REVIEW_BUILDER.comment(
                        "餐费合计增益上限（百分比，默认150）。品牌价值、宴席接待和名厨坐镇的餐费加成共用此上限。")
                .defineInRange("mealBonusCap", 150, 0, 1000);
        PATIENCE_CAP = REVIEW_BUILDER.comment(
                        "耐心合计增益上限（百分比，默认50）。舒适等候和迎宾茶的耐心加成共用此上限。")
                .defineInRange("patienceBonusCap", 50, 0, 100);
        REVIEW_BUILDER.pop();
        REVIEW_SPEC = REVIEW_BUILDER.build();

        // ---- decor.toml: five-dimension atmosphere settings ----
        DECOR_BUILDER.comment("五维氛围设置（扫描范围 / 长期客流 / 五维方块覆盖 / 排除与高级规则）").push("decor");

        DECOR_BUILDER.comment("装潢局部扫描范围。").push("scan");
        DECOR_RADIUS_HORIZONTAL = DECOR_BUILDER.comment("装潢局部扫描的水平半径，默认6格。")
                .defineInRange("decorRadiusHorizontal", 6, 1, 16);
        DECOR_RADIUS_DOWN = DECOR_BUILDER.comment("装潢局部扫描向下的半径（座位以下），默认3格。")
                .defineInRange("decorRadiusDown", 3, 0, 8);
        DECOR_RADIUS_UP = DECOR_BUILDER.comment("装潢局部扫描向上的半径（座位以上），默认5格，可覆盖天花板上的吊灯和吸顶灯。")
                .defineInRange("decorRadiusUp", 5, 0, 12);
        DECOR_BUILDER.pop();

        DECOR_BUILDER.comment("长期氛围统计。").push("traffic");
        DECOR_TRAFFIC_CAP = DECOR_BUILDER.comment("长期氛围带来的额外客流上限，默认10%。五维氛围总分达到300即满氛围客流。")
                .defineInRange("decorTrafficCap", 10, 0, 50);
        DECOR_SAMPLE_WINDOW = DECOR_BUILDER.comment("长期氛围平均值使用的最近顾客样本数量，默认64。")
                .defineInRange("decorSampleWindow", 64, 10, 256);
        DECOR_BUILDER.pop();

        DECOR_BUILDER.comment("五维氛围的方块来源（支持精确 id、* 通配，前缀 ! 表示从该维度移除；按舒适、美观、温馨、娱乐、豪华顺序排列）。")
                .push("blocks");
        DECOR_COMFORT_BLOCKS = blockList(DECOR_BUILDER, "decorComfortBlocks",
                "舒适维度的额外方块；支持精确 id 与 * 通配，前缀 ! 表示从该维度移除（如 !minecraft:*）。");
        DECOR_BEAUTY_BLOCKS = blockList(DECOR_BUILDER, "decorBeautyBlocks",
                "美观维度的额外方块；支持精确 id 与 * 通配，前缀 ! 表示从该维度移除。");
        DECOR_WARMTH_BLOCKS = blockList(DECOR_BUILDER, "decorWarmthBlocks",
                "温馨维度的额外方块；支持精确 id 与 * 通配，前缀 ! 表示从该维度移除。");
        DECOR_ENTERTAINMENT_BLOCKS = blockList(DECOR_BUILDER, "decorEntertainmentBlocks",
                "娱乐维度的额外方块；支持精确 id 与 * 通配，前缀 ! 表示从该维度移除。");
        DECOR_LUXURY_BLOCKS = blockList(DECOR_BUILDER, "decorLuxuryBlocks",
                "豪华维度的额外方块；支持精确 id 与 * 通配，前缀 ! 表示从该维度移除。");
        DECOR_BUILDER.pop();

        DECOR_BUILDER.comment("全局排除与第三方语义扩展。").push("advanced");
        DECOR_EXCLUDED_BLOCKS = DECOR_BUILDER.comment(
                        "全局排除的方块 id，支持 * 通配（例如 yuushya:*cable*）。优先级最高，被排除的方块不参与任何氛围统计。")
                .defineList("decorExcludedBlocks", List.of(), o -> o instanceof String);
        DECOR_VOCABULARY_KEYWORDS = DECOR_BUILDER.comment(
                        "给内置语义组追加关键词，格式：组名=词1,词2。可用的组名见数据包标签 otcplus:decor/group/<组名>（sofa、table、light、precious 等 22 组）；关键词按方块 id 的英文分词匹配，改写后重载配置即生效。")
                .defineList("decorVocabularyKeywords", List.of(), o -> o instanceof String);
        DECOR_GROUP_ASSIGNMENTS = DECOR_BUILDER.comment(
                        "把匹配的方块直接指定到语义组（优先于关键词和组标签，也绕过黑名单），格式：方块id或通配符=组1,组2。顺序决定叠加权重：第一组 1.0、第二组 0.2、第三组 0.1，超过三组忽略。")
                .defineList("decorGroupAssignments", List.of(), o -> o instanceof String);
        DECOR_BUILDER.pop();

        DECOR_BUILDER.pop();
        DECOR_SPEC = DECOR_BUILDER.build();

        // ---- seat.toml: seat registration helpers ----
        SEAT_BUILDER.comment("座位设置").push("seat");
        SEAT_SURFACE_OVERRIDES = SEAT_BUILDER.comment(
                        "第三方座位的座面高度覆盖，格式为 modid:block_id=0.625，可用于修正特殊模型的坐高。")
                .defineList("seatSurfaceOverrides", List.of(), o -> o instanceof String);
        SEAT_BUILDER.pop();
        SEAT_SPEC = SEAT_BUILDER.build();
    }

    private ReviewConfig() {}

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, REVIEW_SPEC, "otcplus/review.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DECOR_SPEC, "otcplus/decor.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SEAT_SPEC, "otcplus/seat.toml");
    }

    @SubscribeEvent
    static void onConfig(ModConfigEvent event) {
        net.minecraftforge.fml.config.IConfigSpec<?> spec = event.getConfig().getSpec();
        if (spec == REVIEW_SPEC) {
            mealCap = MEAL_CAP.get();
            patienceCap = PATIENCE_CAP.get();
        } else if (spec == DECOR_SPEC) {
            decorRadiusHorizontal = DECOR_RADIUS_HORIZONTAL.get();
            decorRadiusDown = DECOR_RADIUS_DOWN.get();
            decorRadiusUp = DECOR_RADIUS_UP.get();
            decorTrafficCap = DECOR_TRAFFIC_CAP.get();
            decorSampleWindow = DECOR_SAMPLE_WINDOW.get();
            decorComfortBlocks = strings(DECOR_COMFORT_BLOCKS.get());
            decorBeautyBlocks = strings(DECOR_BEAUTY_BLOCKS.get());
            decorWarmthBlocks = strings(DECOR_WARMTH_BLOCKS.get());
            decorEntertainmentBlocks = strings(DECOR_ENTERTAINMENT_BLOCKS.get());
            decorLuxuryBlocks = strings(DECOR_LUXURY_BLOCKS.get());
            decorExcludedBlocks = strings(DECOR_EXCLUDED_BLOCKS.get());
            decorVocabularyKeywords = strings(DECOR_VOCABULARY_KEYWORDS.get());
            decorGroupAssignments = strings(DECOR_GROUP_ASSIGNMENTS.get());
            DecorRules.configure(decorVocabularyKeywords, decorGroupAssignments);
            DecorScanner.clearCache();
        } else if (spec == SEAT_SPEC) {
            seatSurfaceOverrides = surfaces(SEAT_SURFACE_OVERRIDES.get());
        }
    }

    public static int mealCap() { return Math.max(0, mealCap); }
    public static int patienceCap() { return Math.max(0, patienceCap); }
    public static int comfortPerLevel() { return 4; }
    public static int decorRadiusHorizontal() { return Math.max(1, decorRadiusHorizontal); }
    public static int decorRadiusDown() { return Math.max(0, decorRadiusDown); }
    public static int decorRadiusUp() { return Math.max(0, decorRadiusUp); }
    public static int decorTrafficCap() { return Math.max(0, decorTrafficCap); }
    public static int decorSampleWindow() { return Math.max(10, decorSampleWindow); }

    public static Float seatSurfaceOverride(String id) { return seatSurfaceOverrides.get(id); }

    /** Glob-matched global exclusion list; excluded blocks never contribute to any dimension. */
    public static boolean decorExcluded(String blockId) {
        return DecorRules.any(decorExcludedBlocks, blockId);
    }

    /** Config override for one dimension: +1 force add, -1 force remove, 0 not mentioned. */
    public static int decorOverride(String category, String blockId) {
        List<String> list = switch (category) {
            case "comfort" -> decorComfortBlocks;
            case "beauty" -> decorBeautyBlocks;
            case "warmth" -> decorWarmthBlocks;
            case "entertainment" -> decorEntertainmentBlocks;
            case "luxury" -> decorLuxuryBlocks;
            default -> List.of();
        };
        return DecorRules.override(list, blockId);
    }

    private static ForgeConfigSpec.ConfigValue<List<? extends String>> blockList(
            ForgeConfigSpec.Builder builder, String key, String comment) {
        return builder.comment(comment).defineList(key, List.of(), o -> o instanceof String);
    }

    private static List<String> strings(List<? extends String> values) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String value : values) if (value != null && !value.isBlank()) result.add(value.trim());
        return List.copyOf(result);
    }

    private static java.util.Map<String, Float> surfaces(List<? extends String> values) {
        java.util.Map<String, Float> result = new java.util.HashMap<>();
        for (String value : values) {
            if (value == null) continue;
            int split = value.indexOf('=');
            if (split <= 0) continue;
            try {
                float surface = Float.parseFloat(value.substring(split + 1).trim());
                if (surface >= 0.0625F && surface <= 2.0F)
                    result.put(value.substring(0, split).trim(), surface);
            } catch (NumberFormatException ignored) {}
        }
        return java.util.Map.copyOf(result);
    }
}