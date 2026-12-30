package com.icewolf.otcplus.seat;

import com.icewolf.otcplus.OtcPlus;
import com.icewolf.otcplus.review.ReviewFrame;
import com.icewolf.otcplus.review.Reviews;
import net.minecraft.nbt.CompoundTag;
import com.icewolf.otcplus.review.ReviewOverlay;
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

    public record SyncAllS2C(String dimKey, Map<Long, Integer> faces, Map<Long, Float> surfaces) implements CustomPacketPayload {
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
                buf.writeFloat(msg.surfaces.getOrDefault(e.getKey(), SeatRecord.DEFAULT_SURFACE));
            }
        }

        private static SyncAllS2C decode(RegistryFriendlyByteBuf buf) {
            String dim = buf.readUtf();
            int count = buf.readVarInt();
            Map<Long, Integer> faces = new HashMap<>();
            Map<Long, Float> surfaces = new HashMap<>();
            for (int i = 0; i < count; i++) {
                long pos = buf.readLong();
                faces.put(pos, buf.readVarInt());
                surfaces.put(pos, buf.readFloat());
            }
            return new SyncAllS2C(dim, faces, surfaces);
        }

        private static void handle(SyncAllS2C msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> SeatClientCache.replaceDimension(msg.dimKey, msg.faces, msg.surfaces));
        }

        @Override
        public Type<SyncAllS2C> type() {
            return TYPE;
        }
    }

    // ---- S2C: one seat added, rotated or removed (facing -1 means removed) --

    public record SyncOneS2C(String dimKey, long posLong, int facing, float surface) implements CustomPacketPayload {
        public static final Type<SyncOneS2C> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "seat_sync_one"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncOneS2C> CODEC =
                StreamCodec.of(SyncOneS2C::encode, SyncOneS2C::decode);

        private static void encode(RegistryFriendlyByteBuf buf, SyncOneS2C msg) {
            buf.writeUtf(msg.dimKey);
            buf.writeLong(msg.posLong);
            buf.writeVarInt(msg.facing);
            buf.writeFloat(msg.surface);
        }

        private static SyncOneS2C decode(RegistryFriendlyByteBuf buf) {
            return new SyncOneS2C(buf.readUtf(), buf.readLong(), buf.readVarInt(), buf.readFloat());
        }

        private static void handle(SyncOneS2C msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> {
                if (msg.facing < 0) {
                    SeatClientCache.clear(msg.dimKey, msg.posLong);
                } else {
                    SeatClientCache.set(msg.dimKey, msg.posLong, msg.facing, msg.surface);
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
        var registrar = event.registrar("5");
        registrar.playToServer(Edit.TYPE, Edit.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player)
                Reviews.edit(player, m.menu, m.shop, m.action, m.expected, m.fund, m.personal, m.currency);
        }));
        registrar.playToClient(Summary.TYPE, Summary.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ReviewOverlay.summary(msg.menu, msg.text)));
        registrar.playToClient(ReviewSync.TYPE, ReviewSync.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ReviewOverlay.receive(msg.frame)));
        registrar.playToClient(SyncAllS2C.TYPE, SyncAllS2C.CODEC, SyncAllS2C::handle);
        registrar.playToClient(SyncOneS2C.TYPE, SyncOneS2C.CODEC, SyncOneS2C::handle);
    }

    public static void edit(Edit request) { PacketDistributor.sendToServer(request); }

    public record Edit(int menu, int shop, int action, long expected, int fund, int personal, String currency) implements CustomPacketPayload {
        static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "manual"));
        static final StreamCodec<RegistryFriendlyByteBuf, Edit> CODEC =
                StreamCodec.of((b, m) -> {
                    b.writeVarInt(m.menu).writeVarInt(m.shop).writeByte(m.action);
                    b.writeLong(m.expected);
                    b.writeVarInt(m.fund).writeVarInt(m.personal);
                    b.writeUtf(m.currency, 512);
                }, b -> new Edit(b.readVarInt(), b.readVarInt(), b.readByte(), b.readLong(), b.readVarInt(), b.readVarInt(), b.readUtf(512)));
        public Type<Edit> type() { return TYPE; }
    }

    public record Summary(int menu, CompoundTag text) implements CustomPacketPayload {
        static final Type<Summary> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "summary"));
        static final StreamCodec<RegistryFriendlyByteBuf, Summary> CODEC =
                StreamCodec.of((b, m) -> b.writeVarInt(m.menu).writeNbt(m.text),
                        b -> new Summary(b.readVarInt(), b.readNbt()));
        public Type<Summary> type() { return TYPE; }
    }

    public static void summary(ServerPlayer player, int menu, CompoundTag text) {
        PacketDistributor.sendToPlayer(player, new Summary(menu, text));
    }

    public record ReviewSync(ReviewFrame frame) implements CustomPacketPayload {
        static final Type<ReviewSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(OtcPlus.MOD_ID, "review"));
        static final StreamCodec<RegistryFriendlyByteBuf, ReviewSync> CODEC =
                StreamCodec.of((buf, msg) -> msg.frame.write(buf), buf -> new ReviewSync(ReviewFrame.read(buf)));
        public Type<ReviewSync> type() { return TYPE; }
    }

    public static void review(ServerPlayer player, ReviewFrame frame) {
        PacketDistributor.sendToPlayer(player, new ReviewSync(frame));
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
        PacketDistributor.sendToPlayer(player, new SyncAllS2C(SeatData.dimKey(level), faces, surfaces));
    }

    public static void broadcastSet(ServerLevel level, BlockPos pos, int facing, float surface) {
        PacketDistributor.sendToPlayersInDimension(level,
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), facing, surface));
    }

    public static void broadcastClear(ServerLevel level, BlockPos pos) {
        PacketDistributor.sendToPlayersInDimension(level,
                new SyncOneS2C(SeatData.dimKey(level), pos.asLong(), -1, 0.0F));
    }
}
