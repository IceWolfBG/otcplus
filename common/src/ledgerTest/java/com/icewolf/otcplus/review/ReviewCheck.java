package com.icewolf.otcplus.review;

import com.icewolf.otcplus.review.ReviewBook.Visit;
import com.icewolf.otcplus.seat.SeatHeight;
import com.icewolf.otcplus.seat.SeatSurfaceEstimator;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

/** Deterministic checks using the production clock, books and NBT codecs. */
public final class ReviewCheck {
    private static Visit start(ReviewBook b, String id, int size, int remaining) {
        Visit v = new Visit(UUID.randomUUID(), 17, id,
                new ServiceTime(1000, id.isEmpty() ? -1 : 1000, 1000 + remaining * 20L, size, true));
        assert b.start(v);
        return v;
    }

    private static void checkMachineTimeouts() {
        var book = new ReviewBook();
        // One portion, no boosts: five through 65 s, four through 130 s, three through 211.25 s.
        for (int sec : new int[]{10, 65, 66, 130}) {
            Visit skipped = start(book, "skipped", 1, sec);
            assert book.finish(skipped, true) == 0 && book.order("skipped") == null;
        }
        assert book.save(new CompoundTag()).getList("shops", 10).size() == 1;
        Visit neutral = start(book, "neutral", 1, 131);
        assert book.finish(neutral, true) == 3 && book.finish(neutral, true) == 0;
        assert book.finish(start(book, "low", 1, 212), true) == 2;
        assert book.history(17).positive == 0 && book.history(17).points == 0;
        assert book.history(17).average() == 2.8;
        var upgraded = new ServiceTime(0, 0, 150*20, 1, false, 0, 10);
        assert upgraded.timeout(false) == 0;
        Visit huge = start(book, "large-expired", 36, 600);
        assert huge.time.stars(huge.time.deadline()-1) == 4;
        assert book.finish(huge, true) == 2;
        Visit walk = start(book, "", 0, 600);
        assert book.greet(walk, "same-tick", 1000, 1, 1200);
        Visit shortOrder = start(book, "ten-seconds", 1, 10);
        ReviewBook saved = new ReviewBook();
        saved.read(book.save(new CompoundTag()));
        assert saved.finish(saved.guest(walk.guest), true) == 2;
        assert saved.finish(saved.guest(shortOrder.guest), true) == 0;
        assert saved.history(17).positive == 0 && saved.history(17).points == 0;
        System.out.println("Machine expiry, four-star boundary, walk-in persistence and no phantom reviews passed");
    }

    private static void checkDecorSnapshot() {
        var none = DecorSnapshot.fromScores(0, 0, 0, 0, 0);
        assert none.patienceBonus() == 0 && none.moodBonus() == 0
                && none.tipBonus() == 0 && none.decayReduction() == 0 && none.mealBonus() == 0;

        var full = DecorSnapshot.fromScores(100, 100, 100, 100, 100);
        assert full.patienceBonus() == 17 && full.moodBonus() == 10
                && full.tipBonus() == 17 && full.decayReduction() == 18 && full.mealBonus() == 28;

        var timeoutWithoutDecor = new ServiceTime(0, 0, 12000, 1, true).timeout(false);
        var timeoutWithDecor = new ServiceTime(0, 0, 12000, 1, true, 0, 0, 20, 50).timeout(false);
        assert timeoutWithoutDecor == timeoutWithDecor;
        assert new ServiceTime(0, 0, 12000, 1, true, 0, 0, 20, 50).percent(0) == 120;

        var history = new ReviewBook.History();
        for (int i = 0; i < 64; i++) history.recordDecor(full);
        assert history.decorSamples() == 64 && history.decorTrafficPercent() == 10;
        assert history.trafficPercent() == 110;

        var balanced = new ReviewBook.History();
        var sixty = new DecorSnapshot(60, 60, 60, 60, 60, 0, 0, 0, 0, 0);
        for (int i = 0; i < 64; i++) balanced.recordDecor(sixty);
        assert balanced.decorTotal() == 300 && balanced.decorTrafficPercent() == 10;
        balanced.recordDecor(none);
        assert balanced.decorSamples() == 64 && balanced.decorTrafficPercent() < 10;

        var focused = new ReviewBook.History();
        var threeMax = new DecorSnapshot(100, 100, 100, 0, 0, 0, 0, 0, 0, 0);
        for (int i = 0; i < 64; i++) focused.recordDecor(threeMax);
        assert focused.decorTotal() == 300 && focused.decorTrafficPercent() == 10;

        var partial = new ReviewBook.History();
        var half = new DecorSnapshot(50, 50, 50, 50, 50, 0, 0, 0, 0, 0);
        for (int i = 0; i < 64; i++) partial.recordDecor(half);
        assert partial.decorTotal() == 250 && partial.decorTrafficPercent() == 8;

        var fresh = new ReviewBook.History();
        fresh.recordDecor(threeMax);
        assert fresh.decorTrafficPercent() == 1;
        System.out.println("Decoration snapshots, local effects, timeout protection and traffic sampling passed");
    }

