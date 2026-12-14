package com.icewolf.otcplus.chairskin;

import cn.breezeth.ordertocook.block.ChairBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Converts a chair state + binding into the target BlockState used for rendering
 * and collision. Pure logic, no world access, safe to call from either side.
 */
public final class ChairSkinState {
    private ChairSkinState() {}

    /**
     * Resolves the target state. Returns null when there is no valid binding,
     * so callers can fall back to the original chair state.
     */
    public static BlockState resolve(BlockState chairState, ChairSkinEntry entry) {
        if (entry == null || !entry.blockExists()) return null;
        if (!(chairState.getBlock() instanceof ChairBlock)) return null;

        Block target = BuiltInRegistries.BLOCK.get(entry.blockId());

        // Start from the target's default state, then apply the chair's horizontal
        // facing inverted (stair FACING = uphill side, chair FACING = guest side).
        BlockState result = target.defaultBlockState();
        Property<?> facingProp = result.getBlock().getStateDefinition().getProperty("facing");
        Direction chairFacing = chairState.getValue(ChairBlock.FACING);
        Direction wanted = chairFacing.getOpposite();

        if (facingProp != null && facingProp.getValueClass() == Direction.class) {
            @SuppressWarnings("unchecked")
            Property<Direction> prop = (Property<Direction>) facingProp;
            if (prop.getPossibleValues().contains(wanted)) {
                result = result.setValue(prop, wanted);
            }
        }

        // yawOffset rotates the whole model in 90-degree steps around Y.
        Rotation rot = rotationFor(entry.yawOffset());
        if (rot != Rotation.NONE) {
            result = result.rotate(rot);
        }
        return result;
    }

    private static Rotation rotationFor(int yaw) {
        int o = ((yaw % 360) + 360) % 360;
        return switch (o) {
            case 90 -> Rotation.CLOCKWISE_90;
            case 180 -> Rotation.CLOCKWISE_180;
            case 270 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }
}
