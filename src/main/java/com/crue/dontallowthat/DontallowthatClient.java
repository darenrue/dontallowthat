package com.crue.dontallowthat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import java.lang.reflect.Field;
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
import net.neoforged.neoforge.client.gui.ModListScreen;
import net.neoforged.neoforge.client.gui.widget.ModListWidget;
import net.neoforged.neoforgespi.language.IModInfo;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Dontallowthat.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = Dontallowthat.MODID, value = Dist.CLIENT)
public class DontallowthatClient {
    private static boolean notificationsShown;
    private static boolean initialAlertShown;
    private static Button modListBlockButton;
    private static ModListScreen blockButtonScreen;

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

        if (!notificationsShown) {
            showMatchNotifications();
        }
    }

    @SubscribeEvent
    static void onModListScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ModListScreen modListScreen)) {
            return;
        }

        Button doneButton = getDoneButton(modListScreen);
        int buttonWidth = 150;
        int buttonHeight = 20;
        int buttonX;
        int buttonY;
        if (doneButton != null) {
            buttonX = doneButton.getX() - buttonWidth - 6;
            buttonY = doneButton.getY();
        } else {
            buttonX = modListScreen.width - buttonWidth - 206;
            buttonY = modListScreen.height - 26;
        }
        buttonX = Math.max(6, buttonX);

        modListBlockButton = Button.builder(
                Component.literal("block mod for further use"),
                button -> openSelectedMod(modListScreen))
                .bounds(buttonX, buttonY, buttonWidth, buttonHeight)
                .build();
        modListBlockButton.active = getSelectedModId(modListScreen) != null;
        blockButtonScreen = modListScreen;
        event.addListener(modListBlockButton);
    }

    @SubscribeEvent
    static void onModListScreenRender(ScreenEvent.Render.Post event) {
        if (modListBlockButton == null
                || !(event.getScreen() instanceof ModListScreen modListScreen)
                || modListBlockButtonScreen() != modListScreen) {
            return;
        }

        String modId = getSelectedModId(modListScreen);
        boolean selectable = modId != null
                && !modId.equals("minecraft")
                && !modId.equals("neoforge")
                && !modId.equals(Dontallowthat.MODID);
        modListBlockButton.active = selectable;

        if (selectable && ModWatchStore.isBlacklisted(modId)) {
            modListBlockButton.setMessage(Component.literal("unblock mod"));
        } else if (selectable) {
            modListBlockButton.setMessage(Component.literal("block mod for further use"));
        } else {
            modListBlockButton.setMessage(Component.literal("block mod for further use"));
        }
    }

    private static ModListScreen modListBlockButtonScreen() {
        return blockButtonScreen;
    }

    private static Button getDoneButton(ModListScreen screen) {
        try {
            Field field = ModListScreen.class.getDeclaredField("doneButton");
            field.setAccessible(true);
            return (Button) field.get(screen);
        } catch (ReflectiveOperationException exception) {
            Dontallowthat.LOGGER.debug("Could not access ModListScreen.doneButton", exception);
            return null;
        }
    }

    private static String getSelectedModId(ModListScreen screen) {
        try {
            Field field = ModListScreen.class.getDeclaredField("selected");
            field.setAccessible(true);
            Object entry = field.get(screen);
            if (entry instanceof ModListWidget.ModEntry modEntry) {
                IModInfo modInfo = modEntry.getInfo();
                return modInfo.getModId();
            }
        } catch (ReflectiveOperationException exception) {
            Dontallowthat.LOGGER.debug("Could not access ModListScreen.selected", exception);
        }
        return null;
    }

    private static void openSelectedMod(ModListScreen screen) {
        String modId = getSelectedModId(screen);
        if (modId == null
                || modId.equals("minecraft")
                || modId.equals("neoforge")
                || modId.equals(Dontallowthat.MODID)) {
            return;
        }
        Minecraft.getInstance().setScreen(new BlacklistScreen(screen, modId));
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