    private static final class TestCamera extends net.minecraft.client.Camera {
        void turn(float yaw, float pitch) { setRotation(yaw, pitch); }
    }

    private static void checkBenefits() {
        var b = new ReviewBook();
        var early = start(b, "old", 6, 600);
        assert !b.buy(17, 8, 0, 899, cost -> false);
        assert b.buy(17, 8, 0, 900, cost -> cost == 150);
        assert b.buy(17, 9, 0, 920, cost -> cost == 300);
        var h = b.history(17);
        assert !h.buy(8, 12900, 921, cost -> { throw new AssertionError(); });
        assert !h.buy(7, 0, 922, cost -> true);
        h.points = 3305;
        int[] prices = {100,300,800,2000,5000};
        for (var offer : new Offer[]{Offer.BRAND, Offer.SERVICE, Offer.BANQUET, Offer.REPUTATION}) {
            for (int level=0; level<5; level++) {
                int price = prices[level];
                assert h.buy(offer.id, level, 930, cost -> cost == price);
            }
            assert !h.buy(offer.id, 5, 931, cost -> { throw new AssertionError(); });
        }
        assert h.points == 25;
        assert h.buy(7, 0, 940, cost -> { throw new AssertionError(); });
        assert h.buy(2, 0, 950, cost -> { throw new AssertionError(); });
        assert h.points == 0 && early.benefits.equals(Benefits.NONE);
        var walk = start(b, "", 0, 1800);
        var snapshot = walk.benefits;
        assert snapshot.meal() == 45 && snapshot.banquet() == 5 && snapshot.trend();
        assert snapshot.service() == 15 && snapshot.care() == 20 && walk.time.patience() == 15;
        assert b.greet(walk, "party", 1001, 36, 37000);
        assert walk.benefits.equals(snapshot);
        var restored = new ReviewBook();
        restored.read(b.save(new CompoundTag()));
        var saved = restored.history(17);
        var guest = restored.order("party");
        assert guest.benefits.equals(snapshot);
        assert !saved.active(Offer.CARE,12900) && saved.active(Offer.TREND,12900);
        assert Benefits.capture(saved,12900).care() == 0;
        assert !Benefits.capture(saved,12920).trend() && Benefits.capture(saved,12939).meal() == 45;
        assert Benefits.capture(saved,12940).meal() == 25;
        assert !saved.buy(8, 0, 12960, cost -> { throw new AssertionError(); });
        assert saved.buy(8, 12900, 12960, cost -> cost == 150);
        assert restored.history(18).value(Offer.CARE) == 0;
        assert Benefits.read(new CompoundTag()).equals(Benefits.NONE);
        var full = new Benefits(45,5,15,20,true,true,0,0);
        var banquet = new Benefits(0,5,0,0,false,false,0,0);
        for (int portions=1; portions<=36; portions++) {
            int extra = Math.min(4,(portions-1)/6)*10;
            assert banquet.percent(portions) == extra;
            assert full.adjusted(100,portions,10) == 100 + Math.min(ReviewConfig.mealCap(),45+extra);
        }
        assert full.adjusted(Integer.MAX_VALUE-100,36,20) == Integer.MAX_VALUE-20;
        assert full.adjusted(0,36,10) == 0;
        assert Math.abs(full.chance(.2,3)-.40) < 1e-9 && Math.abs(full.chance(.2,4)-.55) < 1e-9;
        assert full.chance(.95,5) == 1;
        var warm = new Benefits(0,0,0,0,false,false,0,17);
        assert warm.chance(.2,3) == .2 && warm.bonusTip(100) == 117 && warm.bonusTip(3) == 4;
        int sum = 0;
        for (int roll=0; roll<100; roll++) sum += new Benefits(5,0,0,0,false,false,roll,0).adjusted(1,1,0);
        assert sum == 105;
        guest.benefits = full;
        assert restored.serve(guest,1100) && saved.points == 0;
        assert restored.finish(guest,false) == 5 && saved.points == 5;
        assert restored.finish(guest,false) == 0 && saved.points == 5;
        var interrupted = start(restored, "cut", 7, 600);
        interrupted.benefits = full;
        assert restored.serve(interrupted,1100);
        interrupted.interrupted = true;
        assert restored.finish(interrupted,false) == 4 && saved.points == 7 && saved.positive == 2;
        System.out.println("Upgrade levels, stacked timers, expiry, saved rolls, meal tiers, tip caps and final ratings passed");
    }

