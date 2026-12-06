package com.copperironalloy;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 钢金砧的菜单：经验消耗减半，单纯改名免费。
 *
 * <p>1.21.1 的 {@code AnvilMenu.createResult()} 是 {@code public void}，可以直接覆写——
 * 比 26.x 那套 {@code createResultInternal()} 还省事。</p>
 */
public class SteelGoldAnvilMenu extends AnvilMenu {
    /** 修理时额外恢复的最大耐久比例（不是加耐久上限）。 */
    private static final float EXTRA_REPAIR_RESTORE = 0.10F;

    /** AnvilMenu.cost is a private final DataSlot; drive it directly. */
    private static final java.lang.reflect.Field COST_FIELD = field("cost");
    private static final java.lang.reflect.Field REPAIR_COUNT_FIELD = field("repairItemCountCost");

    private static java.lang.reflect.Field field(String name) {
        try {
            java.lang.reflect.Field f = AnvilMenu.class.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("AnvilMenu." + name + " not found", e);
        }
    }

    public SteelGoldAnvilMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(containerId, inventory, access);
    }

    @Override
    public net.minecraft.world.inventory.MenuType<?> getType() {
        return CopperIronAlloy.STEEL_GOLD_ANVIL_MENU.get();
    }

    @Override
    public void createResult() {
        super.createResult();

        // 先补那 10%，这样即使后面 cost 为 0 也不会被跳过
        applyExtraRepair();

        int cost = this.getCost();
        if (cost <= 0) {
            return;
        }

        // Only an empty second slot identifies a rename, even with prior-work cost.
        int adjusted = (this.inputSlots.getItem(1).isEmpty() && !this.resultSlots.getItem(0).isEmpty())
                ? 0
                : Math.max(1, (cost + 1) / 2);
        try {
            ((net.minecraft.world.inventory.DataSlot) COST_FIELD.get(this)).set(adjusted);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 在钢金砧上修东西：除了原版修好的部分，额外再补 10% 耐久（上限不变）。 */
    private void applyExtraRepair() {
        net.minecraft.world.item.ItemStack input = this.inputSlots.getItem(0);
        net.minecraft.world.item.ItemStack result = this.resultSlots.getItem(0);
        if (input.isEmpty() || result.isEmpty() || !result.isDamageableItem()) {
            return;
        }
        int repairedItems;
        try {
            repairedItems = REPAIR_COUNT_FIELD.getInt(this);
        } catch (IllegalAccessException e) {
            repairedItems = 0;
        }
        boolean repaired = result.getDamageValue() < input.getDamageValue() || repairedItems > 0;
        if (!repaired) {
            return;
        }
        int extra = Math.max(1, Math.round(result.getMaxDamage() * EXTRA_REPAIR_RESTORE));
        result.setDamageValue(Math.max(0, result.getDamageValue() - extra));
    }

    /**
     * 原版 {@code mayPickup} 额外要求 {@code cost > 0}，所以 cost 设成 0 时结果根本拿不下来。
     * 这里去掉那条限制，只要结果槽有东西就能拿。
     */
    @Override
    protected boolean mayPickup(net.minecraft.world.entity.player.Player player, boolean hasItem) {
        return (player.getAbilities().instabuild || player.experienceLevel >= this.getCost()) && hasItem;
    }

    @Override
    protected boolean isValidBlock(BlockState state) {
        return state.is(CopperIronAlloy.STEEL_GOLD_ANVIL.get());
    }
}
