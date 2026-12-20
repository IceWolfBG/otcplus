package com.icewolf.otcplus.cash;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Runs on the local Gradle classpath, no game instance or account required. */
public final class LedgerCheck {
    private static void upgrade(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_LONG)) return;
        long value = tag.getLong(key);
        assert value >= 0;
        var byCurrency = new CompoundTag();
        if (value > 0) byCurrency.putLong("otc", value);
        tag.put(key, byCurrency);
    }

    public static void main(String[] args) throws java.io.IOException {
        TransferCheck.run();
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID();
        CompoundTag root = new CompoundTag(), row = new CompoundTag();
        ListTag shops = new ListTag(), people = new ListTag();
        row.putUUID("owner", owner);
        row.putInt("id", 42);
        row.putLong("pos", 12345L);
        for (UUID id : new UUID[]{owner, member}) {
            CompoundTag account = new CompoundTag();
            account.putUUID("uuid", id);
            account.putInt("rate", id.equals(owner) ? 67 : 33);
            account.putLong("balance", 1L); // Legacy single-currency data
            people.add(account);
        }
        row.put("people", people);
        shops.add(row);
        root.put("shops", shops);
        Ledger ledger = Ledger.read(root);
        Ledger.Shop shop = ledger.lookup(42);
        assert ledger.lookup(43) == null;
        assert shop.terminal.asLong() == 12345L;
        for (int i = 0; i < 3; i++) shop.credit("otc", 1, false);
        assert shop.people.get(member).balance("otc") == 100L;
        shop.credit("otc", 2, true);
        shop.credit("item:minecraft:emerald", 7, false);
        shop.credit("sdm:basic_money", 9, false);
        shop.people.get(member).unconfirmed.put("sdm:other", new long[]{725,-9});
        assert shop.lastSale == 9;
        UUID applicant = UUID.randomUUID();
        shop.apply(applicant,"NewMember");
        shop.apply(applicant,"NewMember");
        assert shop.requests.size() == 1;
        shop.manage(member,applicant.toString(),101);
        assert !shop.people.containsKey(applicant);
        var saved = ledger.save(new CompoundTag());
        assert saved.getList("shops", Tag.TAG_COMPOUND).size() == 1;
        var loaded = Ledger.read(saved).lookup(42);
        assert loaded.lastSale == 9;
        assert loaded.requests.containsKey(applicant);
        String id = applicant.toString();
        loaded.manage(owner,id,101);
        assert loaded.people.get(applicant).percent == 0 && loaded.requests.isEmpty();
        loaded.manage(owner,id,5);
        assert loaded.people.get(owner).percent == 62;
        loaded.credit("other",128,false);
        loaded.credit("other",1,true);
        assert loaded.lastSale == 128;
        loaded.manage(owner,id,-5);
        assert !loaded.people.get(applicant).retired;
        loaded.manage(owner,id,103);
        assert loaded.people.get(applicant).balance("other") == 645 && loaded.people.get(applicant).retired;
        assert loaded.people.get(owner).percent == 67;
        loaded.apply(applicant,"NewMember");
        loaded.manage(owner,id,102);
        assert loaded.requests.isEmpty() && loaded.people.get(applicant).retired;
        var primary = loaded.terminal;
        var extra = new net.minecraft.core.BlockPos(2,4,6);
        loaded.attach(extra);
        loaded.detach(primary);
        assert loaded.terminal.equals(extra);
        loaded.detach(extra);
        assert loaded.terminal == null;
        System.out.println("Staff, approval, last sale and terminal checks passed");
        assert loaded.orders.get("otc") == 3L;
        assert loaded.turnover.get("otc") == 5L;
        assert loaded.people.get(owner).balance("otc") == 336L;
        var a = loaded.people.get(member);
        assert java.util.Arrays.equals(a.unconfirmed.get("sdm:other"), new long[]{725,-9});
        assert a.balance("otc") == 166L;
        assert a.balance("item:minecraft:emerald") == 231L;
        assert a.balance("sdm:basic_money") == 297L;
        a.add("otc", -100L);
        assert a.balance("otc") == 66L;
        try {
            a.add("otc", -67L);
            throw new AssertionError("Overdraft accepted");
        } catch (IllegalArgumentException expected) {
            assert a.balance("otc") == 66L;
        }
        if (args.length != 0) {
            var original = net.minecraft.nbt.NbtIo.readCompressed(new java.io.File(args[0])).getCompound("data");
            var converted = Ledger.read(original).save(new CompoundTag());
            var oldShops = original.getList("shops", Tag.TAG_COMPOUND);
            assert !oldShops.isEmpty();
            // V1 used a scalar per field. Transform only the expected schema differences.
            for (int i = 0; i < oldShops.size(); i++) {
                var old = oldShops.getCompound(i);
                upgrade(old, "turnover");
                upgrade(old, "orders");
                var oldPeople = old.getList("people", Tag.TAG_COMPOUND);
                for (int n = 0; n < oldPeople.size(); n++) upgrade(oldPeople.getCompound(n), "balance");
            }
            assert original.equals(converted) : "Unexpected change to the multi-currency ledger";
            System.out.println("Existing ledger round-trip passed");
        }
        loaded.receive("sample",7,false,"d000379",6);
        loaded.receive("sample",2,true,"d000379",6);
        assert loaded.lastSale == 9 && loaded.customerTip == 1 && loaded.maidTip == 2;
        assert loaded.orders.get("sample")==1 && loaded.turnover.get("sample")==9;
        loaded.receive("sample",Integer.MAX_VALUE,false,"big",Integer.MAX_VALUE);
        loaded.receive("sample",3,true,"big",Integer.MAX_VALUE);
        assert loaded.lastSale == 2147483650L;
        loaded.receive("sample",1,true,"old",6);
        assert loaded.lastSale == 2147483650L;
        System.out.println("Ledger and tip checks passed");
    }
}
