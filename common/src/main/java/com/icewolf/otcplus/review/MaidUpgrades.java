package com.icewolf.otcplus.review;

import java.lang.reflect.Method;
import net.minecraft.server.level.ServerLevel;

/** Optional server bridge. Older Business builds have no training hooks. */
public final class MaidUpgrades {
    private static final Method ACTIVE = resolve();

    private static Method resolve() {
        try {
            return Class.forName("com.icewolf.maidrestaurant.business.core.MaidTraining", false,
                    MaidUpgrades.class.getClassLoader()).getMethod("active", Object.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    static boolean available() { return ACTIVE != null; }

    public static boolean active(Object target) {
        if (ACTIVE == null || target == null) return false;
        try {
            return Boolean.TRUE.equals(ACTIVE.invoke(null, target));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    public static int level(ServerLevel world, int shop, String key) {
        if (available() && shop > 0) {
            for (Offer offer : Offer.ALL)
                if (offer.maid() && offer.key.equals(key)) return ReviewData.get(world).book.level(shop, offer);
        }
        return 0;
    }

    private MaidUpgrades() {}
}
