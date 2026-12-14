package com.icewolf.otcplus.chairskin;

import com.icewolf.otcplus.OtcPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Networking for chair bindings: C2S edits, S2C sync to client render cache. */
public final class ChairSkinNetwork {
    private ChairSkinNetwork() {}

    private static final String PROTOCOL = "1";
    private static SimpleChannel CHANNEL;

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(OtcPlus.MOD_ID, "chairskin"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

        CHANNEL.messageBuilder(SetBindingC2S.class, 0)
                .encoder(SetBindingC2S::encode).decoder(SetBindingC2S::decode)
                .consumerMainThread(SetBindingC2S::handle).add();
        CHANNEL.messageBuilder(ClearBindingC2S.class, 1)
                .encoder(ClearBindingC2S::encode).decoder(ClearBindingC2S::decode)
                .consumerMainThread(ClearBindingC2S::handle).add();
        CHANNEL.messageBuilder(SyncAllS2C.class, 2)
                .encoder(SyncAllS2C::encode).decoder(SyncAllS2C::decode)
                .consumerMainThread(SyncAllS2C::handle).add();
        CHANNEL.messageBuilder(SyncOneS2C.class, 3)
                .encoder(SyncOneS2C::encode).decoder(SyncOneS2C::decode)
                .consumerMainThread(SyncOneS2C::handle).add();
    }

    // ---------- packet payloads ----------

    public record SetBindingC2S(BlockPos pos, ResourceLocation blockId, int yaw) {
        static void encode(SetBindingC2S m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos);
            b.writeResourceLocation(m.blockId);
            b.writeVarInt(m.yaw);
        }
        static SetBindingC2S decode(FriendlyByteBuf b) {
            return new SetBindingC2S(b.readBlockPos(), b.readResourceLocation(), b.readVarInt());
        }
        static void handle(SetBindingC2S m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> ChairSkinActions.setBinding(c.getSender(), m.pos,
                    new ChairSkinEntry(m.blockId, m.yaw)));
            c.setPacketHandled(true);
        }
    }

    public record ClearBindingC2S(BlockPos pos) {
        static void encode(ClearBindingC2S m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); }
        static ClearBindingC2S decode(FriendlyByteBuf b) { return new ClearBindingC2S(b.readBlockPos()); }
        static void handle(ClearBindingC2S m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> ChairSkinActions.clearBinding(c.getSender(), m.pos));
            c.setPacketHandled(true);
        }
    }

    public record SyncAllS2C(String dimKey, Map<Long, ChairSkinEntry> entries) {
        static void encode(SyncAllS2C m, FriendlyByteBuf b) {
            b.writeUtf(m.dimKey);
            b.writeVarInt(m.entries.size());
            for (Map.Entry<Long, ChairSkinEntry> e : m.entries.entrySet()) {
                b.writeLong(e.getKey());
                writeEntry(b, e.getValue());
            }
        }
        static SyncAllS2C decode(FriendlyByteBuf b) {
            String dim = b.readUtf();
            int n = b.readVarInt();
            Map<Long, ChairSkinEntry> map = new HashMap<>();
            for (int i = 0; i < n; i++) {
                map.put(b.readLong(), readEntry(b));
            }
            return new SyncAllS2C(dim, map);
        }
        static void handle(SyncAllS2C m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> {
                ChairSkinClientCache.replaceDimension(m.dimKey, m.entries);
                // Re-render every bound chair in this dimension after a full sync.
                for (Long posLong : m.entries.keySet()) {
                    ChairSkinClientFx.markChunkDirty(null, BlockPos.of(posLong));
                }
            });
            c.setPacketHandled(true);
        }
    }

    public record SyncOneS2C(String dimKey, long posLong, ChairSkinEntry entry) {
        static void encode(SyncOneS2C m, FriendlyByteBuf b) {
            b.writeUtf(m.dimKey);
            b.writeLong(m.posLong);
            b.writeBoolean(m.entry != null);
            if (m.entry != null) writeEntry(b, m.entry);
        }
        static SyncOneS2C decode(FriendlyByteBuf b) {
            String dim = b.readUtf();
            long pos = b.readLong();
            ChairSkinEntry e = b.readBoolean() ? readEntry(b) : null;
            return new SyncOneS2C(dim, pos, e);
        }
        static void handle(SyncOneS2C m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> {
                BlockPos pos = BlockPos.of(m.posLong);
                if (m.entry == null) {
                    ChairSkinClientCache.clear(m.dimKey, pos);
                } else {
                    ChairSkinClientCache.set(m.dimKey, pos, m.entry);
                }
                ChairSkinClientFx.markChunkDirty(null, pos);
            });
            c.setPacketHandled(true);
        }
    }

    private static void writeEntry(FriendlyByteBuf b, ChairSkinEntry e) {
        b.writeResourceLocation(e.blockId());
        b.writeVarInt(e.yawOffset());
    }

    private static ChairSkinEntry readEntry(FriendlyByteBuf b) {
        return new ChairSkinEntry(b.readResourceLocation(), b.readVarInt());
    }

    // ---------- send helpers ----------

    public static void sendTo(SetBindingC2S p) { CHANNEL.sendToServer(p); }
    public static void sendTo(ClearBindingC2S p) { CHANNEL.sendToServer(p); }

    public static void syncDimensionTo(ServerLevel level, ServerPlayer player) {
        ChairSkinData data = ChairSkinData.get(level);
        Map<Long, ChairSkinEntry> flat = new HashMap<>();
        for (Map.Entry<String, ChairSkinEntry> e : data.all().entrySet()) {
            ChairSkinData.ParsedKey pk = ChairSkinData.parseKey(e.getKey());
            if (pk != null && pk.dimKey().equals(ChairSkinData.dimKey(level))) {
                flat.put(pk.pos().asLong(), e.getValue());
            }
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncAllS2C(ChairSkinData.dimKey(level), flat));
    }

    public static void broadcastSet(Level level, BlockPos pos, ChairSkinEntry entry) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new SyncOneS2C(ChairSkinData.dimKey(level), pos.asLong(), entry));
    }

    public static void broadcastClear(Level level, BlockPos pos) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new SyncOneS2C(ChairSkinData.dimKey(level), pos.asLong(), null));
    }
}
