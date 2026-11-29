package com.copperironalloy;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 钢金盔甲：和原版金装一样能让猪灵中立。1.21.1 里护甲必须继承 {@link ArmorItem} 才有防御。 */
public class SteelGoldArmorItem extends ArmorItem {
    public SteelGoldArmorItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Item.Properties properties) {
        super(material, type, properties);
    }

    /** NeoForge 在运行时把 IItemExtension 织进 Item，所以这里的签名就是它。 */
    public boolean makesPiglinsNeutral(ItemStack stack, LivingEntity wearer) {
        return true;
    }
}
