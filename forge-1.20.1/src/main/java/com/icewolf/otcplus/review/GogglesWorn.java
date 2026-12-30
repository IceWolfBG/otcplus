package com.icewolf.otcplus.review;

import com.icewolf.otcplus.item.OtcPlusItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

/** Loader-side check for whether the goggles are actually being worn (helmet slot or Curios). */
public final class GogglesWorn {
    private static Predicate<Player> extra = player -> false;

    private GogglesWorn() {}

    public static void setExtra(Predicate<Player> predicate) {
        extra = predicate;
    }

    public static boolean wearing(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(OtcPlusItems.ATMOSPHERE_GOGGLES.get())
                || extra.test(player);
    }
}