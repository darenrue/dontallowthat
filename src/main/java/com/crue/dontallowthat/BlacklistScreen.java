package com.crue.dontallowthat;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import net.neoforged.neoforgespi.language.IModInfo;

public class BlacklistScreen extends Screen {
    private static final int COLLAPSED_CARD_HEIGHT = 112;
    private static final int EXPANDED_CARD_HEIGHT = 190;

    private final Screen lastScreen;
    private final Map<String, ResourceLocation> logoTextures = new HashMap<>();
    private final Map<ResourceLocation, DynamicTexture> logoDynamicTextures = new HashMap<>();
    private EditBox reasonInput;
    private String expandedModId;
    private String optionsModId;
    private double scrollOffset;
    private boolean draggingScrollbar;
    private String draftReason = "";
    private boolean texturesDisposed;
    private final String targetModId;
    private boolean modalMode;

    public BlacklistScreen(Screen lastScreen) {
        super(Component.literal("super specific options"));
        this.lastScreen = lastScreen;
        this.targetModId = null;
        this.modalMode = false;
    }

    public BlacklistScreen(Screen lastScreen, String targetModId) {
        super(Component.literal("super specific options"));
        this.lastScreen = lastScreen;
        this.targetModId = targetModId;
        this.modalMode = true;
        this.expandedModId = targetModId;
        this.draftReason = currentReason(targetModId);
    }

    @Override
    protected void init() {
        clearWidgets();
        int contentLeft = 12;
        int contentWidth = width - 24;

        if (modalMode) {
            int reasonTop = 124;
            int footerTop = height - 46;
            int reasonHeight = Math.max(80, footerTop - reasonTop - 12);
            reasonInput = new EditBox(font, contentLeft + 16, reasonTop + 38,
                    contentWidth - 32, reasonHeight - 50, Component.literal("Reason"));
            reasonInput.setMaxLength(512);
            reasonInput.setHint(Component.literal("reason"));
            reasonInput.setValue(draftReason);
            reasonInput.setResponder(value -> draftReason = value);
            addRenderableWidget(reasonInput);

            int buttonWidth = 140;
            addRenderableWidget(Button.builder(Component.literal("save"),
                    button -> {
                        ModWatchStore.addToBlacklist(targetModId, reasonInput.getValue());
                        Minecraft.getInstance().setScreen(lastScreen);
                    }).bounds(width - 12 - buttonWidth - 148, height - 40, buttonWidth, 24).build());
            addRenderableWidget(Button.builder(Component.literal("cancel"),
                    button -> Minecraft.getInstance().setScreen(lastScreen))
                    .bounds(width - 12 - buttonWidth, height - 40, buttonWidth, 24).build());
            return;
        }

        addRenderableWidget(Button.builder(Component.literal("super specific options"),
                button -> {
                    expandedModId = null;
                    optionsModId = optionsModId == null ? "__open" : null;
                    scrollOffset = 0;
                    refreshOptions();
                }).bounds(contentLeft, 10, contentWidth, 24).build());

        addRenderableWidget(Button.builder(Component.literal("Done"),
                button -> Minecraft.getInstance().setScreen(lastScreen))
                .bounds(contentLeft, height - 34, contentWidth, 24).build());

        refreshReasonInput();
    }

    private void refreshOptions() {
        refreshReasonInput();
    }

