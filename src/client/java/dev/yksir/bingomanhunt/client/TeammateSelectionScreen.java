package dev.yksir.bingomanhunt.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class TeammateSelectionScreen extends Screen {
    private final Screen parent;
    private int page;
    public TeammateSelectionScreen(Screen parent) { super(Component.translatable("bingo_manhunt.team_tp.select")); this.parent = parent; }
    @Override protected void init() {
        int x = width / 2 - 110, y = 70;
        var view = ManhuntClient.view;
        if (view != null && view.teammates() != null && view.teamTeleport()) {
            int count = view.teammates().size(), capacity = Math.max(1, (height - 150) / 24);
            page = Math.min(page, Math.max(0, (count - 1) / capacity));
            for (var target : view.teammates().subList(Math.min(page * capacity, count), Math.min((page + 1) * capacity, count))) {
                var button = Button.builder(Component.literal(target.name()), b -> {
                    minecraft.gui.setScreen(null);
                    ManhuntClient.send("team_tp", "target", target.id());
                }).bounds(x, y, 220, 20).build();
                button.setTooltip(Tooltip.create(Component.translatable("bingo_manhunt.team_tp.cost")));
                addRenderableWidget(button); y += 24;
            }
            if (page > 0) addRenderableWidget(Button.builder(Component.translatable("bingo_manhunt.previous"), b -> { page--; rebuildWidgets(); }).bounds(x, height - 62, 100, 20).build());
            if ((page + 1) * capacity < count) addRenderableWidget(Button.builder(Component.translatable("bingo_manhunt.next"), b -> { page++; rebuildWidgets(); }).bounds(x + 120, height - 62, 100, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(x, height - 32, 220, 20).build());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.text(minecraft.font, title, (width - minecraft.font.width(title)) / 2, 16, 0xffffffff, true);
        var hint = Component.translatable("bingo_manhunt.team_tp.cost");
        graphics.text(minecraft.font, hint, (width - minecraft.font.width(hint)) / 2, 42, 0xffff5555, true);
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
