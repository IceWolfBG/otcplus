package com.icewolf.otcplus.seat;

import com.icewolf.otcplus.OtcPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Keeps the client-side copy of registered seats in step with the server.
 *
 * <p>Only position and facing are sent — the renderer needs nothing else. A dimension usually
 * holds a few dozen seats, so a full list on login costs almost nothing.
 */
public final class SeatNetwork {
    private SeatNetwork() {}

    private static final String PROTOCOL = "1";
    private static SimpleChannel CHANNEL;

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(OtcPlus.MOD_ID, "seat"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        CHANNEL.messageBuilder(SyncAllS2C.class, 0)
                .encoder(SyncAllS2C::encode).decoder(SyncAllS2C::decode)
                .consumerMainThread(SyncAllS2C::handle).add();
        CHANNEL.messageBuilder(SyncOneS2C.class, 1)
                .encoder(SyncOneS2C::encode).decoder(SyncOneS2C::decode)
                .consumerMainThread(SyncOneS2C::handle).add();
    }

    // ---- S2C: full list for one dimension ----------------------------------

    public record SyncAllS2C(String dimKey, Map<Long, Integer> faces) {
        static void encode(SyncAllS2C m, FriendlyByteBuf b) {
            b.writeUtf(m.dimKey);
            b.writeVarInt(m.faces.size());
            for (Map.Entry<Long, Integer> e : m.faces.entrySet()) {
                b.writeLong(e.getKey());
                b.writeVarInt(e.getValue());
            }
        }
        static SyncAllS2C decode(FriendlyByteBuf b) {
            String dim = b.readUtf();
            int count = b.readVarInt();
            Map<Long, Integer> map = new HashMap<>();
            for (int i = 0; i < count; i++) map.put(b.readLong(), b.readVarInt());
            return new SyncAllS2C(dim, map);
        }
        static void handle(SyncAllS2C m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> SeatClientCache.replaceDimension(m.dimKey, m.faces));
            c.setPacketHandled(true);
        }
    }

    // ---- S2C: one seat added, rotated or removed (facing -1 means removed) --

    public record SyncOneS2C(String dimKey, long posLong, int facing) {
        static void encode(SyncOneS2C m, FriendlyByteBuf b) {
            b.writeUtf(m.dimKey);
            b.writeLong(m.posLong);
            b.writeVarInt(m.facing);
        }
        static SyncOneS2C decode(FriendlyByteBuf b) {
            return new SyncOneS2C(b.readUtf(), b.readLong(), b.readVarInt());
        }
        static void handle(SyncOneS2C m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> {
                if (m.facing < 0) {
                    SeatClientCache.clear(m.dimKey, m.posLong);
                } else {
                    SeatClientCache.set(m.dimKey, m.posLong, m.facing);
                }
            });
            c.setPacketHandled(true);
        }
    }

    // ---- send helpers ------------------------------------------------------

    public static void syncDimensionTo(ServerLevel level, ServerPlayer player) {
        SeatData data = SeatData.of(level);
        if (data == null) return;

        Map<Long, Integer> faces = new HashMap<>();
        for (Map.Entry<Long, SeatRecord> e : data.bucket(level).entrySet()) {
            faces.put(e.getKey(), e.getValue().normalizedFacing());
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncAllS2C(SeatData.dimKey(level), faces));
    }

    public static void broadcastSet(ServerLevel level, BlockPos pos, int facing) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), facing));
    }

    public static void broadcastClear(ServerLevel level, BlockPos pos) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), -1));
    }
}
