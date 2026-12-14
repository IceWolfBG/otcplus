package com.icewolf.otcplus.seat;

import cn.breezeth.ordertocook.core.OrderNpcManager;
import cn.breezeth.ordertocook.entity.SeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Getting anyone who is currently sitting on a seat off it before the seat stops existing. */
public final class SeatCleanup {
    private SeatCleanup() {}

    public static void evictOccupants(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) return;

        String posTag = OrderNpcManager.TAG_CHAIR_SEAT_POS_PREFIX + pos.asLong();
        AABB box = new AABB(pos).inflate(0.75D, 1.5D, 0.75D);

        List<SeatEntity> seats = level.getEntitiesOfClass(SeatEntity.class, box,
                seat -> seat.getTags().contains(posTag));
        for (SeatEntity seat : seats) {
            for (Entity passenger : List.copyOf(seat.getPassengers())) {
                passenger.stopRiding();
            }
            seat.discard();
        }
    }
}
