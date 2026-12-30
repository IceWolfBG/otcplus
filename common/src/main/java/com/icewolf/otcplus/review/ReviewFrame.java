package com.icewolf.otcplus.review;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;

// status: 0 waiting, -1 hide, 1..5 final rating. Position survives NPC removal.
public record ReviewFrame(String dimension, int entity, UUID uuid, ServiceTime time, int status,
                          double x, double y, double z) {
    static ReviewFrame of(Entity e, ServiceTime time, int status) {
        return new ReviewFrame(e.level().dimension().location().toString(), e.getId(), e.getUUID(), time,
                status, e.getX(), e.getY() + e.getBbHeight(), e.getZ());
    }

    public void write(FriendlyByteBuf b) {
        b.writeUtf(dimension);
        b.writeVarInt(entity);
        b.writeUUID(uuid);
        b.writeLong(time.arrival());
        b.writeLong(time.greeted());
        b.writeLong(time.deadline());
        b.writeVarInt(time.portions());
        b.writeBoolean(time.urgent());
        b.writeByte(time.patience());
        b.writeByte(time.goodwill());
        b.writeByte(time.decorBeauty());
        b.writeByte(time.decorEntertainment());
        b.writeByte(status);
        b.writeDouble(x);
        b.writeDouble(y);
        b.writeDouble(z);
    }

    public static ReviewFrame read(FriendlyByteBuf b) {
        return new ReviewFrame(b.readUtf(), b.readVarInt(), b.readUUID(),
                new ServiceTime(b.readLong(), b.readLong(), b.readLong(), b.readVarInt(), b.readBoolean(),
                        b.readUnsignedByte(), b.readUnsignedByte(), b.readUnsignedByte(), b.readUnsignedByte()),
                b.readByte(), b.readDouble(), b.readDouble(), b.readDouble());
    }
}
