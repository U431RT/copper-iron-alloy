package com.copperironalloy;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * 材料替代：按配置把「数据包」挂上去，往通用材料标签里塞我们的锭。
 *
 * <p>为什么必须这么做：NeoForge 21.1 的 <b>标签文件不支持 {@code neoforge:conditions}</b>
 * （条件只对配方 / 战利品表 / 进度 / 注册表数据生效），所以没法用带条件的标签 JSON 来开关，
 * 只能用「按配置决定挂不挂这个数据包」的方式实现。</p>
 *
 * <p>包内只有几个标签文件，随 jar 一起发：</p>
 * <ul>
 *   <li>{@code packs/copper_alloy} → {@code c:ingots/brass}、{@code c:ingots/bronze}</li>
 *   <li>{@code packs/iron} → {@code c:ingots/iron}</li>
 *   <li>{@code packs/steel} → {@code c:ingots/steel}</li>
 *   <li>{@code packs/gold} → {@code c:ingots/gold}</li>
 * </ul>
 */
@EventBusSubscriber(modid = CopperIronAlloy.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class OptionalTags {

    private OptionalTags() {
    }

    @SubscribeEvent
    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        if (read(CopperIronAlloyConfig.ALLOY_AS_COPPER_ALLOY, true)) {
            add(event, "packs/copper_alloy", "铁铜合金 → 铜合金（黄铜/青铜）");
        }
        if (read(CopperIronAlloyConfig.ALLOY_AS_IRON, false)) {
            add(event, "packs/iron", "铁铜合金 → 铁");
        }
        if (read(CopperIronAlloyConfig.STEEL_GOLD_AS_STEEL, true)) {
            add(event, "packs/steel", "钢金合金 → 钢");
        }
        if (read(CopperIronAlloyConfig.STEEL_GOLD_AS_GOLD, false)) {
            add(event, "packs/gold", "钢金合金 → 金");
        }
    }

    private static void add(AddPackFindersEvent event, String path, String title) {
        event.addPackFinders(
                ResourceLocation.fromNamespaceAndPath(CopperIronAlloy.MODID, path),
                PackType.SERVER_DATA,
                Component.literal(title),
                PackSource.BUILT_IN,
                false,
                Pack.Position.BOTTOM);
    }

    /** 配置还没加载时回退到默认值，避免事件阶段炸掉。 */
    private static boolean read(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value.getAsBoolean();
        } catch (Throwable ignored) {
            return fallback;
        }
    }
}
