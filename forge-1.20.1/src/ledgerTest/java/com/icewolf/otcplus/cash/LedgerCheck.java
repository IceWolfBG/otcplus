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
        com.icewolf.otcplus.review.ReviewCheck.run();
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
        var testLedger = Ledger.read(root);
        var testShop = testLedger.lookup(42);
        assert testShop.fund.percent == 0 && !testShop.reserve(-5);
        assert testShop.reserve(5) && !testShop.reserve(10);
        testShop.manageFund(owner, 5, 0, "otc");
        testShop.manageFund(owner, 5, 0, "otc");
        assert testShop.fund.percent == 15 && testShop.people.get(member).percent == 33;
        assert testShop.reserve(-5) && testShop.reserve(-5);
        var capped = Ledger.read(root).lookup(42);
        for (int i = 0; i < 13; i++) assert capped.reserve(5);
        assert !capped.reserve(5) && capped.fund.percent == 65 && capped.people.get(owner).percent == 2;
        testShop.credit("item:minecraft:emerald", 99, false);
        testShop.credit("item:minecraft:emerald", 1, true);
        testShop.credit("sdm:basic_money", 1, false);
        var again = Ledger.read(testLedger.save(new CompoundTag())).lookup(42);
        assert again.fund.percent == 5 && again.fund.balance("sdm:basic_money") == 5;
        assert again.fund.balance("item:minecraft:emerald") == 500;
        assert again.people.get(member).balance("item:minecraft:emerald") == 3300;
        assert again.people.get(owner).balance("item:minecraft:emerald") == 6200;
        assert again.reserve(-5) && again.people.get(owner).percent == 67;
        assert again.fund.balance("item:minecraft:emerald") == 500;
        assert !again.returnFund("sdm:basic_money", 500);
        assert again.returnFund("item:minecraft:emerald", 500);
        assert !again.returnFund("item:minecraft:emerald", 500);
        assert again.people.get(owner).balance("item:minecraft:emerald") == 6700;
        assert again.fund.balance("item:minecraft:emerald") == 0 && again.fund.balance("sdm:basic_money") == 5;
        var checkout = Ledger.read(root).lookup(42);
        checkout.fund.add("split", 3045);
        checkout.people.get(owner).add("split", 5054);
        assert BusinessFunds.split(100, 3045, 5054).equals(new BusinessFunds.Split(3045,4955,20));
        assert BusinessFunds.split(100, Long.MAX_VALUE, Long.MAX_VALUE).equals(new BusinessFunds.Split(10000,0,0));
        assert BusinessFunds.split(100, 45, 55).equals(new BusinessFunds.Split(45,55,99));
        assert BusinessFunds.split(100, 45, 0).equals(new BusinessFunds.Split(0,0,100));
        assert !BusinessFunds.settle(checkout,"split",100,0,0,v -> {throw new AssertionError();});
        assert !BusinessFunds.settle(checkout,"split",100,3045,4955,v -> false);
        assert checkout.fund.balance("split") == 3045 && checkout.people.get(owner).balance("split") == 5054;
        assert BusinessFunds.settle(checkout,"split",100,3045,4955,v -> v == 20);
        assert checkout.fund.balance("split") == 0 && checkout.people.get(owner).balance("split") == 99;
        assert checkout.people.get(member).balance("split") == 0;
        assert !BusinessFunds.settle(checkout,"split",100,3045,4955,v -> true);
        assert BusinessFunds.settle(null,"split",100,0,0,v -> v == 100);
        checkout.fund.add("split", 11000);
        assert BusinessFunds.settle(checkout,"split",100,10000,0,v -> {throw new AssertionError();});
        checkout.manageFund(member,5,0,"split");
        checkout.manageFund(member,0,1000,"split");
        assert checkout.fund.percent == 0 && checkout.fund.balance("split") == 1000;
        checkout.manageFund(owner,5,0,"split");
        assert checkout.fund.percent == 5;
        checkout.detach(checkout.terminal);
        assert BusinessFunds.settle(checkout,"split",100,0,0,v -> v == 100);
        assert checkout.fund.balance("split") == 1000;
        System.out.println("Automatic payment priority, fractions, stale quotes, failures and disconnected tills passed");
        System.out.println("Public fund opt-in, staff shares, currency separation and reload passed");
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
        assert loaded.attach(primary) && !loaded.attach(extra);
        loaded.detach(extra);
        assert loaded.terminal.equals(primary) && loaded.others.isEmpty();
        loaded.detach(primary);
        assert loaded.terminal == null && loaded.attach(extra) && !loaded.attach(primary);
        assert loaded.terminal.equals(extra);
        loaded.detach(extra);
        assert loaded.terminal == null;
        var legacyRoot = root.copy();
        var legacyShop = legacyRoot.getList("shops", Tag.TAG_COMPOUND).getCompound(0);
        legacyShop.putLongArray("extra", new long[]{extra.asLong()});
        var migrated = Ledger.read(legacyRoot);
        var single = migrated.lookup(42);
        assert single.terminal.equals(primary) && single.others.isEmpty() && !single.attach(extra);
        assert single.people.get(owner).balance("otc") == 1;
        var check = Ledger.read(migrated.save(new CompoundTag())).lookup(42);
        assert check.terminal.equals(primary) && check.others.isEmpty();
        legacyShop.putInt("id", -1);
        var personal = Ledger.read(legacyRoot).lookup(-1);
        assert personal.others.contains(extra);
        personal.detach(primary);
        assert personal.terminal.equals(extra);
        System.out.println("Staff, immediate reserve changes, unique attachment, migration and personal boxes passed");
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
                if (old.getInt("id") > 0 && old.contains("pos")) old.remove("extra");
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
