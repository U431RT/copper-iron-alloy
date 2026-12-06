package com.copperironalloy;

import java.util.List;
import java.util.Map;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WaterloggedTransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 铜铁合金 / Copper-Iron Alloy — Minecraft 1.21.1 / NeoForge 21.1.
 *
 * <p>26.x 的 {@code ToolMaterial}、{@code equipment.ArmorMaterial}、{@code Properties.sword()}
 * 在 1.21.1 都不存在，这里分别换成 {@link Tier}、注册式 {@link ArmorMaterial} 加
 * {@link ArmorItem}，以及 {@code ItemAttributeModifiers}。</p>
 */
@Mod(CopperIronAlloy.MODID)
public class CopperIronAlloy {
    public static final String MODID = "copper_iron_alloy";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, MODID);
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<SteelGoldAnvilMenu>> STEEL_GOLD_ANVIL_MENU =
            MENUS.register("steel_gold_anvil", () -> new net.minecraft.world.inventory.MenuType<>(
                    (id, inventory) -> new SteelGoldAnvilMenu(id, inventory, net.minecraft.world.inventory.ContainerLevelAccess.NULL),
                    net.minecraft.world.flag.FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<? extends ICondition>> CONFIG_CONDITION =
            CONDITIONS.register("config_enabled", () -> CopperIronAlloyConfig.ConfigEnabledCondition.CODEC);

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MODID, path));
    }

    public static final TagKey<Item> ALLOY_TOOL_MATERIALS = itemTag("iron_copper_alloy_tool_materials");
    public static final TagKey<Item> ALLOY_REPAIR_MATERIALS = itemTag("iron_copper_alloy_repair_materials");
    public static final TagKey<Item> STEEL_GOLD_REPAIR_MATERIALS = itemTag("steel_gold_repair_materials");
    public static final TagKey<Item> WHITE_DIAMOND_REPAIR_MATERIALS = itemTag("white_diamond_repair_materials");

    // ------------------------------------------------------------------
    // 工具材质（1.21.1 的 Tier 只有 6 个方法）
    // ------------------------------------------------------------------
    private record SimpleTier(
            TagKey<Block> incorrectBlocksForDrops,
            int uses,
            float speed,
            float attackDamageBonus,
            int enchantmentValue,
            TagKey<Item> repairTag) implements Tier {
        @Override
        public int getUses() {
            return this.uses;
        }

        @Override
        public float getSpeed() {
            return this.speed;
        }

        @Override
        public float getAttackDamageBonus() {
            return this.attackDamageBonus;
        }

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return this.incorrectBlocksForDrops;
        }

        @Override
        public int getEnchantmentValue() {
            return this.enchantmentValue;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(this.repairTag);
        }
    }

    public static final Tier ALLOY_TOOL = new SimpleTier(
            BlockTags.INCORRECT_FOR_IRON_TOOL, 220, 5.5F, 1.5F, 14, ALLOY_REPAIR_MATERIALS);

    /** 钢金：内置半级效率（1.25x），所以速度乘了这个系数。 */
    public static final float EFFICIENCY_HALF = 1.25F;
    public static final Tier STEEL_GOLD_TOOL = new SimpleTier(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 900, 7.0F * EFFICIENCY_HALF, 2.5F, 12,
            STEEL_GOLD_REPAIR_MATERIALS);

    public static final Tier WHITE_DIAMOND_TOOL = new SimpleTier(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1800, 8.5F, 3.5F, 12,
            WHITE_DIAMOND_REPAIR_MATERIALS);

    // ------------------------------------------------------------------
    // 护甲材质（1.21.1 必须注册进 ARMOR_MATERIAL 注册表）
    // ------------------------------------------------------------------
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ALLOY_ARMOR = ARMOR_MATERIALS.register(
            "iron_copper_alloy",
            () -> new ArmorMaterial(
                    Map.of(
                            ArmorItem.Type.HELMET, 2,
                            ArmorItem.Type.CHESTPLATE, 5,
                            ArmorItem.Type.LEGGINGS, 4,
                            ArmorItem.Type.BOOTS, 2,
                            ArmorItem.Type.BODY, 5),
                    9,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    () -> Ingredient.of(ALLOY_REPAIR_MATERIALS),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(MODID, "iron_copper_alloy"))),
                    0.0F,
                    0.0F));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> STEEL_GOLD_ARMOR = ARMOR_MATERIALS.register(
            "steel_gold",
            () -> new ArmorMaterial(
                    Map.of(
                            ArmorItem.Type.HELMET, 3,
                            ArmorItem.Type.CHESTPLATE, 7,
                            ArmorItem.Type.LEGGINGS, 6,
                            ArmorItem.Type.BOOTS, 3,
                            ArmorItem.Type.BODY, 6),
                    10,
                    SoundEvents.ARMOR_EQUIP_DIAMOND,
                    () -> Ingredient.of(STEEL_GOLD_REPAIR_MATERIALS),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(MODID, "steel_gold"))),
                    1.0F,
                    0.0F));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> WHITE_DIAMOND_ARMOR = ARMOR_MATERIALS.register(
            "white_diamond",
            () -> new ArmorMaterial(
                    Map.of(
                            ArmorItem.Type.HELMET, 3,
                            ArmorItem.Type.CHESTPLATE, 8,
                            ArmorItem.Type.LEGGINGS, 6,
                            ArmorItem.Type.BOOTS, 3,
                            ArmorItem.Type.BODY, 8),
                    12,
                    SoundEvents.ARMOR_EQUIP_DIAMOND,
                    () -> Ingredient.of(WHITE_DIAMOND_REPAIR_MATERIALS),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(MODID, "white_diamond"))),
                    2.5F,
                    0.0F));

    /** 1.21.1 的护甲耐久 = Type 的倍率，所以把 26.x 的耐久数字当倍率用。 */
    private static Item.Properties armorProps(ArmorItem.Type type, int durabilityMultiplier) {
        return new Item.Properties().durability(type.getDurability(durabilityMultiplier));
    }

    // ------------------------------------------------------------------
    // 方块属性
    // ------------------------------------------------------------------
    private static BlockBehaviour.Properties gemBlockProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.SNOW)
                .strength(5.0F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties torchProps() {
        return BlockBehaviour.Properties.of()
                .noCollission()
                .noOcclusion()
                .instabreak()
                .lightLevel(state -> 15)
                .sound(SoundType.WOOD)
                .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties copperProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .strength(3.0F, 6.0F)
                .sound(SoundType.COPPER)
                .requiresCorrectToolForDrops();
    }

    // ------------------------------------------------------------------
    // 铜铁合金方块族
    // ------------------------------------------------------------------
    public static final DeferredBlock<Block> ALLOY_BLOCK =
            BLOCKS.registerSimpleBlock("iron_copper_alloy_block", copperProps());
    public static final DeferredBlock<Block> CUT_ALLOY_BLOCK =
            BLOCKS.registerSimpleBlock("cut_iron_copper_alloy_block", copperProps());
    public static final DeferredBlock<StairBlock> CUT_ALLOY_STAIRS =
            BLOCKS.register("cut_iron_copper_alloy_stairs",
                    () -> new AlloyStairBlock(CUT_ALLOY_BLOCK.get().defaultBlockState(), copperProps()));
    public static final DeferredBlock<SlabBlock> CUT_ALLOY_SLAB =
            BLOCKS.register("cut_iron_copper_alloy_slab", () -> new SlabBlock(copperProps()));
    public static final DeferredBlock<Block> CHISELED_ALLOY_BLOCK =
            BLOCKS.registerSimpleBlock("chiseled_iron_copper_alloy_block", copperProps());
    public static final DeferredBlock<AlloyGrateBlock> ALLOY_GRATE =
            BLOCKS.register("iron_copper_alloy_grate",
                    () -> new AlloyGrateBlock(
                            copperProps().noOcclusion().isViewBlocking((state, level, pos) -> false)));
    public static final DeferredBlock<AlloyBarsBlock> ALLOY_BARS =
            BLOCKS.register("iron_copper_alloy_bars",
                    () -> new AlloyBarsBlock(
                            copperProps().noOcclusion().isViewBlocking((state, level, pos) -> false)));
    public static final DeferredBlock<AlloyDoorBlock> ALLOY_DOOR =
            BLOCKS.register("iron_copper_alloy_door",
                    () -> new AlloyDoorBlock(BlockSetType.COPPER, copperProps().noOcclusion()));
    public static final DeferredBlock<AlloyTrapdoorBlock> ALLOY_TRAPDOOR =
            BLOCKS.register("iron_copper_alloy_trapdoor",
                    () -> new AlloyTrapdoorBlock(BlockSetType.COPPER, copperProps().noOcclusion()));
    public static final DeferredBlock<CopperBulbBlock> ALLOY_BULB =
            BLOCKS.register("iron_copper_alloy_bulb",
                    () -> new CopperBulbBlock(
                            copperProps().lightLevel(state -> state.getValue(CopperBulbBlock.LIT) ? 15 : 0)));
    public static final DeferredBlock<ChainBlock> ALLOY_CHAIN =
            BLOCKS.register("iron_copper_alloy_chain",
                    () -> new ChainBlock(
                            copperProps().noOcclusion().isViewBlocking((state, level, pos) -> false)));
    public static final DeferredBlock<LightningRodBlock> ALLOY_LIGHTNING_ROD =
            BLOCKS.register("iron_copper_alloy_lightning_rod",
                    () -> new LightningRodBlock(
                            copperProps().noOcclusion().isViewBlocking((state, level, pos) -> false)));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CUT_ALLOY_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(CUT_ALLOY_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CUT_ALLOY_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(CUT_ALLOY_STAIRS);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CUT_ALLOY_SLAB_ITEM = ITEMS.registerSimpleBlockItem(CUT_ALLOY_SLAB);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CHISELED_ALLOY_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(CHISELED_ALLOY_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_GRATE_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_GRATE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_BARS_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_BARS);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_DOOR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_TRAPDOOR_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_TRAPDOOR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_BULB_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_BULB);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_CHAIN_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_CHAIN);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ALLOY_LIGHTNING_ROD_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_LIGHTNING_ROD);

    // ------------------------------------------------------------------
    // 铜铁合金物品
    // ------------------------------------------------------------------
    public static final DeferredItem<Item> RAW_MIXTURE = ITEMS.registerSimpleItem("raw_iron_copper_mixture");
    public static final DeferredItem<Item> ALLOY_INGOT = ITEMS.registerSimpleItem("iron_copper_alloy_ingot");

    public static final DeferredItem<SwordItem> ALLOY_SWORD = ITEMS.registerItem("iron_copper_alloy_sword",
            p -> new SwordItem(ALLOY_TOOL, p.attributes(SwordItem.createAttributes(ALLOY_TOOL, 3, -2.4F))));
    public static final DeferredItem<PickaxeItem> ALLOY_PICKAXE = ITEMS.registerItem("iron_copper_alloy_pickaxe",
            p -> new PickaxeItem(ALLOY_TOOL, p.attributes(DiggerItem.createAttributes(ALLOY_TOOL, 1.0F, -2.8F))));
    public static final DeferredItem<AxeItem> ALLOY_AXE = ITEMS.registerItem("iron_copper_alloy_axe",
            p -> new AxeItem(ALLOY_TOOL, p.attributes(DiggerItem.createAttributes(ALLOY_TOOL, 6.5F, -3.15F))));
    public static final DeferredItem<ShovelItem> ALLOY_SHOVEL = ITEMS.registerItem("iron_copper_alloy_shovel",
            p -> new ShovelItem(ALLOY_TOOL, p.attributes(DiggerItem.createAttributes(ALLOY_TOOL, 1.5F, -3.0F))));
    public static final DeferredItem<HoeItem> ALLOY_HOE = ITEMS.registerItem("iron_copper_alloy_hoe",
            p -> new HoeItem(ALLOY_TOOL, p.attributes(DiggerItem.createAttributes(ALLOY_TOOL, -1.5F, -1.5F))));

    public static final DeferredItem<ShearsItem> ALLOY_SHEARS = ITEMS.registerItem("iron_copper_alloy_shears",
            p -> new ShearsItem(p.durability(220).component(DataComponents.TOOL, ShearsItem.createToolProperties())));

    public static final DeferredItem<AlloyBucketItem> BUCKET = ITEMS.registerItem("iron_copper_alloy_bucket",
            p -> new AlloyBucketItem(AlloyBucketItem.Kind.EMPTY, p.stacksTo(1).durability(AlloyBucketItem.MAX_DAMAGE)));
    public static final DeferredItem<AlloyBucketItem> WATER_BUCKET = ITEMS.registerItem("iron_copper_alloy_water_bucket",
            p -> new AlloyBucketItem(AlloyBucketItem.Kind.WATER, p.stacksTo(1).durability(AlloyBucketItem.MAX_DAMAGE)));
    public static final DeferredItem<AlloyBucketItem> LAVA_BUCKET = ITEMS.registerItem("iron_copper_alloy_lava_bucket",
            p -> new AlloyBucketItem(AlloyBucketItem.Kind.LAVA, p.stacksTo(1).durability(AlloyBucketItem.MAX_DAMAGE)));
    public static final DeferredItem<AlloyBucketItem> POWDER_SNOW_BUCKET = ITEMS.registerItem("iron_copper_alloy_powder_snow_bucket",
            p -> new AlloyBucketItem(AlloyBucketItem.Kind.POWDER_SNOW, p.stacksTo(1).durability(AlloyBucketItem.MAX_DAMAGE)));

    /** 铁铜奶桶：任何哺乳动物都能挤。 */
    public static final DeferredItem<AlloyMilkBucketItem> MILK_BUCKET = ITEMS.registerItem("iron_copper_alloy_milk_bucket",
            p -> new AlloyMilkBucketItem(p.stacksTo(1).craftRemainder(BUCKET.get())));

    public static final DeferredItem<ArmorItem> ALLOY_HELMET = ITEMS.registerItem("iron_copper_alloy_helmet",
            p -> new ArmorItem(ALLOY_ARMOR, ArmorItem.Type.HELMET, p.durability(ArmorItem.Type.HELMET.getDurability(13))));
    public static final DeferredItem<ArmorItem> ALLOY_CHESTPLATE = ITEMS.registerItem("iron_copper_alloy_chestplate",
            p -> new ArmorItem(ALLOY_ARMOR, ArmorItem.Type.CHESTPLATE, p.durability(ArmorItem.Type.CHESTPLATE.getDurability(13))));
    public static final DeferredItem<ArmorItem> ALLOY_LEGGINGS = ITEMS.registerItem("iron_copper_alloy_leggings",
            p -> new ArmorItem(ALLOY_ARMOR, ArmorItem.Type.LEGGINGS, p.durability(ArmorItem.Type.LEGGINGS.getDurability(13))));
    public static final DeferredItem<ArmorItem> ALLOY_BOOTS = ITEMS.registerItem("iron_copper_alloy_boots",
            p -> new ArmorItem(ALLOY_ARMOR, ArmorItem.Type.BOOTS, p.durability(ArmorItem.Type.BOOTS.getDurability(13))));

    // ---- 钢金 ----
    public static final DeferredItem<Item> RAW_STEEL_GOLD = ITEMS.registerSimpleItem("raw_steel_gold_mixture");
    public static final DeferredItem<Item> STEEL_GOLD_INGOT = ITEMS.registerSimpleItem("steel_gold_ingot");

    public static final DeferredItem<SwordItem> STEEL_GOLD_SWORD = ITEMS.registerItem("steel_gold_sword",
            p -> new SwordItem(STEEL_GOLD_TOOL, p.attributes(SwordItem.createAttributes(STEEL_GOLD_TOOL, 3, -2.4F))));
    public static final DeferredItem<PickaxeItem> STEEL_GOLD_PICKAXE = ITEMS.registerItem("steel_gold_pickaxe",
            p -> new PickaxeItem(STEEL_GOLD_TOOL, p.attributes(DiggerItem.createAttributes(STEEL_GOLD_TOOL, 1.0F, -2.8F))));
    public static final DeferredItem<AxeItem> STEEL_GOLD_AXE = ITEMS.registerItem("steel_gold_axe",
            p -> new AxeItem(STEEL_GOLD_TOOL, p.attributes(DiggerItem.createAttributes(STEEL_GOLD_TOOL, 6.0F, -3.0F))));
    public static final DeferredItem<ShovelItem> STEEL_GOLD_SHOVEL = ITEMS.registerItem("steel_gold_shovel",
            p -> new ShovelItem(STEEL_GOLD_TOOL, p.attributes(DiggerItem.createAttributes(STEEL_GOLD_TOOL, 1.5F, -3.0F))));
    public static final DeferredItem<HoeItem> STEEL_GOLD_HOE = ITEMS.registerItem("steel_gold_hoe",
            p -> new HoeItem(STEEL_GOLD_TOOL, p.attributes(DiggerItem.createAttributes(STEEL_GOLD_TOOL, -2.5F, -0.5F))));

    public static final DeferredItem<SteelGoldArmorItem> STEEL_GOLD_HELMET = ITEMS.registerItem("steel_gold_helmet",
            p -> new SteelGoldArmorItem(STEEL_GOLD_ARMOR, ArmorItem.Type.HELMET, p.durability(ArmorItem.Type.HELMET.getDurability(24))));
    public static final DeferredItem<SteelGoldArmorItem> STEEL_GOLD_CHESTPLATE = ITEMS.registerItem("steel_gold_chestplate",
            p -> new SteelGoldArmorItem(STEEL_GOLD_ARMOR, ArmorItem.Type.CHESTPLATE, p.durability(ArmorItem.Type.CHESTPLATE.getDurability(24))));
    public static final DeferredItem<SteelGoldArmorItem> STEEL_GOLD_LEGGINGS = ITEMS.registerItem("steel_gold_leggings",
            p -> new SteelGoldArmorItem(STEEL_GOLD_ARMOR, ArmorItem.Type.LEGGINGS, p.durability(ArmorItem.Type.LEGGINGS.getDurability(24))));
    public static final DeferredItem<SteelGoldArmorItem> STEEL_GOLD_BOOTS = ITEMS.registerItem("steel_gold_boots",
            p -> new SteelGoldArmorItem(STEEL_GOLD_ARMOR, ArmorItem.Type.BOOTS, p.durability(ArmorItem.Type.BOOTS.getDurability(24))));

    public static final DeferredItem<net.minecraft.world.item.FlintAndSteelItem> STEEL_GOLD_FLINT_AND_STEEL = ITEMS.registerItem(
            "steel_gold_flint_and_steel", p -> new net.minecraft.world.item.FlintAndSteelItem(p.stacksTo(1)));

    // ---- 钢金方块 / 砧 / 门 / 灯 ----
    public static final DeferredBlock<Block> STEEL_GOLD_BLOCK = BLOCKS.registerSimpleBlock(
            "steel_gold_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops());

    public static final DeferredBlock<SteelGoldAnvilBlock> STEEL_GOLD_ANVIL = BLOCKS.register(
            "steel_gold_anvil",
            () -> new SteelGoldAnvilBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> STEEL_GOLD_LAMP = BLOCKS.registerSimpleBlock(
            "steel_gold_lamp",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.COPPER)
                    .lightLevel(state -> 15));

    public static final DeferredBlock<SteelGoldDoorBlock> STEEL_GOLD_DOOR = BLOCKS.register(
            "steel_gold_door",
            () -> new SteelGoldDoorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> STEEL_GOLD_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(STEEL_GOLD_BLOCK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> STEEL_GOLD_ANVIL_ITEM = ITEMS.registerSimpleBlockItem(STEEL_GOLD_ANVIL);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> STEEL_GOLD_DOOR_ITEM = ITEMS.registerSimpleBlockItem(STEEL_GOLD_DOOR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> STEEL_GOLD_LAMP_ITEM = ITEMS.registerSimpleBlockItem(STEEL_GOLD_LAMP);

    // ---- 改性白钻 ----
    public static final DeferredItem<Item> DIAMOND_CATALYST = ITEMS.registerSimpleItem("diamond_catalyst");
    public static final DeferredItem<Item> CHARGED_GEM = ITEMS.registerSimpleItem("charged_gem");
    public static final DeferredItem<Item> WHITE_DIAMOND = ITEMS.registerSimpleItem("white_diamond");

    public static final DeferredItem<SwordItem> WHITE_DIAMOND_SWORD = ITEMS.registerItem("white_diamond_sword",
            p -> new SwordItem(WHITE_DIAMOND_TOOL, p.attributes(SwordItem.createAttributes(WHITE_DIAMOND_TOOL, 3, -2.4F))));
    public static final DeferredItem<PickaxeItem> WHITE_DIAMOND_PICKAXE = ITEMS.registerItem("white_diamond_pickaxe",
            p -> new PickaxeItem(WHITE_DIAMOND_TOOL, p.attributes(DiggerItem.createAttributes(WHITE_DIAMOND_TOOL, 1.0F, -2.8F))));
    public static final DeferredItem<AxeItem> WHITE_DIAMOND_AXE = ITEMS.registerItem("white_diamond_axe",
            p -> new AxeItem(WHITE_DIAMOND_TOOL, p.attributes(DiggerItem.createAttributes(WHITE_DIAMOND_TOOL, 5.0F, -3.0F))));
    public static final DeferredItem<ShovelItem> WHITE_DIAMOND_SHOVEL = ITEMS.registerItem("white_diamond_shovel",
            p -> new ShovelItem(WHITE_DIAMOND_TOOL, p.attributes(DiggerItem.createAttributes(WHITE_DIAMOND_TOOL, 1.5F, -3.0F))));
    public static final DeferredItem<HoeItem> WHITE_DIAMOND_HOE = ITEMS.registerItem("white_diamond_hoe",
            p -> new HoeItem(WHITE_DIAMOND_TOOL, p.attributes(DiggerItem.createAttributes(WHITE_DIAMOND_TOOL, -3.0F, 0.0F))));

    public static final DeferredItem<ArmorItem> WHITE_DIAMOND_HELMET = ITEMS.registerItem("white_diamond_helmet",
            p -> new ArmorItem(WHITE_DIAMOND_ARMOR, ArmorItem.Type.HELMET, p.durability(ArmorItem.Type.HELMET.getDurability(35))));
    public static final DeferredItem<ArmorItem> WHITE_DIAMOND_CHESTPLATE = ITEMS.registerItem("white_diamond_chestplate",
            p -> new ArmorItem(WHITE_DIAMOND_ARMOR, ArmorItem.Type.CHESTPLATE, p.durability(ArmorItem.Type.CHESTPLATE.getDurability(35))));
    public static final DeferredItem<ArmorItem> WHITE_DIAMOND_LEGGINGS = ITEMS.registerItem("white_diamond_leggings",
            p -> new ArmorItem(WHITE_DIAMOND_ARMOR, ArmorItem.Type.LEGGINGS, p.durability(ArmorItem.Type.LEGGINGS.getDurability(35))));
    public static final DeferredItem<ArmorItem> WHITE_DIAMOND_BOOTS = ITEMS.registerItem("white_diamond_boots",
            p -> new ArmorItem(WHITE_DIAMOND_ARMOR, ArmorItem.Type.BOOTS, p.durability(ArmorItem.Type.BOOTS.getDurability(35))));

    public static final DeferredBlock<Block> WHITE_DIAMOND_BLOCK =
            BLOCKS.registerSimpleBlock("white_diamond_block", gemBlockProps());

    public static final DeferredBlock<WhiteTorchBlock> WHITE_TORCH =
            BLOCKS.register("white_torch", () -> new WhiteTorchBlock(torchProps()));
    public static final DeferredBlock<WhiteWallTorchBlock> WHITE_WALL_TORCH =
            BLOCKS.register("white_wall_torch", () -> new WhiteWallTorchBlock(torchProps()));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> WHITE_DIAMOND_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem(WHITE_DIAMOND_BLOCK);
    /** 火把物品要同时认识立式与墙式。 */
    public static final DeferredItem<StandingAndWallBlockItem> WHITE_TORCH_ITEM = ITEMS.registerItem(
            "white_torch",
            p -> new StandingAndWallBlockItem(WHITE_TORCH.get(), WHITE_WALL_TORCH.get(), p, Direction.DOWN));

    // ------------------------------------------------------------------
    // 创造模式页签
    // ------------------------------------------------------------------
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("copper_iron_alloy",
            () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup." + MODID))
                    .icon(() -> new ItemStack(ALLOY_INGOT.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(RAW_MIXTURE.get());
                        output.accept(ALLOY_INGOT.get());
                        output.accept(ALLOY_SWORD.get());
                        output.accept(ALLOY_PICKAXE.get());
                        output.accept(ALLOY_AXE.get());
                        output.accept(ALLOY_SHOVEL.get());
                        output.accept(ALLOY_HOE.get());
                        output.accept(ALLOY_SHEARS.get());
                        output.accept(ALLOY_HELMET.get());
                        output.accept(ALLOY_CHESTPLATE.get());
                        output.accept(ALLOY_LEGGINGS.get());
                        output.accept(ALLOY_BOOTS.get());
                        output.accept(BUCKET.get());
                        output.accept(WATER_BUCKET.get());
                        output.accept(LAVA_BUCKET.get());
                        output.accept(POWDER_SNOW_BUCKET.get());
                        output.accept(MILK_BUCKET.get());
                        output.accept(ALLOY_BLOCK_ITEM.get());
                        output.accept(CUT_ALLOY_BLOCK_ITEM.get());
                        output.accept(CUT_ALLOY_STAIRS_ITEM.get());
                        output.accept(CUT_ALLOY_SLAB_ITEM.get());
                        output.accept(CHISELED_ALLOY_BLOCK_ITEM.get());
                        output.accept(ALLOY_GRATE_ITEM.get());
                        output.accept(ALLOY_BARS_ITEM.get());
                        output.accept(ALLOY_DOOR_ITEM.get());
                        output.accept(ALLOY_TRAPDOOR_ITEM.get());
                        output.accept(ALLOY_BULB_ITEM.get());
                        output.accept(ALLOY_CHAIN_ITEM.get());
                        output.accept(ALLOY_LIGHTNING_ROD_ITEM.get());
                        output.accept(RAW_STEEL_GOLD.get());
                        output.accept(STEEL_GOLD_INGOT.get());
                        output.accept(STEEL_GOLD_SWORD.get());
                        output.accept(STEEL_GOLD_PICKAXE.get());
                        output.accept(STEEL_GOLD_AXE.get());
                        output.accept(STEEL_GOLD_SHOVEL.get());
                        output.accept(STEEL_GOLD_HOE.get());
                        output.accept(STEEL_GOLD_HELMET.get());
                        output.accept(STEEL_GOLD_CHESTPLATE.get());
                        output.accept(STEEL_GOLD_LEGGINGS.get());
                        output.accept(STEEL_GOLD_BOOTS.get());
                        output.accept(STEEL_GOLD_FLINT_AND_STEEL.get());
                        output.accept(STEEL_GOLD_BLOCK_ITEM.get());
                        output.accept(STEEL_GOLD_ANVIL_ITEM.get());
                        output.accept(STEEL_GOLD_DOOR_ITEM.get());
                        output.accept(STEEL_GOLD_LAMP_ITEM.get());
                        output.accept(DIAMOND_CATALYST.get());
                        output.accept(CHARGED_GEM.get());
                        output.accept(WHITE_DIAMOND.get());
                        output.accept(WHITE_DIAMOND_SWORD.get());
                        output.accept(WHITE_DIAMOND_PICKAXE.get());
                        output.accept(WHITE_DIAMOND_AXE.get());
                        output.accept(WHITE_DIAMOND_SHOVEL.get());
                        output.accept(WHITE_DIAMOND_HOE.get());
                        output.accept(WHITE_DIAMOND_HELMET.get());
                        output.accept(WHITE_DIAMOND_CHESTPLATE.get());
                        output.accept(WHITE_DIAMOND_LEGGINGS.get());
                        output.accept(WHITE_DIAMOND_BOOTS.get());
                        output.accept(WHITE_DIAMOND_BLOCK_ITEM.get());
                        output.accept(WHITE_TORCH_ITEM.get());
                    })
                    .build());

    public CopperIronAlloy(IEventBus modEventBus, ModContainer modContainer) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
        CONDITIONS.register(modEventBus);
        ARMOR_MATERIALS.register(modEventBus);
        MENUS.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, CopperIronAlloyConfig.SPEC);
        modEventBus.addListener(this::commonSetup);

        NeoForge.EVENT_BUS.addListener(this::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(this::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(this::onItemAttributes);
        NeoForge.EVENT_BUS.addListener(this::onItemCrafted);
    }

    private void onItemAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.is(WHITE_DIAMOND_HELMET.get())) {
            event.addModifier(Attributes.BLOCK_INTERACTION_RANGE,
                    modifier("white_diamond_helmet_reach", 0.5), EquipmentSlotGroup.HEAD);
            event.addModifier(Attributes.ENTITY_INTERACTION_RANGE,
                    modifier("white_diamond_helmet_reach_entity", 0.5), EquipmentSlotGroup.HEAD);
        } else if (stack.is(WHITE_DIAMOND_CHESTPLATE.get())) {
            event.addModifier(Attributes.MAX_HEALTH,
                    modifier("white_diamond_chestplate_health", 10.0), EquipmentSlotGroup.CHEST);
        } else if (stack.is(WHITE_DIAMOND_LEGGINGS.get())) {
            event.addModifier(Attributes.SNEAKING_SPEED,
                    new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MODID, "white_diamond_leggings_sneak"),
                            0.10, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                    EquipmentSlotGroup.LEGS);
        } else if (stack.is(WHITE_DIAMOND_BOOTS.get())) {
            event.addModifier(Attributes.MOVEMENT_SPEED,
                    new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MODID, "white_diamond_boots_speed"),
                            0.10, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                    EquipmentSlotGroup.FEET);
        }
    }

    private void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player) || player.level().isClientSide()) {
            return;
        }
        ItemStack stack = event.getCrafting();
        net.minecraft.core.HolderLookup.RegistryLookup<net.minecraft.world.item.enchantment.Enchantment> enchantments =
                player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        if (stack.is(WHITE_DIAMOND_PICKAXE.get())) {
            stack.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE), 1);
        } else if (stack.is(WHITE_DIAMOND_AXE.get())) {
            stack.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 1);
        } else if (stack.is(WHITE_DIAMOND_SWORD.get())) {
            stack.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING), 1);
        } else if (stack.is(WHITE_DIAMOND_SHOVEL.get())) {
            stack.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        } else if (stack.is(WHITE_DIAMOND_HOE.get())) {
            stack.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 1);
        }
    }

    private static AttributeModifier modifier(String id, double amount) {
        return new AttributeModifier(ResourceLocation.fromNamespaceAndPath(MODID, id), amount,
                AttributeModifier.Operation.ADD_VALUE);
    }

    /** 隐藏的半级时运：一半概率多掉一个。 */
    private void onBlockDrops(BlockDropsEvent event) {
        if (event.getTool().isEmpty() || !event.getTool().is(STEEL_GOLD_PICKAXE.get()) || event.getDrops().isEmpty()) {
            return;
        }
        if (event.getState().hasBlockEntity()) {
            return;
        }
        if (event.getLevel().getRandom().nextFloat() >= 0.5F) {
            return;
        }
        net.minecraft.world.entity.item.ItemEntity pick = event.getDrops()
                .get(event.getLevel().getRandom().nextInt(event.getDrops().size()));
        growDrop(pick.getItem());
    }

    /** 隐藏的半级抢夺。 */
    private void onLivingDrops(LivingDropsEvent event) {
        net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof net.minecraft.world.entity.player.Player player)) {
            return;
        }
        if (!player.getMainHandItem().is(STEEL_GOLD_SWORD.get()) || event.getDrops().isEmpty()) {
            return;
        }
        if (player.getRandom().nextFloat() >= 0.5F) {
            return;
        }
        java.util.List<net.minecraft.world.entity.item.ItemEntity> drops =
                new java.util.ArrayList<>(event.getDrops());
        growDrop(drops.get(player.getRandom().nextInt(drops.size())).getItem());
    }

    private static void growDrop(ItemStack stack) {
        if (!stack.isEmpty() && stack.getMaxStackSize() > 1 && stack.getCount() < stack.getMaxStackSize()
                && !stack.has(DataComponents.CONTAINER) && !stack.has(DataComponents.BLOCK_ENTITY_DATA)) {
            stack.grow(1);
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            for (var interactions : List.of(CauldronInteraction.WATER, CauldronInteraction.LAVA, CauldronInteraction.POWDER_SNOW)) {
                interactions.map().put(WATER_BUCKET.get(), AlloyBucketItem.fillCauldron(
                        AlloyBucketItem.fullWaterCauldron(), SoundEvents.BUCKET_EMPTY));
                interactions.map().put(LAVA_BUCKET.get(), AlloyBucketItem.fillCauldron(
                        net.minecraft.world.level.block.Blocks.LAVA_CAULDRON.defaultBlockState(), SoundEvents.BUCKET_EMPTY_LAVA));
                interactions.map().put(POWDER_SNOW_BUCKET.get(), AlloyBucketItem.fillCauldron(
                        AlloyBucketItem.fullPowderSnowCauldron(), SoundEvents.BUCKET_EMPTY_POWDER_SNOW));
            }
            CauldronInteraction.EMPTY.map().put(WATER_BUCKET.get(),
                    AlloyBucketItem.fillCauldron(AlloyBucketItem.fullWaterCauldron(), SoundEvents.BUCKET_EMPTY));
            CauldronInteraction.EMPTY.map().put(LAVA_BUCKET.get(),
                    AlloyBucketItem.fillCauldron(
                            net.minecraft.world.level.block.Blocks.LAVA_CAULDRON.defaultBlockState(),
                            SoundEvents.BUCKET_EMPTY_LAVA));
            CauldronInteraction.EMPTY.map().put(POWDER_SNOW_BUCKET.get(),
                    AlloyBucketItem.fillCauldron(AlloyBucketItem.fullPowderSnowCauldron(),
                            SoundEvents.BUCKET_EMPTY_POWDER_SNOW));

            CauldronInteraction.WATER.map().put(BUCKET.get(),
                    AlloyBucketItem.scoopFromCauldron(WATER_BUCKET, SoundEvents.BUCKET_FILL, true));
            CauldronInteraction.LAVA.map().put(BUCKET.get(),
                    AlloyBucketItem.scoopFromCauldron(LAVA_BUCKET, SoundEvents.BUCKET_FILL_LAVA, false));
            CauldronInteraction.POWDER_SNOW.map().put(BUCKET.get(),
                    AlloyBucketItem.scoopFromCauldron(POWDER_SNOW_BUCKET, SoundEvents.BUCKET_FILL_POWDER_SNOW, true));
        });
    }
}
