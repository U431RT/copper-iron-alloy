package com.copperironalloy;

import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Use the same menu rules on both sides, including zero-cost rename pickup. */
@EventBusSubscriber(modid = CopperIronAlloy.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientMenus {
    private ClientMenus() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(CopperIronAlloy.STEEL_GOLD_ANVIL_MENU.get(), AnvilScreen::new);
    }
}
