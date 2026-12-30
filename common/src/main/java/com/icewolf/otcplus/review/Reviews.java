package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.api.OrderLifecycleApi;
import cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity;
import cn.breezeth.ordertocook.core.ModConstants;
import cn.breezeth.ordertocook.core.OrderNpcManager;
import com.icewolf.otcplus.review.ReviewBook.Visit;
import com.icewolf.otcplus.seat.SeatNetwork;
import com.icewolf.otcplus.cash.BusinessFunds;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class Reviews {
    private static final String NPC_TAG = "otc_npc";
    private Reviews() {}

    public static void syncMenu(ServerPlayer player, net.minecraft.world.inventory.AbstractContainerMenu menu, int changed) {
        if (!(menu instanceof cn.breezeth.ordertocook.screen.OrderMachineScreenHandler)
                || !(menu.getSlot(0).container instanceof OrderMachineBlockEntity machine)) return;
        int shop = machine.getMachineId();
        if (changed >= 0 && changed != shop) return;
        send(player, menu.containerId, machine, "");
    }

    private static boolean owner(ServerPlayer player, OrderMachineBlockEntity machine) {
        return !player.isSpectator() && player.getGameProfile().getName().equals(machine.snapshotStats().owner());
    }

    private static void send(ServerPlayer player, int menu, OrderMachineBlockEntity machine, String notice) {
        int shop = machine.getMachineId();
        var h = ReviewData.get(player.serverLevel()).book.history(shop);
        CompoundTag tag = new CompoundTag();
        h.describe(tag);
        tag.putBoolean("maidTab", MaidUpgrades.available());
        tag.putInt("shop", shop);
        tag.putString("text", h.summary());
        tag.putInt("starTrafficPct", h.starTrafficPercent());
        tag.putInt("trafficPct", h.trafficPercent());
        tag.putInt("decorStage", h.decorStage(machine.snapshotStats().level()));
        tag.putInt("starQualityPct", h.marketQualityPercent());
        tag.putString("notice", notice);
        if (shop > 0 && owner(player, machine)) {
            tag.putBoolean("owner", true);
            BusinessFunds.describe(player, shop, tag);
        }
        SeatNetwork.summary(player, menu, tag);
    }

    static void refreshMenus(ServerLevel world, int shop, ServerPlayer except) {
        for (ServerPlayer viewer : world.players())
            if (viewer != except) syncMenu(viewer, viewer.containerMenu, shop);
    }

    public static void edit(ServerPlayer player, int menuId, int shop, int action, long expected,
                            int fund, int personal, String currency) {
        var menu = player.containerMenu;
        ServerLevel world = player.serverLevel();
        if (menu.containerId != menuId || !(menu instanceof cn.breezeth.ordertocook.screen.OrderMachineScreenHandler)
                || !menu.stillValid(player) || !(menu.getSlot(0).container instanceof OrderMachineBlockEntity machine)
                || machine.getLevel() != world || machine.isRemoved() || !world.hasChunkAt(machine.getBlockPos())
                || world.getBlockEntity(machine.getBlockPos()) != machine
                || !player.blockPosition().closerThan(machine.getBlockPos(), 9)
                && !ReviewSpace.origin(player).closerThan(machine.getBlockPos(), 9)) return;
        if (action == -1) {
            send(player, menuId, machine, "");
            return;
        }
        if (shop <= 0 || shop != machine.getMachineId() || !owner(player, machine)) {
            send(player, menuId, machine, "仅本店店主可操作");
            return;
        }
        Offer offer = Offer.find(action);
        if (offer == null || offer.maid() && !MaidUpgrades.available()) {
            send(player, menuId, machine, "当前升级不可用");
            return;
        }
        ReviewData data = ReviewData.get(world);
        boolean success = data.book.buy(shop, action, expected, world.getGameTime(),
                cost -> BusinessFunds.pay(player, shop, currency, cost, fund, personal));
        if (success) {
            data.setDirty();
            refreshMenus(world, shop, player);
        }
        String notice = success ? "已购买，对新到店的顾客生效" : "未扣款，余额或等级已更新，请重新确认";
        if (success && offer.maid()) notice = "女仆经营升级成功";
        send(player, menuId, machine, notice);
    }

    public static void lifecycle(OrderLifecycleApi.Event event) {
        var order = event.order();
        if (order.delivery() || order.orderId().isBlank()) return;
        ServerLevel world = event.world();
        ReviewData data = ReviewData.get(world);
        switch (event.type()) {
            case GENERATED -> {
                if (!order.urgent()) return;
                if (data.generatedTick != world.getGameTime()) {
                    data.generated.clear();
                    data.generatedTick = world.getGameTime();
                }
                data.generated.put(order.orderId(), order.foods().values().stream().mapToInt(Integer::intValue).sum());
            }
            case COMPLETED -> delivered(world, order.orderId());
            case EXPIRED -> {
                Visit v = data.book.order(order.orderId());
                if (v != null && v.locked == 0 && world.getGameTime() >= v.time.deadline())
                    finish(world, data, v, true, world.getEntity(v.guest));
            }
            default -> {}
        }
    }

    private static int restaurant(ServerLevel world, BlockPos pos) {
        return world.hasChunkAt(pos) && world.getBlockEntity(pos) instanceof OrderMachineBlockEntity m
                ? m.ensureMachineId(world) : 0;
    }

    private static long tag(Entity npc, String prefix, long missing) {
        for (String s : npc.getTags()) if (s.startsWith(prefix)) {
            try { return Long.parseLong(s.substring(prefix.length())); }
            catch (NumberFormatException ignored) { return missing; }
        }
        return missing;
    }

    public static void walkIn(ServerLevel world, LivingEntity npc) {
        long pos = tag(npc, OrderNpcManager.TAG_WALKIN_MACHINE_POS_PREFIX, Long.MIN_VALUE);
        if (pos == Long.MIN_VALUE) return;
        long now = tag(npc, OrderNpcManager.TAG_WALKIN_SPAWN_TIME, world.getGameTime());
        int shop = restaurant(world, BlockPos.of(pos));
        start(world, npc, new Visit(npc.getUUID(), shop, "",
                new ServiceTime(now, -1, now + ServiceTime.EXPRESS, 0, true)));
    }

    // Optional otcvillager guests own their seating, pre-order deadline and release.
    public static void villager(ServerLevel world, LivingEntity npc, OrderMachineBlockEntity machine) {
        int limit = ServiceTime.EXPRESS;
        try {
            var settings = Class.forName("com.icewolf.otcvillager.OtcVillagerCore").getMethod("settings").invoke(null);
            int ticks = (int)settings.getClass().getMethod("patienceTicks").invoke(settings);
            if (ticks > 0) limit = Math.min(limit, ticks);
        } catch (ReflectiveOperationException ignored) {
            // Older releases without the settings accessor still emit a release reason.
        }
        long now = world.getGameTime();
        start(world, npc, new Visit(npc.getUUID(), machine.ensureMachineId(world), "",
                new ServiceTime(now, -1, now + limit, 0, true)));
    }

    static int portions(CompoundTag order) {
        CompoundTag foods = order.getCompound(ModConstants.NBT_FOOD_LIST);
        int count = 0;
        for (String key : foods.getAllKeys()) count += Math.max(0, foods.getInt(key));
        return count;
    }

    /** Applies the per-restaurant star traffic modifier to OTC's walk-in roll. */
    public static double walkInChance(ServerLevel world, BlockPos machinePos, double base) {
        int shop = restaurant(world, machinePos);
        if (shop <= 0) return base;
        return Math.max(0.0, Math.min(1.0,
                base * ReviewData.get(world).book.history(shop).trafficMultiplier()));
    }

    /** Applies the market-quality modifier to a probability used during settlement. */
    public static double marketQualityChance(ServerLevel world, int shop, double base) {
        if (shop <= 0) return base;
        return ReviewData.get(world).book.history(shop).marketQualityChance(base);
    }

    public static void adjusted(ServerLevel world, CompoundTag order) {
        var generated = ReviewData.get(world).generated;
        String id = order.getString(ModConstants.NBT_ORDER_ID);
        if (generated.containsKey(id)) generated.put(id, portions(order));
    }

    public static void release(ServerLevel world, Entity npc, String reason) {
        ReviewData data = ReviewData.get(world);
        Visit v = data.book.guest(npc.getUUID());
        if (v != null) finish(world, data, v, "patience".equals(reason) || "expired".equals(reason), npc);
    }

    public static void machine(ServerLevel world, LivingEntity npc, BlockPos pos, String id, long expiry, CompoundTag nbt) {
        if (nbt == null || id.isBlank() || nbt.getBoolean(ModConstants.NBT_DELIVERY)) return;
        int count = portions(nbt);
        int shop = nbt.getInt(ModConstants.NBT_MACHINE_ID);
        if (shop <= 0) shop = restaurant(world, pos);
        long now = world.getGameTime();
        start(world, npc, new Visit(npc.getUUID(), shop, id,
                new ServiceTime(now, now, expiry, count, nbt.getBoolean(ModConstants.NBT_URGENT))));
    }

    private static final String CHAIR_SEAT_TAG = "otc_chair_seat_pos:";
    private static final String CHAIR_CUSTOMER_TAG = "otc_chair_customer_pos:";

    /** The chair block the customer is seated on, read from OTC's own seating tags. */
    private static BlockPos chairSeat(Entity npc) {
        Entity vehicle = npc.getVehicle();
        if (vehicle != null) {
            long pos = tag(vehicle, CHAIR_SEAT_TAG, Long.MIN_VALUE);
            if (pos != Long.MIN_VALUE) return BlockPos.of(pos);
        }
        long pos = tag(npc, CHAIR_CUSTOMER_TAG, Long.MIN_VALUE);
        return pos != Long.MIN_VALUE ? BlockPos.of(pos) : null;
    }

    private static void start(ServerLevel world, Entity npc, Visit v) {
        ReviewData data = ReviewData.get(world);
        // OTC seats the customer before registering the visit and tags the pairing with the
        // chair block position.  Score that seat rather than the spawn point, so the value a
        // customer receives is exactly what the atmosphere goggles preview for that seat.
        BlockPos seat = chairSeat(npc);
        if (seat == null) seat = npc.blockPosition();
        v.decor = DecorScanner.capture(world, seat);
        if (!data.book.start(v)) return;
        data.setDirty();
        broadcast(world, npc, v, 0);
    }

    public static void greet(LivingEntity npc, String id, long expiry) {
        if (!(npc.level() instanceof ServerLevel world) || (!npc.getTags().contains(OrderNpcManager.TAG_WALKIN)
                && !npc.getTags().contains("otcvc"))) return;
        ReviewData data = ReviewData.get(world);
        if (data.book.guest(npc.getUUID()) == null) walkIn(world, npc);
        Visit v = data.book.guest(npc.getUUID());
        Integer count = data.generated.remove(id);
        if (!data.book.greet(v, id, world.getGameTime(), count == null ? 1 : count, expiry, MaidUpgrades.active(npc))) return;
        data.setDirty();
        broadcast(world, npc, v, 0);
    }

    public static void delivered(ServerLevel world, String id) {
        ReviewData data = ReviewData.get(world);
        Visit v = data.book.order(id);
        if (!data.book.serve(v, world.getGameTime())) return;
        data.setDirty();
        broadcast(world, world.getEntity(v.guest), v, -1);
    }

    public static void interrupted(Entity npc) {
        if (!(npc.level() instanceof ServerLevel world)) return;
        ReviewData data = ReviewData.get(world);
        Visit v = data.book.guest(npc.getUUID());
        if (v != null && v.locked > 0) {
            v.interrupted = true;
            data.setDirty();
        }
    }

    public static void departure(ServerLevel world, Entity npc, String id, boolean expired) {
        ReviewData data = ReviewData.get(world);
        if (npc == null) return;
        Visit v = data.book.guest(npc.getUUID());
        if (v == null) v = data.book.order(id);
        if (v == null) return;
        // OTC also uses EXPIRED for admin cleanup. Only a genuine deadline counts.
        boolean timeout = expired && (world.getGameTime() >= v.time.deadline()
                || ("walkin".equals(id) && v.order.isEmpty()));
        finish(world, data, v, timeout, npc);
    }

    private static void finish(ServerLevel world, ReviewData data, Visit v, boolean expired, Entity npc) {
        int stars = data.book.finish(v, expired);
        data.setDirty();
        if (stars > 0) refreshMenus(world, v.shop, null);
        broadcast(world, npc, v, stars == 0 ? -1 : stars);
    }

    public static void removed(Entity entity) {
        if (!(entity instanceof LivingEntity) || !(entity.level() instanceof ServerLevel world)) return;
        var reason = entity.getRemovalReason();
        if (reason != Entity.RemovalReason.DISCARDED && reason != Entity.RemovalReason.KILLED) return;
        if (!(entity instanceof cn.breezeth.ordertocook.entity.CustomerEntity)
                && !entity.getTags().contains(NPC_TAG)
                && !entity.getTags().contains(OrderNpcManager.TAG_WALKIN)
                && !entity.getTags().contains("otcvc")) return;
        ReviewData data = ReviewData.get(world);
        Visit v = data.book.guest(entity.getUUID());
        if (v != null) finish(world, data, v, false, entity);
    }

    // Limit the scan to actual visits, never all entities. Covers alternate delivery
    // mods that grant a reward without an animation, and interrupted save/reload.
    public static void tick(ServerLevel world) {
        long now = world.getGameTime();
        if (now % 100 != 0) return;
        ReviewData data = ReviewData.get(world);
        List<Visit> stale = null;
        for (Visit v : data.book.visits()) {
            if (v.locked == 0 && now < v.time.deadline()) {
                // Recover when the initial message preceded the client world or entity spawn.
                if (v.retryDue(now)) broadcast(world, world.getEntity(v.guest), v, 0, 24);
                continue;
            }
            if (v.locked > 0 ? now - v.served < 400 : now - v.time.deadline() < 1200) continue;
            if (stale == null) stale = new ArrayList<>();
            stale.add(v);
        }
        if (stale != null) for (Visit v : stale)
            // Unloading a chunk is neutral. The original deadline still runs while
            // the server ticks, even if no nearby client has the customer loaded.
            finish(world, data, v, v.locked == 0 && now >= v.time.deadline(), world.getEntity(v.guest));
    }

    public static void track(ServerPlayer player, Entity npc) {
        if (!(npc instanceof LivingEntity) || !(npc.level() instanceof ServerLevel world)) return;
        if (!(npc instanceof cn.breezeth.ordertocook.entity.CustomerEntity) && !npc.getTags().contains(NPC_TAG)
                && !npc.getTags().contains(OrderNpcManager.TAG_WALKIN)
                && !npc.getTags().contains("otcvc")) return;
        Visit v = ReviewData.get(world).book.guest(npc.getUUID());
        if (v != null && v.locked == 0) SeatNetwork.review(player, ReviewFrame.of(npc, v.time, 0));
    }

    private static void broadcast(ServerLevel world, Entity npc, Visit v, int status) {
        broadcast(world, npc, v, status, 96);
    }

    private static void broadcast(ServerLevel world, Entity npc, Visit v, int status, int radius) {
        if (npc == null) return;
        ReviewFrame frame = null;
        var position = ReviewSpace.world(world, npc.position(), 1);
        for (ServerPlayer player : world.players()) {
            if (player.position().distanceToSqr(position) > radius * radius) continue;
            if (frame == null) frame = ReviewFrame.of(npc, v.time, status);
            SeatNetwork.review(player, frame);
        }
    }
}
