package com.copperironalloy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 白火把：粒子用 END_ROD。TorchBlock 的构造器在 1.21.1 里是 protected，所以必须有子类。 */
public class WhiteTorchBlock extends TorchBlock {
    public WhiteTorchBlock(BlockBehaviour.Properties properties) {
        super(ParticleTypes.END_ROD, properties);
    }
}
