package com.icewolf.otcplus.cash;

import java.util.Arrays;

final class TransferCheck {
    static void run() {
        assert Arrays.equals(Receipt.lines(9,1,2,true),new String[]{"餐费 6","顾客小费 1","女仆小费 2"});
        assert Arrays.equals(Receipt.lines(7,1,0,false),new String[]{"餐费 6","顾客小费 1"});
        assert Arrays.equals(Receipt.lines(9,1,2,false),new String[]{"其余收入 8","顾客小费 1"});
        int[] counts = new int[36];
        var bag = new Transfers.Slots() {
            public int size() { return counts.length; }
            public int count(int i) { return counts[i]; }
            public void put(int i, int n) { counts[i] = n; }
        };
        for (int face : Payments.VALUES) {
            Arrays.fill(counts,-1);
            counts[35] = 0;
            assert Transfers.coinCount(face - 1,face,false,false) == 0;
            assert Transfers.insert(bag,Transfers.coinCount(400L*face,face,false,false),64,true) == 1;
            assert counts[35] == 1;
            counts[10] = 0;
            assert Transfers.insert(bag,Transfers.coinCount(400L*face,face,false,true),64,true) == 64;
            assert counts[35] == 64 && counts[10] == 1;
            assert Transfers.coinCount(400L*face,face,true,false) == 400;
            assert Transfers.insert(bag,Transfers.coinCount(3L*face,face,false,true),64,true) == 3;
        }
        Arrays.fill(counts,0);
        Arrays.fill(counts,0,9,-1);
        counts[35] = 51;
        assert Transfers.insert(bag, 2000, 64, true) == 64;
        assert counts[35] == 64 && counts[9] == 51 && counts[10] == 0;
        assert Transfers.insert(bag, 2000, 64, false) == 25 * 64 + 13;
        assert Transfers.insert(bag, 100, 64, true) == 0;
        Arrays.fill(counts,-1);
        counts[35] = 63;
        assert Transfers.insert(bag, 500, 64, true) == 1 && counts[35] == 64;
        Arrays.fill(counts,0);
        assert Transfers.insert(bag, 98, 16, true) == 16;
        assert Transfers.insert(bag, 7, 16, true) == 7;
        assert Transfers.insert(bag, 0, 16, true) == 0;
        assert Transfers.request(731, Long.MAX_VALUE, 49, true) == 731;
        assert Transfers.request(5, 100, 1234, false) == -12;
        assert Transfers.request(99, 100, 1234, false) == -1;
        assert Transfers.request(42, Long.MAX_VALUE, Long.MAX_VALUE - 55, true) == 0;
        assert Transfers.settle(731,0,731) == 731;
        assert Transfers.settle(731,701,731) == 30;
        assert Transfers.settle(12,12,-80) == 0;
        assert Transfers.settle(12,92,-80) == -80;
        try {
            Transfers.settle(12,15,12);
            throw new AssertionError("Wrong transfer direction");
        } catch (IllegalStateException expected) { }
        class TestWallet implements Transfers.Wallet {
            long funds = 731;
            public long balance() { return funds; }
            public long limit() { return Long.MAX_VALUE; }
            public void set(long target) { funds = target; }
        }
        var wallet = new TestWallet();
        try {
            long credit = Transfers.apply(wallet, wallet.balance(), 731);
            assert credit == 731 && wallet.balance() == 0;
            long debit = Transfers.apply(wallet, wallet.balance(), -731);
            assert debit == -731 && wallet.balance() == 731;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        System.out.println("36-slot and simulated wallet checks passed");
    }
}
