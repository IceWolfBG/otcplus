package com.icewolf.otcplus.review;

import java.util.List;

/** Display order is independent of server action IDs. Each tab keeps its own position. */
final class ManualIndex {
    record Item(int id, String key, String name, int limit, int icon, String firstLine, String secondLine,
                String metric, java.util.function.IntFunction<String> valueAt) {
        boolean timed() { return limit == 0; }
    }

    private static Item entry(Offer offer, String name, String first, String second, String metric,
                              java.util.function.IntFunction<String> value) {
        return new Item(offer.id, offer.key, name, offer.timed ? 0 : Offer.CAP, offer.id, first, second, metric, value);
    }

    static final List<Item> UPGRADES = List.of(
            entry(Offer.COMFORT, "舒适等候", "顾客等候时更有耐心。", "订单到期时间不变。",
                    "耐心基准", level -> "+" + level*ReviewConfig.comfortPerLevel() + "%"),
            entry(Offer.REGULAR, "熟客关系", "每级降低满意度门槛", "四星降 2 点，五星降 1 点",
                    "四星门槛", level -> (ServiceTime.BASE_GOOD_THRESHOLD - ServiceTime.GOODWILL_STEP*level) + "%"),
            entry(Offer.BRAND, "品牌价值", "提升新客的餐费收入。", "不放大小费和额外奖励。",
                    "餐费加成", level -> "+" + level*5 + "%"),
            entry(Offer.SERVICE, "优质服务", "送餐时达到四星及以上，", "提高顾客给小费的概率。",
                    "小费概率加成", level -> "+" + level*3 + "%"),
            entry(Offer.BANQUET, "宴席接待", "全单达到 7、13、19、25 份", "每级加 2%、4%、6%、8%。",
                    "25 份起的餐费加成", level -> "+" + level*8 + "%"),
            entry(Offer.REPUTATION, "金牌口碑", "获得五星评价时，有机会", "额外得到 1 好评点。",
                    "额外得点概率", level -> level*10 + "%"));
    static final List<Item> MAIDS = List.of(
            entry(Offer.WELCOME, "迎宾礼仪", "女仆接待散客时，减免", "接待前损失的满意度。",
                    "等候损失减免", level -> level*10 + "%"),
            entry(Offer.STEPS, "轻盈步伐", "加快女仆接单、打包、", "送餐及收盘补货时的脚步。",
                    "工作移速", level -> "+" + level*5 + "%"),
            entry(Offer.GRATUITY, "贴心侍奉", "有好感等级的女仆送餐时，", "每级提高 3 个百分点。",
                    "女仆小费概率加成", level -> "+" + level*3 + "%"),
            entry(Offer.SAVING, "精打细算", "女仆打包外卖时，有机会", "省下一份包装皮革。",
                    "节省概率", level -> level*5 + "%"));
    static final List<Item> BOOSTS = List.of(
            entry(Offer.TEA, "迎宾茶", "供应 10 分钟，期间新客", "耐心基准提高 15%。",
                    "当前加成", bonus -> "+" + bonus + "%"),
            entry(Offer.CHEF, "名厨坐镇", "持续 10 分钟，期间新客", "餐费额外增加 20%。",
                    "餐费加成", bonus -> "+20%"),
            entry(Offer.CARE, "贴心服务", "持续 10 分钟，新客小费", "概率提高 20 个百分点。",
                    "概率加成", bonus -> "+20%"),
            entry(Offer.TREND, "口碑热潮", "持续 10 分钟，期间新客", "给五星时多得 1 好评点。",
                    "五星奖励", bonus -> "+1 点"));

    private static final List<Item> WITH_MAIDS =
            java.util.stream.Stream.concat(UPGRADES.stream(), MAIDS.stream()).toList();

    static List<Item> permanent(boolean linked) {
        return linked ? WITH_MAIDS : UPGRADES;
    }

    static final int VISIBLE = 5, TOP = 53, ROW = 23, HEIGHT = ROW * VISIBLE;
    final List<Item> items;
    private int first, selected;

    ManualIndex(List<Item> items) {
        if (items.isEmpty()) throw new IllegalArgumentException("Empty manual tab");
        this.items = List.copyOf(items);
    }

    int first() { return first; }
    int selected() { return selected; }
    Item item() { return items.get(selected); }
    int maxFirst() { return Math.max(0, items.size() - VISIBLE); }

    int indexAt(int y) {
        if (y < TOP || y >= TOP + HEIGHT) return -1;
        int index = first + (y - TOP) / ROW;
        return index < items.size() ? index : -1;
    }

    void select(int index) {
        selected = Math.max(0, Math.min(items.size() - 1, index));
        first = Math.max(selected - VISIBLE + 1, Math.min(first, selected));
    }

    void scroll(int rows) {
        first = Math.max(0, Math.min(maxFirst(), first + rows));
    }

    int thumbHeight() { return Math.max(12, HEIGHT * VISIBLE / Math.max(items.size(), VISIBLE)); }
    int thumbTop() {
        return TOP + Math.round(first * (HEIGHT - thumbHeight()) / (float)Math.max(1, maxFirst()));
    }

    void drag(int top) {
        int travel = HEIGHT - thumbHeight();
        if (travel > 0) first = Math.round(Math.max(0, Math.min(travel, top - TOP)) * (float)maxFirst() / travel);
    }
}
