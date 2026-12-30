package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.screen.OrderMachineScreen;
import com.icewolf.otcplus.seat.SeatNetwork;
import com.icewolf.otcplus.cash.BusinessFunds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import com.icewolf.otcplus.review.ManualIndex.Item;
import org.lwjgl.glfw.GLFW;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** A layer over the machine. Keep its server container open throughout the purchase. */
final class ManualScreen extends ManualInput {
    private static final int W = 308, H = 194;
    private static final int INK = 0xFF462A1E, LIGHT = 0xFFFFF2CD, MUTED = 0xFF765337;
    private static final int GREEN = 0xFF285B47, RED = 0xFF913929;
    private static int current = -1;
    private static CompoundTag data = new CompoundTag();
    private final int menu;
    private ManualIndex upgrades = new ManualIndex(ManualIndex.permanent(data.getBoolean("maidTab")));
    private final ManualIndex boosts = new ManualIndex(ManualIndex.BOOSTS);
    private ManualIndex tab = upgrades;
    private Item pending;
    private boolean sent;
    private int grip = -1;
    private String notice = "";
    private int noticeTicks;
    private final String[] clocks = new String[Offer.ALL.length];
    private final int[] seconds = new int[Offer.ALL.length];

    static void clear() { current = -1; data = new CompoundTag(); }

