package com.ashenlight.ashenrail;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;

// An open metal crate full of track ballast. Its item lays the ballast (see BallastCrateItem); set down as a
// block, it remembers how much of it has been used, and gives that back when it is broken.
//
// Its model and texture are made by model_tools/BallastCrateBuilder.java.
public class BallastCrateBlock extends Block {
    // how many blocks of track a crate is enough for, and how many it has been used for
    public static final int CAPACITY = 16;
    public static final IntegerProperty USED = IntegerProperty.create("used", 0, CAPACITY - 1);

    public BallastCrateBlock() {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .noOcclusion()
                .strength(3.5f)
                .sound(SoundType.METAL));
        this.registerDefaultState(this.getStateDefinition().any().setValue(USED, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(USED);
    }
}
