package com.icewolf.otcplus.cash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

final class TillNetwork {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(CashRegister.MOD_ID,"cash"), () -> "3", "3"::equals,"3"::equals);
    // The text field is a member name for share edits or the currency shown on screen for payments.
    record Request(int id,int action,String text,int option) {}
    record State(int id,CompoundTag view,String status) {}

    static void init() {
        CHANNEL.messageBuilder(Request.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((m,b) -> { b.writeInt(m.id); b.writeInt(m.action); b.writeUtf(m.text); b.writeInt(m.option); })
            .decoder(b -> new Request(b.readInt(),b.readInt(),b.readUtf(512),b.readInt()))
            .consumerMainThread((m,c) -> {
                ServerPlayer p = c.get().getSender();
                if (p != null && p.containerMenu instanceof TillMenu menu && menu.containerId == m.id && menu.stillValid(p))
                    if (m.action != -2 || m.text.length() <= 36) menu.act(m.action,m.text,m.option);
            }).add();
        CHANNEL.messageBuilder(State.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b) -> { b.writeInt(m.id); b.writeNbt(m.view); b.writeUtf(m.status); })
            .decoder(b -> new State(b.readInt(),b.readNbt(),b.readUtf()))
            .consumerMainThread((m,c) -> TillClient.receive(m)).add();
    }
    static void send(Request request) { CHANNEL.sendToServer(request); }
    static void sync(ServerPlayer p,State state) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),state); }
}
