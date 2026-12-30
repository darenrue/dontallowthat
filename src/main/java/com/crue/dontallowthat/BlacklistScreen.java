package com.crue.dontallowthat;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

public class BlacklistScreen extends Screen {
    private static final int PAGE_SIZE = 8;

    private final Screen lastScreen;
    private int page;

    public BlacklistScreen(Screen lastScreen) {
        super(Component.literal("ModWatch Blacklist"));
        this.lastScreen = lastScreen;
    }

    @Override
    protected void init() {
        clearWidgets();

        addRenderableWidget(Button.builder(Component.literal("Done"),
                button -> Minecraft.getInstance().setScreen(lastScreen))
                .bounds(width / 2 - 100, height - 28, 200, 20)
                .build());

        List<IModInfo> mods = selectableMods();
        int pageCount = Math.max(1, (mods.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pageCount - 1));

        int from = page * PAGE_SIZE;
        int to = Math.min(mods.size(), from + PAGE_SIZE);
        int y = 42;
        for (int i = from; i < to; i++) {
            IModInfo mod = mods.get(i);
            boolean blacklisted = ModWatchStore.isBlacklisted(mod.getModId());
            Component actionText = Component.literal(blacklisted ? "Remove" : "Add to Blacklist");
            addRenderableWidget(Button.builder(actionText, button -> {
                if (ModWatchStore.isBlacklisted(mod.getModId())) {
                    ModWatchStore.removeFromBlacklist(mod.getModId());
                } else {
                    ModWatchStore.addToBlacklist(mod.getModId(), "Added from ModWatch");
                }
                refreshWidgets();
            }).bounds(width / 2 - 60, y, 160, 20).build());

            y += 24;
        }

        if (pageCount > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"),
                    button -> {
                        page--;
                        refreshWidgets();
                    }).bounds(width / 2 - 100, height - 52, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"),
                    button -> {
                        page++;
                        refreshWidgets();
                    }).bounds(width / 2 + 80, height - 52, 20, 20).build());
        }
    }

    private void refreshWidgets() {
        init();
    }

    private List<IModInfo> selectableMods() {
        List<IModInfo> result = new ArrayList<>();
        ModList modList = ModList.get();
        if (modList == null) {
            return result;
        }
        for (IModInfo mod : modList.getMods()) {
            if (!mod.getModId().equals("minecraft")
                    && !mod.getModId().equals("neoforge")
                    && !mod.getModId().equals(Dontallowthat.MODID)) {
                result.add(mod);
            }
        }
        return result;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);

        List<IModInfo> mods = selectableMods();
        int from = page * PAGE_SIZE;
        int to = Math.min(mods.size(), from + PAGE_SIZE);
        int y = 42;
        for (int i = from; i < to; i++) {
            IModInfo mod = mods.get(i);
            graphics.drawString(font,
                    mod.getDisplayName() + " [" + mod.getModId() + " " + mod.getVersion() + "]",
                    width / 2 - 255,
                    y + 6,
                    0xD0D0D0);
            y += 24;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