    private static void checkRegularUpgrade() {
        // A restaurant saved at the previous cap, with one customer already waiting.
        var legacy = new ReviewBook();
        assert legacy.finish(start(legacy, "", 0, 600), true) == 3;
        legacy.history(17).points = 120;
        for (int level = 0; level < 3; level++) assert legacy.buy(17, 1, level, 0, cost -> true);
        legacy.history(17).points = 700;
        start(legacy, "existing", 1, 600);
        var book = new ReviewBook();
        book.read(legacy.save(new CompoundTag()));
        var h = book.history(17);
        var entry = ManualIndex.UPGRADES.get(1);
        assert entry.limit() == 5 && entry.valueAt().apply(5).equals("50%");
        assert h.level(Offer.REGULAR) == 3 && book.order("existing").time.goodThreshold() == 54;
        assert h.buy(1, 3, 1001, cost -> cost == 2000) && h.points == 500;
        assert start(book, "level4", 1, 600).time.goodThreshold() == 52;
        assert !h.buy(1, 3, 1002, cost -> { throw new AssertionError(); });
        assert h.buy(1, 4, 1003, cost -> cost == 5000) && h.points == 0;
        h.points = 1000;
        assert !h.buy(1, 5, 1004, cost -> { throw new AssertionError(); });
        start(book, "level5", 1, 600);
        var restored = new ReviewBook();
        restored.read(book.save(new CompoundTag()));
        assert restored.history(17).level(Offer.REGULAR) == 5 && restored.history(17).points == 1000;
        assert restored.order("existing").time.goodThreshold() == 54;
        assert restored.order("level4").time.goodThreshold() == 52;
        var clock = restored.order("level5").time;
        assert clock.goodThreshold() == 50;
        assert clock.fiveThreshold() == 75;
        assert restored.order("existing").time.fiveThreshold() == 77;
        assert restored.order("level4").time.fiveThreshold() == 76;
        long five = clock.greeted() + clock.best() * 5L / 4;
        assert clock.percent(five) == 75 && restored.order("existing").time.stars(five) == 4;
        long four = clock.greeted() + clock.best() * 5L / 2;
        assert clock.stars(five) == 5 && clock.stars(five+1) == 4;
        assert clock.percent(four) == 50 && clock.stars(four) == 4 && clock.stars(four+1) == 3;
        assert restored.order("existing").time.stars(four) == 3;
        assert restored.serve(restored.order("level5"), five);
        assert restored.finish(restored.order("level5"), false) == 5;
        assert restored.history(17).points == 1003;
        System.out.println("Regular levels 3 -> 5: costs, cap, both thresholds, active visits, reload and points passed");
    }

