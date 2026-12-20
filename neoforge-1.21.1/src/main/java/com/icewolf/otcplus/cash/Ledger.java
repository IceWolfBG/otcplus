package com.icewolf.otcplus.cash;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

// OTC allocates restaurant ids independently in each dimension. Never key by courier.
final class Ledger extends SavedData {
    private final Map<Integer, Shop> shops = new HashMap<>();

    static Ledger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Ledger::new, (tag, registries) -> read(tag), null), "otcplus_cash");
    }

    Shop lookup(int id) { return shops.get(id); }

    Shop bind(int id, ServerPlayer player, BlockPos pos) {
        Shop s = shops.computeIfAbsent(id, key -> new Shop(id, player.getUUID()));
        if (!s.owner.equals(player.getUUID())) return null;
        s.attach(pos);
        s.people.get(s.owner).name = player.getGameProfile().getName();
        s.changed();
        return s;
    }

    static class Account {
        final Map<String,long[]> unconfirmed = new HashMap<>();
        boolean retired;
        String name = "";
        int percent;
        final Map<String,Long> balances = new HashMap<>();
        long balance(String currency) { return balances.getOrDefault(currency,0L); }
        void add(String currency, long cents) {
            long amount = Math.addExact(balance(currency),cents);
            if (amount < 0) throw new IllegalArgumentException("余额不足");
            if (amount == 0) balances.remove(currency);
            else balances.put(currency,amount);
        }
    }

    final class Shop {
        final UUID owner;
        final int id;
        final Map<UUID, Account> people = new LinkedHashMap<>();
        BlockPos terminal;
        final Set<BlockPos> others = new LinkedHashSet<>();
        void attach(BlockPos pos) {
            if (terminal == null) terminal = pos.immutable();
            else if (!terminal.equals(pos)) others.add(pos.immutable());
            changed();
        }
        void detach(BlockPos pos) {
            if (pos.equals(terminal)) terminal = others.stream().findFirst().orElse(null);
            others.remove(terminal);
            others.remove(pos);
            changed();
        }
        void refresh(ServerLevel level) {
            if (terminal != null) refreshAt(level,terminal);
            for (var pos : others) refreshAt(level,pos);
        }
        private void refreshAt(ServerLevel level, BlockPos pos) {
            if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof Till till) till.refresh();
        }
        final Map<String,Long> turnover = new HashMap<>();
        final Map<String,Long> orders = new HashMap<>();
        long version;

        Shop(int id, UUID owner) {
            this.id = id;
            this.owner = owner;
            Account a = new Account();
            a.percent = 100;
            people.put(owner, a);
        }

        void changed() { version++; setDirty(); }

        final Map<UUID,String> requests = new LinkedHashMap<>();
        long lastSale, customerTip, maidTip;
        String lastOrder = "", lastCurrency = "";

        void receive(String currency, int coins, boolean maid, String order, int prestige) {
            credit(currency,coins,maid);
            if (!maid) {
                lastOrder = order;
                lastCurrency = currency;
                customerTip = prestige > 0 ? Math.max(0L,(long)coins-prestige) : 0;
                maidTip = 0;
            } else if (!order.isBlank() && order.equals(lastOrder) && currency.equals(lastCurrency)) {
                lastSale += coins;
                maidTip += coins;
            }
        }
        void receiptTag(CompoundTag t) {
            if (lastSale <= 0) return;
            t.putLong("lastSale",lastSale);
            t.putLong("customerTip",customerTip);
            t.putLong("maidTip",maidTip);
            t.putString("lastOrder",lastOrder);
            t.putString("lastCurrency",lastCurrency);
        }

        String apply(UUID target, String name) {
            if (people.containsKey(target) && !people.get(target).retired) return "你已是店员";
            if (requests.containsKey(target)) return "申请已提交，等待店主处理";
            if (requests.size() >= 64) return "申请列表已满";
            requests.put(target, name);
            changed();
            return "已申请加入餐厅";
        }

        String manage(UUID actor, String key, int op) {
            if (!owner.equals(actor)) return "仅店主可管理";
            UUID target;
            try { target = UUID.fromString(key); }
            catch (IllegalArgumentException e) { return "无效玩家"; }
            if (target.equals(owner)) return "店主获得剩余比例";
            Account a = people.get(target);
            if (op == 101 || op == 102) {
                String name = requests.remove(target);
                if (name == null) return "申请已处理";
                if (op == 101) {
                    if (a == null) { a = new Account(); people.put(target,a); }
                    a.name = name;
                    a.retired = false;
                }
                changed();
                return op == 101 ? "已加入，初始分红 0%" : "已拒绝申请";
            }
            if (a == null || a.retired) return "成员已离开";
            boolean remove = op == 103;
            if (!remove && op != 1 && op != -1 && op != 5 && op != -5) return "操作无效";
            Account boss = people.get(owner);
            int delta = remove ? -a.percent : Math.max(-a.percent, Math.min(boss.percent, op));
            boss.percent -= delta;
            a.percent += delta;
            if (remove) {
                a.retired = true;
                if (a.balances.isEmpty() && a.unconfirmed.isEmpty()) people.remove(target);
            }
            changed();
            return remove ? "已移除，旧余额仍可领" : "已保存，下一单生效";
        }

        // A whole coin times an integer percent is already in hundredths. No rounding.
        void credit(String currency, int coins, boolean bonus) {
            for (Account a : people.values()) {
                if (a.percent > 0) a.add(currency, (long) coins * a.percent);
            }
            turnover.merge(currency, (long) coins, Long::sum);
            if (!bonus) { lastSale = coins; orders.merge(currency, 1L, Long::sum); }
            changed();
        }

        ListTag requestList() {
            ListTag result = new ListTag();
            requests.forEach((uuid,name) -> {
                CompoundTag row = new CompoundTag();
                row.putString("uuid",uuid.toString());
                row.putString("name",name);
                result.add(row);
            });
            return result;
        }

        CompoundTag view(UUID who) {
            CompoundTag tag = new CompoundTag();
            Account a = people.get(who);
            Currency current = Currency.current();
            String key = current == null ? "" : current.key();
            tag.putString("currency", key);
            tag.putBoolean("other", a != null && a.balances.keySet().stream().anyMatch(k -> !k.equals(key)));
            tag.putInt("id", id);
            tag.putBoolean("showMaid", net.neoforged.fml.ModList.get().isLoaded("maid_restaurant_business"));
            if (lastSale > 0) {
                tag.putLong("lastSale",lastSale);
                tag.putLong("customerTip",customerTip);
                tag.putLong("maidTip",maidTip);
            }
            tag.putLong("balance", a == null ? 0 : a.balance(key));
            tag.putInt("rate", a == null ? 0 : a.percent);
            tag.putBoolean("owner", owner.equals(who));
            ListTag list = new ListTag();
            for (var e : people.entrySet()) {
                if (e.getValue().retired) continue;
                CompoundTag row = new CompoundTag();
                row.putString("uuid",e.getKey().toString());
                row.putString("name", e.getValue().name);
                row.putInt("rate", e.getValue().percent);
                list.add(row);
            }
            tag.put("members", list);
            if (owner.equals(who)) tag.put("requests", requestList());
            return tag;
        }
    }

    private static void writeAmounts(CompoundTag tag, String field, Map<String,Long> amounts) {
        CompoundTag values = new CompoundTag();
        amounts.forEach(values::putLong);
        tag.put(field,values);
    }

    // Version 1.0 stored only the oTc amount as a single long.
    private static void readAmounts(CompoundTag tag, String field, Map<String,Long> amounts) {
        if (tag.contains(field,Tag.TAG_LONG)) {
            if (tag.getLong(field) > 0) amounts.put(Currency.OTC,tag.getLong(field));
            return;
        }
        CompoundTag values = tag.getCompound(field);
        for (String key : values.getAllKeys()) {
            if (values.getLong(key) > 0) amounts.put(key,values.getLong(key));
        }
    }

    @Override public CompoundTag save(CompoundTag root, net.minecraft.core.HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Shop s : shops.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", s.owner);
            t.putInt("id", s.id);
            s.receiptTag(t);
            if (!s.requests.isEmpty()) t.put("requests",s.requestList());
            if (!s.others.isEmpty()) t.putLongArray("extra",s.others.stream().mapToLong(BlockPos::asLong).toArray());
            if (s.terminal != null) t.putLong("pos", s.terminal.asLong());
            writeAmounts(t,"turnover",s.turnover);
            writeAmounts(t,"orders",s.orders);
            ListTag accounts = new ListTag();
            s.people.forEach((uuid,a) -> {
                CompoundTag row = new CompoundTag();
                row.putUUID("uuid",uuid);
                row.putString("name",a.name);
                row.putInt("rate",a.percent);
                if (a.retired) row.putBoolean("retired",true);
                writeAmounts(row,"balance",a.balances);
                if (!a.unconfirmed.isEmpty()) {
                    CompoundTag pending = new CompoundTag();
                    a.unconfirmed.forEach(pending::putLongArray);
                    row.put("pending", pending);
                }
                accounts.add(row);
            });
            t.put("people",accounts);
            list.add(t);
        }
        root.put("shops",list);
        return root;
    }

    static Ledger read(CompoundTag root) {
        Ledger ledger = new Ledger();
        for (Tag value : root.getList("shops",Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) value;
            int id = t.getInt("id");
            Shop s = ledger.new Shop(id,t.getUUID("owner"));
            for (long pos : t.getLongArray("extra")) s.others.add(BlockPos.of(pos));
            s.lastSale = t.getLong("lastSale");
            s.customerTip = t.getLong("customerTip");
            s.maidTip = t.getLong("maidTip");
            s.lastOrder = t.getString("lastOrder");
            s.lastCurrency = t.getString("lastCurrency");
            for (Tag item : t.getList("requests",Tag.TAG_COMPOUND)) {
                var row = (CompoundTag)item;
                s.requests.put(UUID.fromString(row.getString("uuid")),row.getString("name"));
            }
            s.terminal = t.contains("pos") ? BlockPos.of(t.getLong("pos")) : null;
            readAmounts(t,"turnover",s.turnover);
            readAmounts(t,"orders",s.orders);
            for (Tag entry : t.getList("people",Tag.TAG_COMPOUND)) {
                CompoundTag row = (CompoundTag) entry;
                Account a = new Account();
                a.retired = row.getBoolean("retired");
                a.name = row.getString("name");
                a.percent = row.getInt("rate");
                readAmounts(row,"balance",a.balances);
                var pending = row.getCompound("pending");
                for (String key : pending.getAllKeys()) a.unconfirmed.put(key, pending.getLongArray(key));
                s.people.put(row.getUUID("uuid"),a);
            }
            ledger.shops.put(id,s);
        }
        return ledger;
    }
}
