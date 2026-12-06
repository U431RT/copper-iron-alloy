package com.copperironalloy;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.core.Direction;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * A deliberately dumb bucket: no fluid registry lookups and no BucketLib, just the
 * handful of vanilla behaviours written out by hand.
 *
 * <p>1.21.1 没有 {@code InteractionResult.heldItemTransformedTo}，所以换桶一律写成
 * 「服务端 setItemInHand + sidedSuccess」。</p>
 */
public class AlloyBucketItem extends Item {
    /**
     * 铜桶的耐久 = 能倒出多少次岩浆。只有岩浆算高温，水 / 细雪 / 奶都不伤铜，
     * 舀入也不扣——铜是被「倒出的高温液体」烧坏的。
     * 想调手感就改这一个数：越高越耐用，碎裂时整只桶消失。
     */
    public static final int MAX_DAMAGE = 64;

    public enum Kind {
        EMPTY,
        WATER,
        LAVA,
        POWDER_SNOW
    }

    private final Kind kind;

    public AlloyBucketItem(Kind kind, Item.Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return this.kind;
    }

    // ------------------------------------------------------------------
    // milking: any mammal, not just cows
    // ------------------------------------------------------------------
    private static final java.util.Set<String> NON_MILKERS = java.util.Set.of(
            "Chicken", "Parrot", "Frog", "Turtle", "Axolotl", "Bee", "Sniffer", "Bat",
            "Squid", "GlowSquid", "Cod", "Salmon", "TropicalFish", "Pufferfish", "Allay");

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, net.minecraft.world.entity.LivingEntity entity,
            InteractionHand hand) {
        if (this.kind != Kind.EMPTY || !(entity instanceof net.minecraft.world.entity.animal.Animal)) {
            return InteractionResult.PASS;
        }
        if (NON_MILKERS.contains(entity.getClass().getSimpleName())) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            ItemStack milk = stack.transmuteCopy(CopperIronAlloy.MILK_BUCKET.get(), 1);
            player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(stack, player, milk));
            player.playSound(SoundEvents.COW_MILK, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    // ------------------------------------------------------------------
    // block interaction
    // ------------------------------------------------------------------
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        // cauldrons are handled by the cauldron interaction tables
        if (state.getBlock() instanceof AbstractCauldronBlock) {
            return InteractionResult.PASS;
        }

        return this.kind == Kind.EMPTY
                ? this.scoopFrom(level, player, context.getHand(), pos, state)
                : this.pour(context, level, player, pos, state);
    }

    /**
     * 点“直接的水方块”时必须靠这里：客户端射线是 Fluid.NONE，水不挡射线，
     * useOn 拿到的永远是水下面那个方块。原版 BucketItem 也是只覆写 use，
     * 用 SOURCE_ONLY 重新打一次带液体的射线。
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (this.kind != Kind.EMPTY) {
            return InteractionResultHolder.pass(held);
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(held);
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof AbstractCauldronBlock) {
            return InteractionResultHolder.pass(held);
        }
        InteractionResult result = this.scoopFrom(level, player, hand, pos, state);
        return result.consumesAction()
                ? InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide())
                : InteractionResultHolder.pass(held);
    }

    private static Kind kindOf(BlockState state) {
        FluidState fluid = state.getFluidState();
        if (fluid.is(Fluids.WATER)) {
            return Kind.WATER;
        }
        if (fluid.is(Fluids.LAVA)) {
            return Kind.LAVA;
        }
        if (state.is(Blocks.POWDER_SNOW)) {
            return Kind.POWDER_SNOW;
        }
        return null;
    }

    /**
     * 三级兜底舀液体：
     * 1) 方块自己实现了 {@link BucketPickup}（水/岩浆/细雪/含水楼梯台阶/气泡柱/海泡菜…）
     * 2) 带 WATERLOGGED 属性且为 true（覆盖没实现接口的模组含水方块）
     * 3) getFluidState() 是源液体、方块又不是液体本身（海草/海带/活珊瑚这类泡在水里的方块）
     *    —— A 方案：直接移除方块，不掉落。
     */
    private InteractionResult scoopFrom(Level level, Player player, InteractionHand hand,
            BlockPos pos, BlockState state) {
        Kind scooped = kindOf(state);
        if (scooped == null) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, held)) {
            return InteractionResult.FAIL;
        }
        // Predict the interaction only; pickupBlock mutates the world.
        if (level.isClientSide()) {
            return state.getFluidState().isSource() || scooped == Kind.POWDER_SNOW
                    ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        boolean took = false;

        // 1) 方块自己支持
        if (state.getBlock() instanceof BucketPickup pickup) {
            ItemStack taken = pickup.pickupBlock(player, level, pos, state);
            if (!taken.isEmpty()) {
                pickup.getPickupSound().ifPresent(sound -> player.playSound(sound, 1.0F, 1.0F));
                took = true;
            }
        }

        // 2) 含水属性
        if (!took && scooped == Kind.WATER
                && state.hasProperty(BlockStateProperties.WATERLOGGED)
                && state.getValue(BlockStateProperties.WATERLOGGED)) {
            if (!level.isClientSide()) {
                BlockState cleared = state.setValue(BlockStateProperties.WATERLOGGED, false);
                level.setBlock(pos, cleared, 3);
                if (!cleared.canSurvive(level, pos)) {
                    level.destroyBlock(pos, false);
                }
            }
            player.playSound(SoundEvents.BUCKET_FILL, 1.0F, 1.0F);
            took = true;
        }

        // 3) 泡在源液体里的方块（海草/海带/活珊瑚…）
        if (!took && state.getFluidState().isSource() && !(state.getBlock() instanceof LiquidBlock)) {
            if (!level.isClientSide()) {
                // destroyBlock restores the fluid state and would leave a refillable source.
                if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)) {
                    return InteractionResult.PASS;
                }
            }
            player.playSound(SoundEvents.BUCKET_FILL, 1.0F, 1.0F);
            took = true;
        }

        if (!took) {
            return InteractionResult.PASS;
        }

        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        ItemStack result = held.transmuteCopy(itemFor(scooped), 1);
        player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(held, player, result));
        return InteractionResult.sidedSuccess(false);
    }

    private InteractionResult pour(UseOnContext context, Level level, Player player, BlockPos pos, BlockState state) {
        if (this.kind == Kind.POWDER_SNOW) {
            return this.pourPowderSnow(context, level, player, pos, state);
        }

        Fluid fluid = this.kind == Kind.WATER ? Fluids.WATER : Fluids.LAVA;
        BlockPos target = state.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, pos, state, fluid)
                ? pos
                : pos.relative(context.getClickedFace());
        BlockState at = level.getBlockState(target);

        if (!canModify(level, player, context, target)) {
            return InteractionResult.FAIL;
        }
        // Match vanilla: water evaporates in ultra-warm dimensions.
        if (fluid == Fluids.WATER && level.dimensionType().ultraWarm()
                && (at.canBeReplaced(fluid) || (at.getBlock() instanceof LiquidBlockContainer container
                && container.canPlaceLiquid(player, level, target, at, fluid)))) {
            if (!level.isClientSide()) {
                level.playSound(null, target, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F);
                if (level instanceof net.minecraft.server.level.ServerLevel server) {
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                            target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                            8, 0.3, 0.3, 0.3, 0.0);
                }
            }
            return finishPour(context, level, player);
        }
        boolean placed;
        if (at.getBlock() instanceof LiquidBlockContainer container && container.canPlaceLiquid(player, level, target, at, fluid)) {
            if (!level.isClientSide()) {
                if (!container.placeLiquid(level, target, at, fluid.defaultFluidState())) {
                    return InteractionResult.PASS;
                }
            }
            placed = true;
        } else if (at.canBeReplaced(fluid)) {
            if (!level.isClientSide()) {
                if (!level.setBlock(target, fluid.defaultFluidState().createLegacyBlock(), 11)) {
                    return InteractionResult.PASS;
                }
            }
            placed = true;
        } else {
            placed = false;
        }

        if (!placed) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            level.playSound(null, target,
                    this.kind == Kind.WATER ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_EMPTY_LAVA,
                    SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(null, GameEvent.FLUID_PLACE, target);
        }
        return finishPour(context, level, player);
    }

    private InteractionResult pourPowderSnow(UseOnContext context, Level level, Player player, BlockPos pos, BlockState state) {
        BlockPos target = state.canBeReplaced() ? pos : pos.relative(context.getClickedFace());
        if (!canModify(level, player, context, target)) {
            return InteractionResult.FAIL;
        }
        if (!level.getBlockState(target).canBeReplaced()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (!level.setBlock(target, Blocks.POWDER_SNOW.defaultBlockState(), 3)) {
                return InteractionResult.PASS;
            }
            level.playSound(null, target, SoundEvents.BUCKET_EMPTY_POWDER_SNOW, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(null, GameEvent.FLUID_PLACE, target);
        }
        return finishPour(context, level, player);
    }

    private static boolean canModify(Level level, Player player, UseOnContext context, BlockPos target) {
        return level.mayInteract(player, context.getClickedPos()) && level.mayInteract(player, target)
                && player.mayUseItemAt(target, context.getClickedFace(), context.getItemInHand());
    }

    private InteractionResult finishPour(UseOnContext context, Level level, Player player) {
        if (!player.getAbilities().instabuild && !level.isClientSide()) {
            player.setItemInHand(context.getHand(), pouredOut(context.getItemInHand(), player, level));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * 倒空一只桶：内容物是岩浆就额外扣一点耐久（高温烧铜），到顶整只碎掉；
     * 水 / 细雪 / 奶倒出来不伤桶。返回 {@link ItemStack#EMPTY} 表示桶碎了。
     */
    public static ItemStack pouredOut(ItemStack used, Player player, Level level) {
        int damage = used.getDamageValue();
        if (used.is(CopperIronAlloy.LAVA_BUCKET.get())) {
            damage++;
            if (damage >= MAX_DAMAGE) {
                breakSound(player, level);
                return ItemStack.EMPTY;
            }
        }
        ItemStack empty = used.transmuteCopy(CopperIronAlloy.BUCKET.get(), 1);
        empty.setDamageValue(damage);
        return empty;
    }

    private static void breakSound(Player player, Level level) {
        if (!level.isClientSide()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static Item itemFor(Kind kind) {
        return switch (kind) {
            case WATER -> CopperIronAlloy.WATER_BUCKET.get();
            case LAVA -> CopperIronAlloy.LAVA_BUCKET.get();
            case POWDER_SNOW -> CopperIronAlloy.POWDER_SNOW_BUCKET.get();
            case EMPTY -> CopperIronAlloy.BUCKET.get();
        };
    }

    // ------------------------------------------------------------------
    // cauldron interactions (filled in during common setup)
    // ------------------------------------------------------------------

    /** empty bucket -> filled bucket; water cauldrons must be full, lava / powder snow any level. */
    public static CauldronInteraction scoopFromCauldron(Supplier<? extends Item> filled, SoundEvent sound,
            boolean requireFull) {
        return (state, level, pos, player, hand, stack) -> {
            if (requireFull && state.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, stack)) {
                return ItemInteractionResult.FAIL;
            }
            if (!level.isClientSide()) {
                ItemStack result = stack.transmuteCopy(filled.get(), 1);
                player.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(stack, player, result));
                level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
                level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
            }
            return ItemInteractionResult.SUCCESS;
        };
    }

    /** filled bucket -> empty cauldron becomes a full one. */
    public static CauldronInteraction fillCauldron(BlockState filled, SoundEvent sound) {
        return (state, level, pos, player, hand, stack) -> {
            if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, stack)) {
                return ItemInteractionResult.FAIL;
            }
            if (state.equals(filled)) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!level.isClientSide()) {
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, pouredOut(stack, player, level));
                }
                level.setBlockAndUpdate(pos, filled);
                level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(null, GameEvent.FLUID_PLACE, pos);
            }
            return ItemInteractionResult.SUCCESS;
        };
    }

    static BlockState fullWaterCauldron() {
        return Blocks.WATER_CAULDRON.defaultBlockState()
                .setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL);
    }

    static BlockState fullPowderSnowCauldron() {
        return Blocks.POWDER_SNOW_CAULDRON.defaultBlockState()
                .setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL);
    }
}