    private static void checkDirectory() {
        var entries = new java.util.ArrayList<ManualIndex.Item>();
        for (int i = 0; i < 37; i++) {
            entries.add(new ManualIndex.Item(100-i, "demo"+i, "demo", 5, 0, "", "", "", String::valueOf));
        }
        var list = new ManualIndex(entries);
        assert list.indexAt(ManualIndex.TOP-1) == -1;
        assert list.indexAt(ManualIndex.TOP+ManualIndex.HEIGHT) == -1;
        for (int n = 0; n < 37; n++) {
            list.scroll(1);
            assert list.first() == Math.min(32, n+1);
            for (int row = 0; row < ManualIndex.VISIBLE; row++) {
                int position = list.indexAt(ManualIndex.TOP+row*ManualIndex.ROW);
                assert position == list.first()+row;
                list.select(position);
                assert list.item().id() == 100-position;
            }
        }
        list.drag(-100);
        assert list.first() == 0 && list.selected() == 36;
        list.drag(999);
        assert list.first() == 32 && list.thumbTop()+list.thumbHeight() == ManualIndex.TOP+ManualIndex.HEIGHT;
        list.select(8);
        assert list.first() == 8 && list.item().id() == 92;
        var boosts = new ManualIndex(ManualIndex.BOOSTS);
        boosts.scroll(99);
        assert boosts.first() == 0 && boosts.indexAt(ManualIndex.TOP+4*ManualIndex.ROW) == -1;
        assert list.first() == 8 && list.item().id() == 92;
        var real = new ManualIndex(ManualIndex.UPGRADES);
        real.select(real.indexAt(ManualIndex.TOP+ManualIndex.ROW+1));
        var h = new ReviewBook.History();
        h.points = 10;
        assert h.buy(real.item().id(),0,0,cost -> cost == 100);
        assert h.level(Offer.REGULAR) == 1 && h.level(Offer.COMFORT) == 0 && h.points == 0;
        System.out.println("37-entry manual: scroll, selection IDs, thumb bounds, tabs and selected upgrade passed");
    }

    private static void checkMovingNameplate() {
        var camera = new TestCamera();
        var offset = new net.minecraft.world.phys.Vec3(0, 2.45, 0);
        var projection = new org.joml.Matrix4f().setPerspective((float)Math.toRadians(80), 2560f / 1476, 0.05f, 128);
        // Keep the same seated guest in view while moving the camera rapidly and
        // alternating the sign of yaw and pitch. Simulate small sub-pixel motions too.
        for (int i = 0; i < 240; i++) {
            float yaw = (float)(32 * Math.sin(i * 0.32));
            float pitch = (float)(14 * Math.cos(i * 0.21));
            camera.turn(yaw, pitch);
            var entity = new org.joml.Matrix4f().rotateZ(i*0.0008f).rotateX((float)Math.toRadians(pitch))
                    .rotateY((float)Math.toRadians(yaw + 180)).translate(0.0003f * i, -1.95f, 3.2f);
            var unchanged = new org.joml.Matrix4f(entity);
            var bar = ReviewNameplate.transform(entity, offset, camera.rotation(), 3.2);
            assert entity.equals(unchanged);
            var name = new org.joml.Matrix4f(projection).mul(entity).translate(0, 2.45f, 0);
            var screen = new org.joml.Matrix4f(projection).mul(bar);
            var label = name.transformProject(new org.joml.Vector3f());
            var middle = screen.transformProject(new org.joml.Vector3f(0, -6.5f, 0));
            var left = screen.transformProject(new org.joml.Vector3f(-24, -6.5f, 0));
            var right = screen.transformProject(new org.joml.Vector3f(24, -6.5f, 0));
            // Both renderers receive the same camera pose, including non-vanilla camera roll.
            var world = new org.joml.Matrix4f().rotateZ(i*0.0008f).rotateX((float)Math.toRadians(pitch))
                    .rotateY((float)Math.toRadians(yaw + 180));
            var anchor = new net.minecraft.world.phys.Vec3(0.0003f*i,0.5,3.2);
            var copy = new org.joml.Matrix4f(world);
            var stars = ReviewNameplate.starTransform(world, anchor, camera.rotation(), 3.2);
            assert world.equals(copy);
            var center = new org.joml.Matrix4f(projection).mul(stars).transformProject(new org.joml.Vector3f());
            assert Math.abs(center.x-middle.x)*1280 < 0.01 && Math.abs(center.y-middle.y)*738 < 0.01;
            if (i == 0) assert Math.abs(middle.x - label.x) * 1280 < 0.01;
            assert middle.y > label.y && left.x < middle.x && right.x > middle.x;
            assert Math.abs(left.y + right.y - 2*middle.y) * 738 < 0.01;
        }
        float previous = Float.MAX_VALUE;
        for (int d = 2; d <= 16; d++) {
            var stars = ReviewNameplate.starTransform(new org.joml.Matrix4f(),
                    new net.minecraft.world.phys.Vec3(0,0,-d),new org.joml.Quaternionf(),d);
            var screen = new org.joml.Matrix4f(projection).mul(stars);
            float width = Math.abs(screen.transformProject(new org.joml.Vector3f(1,0,0)).x);
            assert width > 0 && width < previous;
            previous = width;
        }
        System.out.println("Stars align through 240 moving views and shrink from 2 to 16 blocks: passed");
        System.out.println("240 camera motion frames: name alignment, bar orientation and pose isolation passed");
    }