    private void refreshReasonInput() {
        if (reasonInput != null) {
            removeWidget(reasonInput);
        }
        if (expandedModId == null) {
            reasonInput = null;
            return;
        }
        int listTop = 48;
        int listBottom = height - 44;
        int cardWidth = width - 48;
        int cardLeft = 16;
        int y = listTop - (int) scrollOffset;
        for (IModInfo mod : selectableMods()) {
            int cardHeight = mod.getModId().equals(expandedModId) ? EXPANDED_CARD_HEIGHT : COLLAPSED_CARD_HEIGHT;
            if (mod.getModId().equals(expandedModId)) {
                int boxLeft = cardLeft + 68;
                int boxWidth = cardWidth - 84;
                int boxTop = y + 82;
                int boxHeight = 52;
                if (boxTop < listBottom && boxTop + boxHeight > listTop) {
                    reasonInput = new EditBox(font, boxLeft, boxTop, boxWidth, boxHeight,
                            Component.literal("Reason"));
                    reasonInput.setMaxLength(512);
                    reasonInput.setHint(Component.literal("reason"));
                    reasonInput.setValue(draftReason);
                    reasonInput.setResponder(value -> draftReason = value);
                    addRenderableWidget(reasonInput);
                }
            }
            y += cardHeight + 8;
        }
    }

    private ModWatchStore.WatchEntry findEntry(String modId) {
        for (ModWatchStore.WatchEntry entry : ModWatchStore.getEntries()) {
            if (entry.modId.equals(modId)) {
                return entry;
            }
        }
        return null;
    }

    private String currentReason(String modId) {
        ModWatchStore.WatchEntry entry = findEntry(modId);
        return entry == null || entry.reason == null ? "" : entry.reason;
    }

    private List<IModInfo> selectableMods() {
        List<IModInfo> result = new ArrayList<>();
        ModList modList = ModList.get();
        if (modList == null) {
            return result;
        }
        for (IModInfo mod : modList.getMods()) {
            String id = mod.getModId();
            if (!id.equals("minecraft") && !id.equals("neoforge") && !id.equals(Dontallowthat.MODID)) {
                result.add(mod);
            }
        }
        return result;
    }

    private int totalListHeight() {
        int height = 0;
        for (IModInfo mod : selectableMods()) {
            height += (mod.getModId().equals(expandedModId) ? EXPANDED_CARD_HEIGHT : COLLAPSED_CARD_HEIGHT) + 8;
        }
        return height;
    }

    private double maxScroll() {
        int listHeight = height - 44 - 48;
        return Math.max(0, totalListHeight() - listHeight);
    }

    private void clampScroll() {
        scrollOffset = Math.max(0, Math.min(maxScroll(), scrollOffset));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        if (modalMode) {
            renderModal(graphics);
            return;
        }

        int listLeft = 12;
        int listRight = width - 12;
        int listTop = 48;
        int listBottom = height - 44;
        graphics.enableScissor(listLeft, listTop, listRight, listBottom);

        int cardLeft = 16;
        int cardWidth = width - 32;
        int y = listTop - (int) scrollOffset;

        List<IModInfo> mods = selectableMods();
        for (IModInfo mod : mods) {
            boolean expanded = mod.getModId().equals(expandedModId);
            int cardHeight = expanded ? EXPANDED_CARD_HEIGHT : COLLAPSED_CARD_HEIGHT;

            graphics.fill(cardLeft, y, cardLeft + cardWidth, y + cardHeight, 0xCC303030);
            graphics.fill(cardLeft, y, cardLeft + cardWidth, y + 1, 0xFF505050);

            if (expanded) {
                renderLogo(graphics, mod, cardLeft + 8, y + 8, 48);
                graphics.drawString(font, mod.getDisplayName(), cardLeft + 64, y + 10, 0xFFFFFF);
                renderDescription(graphics, mod, cardLeft + 64, y + 26, cardWidth - 80);

                graphics.fill(cardLeft + 68, y + 82, cardLeft + cardWidth - 16, y + 178, 0xFF4A4A4A);
                graphics.drawString(font, Component.literal("reason"), cardLeft + 76, y + 66, 0xFFFFFF);

                int saveWidth = 78;
                int cancelWidth = 78;
                int buttonTop = y + 150;
                drawButton(graphics, cardLeft + cardWidth - cancelWidth - saveWidth - 24, buttonTop,
                        saveWidth, 20, "save", mouseX, mouseY);
                drawButton(graphics, cardLeft + cardWidth - cancelWidth - 16, buttonTop,
                        cancelWidth, 20, "cancel", mouseX, mouseY);
            } else {
                renderLogo(graphics, mod, cardLeft + 8, y + 8, 96);
                int textLeft = cardLeft + 112;
                int textWidth = cardWidth - 128;
                graphics.drawString(font, mod.getDisplayName(), textLeft, y + 14, 0xFFFFFF);
                renderDescription(graphics, mod, textLeft, y + 34, textWidth);
                drawButton(graphics, textLeft, y + 70, Math.min(220, textWidth), 28,
                        ModWatchStore.isBlacklisted(mod.getModId()) ? "disable? remove" : "disable?",
                        mouseX, mouseY);
            }
            y += cardHeight + 8;
        }

        graphics.disableScissor();

        if (maxScroll() > 0) {
            int trackTop = listTop;
            int trackHeight = listBottom - listTop;
            int thumbHeight = Math.max(24, (int) ((double) trackHeight * trackHeight / (trackHeight + maxScroll())));
            int thumbTop = trackTop + (int) ((trackHeight - thumbHeight) * (scrollOffset / maxScroll()));
            graphics.fill(listRight - 6, trackTop, listRight - 1, listBottom, 0xFF202020);
            graphics.fill(listRight - 6, thumbTop, listRight - 1, thumbTop + thumbHeight, 0xFF9A9A9A);
        }

        if ("__open".equals(optionsModId)) {
            renderOptionsOverlay(graphics, mouseX, mouseY);
        }
    }

