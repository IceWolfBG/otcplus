package com.icewolf.otcplus.seat;

import com.icewolf.otcplus.OtcPlus;
import com.icewolf.otcplus.review.ReviewFrame;
import com.icewolf.otcplus.review.Reviews;
import net.minecraft.nbt.CompoundTag;
import com.icewolf.otcplus.review.ReviewOverlay;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkDirection;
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

    private static final String PROTOCOL = "5";
    private static SimpleChannel CHANNEL;

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(OtcPlus.MOD_ID, "seat"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        CHANNEL.messageBuilder(Edit.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m,b) -> {
                    b.writeVarInt(m.menu).writeVarInt(m.shop).writeByte(m.action);
                    b.writeLong(m.expected);
                    b.writeVarInt(m.fund).writeVarInt(m.personal);
                    b.writeUtf(m.currency, 512);
                }).decoder(b -> new Edit(b.readVarInt(), b.readVarInt(), b.readByte(), b.readLong(), b.readVarInt(), b.readVarInt(), b.readUtf(512)))
                .consumerMainThread((m,ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) Reviews.edit(player, m.menu, m.shop, m.action, m.expected, m.fund, m.personal, m.currency);
                }).add();
        CHANNEL.messageBuilder(Summary.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m,b) -> b.writeVarInt(m.menu).writeNbt(m.text))
                .decoder(b -> new Summary(b.readVarInt(), b.readNbt()))
                .consumerMainThread((m,ctx) -> ReviewOverlay.summary(m.menu, m.text)).add();
        CHANNEL.messageBuilder(ReviewFrame.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ReviewFrame::write).decoder(ReviewFrame::read)
                .consumerMainThread((frame, ctx) -> ReviewOverlay.receive(frame)).add();
        CHANNEL.messageBuilder(SyncAllS2C.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncAllS2C::encode).decoder(SyncAllS2C::decode)
                .consumerMainThread(SyncAllS2C::handle).add();
        CHANNEL.messageBuilder(SyncOneS2C.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncOneS2C::encode).decoder(SyncOneS2C::decode)
                .consumerMainThread(SyncOneS2C::handle).add();
    }

    // ---- S2C: full list for one dimension ----------------------------------

    public record SyncAllS2C(String dimKey, Map<Long, Integer> faces, Map<Long, Float> surfaces) {
        static void encode(SyncAllS2C m, FriendlyByteBuf b) {
            b.writeUtf(m.dimKey);
            b.writeVarInt(m.faces.size());
            for (Map.Entry<Long, Integer> e : m.faces.entrySet()) {
                b.writeLong(e.getKey());
                b.writeVarInt(e.getValue());
                b.writeFloat(m.surfaces.getOrDefault(e.getKey(), SeatRecord.DEFAULT_SURFACE));
            }
        }
        static SyncAllS2C decode(FriendlyByteBuf b) {
            String dim = b.readUtf();
            int count = b.readVarInt();
            Map<Long, Integer> faces = new HashMap<>();
            Map<Long, Float> surfaces = new HashMap<>();
            for (int i = 0; i < count; i++) {
                long pos = b.readLong();
                faces.put(pos, b.readVarInt());
                surfaces.put(pos, b.readFloat());
            }
            return new SyncAllS2C(dim, faces, surfaces);
        }
        static void handle(SyncAllS2C m, Supplier<NetworkEvent.Context> ctx) {
            SeatClientCache.replaceDimension(m.dimKey, m.faces, m.surfaces);
        }
    }

    // ---- S2C: one seat added, rotated or removed (facing -1 means removed) --

    public record SyncOneS2C(String dimKey, long posLong, int facing, float surface) {
        static void encode(SyncOneS2C m, FriendlyByteBuf b) {
            b.writeUtf(m.dimKey);
            b.writeLong(m.posLong);
            b.writeVarInt(m.facing);
            b.writeFloat(m.surface);
        }
        static SyncOneS2C decode(FriendlyByteBuf b) {
            return new SyncOneS2C(b.readUtf(), b.readLong(), b.readVarInt(), b.readFloat());
        }
        static void handle(SyncOneS2C m, Supplier<NetworkEvent.Context> ctx) {
            if (m.facing < 0) SeatClientCache.clear(m.dimKey, m.posLong);
            else SeatClientCache.set(m.dimKey, m.posLong, m.facing, m.surface);
        }
    }

    // ---- send helpers ------------------------------------------------------

    public record Edit(int menu, int shop, int action, long expected, int fund, int personal, String currency) {}
    public static void edit(Edit request) { CHANNEL.sendToServer(request); }

    public record Summary(int menu, CompoundTag text) {}

    public static void summary(ServerPlayer player, int menu, CompoundTag text) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Summary(menu, text));
    }

    public static void review(ServerPlayer player, ReviewFrame frame) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), frame);
    }

    public static void syncDimensionTo(ServerLevel level, ServerPlayer player) {
        SeatData data = SeatData.of(level);
        if (data == null) return;

        Map<Long, Integer> faces = new HashMap<>();
        Map<Long, Float> surfaces = new HashMap<>();
        for (Map.Entry<Long, SeatRecord> e : data.bucket(level).entrySet()) {
            faces.put(e.getKey(), e.getValue().normalizedFacing());
            surfaces.put(e.getKey(), e.getValue().seatSurface());
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncAllS2C(SeatData.dimKey(level), faces, surfaces));
    }

    public static void broadcastSet(ServerLevel level, BlockPos pos, int facing, float surface) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), facing, surface));
    }

    public static void broadcastClear(ServerLevel level, BlockPos pos) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), -1, 0.0F));
    }
}
