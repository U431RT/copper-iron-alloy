package com.copperironalloy;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * 铁铜奶桶的行为等价物。
 *
 * <p>1.21.1 没有 {@code Consumables.MILK_BUCKET} 组件，所以把原版 {@code MilkBucketItem}
 * 的三段逻辑（喝、清效果、还空桶）抄出来，但保留我们自己的桶道具。</p>
 */
public class AlloyMilkBucketItem extends Item {
    private static final int DRINK_DURATION = 32;

    public AlloyMilkBucketItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            entity.removeAllEffects();
        }
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            int damage = stack.getDamageValue();
            stack.shrink(1);
            ItemStack empty = new ItemStack(CopperIronAlloy.BUCKET.get());
            empty.setDamageValue(damage);
            if (stack.isEmpty()) {
                return empty;
            }
            if (!player.getInventory().add(empty)) {
                player.drop(empty, false);
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return entity instanceof Player player && player.getAbilities().instabuild ? 0 : DRINK_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @SuppressWarnings("unused")
    private static void clearEffects(LivingEntity entity) {
        for (MobEffectInstance effect : entity.getActiveEffects()) {
            entity.removeEffect(effect.getEffect());
        }
    }
}