    private void renderDescription(GuiGraphics graphics, IModInfo mod, int x, int y, int width) {
        String description = mod.getDescription();
        if (description == null || description.isBlank()) {
            description = mod.getModId() + " " + mod.getVersion();
        }
        String clipped = font.plainSubstrByWidth(description, width);
        graphics.drawString(font, clipped, x, y, 0xD0D0D0);
    }

    private void renderModal(GuiGraphics graphics) {
        IModInfo mod = findMod(targetModId);
        if (mod == null) {
            graphics.drawCenteredString(font, Component.literal("Selected mod not found"),
                    width / 2, 30, 0xFF5555);
            return;
        }

        int left = 12;
        int cardTop = 12;
        int cardWidth = width - 24;
        int cardHeight = 100;
        graphics.fill(left, cardTop, left + cardWidth, cardTop + cardHeight, 0xF0404040);

        renderLogo(graphics, mod, left + 12, cardTop + 12, 72);
        int textLeft = left + 96;
        int textWidth = cardWidth - 108;
        graphics.drawString(font, mod.getDisplayName(), textLeft, cardTop + 18, 0xFFFFFF);
        renderDescription(graphics, mod, textLeft, cardTop + 38, textWidth);

        int reasonTop = 124;
        int reasonHeight = Math.max(80, height - 46 - reasonTop - 12);
        graphics.fill(left, reasonTop, left + cardWidth, reasonTop + reasonHeight, 0xF0404040);
        graphics.drawString(font, Component.literal("reason"), left + 16, reasonTop + 12, 0xFFFFFF);
    }

    private IModInfo findMod(String modId) {
        for (IModInfo mod : selectableMods()) {
            if (mod.getModId().equals(modId)) {
                return mod;
            }
        }
        ModList modList = ModList.get();
        if (modList != null) {
            for (IModInfo mod : modList.getMods()) {
                if (mod.getModId().equals(modId)) {
                    return mod;
                }
            }
        }
        return null;
    }

    private void renderOptionsOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = 12;
        int top = 38;
        int boxWidth = width - 24;
        int boxHeight = Math.min(220, height - 86);
        graphics.fill(left, top, left + boxWidth, top + boxHeight, 0xF0202020);
        graphics.drawString(font, "Loaded mods", left + 8, top + 8, 0xFFFFFF);