    private static void checkSeatAndDisplay() {
        for (int y : new int[]{-60,-1,0,64,255}) {
            for (float surface : new float[]{0.375f,0.5f,0.5625f,0.875f,1.25f}) {
                for (boolean maid : new boolean[]{false,true}) {
                    double otc = y + 1 - (maid ? 0.4750000000000001 : 1.0375);
                    assert SeatHeight.chair(-1.5, otc, 2.5).equals(new net.minecraft.core.BlockPos(-2,y,2));
                    double first = SeatHeight.adjusted(otc,surface);
                    assert Math.abs(first - (y + (double)surface - (maid ? 0.0375 : 0.6))) < 1e-7;
                    assert Math.abs(first - SeatHeight.riding(y,surface,maid)) < 1e-7;
                    if (surface == 0.5625f) assert first == otc;
                }
            }
        }
        assert ReviewNameplate.mark(0) == -22 && ReviewNameplate.mark(100) == 22;

        var stool = Shapes.or(
                Shapes.create(new AABB(5/16D, 0, 5/16D, 11/16D, 2/16D, 11/16D)),
                Shapes.create(new AABB(7/16D, 1/16D, 7/16D, 9/16D, 12/16D, 9/16D)),
                Shapes.create(new AABB(2/16D, 12/16D, 3/16D, 14/16D, 15/16D, 14/16D)),
                Shapes.create(new AABB(2/16D, 15/16D, 11/16D, 14/16D, 21/16D, 14/16D)));
        assert Math.abs(SeatSurfaceEstimator.estimate(stool) - 0.9375F) < 1.0E-6F;
        var sofa = Shapes.or(
                Shapes.create(new AABB(0, 0, 0, 1, 8/16D, 1)),
                Shapes.create(new AABB(0, 8/16D, 11/16D, 1, 18/16D, 1)));
        assert Math.abs(SeatSurfaceEstimator.estimate(sofa) - 0.5F) < 1.0E-6F;
        var kitchenChair = Shapes.or(
                Shapes.create(new AABB(2/16D, 0, 2/16D, 14/16D, 9/16D, 14/16D)),
                Shapes.create(new AABB(2/16D, 0, 12/16D, 14/16D, 19/16D, 14/16D)));
        assert Math.abs(SeatSurfaceEstimator.estimate(kitchenChair) - 0.5625F) < 1.0E-6F;
        assert Math.abs(SeatSurfaceEstimator.estimate(
                Shapes.create(new AABB(0.25D, 0, 0.25D, 0.75D, 0.375D, 0.75D))) - 0.375F) < 1.0E-6F;
        assert SeatSurfaceEstimator.estimate(Shapes.empty()) == 0.5625F;
        assert ReviewNameplate.mark(50) == 0 && ReviewNameplate.mark(60) < ReviewNameplate.mark(80);
        assert ReviewNameplate.starAlpha(45) == 255 && ReviewNameplate.starAlpha(60) == 0;
        assert ReviewNameplate.detail(1200,false,100).equals("1:00");
        assert ReviewNameplate.detail(1199,true,85.8).equals("85%  1:00");
        for (int level=0;level<=5;level++) {
            int good = 60-2*level;
            int five = 80-level;
            var t = new ServiceTime(0,0,36000,1,false,0,2*level);
            assert t.fiveThreshold() == five && t.goodThreshold() == good;
            assert ManualIndex.UPGRADES.get(1).valueAt().apply(level).equals(good+"%");
            assert ServiceTime.fiveThresholdForLevel(level) == five;
            assert ReviewNameplate.color(good,good,five) == 0xFFBADD60;
            assert ReviewNameplate.color(five,good,five) == 0xFF60D991;
            assert ReviewNameplate.mark(good) < ReviewNameplate.mark(five);
            // One portion consumes one point every 65 ticks.
            long fiveEnd = (100-five)*65L, fourEnd = (100-good)*65L;
            assert t.percent(fiveEnd) == five && t.stars(fiveEnd) == 5 && t.stars(fiveEnd+1) == 4;
            assert t.percent(fourEnd) == good && t.stars(fourEnd) == 4 && t.stars(fourEnd+1) == 3;
            var waiting = new ServiceTime(0,-1,12000,1,true,0,2*level);
            assert waiting.stars((100-five)*120L) == 5 && waiting.stars((100-five)*120L+1) == 4;
        }
        System.out.println("50 chair/rider cases, seat re-anchoring, threshold ticks, countdown and star fade passed");
    }

