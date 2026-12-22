package com.icewolf.otcplus.review;

import cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity;
import cn.breezeth.ordertocook.config.ConfigManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class ReviewCommands {
    private static final int RANGE = 64;
    private ReviewCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("otcplus")
                .then(Commands.literal("points").requires(source -> source.hasPermission(4))
                        .executes(ctx -> points(ctx.getSource(), 0))
                        .then(Commands.argument("delta", IntegerArgumentType.integer())
                                .executes(ctx -> points(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "delta"))))));
    }

    // Match OTC newnpc/neworder's box and its X, Z, Y traversal order for ties.
    static boolean nearer(BlockPos origin, BlockPos pos, BlockPos best) {
        if (Math.abs(pos.getX()-origin.getX()) > RANGE || Math.abs(pos.getZ()-origin.getZ()) > RANGE
                || Math.abs(pos.getY()-origin.getY()) > 8) return false;
        if (best == null) return true;
        double d = origin.distSqr(pos), current = origin.distSqr(best);
        if (d != current) return d < current;
        if (pos.getX() != best.getX()) return pos.getX() < best.getX();
        if (pos.getZ() != best.getZ()) return pos.getZ() < best.getZ();
        return pos.getY() < best.getY();
    }

    private static OrderMachineBlockEntity nearest(ServerLevel world, BlockPos origin) {
        OrderMachineBlockEntity best = null;
        // Only inspect actual block entities in loaded chunks. Never load terrain for a command.
        for (int x = (origin.getX()-RANGE)>>4; x <= (origin.getX()+RANGE)>>4; x++) {
            for (int z = (origin.getZ()-RANGE)>>4; z <= (origin.getZ()+RANGE)>>4; z++) {
                var chunk = world.getChunkSource().getChunkNow(x,z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof OrderMachineBlockEntity machine && !machine.isRemoved()
                            && nearer(origin, machine.getBlockPos(), best == null ? null : best.getBlockPos()))
                        best = machine;
                }
            }
        }
        return best;
    }

    private static int points(CommandSourceStack source, int delta) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("message.ordertocook.cmd.player_only"));
            return 0;
        }
        if (!ConfigManager.isDevModeEnabled()) {
            source.sendFailure(Component.literal("请先使用 /ordertocook dev true 开启开发模式"));
            return 0;
        }
        var world = player.serverLevel();
        var machine = nearest(world, ReviewSpace.origin(player));
        if (machine == null) {
            source.sendFailure(Component.translatable("message.ordertocook.cmd.no_machine"));
            return 0;
        }
        int shop = machine.getMachineId();
        if (shop <= 0) {
            source.sendFailure(Component.literal("最近的打单机尚未分配餐厅编号"));
            return 0;
        }
        var data = ReviewData.get(world);
        long before = data.book.history(shop).points;
        String label = "餐厅 #" + shop + " (" + machine.getBlockPos().toShortString() + ") 好评点 ";
        if (delta == 0) {
            source.sendSuccess(() -> Component.literal(label + before), false);
            return 1;
        }
        if (!data.book.adjustPoints(shop, delta)) {
            source.sendFailure(Component.literal(label + before + (delta < 0 ? "，余额不足，未扣减" : "，超出上限，未增加")));
            return 0;
        }
        data.setDirty();
        Reviews.refreshMenus(world, shop, null);
        source.sendSuccess(() -> Component.literal(label + before + " → " + (before + delta)), false);
        return 1;
    }
}
