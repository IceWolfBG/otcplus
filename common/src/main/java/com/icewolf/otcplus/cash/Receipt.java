package com.icewolf.otcplus.cash;

final class Receipt {
    private Receipt() {}

    static String[] lines(long sale, long customer, long maid, boolean showMaid) {
        // A save may retain an old receipt after the optional mod is removed.
        String meal = (!showMaid && maid > 0 ? "其余收入 " : "餐费 ") + (sale - customer - (showMaid ? maid : 0));
        String tip = "顾客小费 " + customer;
        return showMaid ? new String[]{meal, tip, "女仆小费 " + maid} : new String[]{meal, tip};
    }
}
