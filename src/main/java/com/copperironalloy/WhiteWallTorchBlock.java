package com.copperironalloy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 墙上的白火把。 */
public class WhiteWallTorchBlock extends WallTorchBlock {
    public WhiteWallTorchBlock(BlockBehaviour.Properties properties) {
        super(ParticleTypes.END_ROD, properties);
    }
}
