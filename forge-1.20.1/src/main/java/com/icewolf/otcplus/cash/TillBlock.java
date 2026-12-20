package com.icewolf.otcplus.cash;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.registries.ForgeRegistries;

final class TillBlock extends Block implements EntityBlock {
    static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;
    private static final ResourceLocation COUNTER = new ResourceLocation("ordertocook","countertop");
    private static final VoxelShape[] OUTLINES = new VoxelShape[4];
    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Block.box(.75,0,1,15.25,4.65,15);
            for (int i=0;i<5;i++) {
                double z = i==4 ? 9.88 : 1.72+i*2.04;
                double end = i==4 ? 14.65 : z+2.04;
                double y = i==4 ? 13.2 : 6.58+i*.95;
                shape = Shapes.or(shape, switch (facing) {
                    case NORTH -> Block.box(1.2,4.65,z,14.8,y,end);
                    case SOUTH -> Block.box(1.2,4.65,16-end,14.8,y,16-z);
                    case EAST -> Block.box(16-end,4.65,1.2,16-z,y,14.8);
                    default -> Block.box(z,4.65,1.2,end,y,14.8);
                });
            }
            OUTLINES[facing.get2DDataValue()] = shape;
        }
    }

    TillBlock() {
        super(Properties.of().strength(2,5).noOcclusion().sound(SoundType.COPPER).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACE,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACE); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACE,ctx.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s, Rotation rot) { return s.setValue(FACE,rot.rotate(s.getValue(FACE))); }
    @Override public BlockState mirror(BlockState s, Mirror m) { return rotate(s,m.getRotation(s.getValue(FACE))); }
    @Override public VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return OUTLINES[s.getValue(FACE).get2DDataValue()];
    }
    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.isFaceSturdy(level,pos.below(),Direction.UP) || COUNTER.equals(ForgeRegistries.BLOCKS.getKey(under.getBlock()));
    }
    @Override public BlockState updateShape(BlockState s,Direction side,BlockState other,LevelAccessor world,BlockPos pos,BlockPos from) {
        return side == Direction.DOWN && !canSurvive(s,world,pos) ? Blocks.AIR.defaultBlockState() : s;
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof Till till) till.placed(player);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Till(pos,state); }
    @Override public boolean triggerEvent(BlockState s, Level world, BlockPos pos, int event, int arg) {
        return world.getBlockEntity(pos) instanceof Till t && t.triggerEvent(event,arg);
    }
    @Override public void onRemove(BlockState s,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!next.is(this) && level.getBlockEntity(pos) instanceof Till t) t.unbind();
        super.onRemove(s,level,pos,next,moving);
    }
    @Override public InteractionResult use(BlockState state,Level world,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit) {
        if (p instanceof ServerPlayer server && world.getBlockEntity(pos) instanceof Till t) t.open(server);
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack, @Nullable BlockGetter level,List<Component> text,TooltipFlag flag) {
        text.add(Component.literal("§75 格内自动绑定最近的打单机"));
        text.add(Component.literal("§7无打单机时，首次右键认领个人钱箱"));
    }
}
