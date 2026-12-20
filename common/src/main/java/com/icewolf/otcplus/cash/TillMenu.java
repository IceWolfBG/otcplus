package com.icewolf.otcplus.cash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

final class TillMenu extends AbstractContainerMenu {
    CompoundTag view;
    private Till till;
    private Ledger.Shop shop;
    private ServerPlayer user;
    private long version;
    String status = "";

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
            && !till.isRemoved() && till.getBlockPos().closerToCenterThan(p.position(),8)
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
    void act(int action,String name,int option) {
        String message = switch(action) {
            case -2 -> shop.manage(user.getUUID(),name,option);
            case -1,0,1,5,20,100,10000 -> option == 0 || (option == 1 && action > 0)
                    ? Payments.transact(user,shop,action,name,option == 1) : "无效操作";
            default -> "无效操作";
        };
        update(message);
    }
    private void update(String message) {
        version = shop.version;
        TillNetwork.sync(user,new TillNetwork.State(containerId,shop.view(user.getUUID()),message));
    }
}
