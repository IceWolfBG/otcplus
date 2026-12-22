package com.icewolf.otcplus.cash;

import cn.breezeth.ordertocook.core.MachineRankingState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

final class TillMenu extends AbstractContainerMenu {
    private static final double REACH = 8.0;
    CompoundTag view;
    private Till till;
    private Ledger.Shop shop;
    private ServerPlayer user;
    private long version;
    String status = "";

    // OTC stores the name per dimension and updates it when the machine is renamed.
    static CompoundTag snapshot(Ledger.Shop shop, ServerPlayer user) {
        CompoundTag data = shop.view(user.getUUID());
        if (shop.id > 0) {
            var stats = MachineRankingState.get(user.serverLevel()).getOrCreate(shop.id);
            if (stats.name != null && !stats.name.isBlank()) data.putString("restaurantName", stats.name.strip());
        }
        return data;
    }

    TillMenu(int id, CompoundTag data) {
        super(CashRegister.MENU.get(),id);
        view = data;
    }
    TillMenu(int id, Till till, Ledger.Shop shop, ServerPlayer user, CompoundTag initial) {
        this(id,initial);
        this.shop = shop;
        this.till = till;
        this.user = user;
        version = shop.version;
        till.viewers(1);
    }
    @Override public ItemStack quickMoveStack(Player p,int slot) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) {
        return till == null || (p == user && p.isAlive() && !p.isSpectator() && p.level() == till.getLevel()
            && !till.isRemoved() && till.distanceToCenterSqr(p.position()) < REACH * REACH
            && till.shop() == shop && shop.people.containsKey(p.getUUID()));
    }
    @Override public void removed(Player p) {
        super.removed(p);
        if (till != null) till.viewers(-1);
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (shop != null && version != shop.version) update("");
    }
    void act(int action,String name,int option,long expected) {
        String message = switch(action) {
            case -3 -> {
                Currency c = Currency.current();
                yield c == null || !c.key().equals(name) ? "币种已变化，请重新确认"
                        : shop.manageFund(user.getUUID(), option, expected, name);
            }
            case -2 -> shop.manage(user.getUUID(),name,option);
            case -1,0,1,5,20,100,10000 -> option == 0 || (option == 1 && action > 0)
                    ? Payments.transact(user,shop,action,name,option == 1) : "无效操作";
            default -> "无效操作";
        };
        update(message);
    }
    private void update(String message) {
        version = shop.version;
        TillNetwork.sync(user,new TillNetwork.State(containerId,snapshot(shop,user),message));
    }
}