    static void receive(int menu, CompoundTag tag) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.containerMenu.containerId != menu) return;
        current = menu;
        data = tag;
        if (mc.screen instanceof ManualScreen manual && manual.menu == menu) {
            // The first server snapshot may arrive after the screen opens.
            var items = ManualIndex.permanent(tag.getBoolean("maidTab"));
            if (!manual.upgrades.items.equals(items)) {
                var updated = new ManualIndex(items);
                updated.select(manual.upgrades.selected());
                updated.scroll(manual.upgrades.first() - updated.first());
                if (manual.tab == manual.upgrades) manual.tab = updated;
                manual.upgrades = updated;
                manual.grip = -1;
            }
            manual.notice = tag.getString("notice");
            manual.noticeTicks = manual.notice.isEmpty() ? 0 : 60;
            manual.sent = false;
            manual.pending = null;
        }
    }

    static final int BUTTON_WIDTH = 60, BUTTON_HEIGHT = 20;

    static int buttonX(OrderMachineScreen screen) { return Math.max(1, screen.oc$getGuiLeft() - 64); }

    static int buttonY(OrderMachineScreen screen) { return screen.oc$getGuiTop() + 20; }

    static Button button(OrderMachineScreen screen) {
        return Button.builder(Component.literal("经营手册"), b -> {
            int id = screen.getMenu().containerId;
            if (id != current) clear();
            var manual = new ManualScreen(id);
            manual.sent = true;
            Minecraft.getInstance().pushGuiLayer(manual);
            SeatNetwork.edit(new SeatNetwork.Edit(id, 0, -1, 0, 0, 0, ""));
        }).bounds(buttonX(screen), buttonY(screen), BUTTON_WIDTH, BUTTON_HEIGHT).build();
    }

    private ManualScreen(int menu) {
        super(Component.literal("经营手册"));
        this.menu = menu;
    }

    @Override public void tick() {
        if (noticeTicks > 0) noticeTicks--;
        if (minecraft.player == null || minecraft.player.containerMenu.containerId != menu) onClose();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.popGuiLayer(); }

    private int price(Item item) {
        return Offer.find(item.id()).coins(data.getInt(item.key()));
    }

    private int points(Item item) {
        return Offer.find(item.id()).points(data.getInt(item.key()));
    }

    private String cost(Item item) {
        int coins = price(item), points = points(item);
        String money = coins == 0 ? "" : coins + " " + unit();
        return money + (coins > 0 && points > 0 ? " + " : "") + (points > 0 ? points + " 好评点" : "");
    }

    private int timeLeft(Item item) {
        long ticks = data.getLong(item.key()) - minecraft.level.getGameTime();
        return (int)Math.min(Offer.DURATION/20, Math.max(0, ticks + 19) / 20);
    }

    private String remaining(Item item) {
        int sec = timeLeft(item);
        int index = Offer.find(item.id()).ordinal();
        if (clocks[index] == null || seconds[index] != sec) {
            seconds[index] = sec;
            clocks[index] = sec == 0 ? "未开启" : String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
        }
        return clocks[index];
    }

    private BusinessFunds.Split plan(Item item) {
        return BusinessFunds.split(price(item), data.getLong("fund"), data.getLong("personal"));
    }

    private String unavailable(Item item) {
        if (sent) return "正在同步…";
        if (!data.getBoolean("owner")) return "仅店主可购买";
        if (item.timed() && timeLeft(item) > 0) return item.id() == Offer.TEA.id ? "供应中" : "生效中";
        if (!item.timed() && price(item) == 0) return "已满级";
        long missing = points(item) - data.getLong("points");
        if (missing > 0) return "还差 " + missing + " 好评点";
        if (price(item) == 0) return "";
        if (data.getString("currency").isEmpty()) return "当前货币不可用";
        long shortfall = plan(item).items() - data.getLong("items");
        if (shortfall <= 0) return "";
        return data.getString("currency").startsWith("sdm:") ? "收银机或 SDM 钱包余额不足" : "还差 " + shortfall + " " + unit();
    }

    private static String amount(int cents) {
        return cents%100 == 0 ? Integer.toString(cents/100) : String.format(Locale.ROOT, "%d.%02d", cents/100, cents%100);
    }

    private String unit() {
        String name = data.getString("unit");
        if (data.getString("currency").startsWith("item:")) return Component.translatable(name).getString();
        // 与 SDM 钱包兼容时，手册里的升级费用只显示「币」，不显示 basic_money 这类内部货币 id
        if (data.getString("currency").startsWith("sdm:")) return "币";
        return name.isEmpty() ? "币" : name;
    }

    private void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(ReviewClient.MANUAL, x, y, (float)u, (float)v, w, h, 512, 256);
    }

    private void label(GuiGraphics g, String s, int x, int y, int w, float size, int color, boolean center) {
        float scale = Math.min(size, w / (float)Math.max(1, font.width(s)));
        int inset = center ? Math.round((w - font.width(s)*scale)*0.5f) : 0;
        g.pose().pushPose();
        g.pose().translate(x+inset, y+Math.round((size-scale)*4), 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    private int left() { return (width-W)/2; }
    private int top() { return (height-H+20)/2; }

    private void drawTab(GuiGraphics g, ManualIndex index, int x, String text, int mx, int my) {
        boolean hover = mx >= x && mx < x+56 && my >= 34 && my < 51;
        sprite(g, x, 34, tab == index ? 381 : hover ? 443 : 319, 5, 56, 17);
        label(g, text, x, 37, 56, 1, tab == index ? LIGHT : INK, true);
    }

    private void directory(GuiGraphics g, int mx, int my) {
        sprite(g, 15, 14, 346, 154, 15, 13);
        label(g, "经营手册", 34, 15, 53, 1.12f, INK, false);
        label(g, "#" + data.getInt("shop"), 87, 16, 42, 0.92f, MUTED, true);
        drawTab(g, upgrades, 14, "永久升级", mx, my);
        drawTab(g, boosts, 73, "短期增益", mx, my);
        int end = Math.min(tab.items.size(), tab.first() + ManualIndex.VISIBLE);
        for (int i = tab.first(); i < end; i++) {
            int y = ManualIndex.TOP + (i - tab.first()) * ManualIndex.ROW;
            Item item = tab.items.get(i);
            boolean active = i == tab.selected();
            if (active || (mx >= 14 && mx < 123 && tab.indexAt(my) == i))
                sprite(g, 14, y, 319, active ? 27 : 50, 109, 21);
            if (item.icon() >= 10) sprite(g, 20, y+4, 270+(item.icon()-10)*13, 198, 12, 12);
            else sprite(g, 20, y+4, item.icon()*13, 234, 12, 12);
            label(g, item.name(), 37, y+5, 55, 1, active ? RED : INK, false);
            String rank = item.timed() ? remaining(item) : data.getInt(item.key()) + "/" + item.limit();
            label(g, rank, 92, y+6, 29, 0.9f, active ? RED : MUTED, true);
        }
        if (tab.items.size() <= 3) sprite(g, 31, 124, 316, 211, 82, 41);
        if (tab.maxFirst() > 0) {
            g.fill(125, ManualIndex.TOP, 129, ManualIndex.TOP + ManualIndex.HEIGHT, 0xFFD9B687);
            int y = tab.thumbTop();
            g.fill(124, y, 130, y + tab.thumbHeight(), GREEN);
            g.fill(125, y+1, 129, y+tab.thumbHeight()-1, 0xFF64876A);
        }
        String footer = tab.maxFirst() > 0 ? (tab.first()+1) + " - " + end + "  /  " + tab.items.size()
                : "共 " + tab.items.size() + " 项";
        label(g, footer, 16, 171, 112, 0.85f, MUTED, true);
    }

    private void heading(GuiGraphics g, Item item) {
        int icon = item.icon();
        if (icon >= 10) sprite(g, 162, 19, 404 + (icon-10)*26, 220, 24, 24);
        else sprite(g, 162, 19, icon < 7 ? 320 + icon*28 : 320,
                icon < 7 ? 76 : 102 + (icon-7)*34, 24, 24);
        label(g, item.name(), 192, 17, 83, 1.25f, INK, false);
        String rank = item.timed() ? "短期增益" : "等级  " + data.getInt(item.key()) + " / " + item.limit();
        label(g, rank, 192, 34, 94, 0.95f, MUTED, false);
    }

    private void thresholdRow(GuiGraphics g, int y, String title, String current, String next) {
        label(g, title, 165, y, 41, .95f, MUTED, false);
        if (next == null) {
            label(g, current, 246, y, 39, 1, GREEN, true);
        } else {
            label(g, current, 208, y, 27, 1, INK, true);
            label(g, "→", 235, y, 15, 1, MUTED, true);
            label(g, next, 252, y, 27, 1, GREEN, true);
        }
    }

    private void effects(GuiGraphics g, Item item) {
        sprite(g, 160, 84, 0, 198, 132, 32);
        label(g, item.firstLine(), 162, 57, 128, 1, INK, false);
        label(g, item.secondLine(), 162, 70, 128, 1, INK, false);
        if (item.timed()) {
            boolean running = timeLeft(item) > 0;
            label(g, running ? "剩余时间" : "持续时间", 166, 88, 57, .93f, MUTED, true);
            label(g, running ? remaining(item) : "10:00", 166, 101, 57, 1.1f, GREEN, true);
            int bonus = ReviewConfig.comfortPerLevel()*data.getInt("comfort") + (running ? 15 : 0);
            label(g, item.metric(), 229, 88, 57, .93f, MUTED, true);
            label(g, item.valueAt().apply(bonus), 229, 101, 57, 1.1f, GREEN, true);
            g.fill(225, 89, 226, 111, 0xFFCEAA74);
            if (running) g.fill(164, 113, 164+(int)Math.ceil(124*timeLeft(item)/600.0), 115, GREEN);
            label(g, "费用   " + cost(item), 161, 124, 130, 1, RED, true);
        } else {
            int level = data.getInt(item.key());
            boolean full = level >= item.limit();
            String now = item.valueAt().apply(level);
            if (item.id() == Offer.REGULAR.id) {
                thresholdRow(g, 88, item.metric(), now, full ? null : item.valueAt().apply(level+1));
                thresholdRow(g, 101, "五星门槛", ServiceTime.fiveThresholdForLevel(level) + "%",
                        full ? null : ServiceTime.fiveThresholdForLevel(level+1) + "%");
            } else {
                label(g, item.metric(), 164, 87, 124, 0.95f, MUTED, true);
                if (full) label(g, now, 164, 101, 124, 1.12f, GREEN, true);
                else {
                    label(g, now, 163, 101, 48, 1.1f, INK, true);
                    label(g, "→", 215, 100, 22, 1, MUTED, true);
                    label(g, item.valueAt().apply(level+1), 241, 101, 48, 1.1f, GREEN, true);
                }
            }
            String cost = full ? "已达到最高等级" : cost(item);
            label(g, cost, 161, 124, 130, 1, RED, true);
        }
    }

    private void line(GuiGraphics g, String key, String value, int y) {
        label(g, key, 165, y, 47, 1, MUTED, false);
        label(g, value, 211, y, 76, 1, INK, true);
    }

    private void receipt(GuiGraphics g, Item item) {
        label(g, "确认扣款", 161, 56, 130, 1.05f, RED, true);
        sprite(g, 160, 70, 136, 198, 132, 46);
        if (price(item) == 0) {
            line(g, "好评点", points(item) + " 点", 88);
            label(g, "持续 10 分钟", 161, 122, 130, 1, MUTED, true);
            return;
        }
        var split = plan(item);
        int count = (split.fund() > 0 ? 1 : 0) + (split.personal() > 0 ? 1 : 0) + (split.items() > 0 ? 1 : 0);
        int y = 88 - (count-1)*7;
        if (split.fund() > 0) {
            line(g, "公款", amount(split.fund()), y);
            y += 14;
        }
        if (split.personal() > 0) {
            line(g, "收银机", amount(split.personal()), y);
            y += 14;
        }
        if (split.items() > 0) line(g, data.getString("currency").startsWith("sdm:") ? "钱包" : "背包", Integer.toString(split.items()), y);
        label(g, "合计 " + cost(item), 161, 122, 130, 1, RED, true);
    }

    private void details(GuiGraphics g, int mx, int my) {
        Item item = tab.item();
        heading(g, item);
        boolean confirm = pending == item;
        if (confirm) receipt(g, item);
        else effects(g, item);
        String problem = unavailable(item);
        boolean hover = purchaseAt(mx,my);
        int style = !problem.isEmpty() ? 3 : confirm ? 2 : hover ? 1 : 0;
        sprite(g, 160, 141, 362, 107+26*style, 132, 22);
        String title = !problem.isEmpty() ? problem : confirm ? "确认购买" : item.timed() ? (item.id() == Offer.TEA.id ? "开始供应" : "开启增益") : "升至 " + (data.getInt(item.key())+1) + " 级";
        label(g, title, 170, 146, 112, 1.04f, problem.isEmpty() ? LIGHT : MUTED, true);
        String hint = confirm ? "取消" : noticeTicks > 0 ? notice : switch (Offer.find(item.id())) {
            case COMFORT, TEA -> "耐心加成上限 +" + ReviewConfig.patienceCap() + "%";
            case BRAND, BANQUET, CHEF -> "餐费加成合计上限 +" + ReviewConfig.mealCap() + "%";
            case SERVICE, CARE -> "小费概率最高 100%";
            case REPUTATION, TREND -> "五星额外好评点可叠加";
            case WELCOME -> "每位散客仅生效一次";
            case STEPS -> "仅在营业工作中生效";
            case GRATUITY -> "不影响顾客小费";
            case SAVING -> "仍需备有包装材料";
            default -> "仅对新到店顾客生效";
        };
        label(g, hint, 159, 168, 134, .9f, confirm ? RED : MUTED, true);
        if (confirm) g.fill(216, 177, 236, 178, RED);
    }

    private boolean closeAt(int x, int y) { return x >= 277 && x < 295 && y >= 0 && y < 24; }
    private boolean purchaseAt(int x, int y) { return x >= 160 && x < 292 && y >= 141 && y < 163; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0xB00F0A07);
        if (current == menu) ReviewOverlay.drawSummary(g, width, top()-20, data.getString("text"));
        mx -= left();
        my -= top();
        g.pose().pushPose();
        g.pose().translate(left(), top(), 0);
        sprite(g, 0, 0, 0, 0, W, H);
        sprite(g, 277, 0, closeAt(mx,my) ? 462 : 438, 28, 18, 24);
        label(g, "×", 277, 5, 18, 1, LIGHT, true);
        directory(g, mx, my);
        details(g, mx, my);
        g.pose().popPose();
    }

    private void cancel() {
        pending = null;
        noticeTicks = 0;
    }

    private void purchase() {
        Item item = tab.item();
        if (!unavailable(item).isEmpty()) return;
        if (pending != item) {
            pending = item;
            return;
        }
        cancel();
        sent = true;
        long expected = item.timed() ? data.getLong(item.key()) : data.getInt(item.key());
        var split = plan(item);
        SeatNetwork.edit(new SeatNetwork.Edit(menu, data.getInt("shop"), item.id(), expected,
                split.fund(), split.personal(), data.getString("currency")));
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        int mx = (int)x-left(), my = (int)y-top();
        if (closeAt(mx,my)) onClose();
        else if (purchaseAt(mx,my)) purchase();
        else {
            cancel();
            if (my >= 34 && my < 51) {
                if (mx >= 14 && mx < 70) tab = upgrades;
                if (mx >= 73 && mx < 129) tab = boosts;
            } else if (tab.indexAt(my) >= 0 && mx >= 14 && mx < 123) {
                tab.select(tab.indexAt(my));
            } else if (mx >= 123 && mx < 131 && tab.maxFirst() > 0
                    && my >= ManualIndex.TOP && my < ManualIndex.TOP + ManualIndex.HEIGHT) {
                grip = my-tab.thumbTop();
                if (grip < 0 || grip >= tab.thumbHeight()) grip = tab.thumbHeight()/2;
                tab.drag(my-grip);
            }
        }
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != 0 || grip < 0) return false;
        tab.drag((int)y-top()-grip);
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) grip = -1;
        return true;
    }

    @Override boolean scrollDirectory(double x, double y, double delta) {
        if (x < left()+8 || x >= left()+139 || y < top()+32 || y >= top()+182 || delta == 0) return false;
        cancel();
        tab.scroll(delta > 0 ? -1 : 1);
        return true;
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && pending != null) {
            cancel();
            return true;
        }
        int rows = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -ManualIndex.VISIBLE;
            case GLFW.GLFW_KEY_PAGE_DOWN -> ManualIndex.VISIBLE;
            default -> 0;
        };
        if (rows != 0) {
            cancel();
            tab.select(tab.selected()+rows);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }
}
