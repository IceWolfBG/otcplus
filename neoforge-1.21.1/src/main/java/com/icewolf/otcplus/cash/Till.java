package com.icewolf.otcplus.cash;

import com.icewolf.otcplus.seat.SableSeats;
import com.icewolf.otcplus.seat.SableSeatBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import cn.breezeth.ordertocook.block.entity.OrderMachineBlockEntity;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.HolderLookup;

final class Till extends BlockEntity {
    private int id, viewers;
    private boolean open;
    private long start;
    private float from;

    Till(BlockPos pos,BlockState state) { super(CashRegister.TILL.get(),pos,state); }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) { super.saveAdditional(tag,registries); tag.putInt("restaurant",id); }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) { super.loadAdditional(tag,registries); if (tag.contains("display")) { display = tag.getLong("display"); return; } id = tag.getInt("restaurant"); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        var s = shop();
        t.putLong("display",s == null ? 0 : s.lastSale);
        t.putBoolean("open",viewers > 0);
        return t;
    }
    @Override public void handleUpdateTag(CompoundTag t, HolderLookup.Provider registries) { display = t.getLong("display"); open = t.getBoolean("open"); from = open ? 1 : 0; }

    double distanceToCenterSqr(Vec3 player) {
        if (SableSeats.available()) return SableSeatBridge.distanceToCenterSqr(level, player, worldPosition);
        return worldPosition.distToCenterSqr(player);
    }

    Ledger.Shop shop() {
        if (id == 0 || !(level instanceof ServerLevel server)) return null;
        Ledger.Shop s = Ledger.get(server).lookup(id);
        return s != null && (worldPosition.equals(s.terminal) || s.others.contains(worldPosition)) ? s : null;
    }
    void unbind() {
        var s = shop();
        if (s != null) s.detach(worldPosition);
    }
    private Ledger.Shop link(ServerPlayer p, boolean placement) {
        var server = (ServerLevel)level;
        int nearest = 0;
        String name = "";
        double dist = 26;
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-5,-5,-5),worldPosition.offset(5,5,5))) {
            double d = pos.distSqr(worldPosition);
            if (d >= dist || !server.hasChunkAt(pos)) continue;
            if (server.getBlockState(pos).hasBlockEntity()
                    && server.getBlockEntity(pos) instanceof OrderMachineBlockEntity machine) {
                nearest = machine.getMachineId();
                name = machine.snapshotStats().owner();
                dist = d;
            }
        }
        var ledger = Ledger.get(server);
        Ledger.Shop result;
        if (dist == 26) {
            if (placement) return null;
            int key = -1;
            while (ledger.lookup(key) != null && !ledger.lookup(key).owner.equals(p.getUUID())) key--;
            result = ledger.bind(key,p,worldPosition);
        } else {
            var owner = server.getServer().getPlayerList().getPlayerByName(name);
            result = ledger.lookup(nearest);
            if (result != null && result.occupiedByAnother(worldPosition)) {
                p.displayClientMessage(Component.literal("该打单机已绑定收银机，请先拆除原收银机"),true);
                return null;
            }
            if (nearest <= 0 || name.isBlank()) result = null;
            else if (owner != null) result = ledger.bind(nearest,owner,worldPosition);
            else if (result == null || !result.people.get(result.owner).name.equals(name)
                    || !result.attach(worldPosition)) result = null;
        }
        if (result == null) {
            p.displayClientMessage(Component.literal("请让打单机店主上线并确认归属"),true);
            return null;
        }
        id = result.id;
        setChanged();
        refresh();
        return result;
    }

    void placed(ServerPlayer p) { if (shop() == null) link(p,true); }

    long display;
    void refresh() {
        if (level instanceof ServerLevel server) {
            var state = getBlockState();
            server.sendBlockUpdated(worldPosition,state,state,2);
        }
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    void open(ServerPlayer p) {
        if (p.isSpectator()) return;
        Ledger.Shop bound = shop();
        final Ledger.Shop s = bound == null ? link(p,false) : bound;
        if (s == null) return;
        if (!s.people.containsKey(p.getUUID())) {
            p.displayClientMessage(Component.literal("空手潜行右键打单机申请加入餐厅"),true);
            return;
        }
        CompoundTag initial = TillMenu.snapshot(s,p);
        p.openMenu(new SimpleMenuProvider((n,inv,who) -> new TillMenu(n,this,s,p,initial),getBlockState().getBlock().getName()), buf -> buf.writeNbt(initial));
    }
    void viewers(int change) {
        boolean was = viewers > 0;
        viewers = Math.max(0,viewers+change);
        if (isRemoved() || was == (viewers > 0)) return;
        level.blockEvent(worldPosition,getBlockState().getBlock(),1,viewers > 0 ? 1 : 0);
        level.playSound(null,worldPosition,viewers > 0 ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE,SoundSource.BLOCKS,.48f,1.4f);
    }
    @Override public boolean triggerEvent(int event,int arg) {
        if (event != 1) return false;
        if (level.isClientSide) {
            from = slide(0);
            open = arg != 0;
            start = level.getGameTime();
        }
        return true;
    }
    float slide(float partial) {
        float t = Math.min(1,(level.getGameTime()-start+partial)/6f);
        return from + ((open ? 1 : 0)-from)*t*t*(3-2*t);
    }
}
