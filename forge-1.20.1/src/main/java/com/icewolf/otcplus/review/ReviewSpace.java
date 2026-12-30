package com.icewolf.otcplus.review;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class ReviewSpace {
    private ReviewSpace() {}

    static BlockPos origin(ServerPlayer player) {
        return player.blockPosition();
    }

    static Vec3 center(Player player) {
        return player.position();
    }

    static Vec3 world(Level level, Vec3 point, float partial) {
        return point;
    }

    static Vec3 anchor(Entity guest, Vec3 point) {
        return point;
    }

    static boolean moving(Entity guest) {
        return false;
    }
}
