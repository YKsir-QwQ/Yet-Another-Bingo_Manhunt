package dev.yksir.bingomanhunt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class TargetSelectionScreen extends Screen {
    private final Screen parent;
    private int page;
    private final boolean spectator;
    private java.util.List<dev.yksir.bingomanhunt.ManhuntRuntime.Target> displayedTargets = java.util.List.of();
    public TargetSelectionScreen(Screen parent) { this(parent, false); }
    public TargetSelectionScreen(Screen parent, boolean spectator) { super(Component.translatable(spectator ? "bingo_manhunt.spectate.select" : "bingo_manhunt.select")); this.parent = parent; this.spectator = spectator; }
    @Override protected void init() {
        int x = width / 2 - 110, y = 48;
        var view = ManhuntClient.view;
        if (view != null) {
            var targets = spectator ? view.spectatorTargets() : view.targets();
            if (targets == null) targets = java.util.List.of();
            displayedTargets = java.util.List.copyOf(targets);
            int count = targets.size(), capacity = Math.max(1, (height - 120) / 24);
            page = Math.min(page, Math.max(0, (count - 1) / capacity));
            for (var target : targets.subList(Math.min(page * capacity, count), Math.min((page + 1) * capacity, count))) {
                addRenderableWidget(Button.builder(Component.literal(target.name() + (target.online() ? "" : " · 离线")), b -> {
                    if (spectator && ManhuntClient.view != null && ManhuntClient.view.attachSpectating()) minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                    minecraft.gui.setScreen(null);
                    ManhuntClient.send(spectator ? "spectate" : "select", "target", target.id());
                }).bounds(x, y, 220, 20).build()); y += 24;
            }
            if (page > 0) addRenderableWidget(Button.builder(Component.translatable("bingo_manhunt.previous"), b -> { page--; rebuildWidgets(); }).bounds(x, height - 62, 100, 20).build());
            if ((page + 1) * capacity < count) addRenderableWidget(Button.builder(Component.translatable("bingo_manhunt.next"), b -> { page++; rebuildWidgets(); }).bounds(x + 120, height - 62, 100, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x, height - 32, 220, 20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.text(minecraft.font, title, (width - minecraft.font.width(title)) / 2, 20, 0xffffffff, true);
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public void tick() {
        var view = ManhuntClient.view;
        var targets = view == null ? null : spectator ? view.spectatorTargets() : view.targets();
        if (targets != null && !displayedTargets.equals(targets)) rebuildWidgets();
    }
    @Override public boolean isPauseScreen() { return false; }
}
