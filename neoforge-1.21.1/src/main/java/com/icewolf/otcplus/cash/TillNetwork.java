package com.icewolf.otcplus.cash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class TillNetwork {
    record Request(int id, int action, String text, int option, long expected) implements CustomPacketPayload {
        Request(int id, int action, String text, int option) { this(id, action, text, option, 0); }
        static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CashRegister.MOD_ID, "cash_request"));
        static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC = StreamCodec.of(
            (b,m) -> { b.writeInt(m.id); b.writeInt(m.action); b.writeUtf(m.text,512); b.writeInt(m.option); b.writeLong(m.expected); },
            b -> new Request(b.readInt(), b.readInt(), b.readUtf(512), b.readInt(), b.readLong()));
        @Override public Type<Request> type() { return TYPE; }
    }
    record State(int id, CompoundTag view, String status) implements CustomPacketPayload {
        static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CashRegister.MOD_ID, "cash_state"));
        static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC = StreamCodec.of(
            (b,m) -> { b.writeInt(m.id); b.writeNbt(m.view); b.writeUtf(m.status); },
            b -> new State(b.readInt(), b.readNbt(), b.readUtf()));
        @Override public Type<State> type() { return TYPE; }
    }
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToServer(Request.TYPE, Request.CODEC, (m,ctx) -> {
            if (ctx.player() instanceof ServerPlayer p && p.containerMenu instanceof TillMenu menu
                    && menu.containerId == m.id && menu.stillValid(p) && (m.action != -2 || m.text.length() <= 36))
                menu.act(m.action,m.text,m.option,m.expected);
        });
        registrar.playToClient(State.TYPE, State.CODEC, (m,ctx) -> {
            if (ctx.player().containerMenu instanceof TillMenu menu && menu.containerId == m.id) {
                menu.view = m.view;
                menu.status = m.status;
            }
        });
    }
    static void send(Request request) { PacketDistributor.sendToServer(request); }
    static void sync(ServerPlayer p,State state) { PacketDistributor.sendToPlayer(p,state); }
}
