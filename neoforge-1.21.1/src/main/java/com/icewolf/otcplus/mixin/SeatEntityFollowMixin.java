package com.icewolf.otcplus.mixin;

import cn.breezeth.ordertocook.entity.SeatEntity;
import com.icewolf.otcplus.seat.SeatLookup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Re-anchors customer seats every tick.
 *
 * <p>Runs before {@code super.tick()} so the passenger is positioned onto the projected spot in
 * the same tick rather than lagging one behind. Seats without a registered chair (OTC's own
 * chairs, player seats) are ignored by the lookup, so this has no effect on vanilla behaviour.
 */
@Mixin(value = SeatEntity.class, remap = false)
public abstract class SeatEntityFollowMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void otcplus$followChair(CallbackInfo ci) {
        SeatLookup.repositionSeat((SeatEntity) (Object) this);
    }
}