    private static void checkPoints() {
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        ReviewCommands.register(dispatcher);
        var points = dispatcher.getRoot().getChild("otcplus").getChild("points");
        assert points.getCommand() != null && points.getChild("delta").getCommand() != null;
        var origin = new net.minecraft.core.BlockPos(-33, 70, -16);
        assert ReviewCommands.nearer(origin, origin.offset(64,-8,-64), null);
        assert !ReviewCommands.nearer(origin, origin.offset(65,0,0), null);
        assert !ReviewCommands.nearer(origin, origin.offset(0,9,0), null);
        assert !ReviewCommands.nearer(origin, origin.offset(0,0,-65), null);
        assert ReviewCommands.nearer(origin, origin.offset(-1,0,0), origin.offset(0,0,-1));
        assert ReviewCommands.nearer(origin, origin.offset(0,0,-1), origin.offset(0,-1,0));
        assert ReviewCommands.nearer(origin, origin.below(), origin.above());
        assert ReviewCommands.nearer(origin, origin.above(), origin.offset(-2,0,0));
        var b = new ReviewBook();
        assert !b.adjustPoints(0,100) && !b.adjustPoints(17,-1);
        assert b.adjustPoints(17,100) && b.history(17).points == 100;
        assert b.history(17).positive == 0 && b.history(17).average() == 3;
        assert !b.adjustPoints(17,Integer.MIN_VALUE) && b.history(17).points == 100;
        assert b.adjustPoints(17,-50);
        assert b.buy(17,1,0,100,cost -> cost==100);
        var reloaded = new ReviewBook();
        reloaded.read(b.save(new CompoundTag()));
        assert reloaded.history(17).points == 40 && reloaded.history(18).points == 0;
        assert reloaded.adjustPoints(17,-40) && reloaded.history(17).points == 0;
        reloaded.history(17).points = Long.MAX_VALUE;
        assert !reloaded.adjustPoints(17,1) && reloaded.history(17).points == Long.MAX_VALUE;
        var guest = start(reloaded, "sync", 1, 600);
        assert guest.retryDue(100) && !guest.retryDue(200) && !guest.retryDue(699) && guest.retryDue(700);
        assert reloaded.serve(guest, 1100) && reloaded.finish(guest,false) == 5;
        assert reloaded.history(17).points == Long.MAX_VALUE;
        System.out.println("Nearest machine range, distance, ties and isolated review point edits passed");
    }

