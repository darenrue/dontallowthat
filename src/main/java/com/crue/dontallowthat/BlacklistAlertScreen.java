package com.crue.dontallowthat;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public class BlacklistAlertScreen extends Screen {
    private final Screen titleScreen;
    private final List<ModWatchStore.Match> matches;
    private int matchIndex;

    public BlacklistAlertScreen(Screen titleScreen, List<ModWatchStore.Match> matches) {
        super(Component.literal("ModWatch incompatible mod alert"));
        this.titleScreen = titleScreen;
        this.matches = List.copyOf(matches);
    }

    @Override
    protected void init() {
        clearWidgets();

        int buttonWidth = Math.min(220, width - 24);
        addRenderableWidget(Button.builder(Component.literal("OK"),
                button -> advance())
                .bounds(width / 2 - buttonWidth / 2, height - 44, buttonWidth, 24)
                .build());
    }

    private void advance() {
        matchIndex++;
        if (matchIndex < matches.size()) {
            Minecraft.getInstance().setScreen(
                    new BlacklistAlertScreen(titleScreen, matches.subList(matchIndex, matches.size())));
        } else {
            Minecraft.getInstance().setScreen(titleScreen);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        if (matches.isEmpty()) {
            return;
        }

        ModWatchStore.Match match = matches.get(0);
        int panelWidth = Math.min(520, width - 32);
        int panelLeft = (width - panelWidth) / 2;
        int panelTop = Math.max(24, height / 2 - 110);
        int panelHeight = 220;

        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xF0202020);
        graphics.drawCenteredString(font,
                Component.literal("We found an incompatible mod"),
                width / 2,
                panelTop + 20,
                0xFF5555);

        String name = match.displayName();
        if (name == null || name.isBlank()) {
            name = match.modId();
        }
        graphics.drawCenteredString(font,
                Component.literal(name),
                width / 2,
                panelTop + 52,
                0xFFFFFF);

        graphics.drawCenteredString(font,
                Component.literal(match.modId() + " " + match.version() + " [" + match.severity() + "]"),
                width / 2,
                panelTop + 72,
                0xA0A0A0);

        String reason = match.reason();
        if (reason == null || reason.isBlank()) {
            reason = "This mod is on the dontallowthat watchlist.";
        }
        int reasonTop = panelTop + 104;
        List<FormattedCharSequence> lines = font.split(Component.literal(reason), panelWidth - 32);
        for (int i = 0; i < lines.size() && i < 5; i++) {
            graphics.drawCenteredString(font,
                    lines.get(i),
                    width / 2,
                    reasonTop + i * 10,
                    0xFFFFFF);
        }

        if (matches.size() > 1) {
            graphics.drawCenteredString(font,
                    Component.literal((matchIndex + 1) + " of " + matches.size()),
                    width / 2,
                    panelTop + panelHeight - 12,
                    0xA0A0A0);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
