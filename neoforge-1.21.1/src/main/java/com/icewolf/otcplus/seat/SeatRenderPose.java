package com.icewolf.otcplus.seat;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * World placement of a seat that lives on a Sable structure: where its centre ends up, how the
 * structure is rotated and how it is scaled. Mirrors what the outline renderer needs.
 */
public record SeatRenderPose(Vec3 center, Quaternionf rotation, float sx, float sy, float sz) {}
