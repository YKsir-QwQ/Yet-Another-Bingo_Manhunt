package dev.yksir.bingomanhunt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class TargetSelectionScreen extends ClientScreen {
    private final Screen parent;
    private int page;
    private java.util.List<dev.yksir.bingomanhunt.ManhuntRuntime.Target> displayedTargets = java.util.List.of();
    public TargetSelectionScreen(Screen parent) {
        super(Component.translatable("bingo_manhunt.select"));
        this.parent = parent;
    }
    @Override protected void init() {
        int x = width / 2 - 110, y = 48;
        var view = ManhuntClient.view;
        if (view != null) {
            var targets = view.targets();
            if (targets == null) targets = java.util.List.of();
            displayedTargets = java.util.List.copyOf(targets);
            int count = targets.size(), capacity = Math.max(1, (height - 120) / 24);
            page = Math.min(page, Math.max(0, (count - 1) / capacity));
            for (var target : targets.subList(Math.min(page * capacity, count), Math.min((page + 1) * capacity, count))) {
                addRenderableWidget(Button.builder(target.online() ? Component.literal(target.name()) : Component.translatable("bingo_manhunt.track.offline", target.name()), b -> {
                    Screens.open(null);
                    ManhuntClient.send("select", "target", target.id());
                }).bounds(x, y, 220, 20).build()); y += 24;
            }
            if (page > 0) addRenderableWidget(Button.builder(Component.translatable("bingo_manhunt.previous"), b -> { page--; rebuildWidgets(); }).bounds(x, height - 62, 100, 20).build());
            if ((page + 1) * capacity < count) addRenderableWidget(Button.builder(Component.translatable("bingo_manhunt.next"), b -> { page++; rebuildWidgets(); }).bounds(x + 120, height - 62, 100, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x, height - 32, 220, 20).build());
    }
    @Override protected void drawHeader(GuiGraphicsExtractor graphics) {
        graphics.centeredText(minecraft.font, title, width / 2, 20, 0xffffffff);
    }
    @Override public void onClose() { Screens.open(parent); }
    @Override public void tick() {
        var view = ManhuntClient.view;
        var targets = view == null ? null : view.targets();
        if (targets != null && !displayedTargets.equals(targets)) rebuildWidgets();
    }
    @Override public boolean isPauseScreen() { return false; }
}
