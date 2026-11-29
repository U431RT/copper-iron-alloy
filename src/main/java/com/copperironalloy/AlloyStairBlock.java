package com.copperironalloy;

import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** 楼梯方块：1.21.1 的 StairBlock 构造器是 protected，所以要个子类。 */
public class AlloyStairBlock extends StairBlock {
    public AlloyStairBlock(BlockState baseState, BlockBehaviour.Properties properties) {
        super(baseState, properties);
    }
}
