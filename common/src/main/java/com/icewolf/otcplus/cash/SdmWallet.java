package com.icewolf.otcplus.cash;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

// CoinUtils.giveCoins returns void even when SDM rejected the payment. Use the
// same wallet API directly so we can verify the amount received before debiting.
final class SdmWallet implements Transfers.Wallet {
    private static final String HELPER = "net.sixik.sdm_economy.api.CurrencyHelper";
    private final Method read, set;
    private final Object holder;
    private final String key;

    private SdmWallet(Method read, Method set, Object holder, String key) {
        this.read = read;
        this.set = set;
        this.holder = holder;
        this.key = key;
    }

    static SdmWallet open(ServerPlayer player, String key) throws ReflectiveOperationException {
        SdmWallet wallet = find(Class.forName(HELPER),player,key);
        // Never send a named currency to a different (default) account.
        if (wallet == null && "basic_money".equals(key)) {
            wallet = find(Class.forName(HELPER + "$Basic"),player,null);
        }
        if (wallet == null) throw new NoSuchMethodException("SDM CurrencyHelper: " + key);
        return wallet;
    }

    private static SdmWallet find(Class<?> helper, ServerPlayer player, String key) {
        int count = key == null ? 1 : 2;
        for (Method get : helper.getMethods()) {
            Class<?>[] p = get.getParameterTypes();
            if (!Modifier.isStatic(get.getModifiers()) || !get.getName().equals("getMoney") || p.length != count
                    || (key != null && p[1] != String.class)) continue;
            Object holder = p[0] == UUID.class ? player.getUUID() : player;
            if (!p[0].isInstance(holder)) continue;
            for (Method set : helper.getMethods()) {
                Class<?>[] q = set.getParameterTypes();
                if (!Modifier.isStatic(set.getModifiers()) || !set.getName().equals("setMoney") || q.length != count+1
                        || q[0] != p[0] || (key != null && q[1] != String.class)) continue;
                if (q[count] == long.class || q[count] == Long.class || q[count] == int.class || q[count] == Integer.class) {
                    return new SdmWallet(get,set,holder,key);
                }
            }
        }
        return null;
    }

    public long balance() throws ReflectiveOperationException {
        Object value = key == null ? read.invoke(null,holder) : read.invoke(null,holder,key);
        if (value instanceof Number n && n.longValue() >= 0) return n.longValue();
        throw new IllegalStateException("无法读取 SDM 余额");
    }

    public long limit() {
        var type = set.getParameterTypes()[set.getParameterCount()-1];
        return type == int.class || type == Integer.class ? Integer.MAX_VALUE : Long.MAX_VALUE;
    }

    public void set(long amount) throws ReflectiveOperationException {
        Object value = amount;
        if (limit() == Integer.MAX_VALUE) value = Math.toIntExact(amount);
        if (key == null) set.invoke(null,holder,value);
        else set.invoke(null,holder,key,value);
    }
}
