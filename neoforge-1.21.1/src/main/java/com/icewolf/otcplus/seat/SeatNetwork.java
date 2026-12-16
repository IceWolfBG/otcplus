package com.icewolf.otcplus.seat;

import com.icewolf.otcplus.OtcPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps the client-side copy of registered seats in step with the server.
 *
 * <p>Only the position and facing are sent — the renderer needs nothing else. A dimension usually
 * holds a few dozen seats, so a full list on login costs almost nothing and avoids a separate
 * request round-trip.
 */
public final class SeatNetwork {
    private SeatNetwork() {}

    // ---- S2C: full list for one dimension ----------------------------------

    public record SyncAllS2C(String dimKey, Map<Long, Integer> faces) implements CustomPacketPayload {
        public static final Type<SyncAllS2C> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "seat_sync_all"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncAllS2C> CODEC =
                StreamCodec.of(SyncAllS2C::encode, SyncAllS2C::decode);

        private static void encode(RegistryFriendlyByteBuf buf, SyncAllS2C msg) {
            buf.writeUtf(msg.dimKey);
            buf.writeVarInt(msg.faces.size());
            for (Map.Entry<Long, Integer> e : msg.faces.entrySet()) {
                buf.writeLong(e.getKey());
                buf.writeVarInt(e.getValue());
            }
        }

        private static SyncAllS2C decode(RegistryFriendlyByteBuf buf) {
            String dim = buf.readUtf();
            int count = buf.readVarInt();
            Map<Long, Integer> map = new HashMap<>();
            for (int i = 0; i < count; i++) {
                map.put(buf.readLong(), buf.readVarInt());
            }
            return new SyncAllS2C(dim, map);
        }

        private static void handle(SyncAllS2C msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> SeatClientCache.replaceDimension(msg.dimKey, msg.faces));
        }

        @Override
        public Type<SyncAllS2C> type() {
            return TYPE;
        }
    }

    // ---- S2C: one seat added, rotated or removed (facing -1 means removed) --

    public record SyncOneS2C(String dimKey, long posLong, int facing) implements CustomPacketPayload {
        public static final Type<SyncOneS2C> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "seat_sync_one"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncOneS2C> CODEC =
                StreamCodec.of(SyncOneS2C::encode, SyncOneS2C::decode);

        private static void encode(RegistryFriendlyByteBuf buf, SyncOneS2C msg) {
            buf.writeUtf(msg.dimKey);
            buf.writeLong(msg.posLong);
            buf.writeVarInt(msg.facing);
        }

        private static SyncOneS2C decode(RegistryFriendlyByteBuf buf) {
            return new SyncOneS2C(buf.readUtf(), buf.readLong(), buf.readVarInt());
        }

        private static void handle(SyncOneS2C msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                if (msg.facing < 0) {
                    SeatClientCache.clear(msg.dimKey, msg.posLong);
                } else {
                    SeatClientCache.set(msg.dimKey, msg.posLong, msg.facing);
                }
            });
        }

        @Override
        public Type<SyncOneS2C> type() {
            return TYPE;
        }
    }

    // ---- registration / send helpers ---------------------------------------

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(SyncAllS2C.TYPE, SyncAllS2C.CODEC, SyncAllS2C::handle);
        registrar.playToClient(SyncOneS2C.TYPE, SyncOneS2C.CODEC, SyncOneS2C::handle);
    }

    public static void syncDimensionTo(ServerLevel level, ServerPlayer player) {
        SeatData data = SeatData.of(level);
        if (data == null) return;

        Map<Long, Integer> faces = new HashMap<>();
        for (Map.Entry<Long, SeatRecord> e : data.bucket(level).entrySet()) {
            faces.put(e.getKey(), e.getValue().normalizedFacing());
        }
        PacketDistributor.sendToPlayer(player, new SyncAllS2C(SeatData.dimKey(level), faces));
    }

    public static void broadcastSet(ServerLevel level, BlockPos pos, int facing) {
        PacketDistributor.sendToPlayersInDimension(level,
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), facing));
    }

    public static void broadcastClear(ServerLevel level, BlockPos pos) {
        PacketDistributor.sendToPlayersInDimension(level,
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), -1));
    }
}
