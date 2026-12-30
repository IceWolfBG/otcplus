package com.icewolf.otcplus.review;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import com.icewolf.otcplus.seat.SableSeats;
import com.icewolf.otcplus.seat.SableSeatBridge;

final class ReviewSpace {
    private ReviewSpace() {}

    static BlockPos origin(ServerPlayer player) {
        return SableSeats.scanOrigin(player, player.blockPosition());
    }

    /** Client-side scan center: plot coordinates while standing on a Sable structure. */
    static Vec3 center(Player player) {
        return SableSeats.available()
                ? SableSeatBridge.toPlotPosition(player.level(), player, player.position())
                : player.position();
    }

    static Vec3 world(Level level, Vec3 point, float partial) {
        return SableSeats.available() ? SableSeatBridge.reviewWorld(level, point, partial) : point;
    }

    static Vec3 anchor(Entity guest, Vec3 point) {
        return SableSeats.available() ? SableSeatBridge.reviewAnchor(guest, point) : point;
    }

    static boolean moving(Entity guest) {
        return SableSeats.available() && SableSeatBridge.movingGuest(guest);
    }
}
