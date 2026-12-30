package com.crue.dontallowthat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Dontallowthat.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = Dontallowthat.MODID, value = Dist.CLIENT)
public class DontallowthatClient {
    private static boolean notificationsShown;
    private static boolean initialAlertShown;

    public DontallowthatClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        Dontallowthat.LOGGER.info("ModWatch client setup for {}", Minecraft.getInstance().getUser().getName());
    }

    @SubscribeEvent
    static void onTitleScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen titleScreen)) {
            return;
        }

        Button modWatchButton = Button.builder(
                Component.literal("ModWatch"),
                button -> Minecraft.getInstance().setScreen(new BlacklistScreen(titleScreen)))
                .bounds(4, 4, 82, 20)
                .build();
        event.addListener(modWatchButton);

        if (!notificationsShown) {
            showMatchNotifications();
        }
    }

    @SubscribeEvent
    static void onScreenOpening(ScreenEvent.Opening event) {
        if (initialAlertShown
                || !(event.getNewScreen() instanceof TitleScreen titleScreen)
                || ModWatchStore.getMatches().isEmpty()) {
            return;
        }

        initialAlertShown = true;
        event.setNewScreen(new BlacklistAlertScreen(titleScreen, ModWatchStore.getMatches()));
    }

    @SubscribeEvent
    static void onClientJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        showMatchNotifications();
    }

    private static void showMatchNotifications() {
        if (notificationsShown) {
            return;
        }
        notificationsShown = true;
        for (ModWatchStore.Match match : ModWatchStore.getMatches()) {
            Component title = Component.literal("We found an incompatible mod: " + match.displayName());
            Component reason = Component.literal(match.reason());
            SystemToast.addOrUpdate(
                    Minecraft.getInstance().getToasts(),
                    SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    title,
                    reason);
        }
    }
}