    private static void checkMaidTraining() {
        ReviewBook book = new ReviewBook();
        assert book.adjustPoints(17, 4000);
        assert ManualIndex.MAIDS.size() == 4;
        var base = new ManualIndex(ManualIndex.permanent(false));
        var linked = new ManualIndex(ManualIndex.permanent(true));
        assert base.items.size() == 6 && base.maxFirst() == 1;
        assert linked.items.size() == 10 && linked.maxFirst() == 5;
        assert linked.items.subList(0, 6).equals(base.items);
        assert linked.items.subList(6, 10).equals(ManualIndex.MAIDS);
        linked.select(9);
        assert linked.first() == 5 && linked.item().id() == Offer.SAVING.id;
        assert linked.indexAt(ManualIndex.TOP + ManualIndex.HEIGHT - 1) == 9;
        assert ManualIndex.BOOSTS.size() == 4;
        for (var item : ManualIndex.MAIDS) {
            Offer offer = Offer.find(item.id());
            assert offer.maid() && !offer.timed && item.limit() == 5;
            for (int i = 0; i < 5; ++i) {
                int price = offer.coins(i);
                assert book.buy(17, item.id(), i, 100, cost -> cost == price);
                assert !book.buy(17, item.id(), i, 100, cost -> { throw new AssertionError(); });
            }
            assert !book.buy(17, item.id(), 5, 100, cost -> { throw new AssertionError(); });
            assert book.level(18, offer) == 0;
        }
        assert book.history(17).points == 720;
        Visit maid = start(book, "", 0, 600);
        Visit manual = start(book, "", 0, 600);
        long now = 1000 + ServiceTime.EXPRESS / 5;
        long expires = 1000 + ServiceTime.EXPRESS;
        assert book.greet(maid, "auto", now, 2, expires, true);
        assert !book.greet(maid, "twice", now, 2, expires, true);
        assert book.greet(manual, "manual", now, 2, expires, false);
        assert maid.time.percent(now) == 90 && manual.time.percent(now) == 80;
        assert maid.time.deadline() == expires && maid.time.best() == manual.time.best();
        ReviewBook restored = new ReviewBook();
        restored.read(book.save(new CompoundTag()));
        assert restored.order("auto").time.equals(maid.time);
        for (var item : ManualIndex.MAIDS) assert restored.level(17, Offer.find(item.id())) == 5;
    }

