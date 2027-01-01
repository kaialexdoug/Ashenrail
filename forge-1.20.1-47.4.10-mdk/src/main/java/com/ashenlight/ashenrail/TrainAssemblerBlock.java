package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

import java.util.EnumMap;
import java.util.Map;

// The train assembler: a machine that builds train cars out of materials, and puts them on the stretch
// of track it was linked to (see TrainAssemblerItem). A right-click opens its menu.
//
// Its model and texture are made by model_tools/TrainAssemblerBuilder.java.
public class TrainAssemblerBlock extends HorizontalDirectionalBlock implements EntityBlock {
    // the table, and the arm that stands on it: on the right, for someone who stands in front
    private static final VoxelShape TABLE = Block.box(0.0d, 0.0d, 0.0d, 16.0d, 11.0d, 16.0d);
    private static final Map<Direction, VoxelShape> SHAPES = shapes(12.5d, 11.0d, 3.5d, 15.5d, 16.0d, 15.0d);

    public TrainAssemblerBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .noOcclusion()
                .strength(3.5f)
                .sound(SoundType.METAL));
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    // the arm is where these numbers say when the front is to the north, and turns with the front
    private static Map<Direction, VoxelShape> shapes(double x0, double y0, double z0, double x1, double y1, double z1) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            shapes.put(facing, Shapes.or(TABLE, Block.box(x0, y0, z0, x1, y1, z1)));
            // a quarter turn to the right: what was east is south, and what was south is west
            double newX0 = 16.0d - z1, newX1 = 16.0d - z0;
            z0 = x0;
            z1 = x1;
            x0 = newX0;
            x1 = newX1;
        }
        return shapes;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrainAssemblerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != AshenRail.TRAIN_ASSEMBLER_BLOCK_ENTITY.get()) return null;
        return (ticking, pos, at, blockEntity) -> ((TrainAssemblerBlockEntity) blockEntity).serverTick();
    }

    // The track that the item was linked to is the block's from now on. (A client that places it knows
    // the track as well, and does not wait to be told: see HazardPlates.)
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof TrainAssemblerBlockEntity assembler) {
            assembler.setTrack(TrainAssemblerItem.link(stack, level));
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer opener && level.getBlockEntity(pos) instanceof TrainAssemblerBlockEntity assembler) {
            NetworkHooks.openScreen(opener, assembler, buffer -> assembler.look().write(buffer));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