        List<IModInfo> mods = selectableMods();
        int y = top + 30;
        for (int i = 0; i < mods.size() && y + 20 < top + boxHeight - 8; i++) {
            IModInfo mod = mods.get(i);
            drawButton(graphics, left + 8, y, boxWidth - 16, 20,
                    mod.getDisplayName() + "  [" + mod.getModId() + "]",
                    mouseX, mouseY);
            y += 24;
        }
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int width, int height,
                            String text, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        graphics.fill(x, y, x + width, y + height, hovered ? 0xFF777777 : 0xFF555555);
        graphics.drawCenteredString(font, Component.literal(font.plainSubstrByWidth(text, Math.max(1, width - 8))),
                x + width / 2, y + (height - 8) / 2, 0xFFFFFF);
    }

    private void renderLogo(GuiGraphics graphics, IModInfo mod, int x, int y, int size) {
        ResourceLocation texture = logoTextures.get(mod.getModId());
        if (texture != null) {
            graphics.blit(texture, x, y, 0, 0, size, size, size, size);
            return;
        }
        graphics.fill(x, y, x + size, y + size, 0xFF777777);
        String monogram = mod.getDisplayName();
        if (monogram == null || monogram.isBlank()) {
            monogram = mod.getModId();
        }
        monogram = monogram.substring(0, 1).toUpperCase();
        graphics.drawCenteredString(font, Component.literal(monogram),
                x + size / 2, y + size / 2 - 4, 0xFFFFFF);
        loadLogo(mod);
    }

    private void loadLogo(IModInfo mod) {
        if (logoTextures.containsKey(mod.getModId())) {
            return;
        }
        Optional<String> logoFile = mod.getLogoFile();
        if (logoFile.isEmpty()) {
            logoTextures.put(mod.getModId(), null);
            return;
        }
        try {
            var resourcePack = ResourcePackLoader.getPackFor(mod.getModId())
                    .orElse(null);
            if (resourcePack == null) {
                logoTextures.put(mod.getModId(), null);
                return;
            }
            try (PackResources packResources = resourcePack.openPrimary(new PackLocationInfo(
                    "mod/" + mod.getModId(), Component.empty(), PackSource.BUILT_IN, Optional.empty()))) {
                IoSupplier<InputStream> logoResource = packResources.getRootResource(
                        logoFile.get().split("[/\\\\]"));
                if (logoResource == null) {
                    logoTextures.put(mod.getModId(), null);
                    return;
                }
                NativeImage logo;
                try (InputStream input = logoResource.get()) {
                    logo = NativeImage.read(input);
                }

                TextureManager textureManager = Minecraft.getInstance().getTextureManager();
                String path = mod.getModId().replace('.', '_');
                ResourceLocation location = ResourceLocation.fromNamespaceAndPath(Dontallowthat.MODID,
                        "modlogo/" + path);
                DynamicTexture texture = new DynamicTexture(logo);
                textureManager.register(location, texture);
                logoTextures.put(mod.getModId(), location);
                logoDynamicTextures.put(location, texture);
            }
        } catch (IOException | IllegalArgumentException exception) {
            logoTextures.put(mod.getModId(), null);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (modalMode) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        if (mouseY >= 48 && mouseY < height - 44) {
            scrollOffset -= verticalAmount * 24;
            clampScroll();
            refreshReasonInput();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (modalMode) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 0) {
            int listTop = 48;
            int listBottom = height - 44;
            int listRight = width - 12;

            if ("__open".equals(optionsModId)) {
                int left = 12;
                int top = 38;
                int boxWidth = width - 24;
                int boxHeight = Math.min(220, height - 86);
                int optionY = top + 30;
                for (IModInfo mod : selectableMods()) {
                    if (mouseX >= left + 8 && mouseX < left + boxWidth - 8
                            && mouseY >= optionY && mouseY < optionY + 20) {
                        expandedModId = mod.getModId();
                        draftReason = currentReason(mod.getModId());
                        optionsModId = null;
                        refreshReasonInput();
                        return true;
                    }
                    optionY += 24;
                    if (optionY + 20 >= top + boxHeight - 8) {
                        break;
                    }
                }
                if (mouseX >= left && mouseX < left + boxWidth
                        && mouseY >= top && mouseY < top + boxHeight) {
                    return true;
                }
            }

            if (maxScroll() > 0
                    && mouseX >= listRight - 6 && mouseX < listRight - 1
                    && mouseY >= listTop && mouseY < listBottom) {
                draggingScrollbar = true;
                setScrollFromScrollbarMouse(mouseY);
                return true;
            }

            int cardLeft = 16;
            int cardWidth = width - 32;
            int y = listTop - (int) scrollOffset;

            for (IModInfo mod : selectableMods()) {
                boolean expanded = mod.getModId().equals(expandedModId);
                int cardHeight = expanded ? EXPANDED_CARD_HEIGHT : COLLAPSED_CARD_HEIGHT;

                if (mouseY >= y && mouseY < y + cardHeight) {
                    if (expanded) {
                        int saveWidth = 78;
                        int cancelWidth = 78;
                        int buttonTop = y + 150;
                        int saveLeft = cardLeft + cardWidth - cancelWidth - saveWidth - 24;
                        int cancelLeft = cardLeft + cardWidth - cancelWidth - 16;
                        if (mouseX >= saveLeft && mouseX < saveLeft + saveWidth
                                && mouseY >= buttonTop && mouseY < buttonTop + 20) {
                            String reason = reasonInput == null ? draftReason : reasonInput.getValue();
                            ModWatchStore.addToBlacklist(mod.getModId(), reason);
                            draftReason = "";
                            expandedModId = null;
                            refreshReasonInput();
                            return true;
                        }
                        if (mouseX >= cancelLeft && mouseX < cancelLeft + cancelWidth
                                && mouseY >= buttonTop && mouseY < buttonTop + 20) {
                            draftReason = "";
                            expandedModId = null;
                            refreshReasonInput();
                            return true;
                        }
                    } else {
                        int textLeft = cardLeft + 112;
                        int textWidth = cardWidth - 128;
                        int actionTop = y + 70;
                        if (mouseX >= textLeft && mouseX < textLeft + Math.min(220, textWidth)
                                && mouseY >= actionTop && mouseY < actionTop + 28) {
                            if (ModWatchStore.isBlacklisted(mod.getModId())) {
                                ModWatchStore.removeFromBlacklist(mod.getModId());
                            } else {
                                expandedModId = mod.getModId();
                                draftReason = currentReason(mod.getModId());
                                scrollOffset = Math.max(0, y - listTop);
                                clampScroll();
                                refreshReasonInput();
                            }
                            return true;
                        }
                    }
                }
                y += cardHeight + 8;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void refreshWidgets() {
        init();
    }

    private void setScrollFromScrollbarMouse(double mouseY) {
        int trackTop = 48;
        int trackBottom = height - 44;
        int trackHeight = trackBottom - trackTop;
        int thumbHeight = Math.max(24, (int) ((double) trackHeight * trackHeight / (trackHeight + maxScroll())));
        int available = trackHeight - thumbHeight;
        if (available <= 0) {
            scrollOffset = 0;
            return;
        }
        scrollOffset = Math.max(0, Math.min(maxScroll(),
                ((mouseY - trackTop - thumbHeight / 2.0) / available) * maxScroll()));
        clampScroll();
        refreshReasonInput();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (draggingScrollbar && button == 0) {
            setScrollFromScrollbarMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            draggingScrollbar = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void removed() {
        super.removed();
        if (texturesDisposed) {
            return;
        }
        texturesDisposed = true;
        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        for (Map.Entry<ResourceLocation, DynamicTexture> entry : logoDynamicTextures.entrySet()) {
            textureManager.release(entry.getKey());
            entry.getValue().close();
        }
        logoDynamicTextures.clear();
        logoTextures.clear();
    }

    @Override
    public void onClose() {
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