    public static void run() {
        checkMaidTraining();
        assert ReviewCheck.class.desiredAssertionStatus();
        checkMachineTimeouts();
        checkDecorSnapshot();
        checkPoints();
        checkSeatAndDisplay();
        checkDirectory();
        checkMovingNameplate();
        for (int size = 1; size <= 36; size++) for (boolean urgent : new boolean[]{true,false}) {
            int duration = urgent ? 12000 : 36000;
            var t = new ServiceTime(0, 0, duration, size, urgent);
            assert t.best() == Math.min((45 + 20 * size) * 20, duration * 4 / 5);
            assert t.stars(t.best()) == 5 && t.stars(t.best() + 1) == 4;
            double last = 100;
            for (int tick = 0; tick < duration; tick++) {
                double mood = t.percent(tick);
                assert mood <= last && mood >= 0;
                if (urgent && size >= 22) assert t.stars(tick) >= 4;
                last = mood;
            }
        }
        // Reproduce the timing recorded for a three-portion walk-in in the beta.1 test save.
        var existing = new ServiceTime(848293L, 848311L, 860293L, 3, true);
        assert existing.percent(848400L) > 98 && existing.percent(848400L) < 100;
        ReviewBook b = new ReviewBook();
        assert b.history(17).average() == 3;
        Visit walk = start(b, "", 0, 600);
        assert b.finish(walk, true) == 3; // unattended
        assert b.finish(walk, true) == 0;
        assert b.history(17).average() == 3;
        assert b.history(17).points == 0 && b.history(17).positive == 0;
        Visit waiting = start(b, "", 0, 300);
        ReviewBook reloaded = new ReviewBook();
        reloaded.read(b.save(new CompoundTag()));
        assert reloaded.finish(reloaded.guest(waiting.guest), true) == 3;
        assert reloaded.history(17).points == 0 && reloaded.history(17).positive == 0;
        assert b.greet(waiting, "taken", 1200, 4, 13000);
        assert b.finish(waiting, true) == 2;
        assert b.history(17).average() == 2.8;
        Visit lost = start(b, "", 0, 600);
        assert b.finish(lost, false) == 0; // admin cleanup
        Visit next = start(b, "", 0, 600);
        double before = next.time.percent(4000);
        assert before == 75 && b.greet(next, "maid", 4000, 6, 13000);
        assert !b.greet(next, "again", 4500, 6, 13000);
        assert next.time.percent(4000) == before;
        assert b.serve(next, 4100) && next.locked == 4;
        assert !b.serve(next, 10000);
        Visit prompt = start(b, "urgent", 6, 60);
        assert prompt.time.percent(1000) == 100 && prompt.time.stars(2199) == 5;
        assert !b.start(new Visit(UUID.randomUUID(), 17, "urgent", prompt.time));
        assert b.serve(prompt, 2199);
        assert b.finish(prompt, false) == 5;
        assert b.history(17).points == 3 && b.history(17).positive == 1;
        Visit late = start(b, "late", 1, 60);
        assert b.finish(late, true) == 0;
        assert b.history(17).points == 3; // no points for protected timeouts
        Visit regular = start(b, "regular", 1, 600);
        assert b.finish(regular, true) == 2;
        Visit whole = start(b, "large", 36, 600);
        assert b.serve(whole, 12999);
        whole.interrupted = true;
        var data = b.save(new CompoundTag());
        ReviewBook restored = new ReviewBook();
        restored.read(data);
        assert restored.guest(next.guest) == restored.order("maid");
        assert restored.finish(restored.order("maid"), false) == 4;
        assert restored.finish(restored.order("large"), false) == 3;
        assert restored.finish(restored.order("large"), true) == 0;
        assert restored.history(17).points == 6 && restored.history(17).positive == 2;
        for (int i=0; i<30; i++) {
            Visit v = start(restored, "test"+i, 3, 600);
            assert restored.serve(v, 1010) && restored.finish(v, false) == 5;
        }
        assert restored.history(17).average() == 5 && restored.history(18).average() == 3;
        ReviewBook saved = new ReviewBook();
        saved.read(restored.save(new CompoundTag()));
        assert saved.history(17).average() == 5;
        assert saved.history(17).points == 96 && saved.history(17).positive == 32;
        assert saved.visits().isEmpty();
        var h = saved.history(17);
        Visit early = start(saved, "early", 2, 600);
        assert !h.buy(0, 0, 990, cost -> false);
        assert h.points == 96 && h.level(Offer.COMFORT) == 0;
        assert h.buy(0, 0, 990, cost -> cost == 100);
        assert !h.buy(0, 0, 990, cost -> { throw new AssertionError(); });
        assert h.buy(1, 0, 991, cost -> cost == 100);
        assert h.buy(2, 0, 992, cost -> { throw new AssertionError(); });
        assert !h.buy(2, h.value(Offer.TEA), 993, cost -> true);
        assert !h.buy(-1, 1, 994, cost -> true);
        assert h.points == 71 && h.positive == 32 && h.average() == 5;
        Visit improved = start(saved, "", 0, 600);
        assert early.time.patience() == 0 && improved.time.patience() == 19;
        assert saved.greet(improved, "new", 1100, 6, 13000);
        assert improved.time.best() == 3927 && improved.time.deadline() == 13000;
        assert improved.time.goodThreshold() == 58;
        var after = new ReviewBook();
        after.read(saved.save(new CompoundTag()));
        assert after.order("new").time.equals(improved.time);
        assert after.order("early").time.patience() == 0;
        assert after.history(17).points == 71 && after.history(17).value(Offer.TEA) == 12992;
        var later = h.onArrival(new ServiceTime(12992, 12992, 24992, 36, true));
        assert later.patience() == 4 && later.best() == 9600;
        assert !h.buy(0, 2, 13000, cost -> true);
        assert Offer.COMFORT.coins(5) == 0 && Offer.REGULAR.coins(5) == 0;
        checkRegularUpgrade();
        checkBenefits();
        System.out.println("Manual costs, rejection, snapshot, tea expiry and reload passed");
        var frame = new ReviewFrame("minecraft:overworld", 42, next.guest, improved.time, 4, 1.25, 2.5, -8.5);
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            frame.write(buffer);
            assert frame.equals(ReviewFrame.read(buffer)) && !buffer.isReadable();
        } finally {
            buffer.release();
        }
        System.out.println("Review network frame round-trip passed");
        System.out.println("Service clocks, walk-ins, late pickup, duplicates, early plates, rolling ratings and reload passed");
    }
}
