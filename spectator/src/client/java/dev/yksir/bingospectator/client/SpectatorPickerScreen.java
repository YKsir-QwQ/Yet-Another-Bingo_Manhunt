package dev.yksir.bingospectator.client;

import dev.yksir.bingospectator.SpectatorDisplay;
import dev.yksir.bingospectator.SpectatorStatePayload;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** Displays only server-approved targets. Paging keeps long rosters usable at minimum GUI size. */
final class SpectatorPickerScreen extends SpectatorScreen {
    private SpectatorStatePayload shown;
    private int page, rows, top;
    private Button backpack;
    SpectatorPickerScreen() { super(text("picker")); }
    private static Component text(String key, Object... args) {
        return Component.translatable("bingo_spectator." + key, args);
    }
    private static Component displayName() {
        return text("display", text("display." + SpectatorPreferences.display().name().toLowerCase(Locale.ROOT)));
    }
    private Button button(Component title, int x, int y, int w, Button.OnPress action) {
        var button = addRenderableWidget(Button.builder(title, action).bounds(x, y, w, 20).build());
        SpectatorLabels.set(font, button, title);
        if (button.getMessage() != title) button.setTooltip(Tooltip.create(title));
        return button;
    }
    @Override protected void init() {
        shown = SpectatorClient.view;
        rows = Math.clamp((height - 132) / 23, 1, 8);
        top = (height - (rows * 23 + 118)) / 2;
        int center = width / 2, firstY = top + 33;
        int perPage = rows * 2;
        int last = Math.max(0, (shown.targets().size() - 1) / perPage);
        page = Math.min(page, last);
        for (int i = 0; i < perPage && page * perPage + i < shown.targets().size(); i++) {
            var target = shown.targets().get(page * perPage + i);
            boolean following = target.id().equals(shown.camera());
            var label = Component.literal((following ? "▶ " : "") + target.name());
            if (following) label.withColor(0x9cebb6);
            button(label, center - 142 + (i % 2) * 144, firstY + (i / 2) * 23, 140,
                    b -> { SpectatorClient.watch(target.id()); onClose(); });
        }
        int y = firstY + rows * 23 + 3;
        if (last > 0) {
            button(Component.literal("◀"), center - 142, y, 32, b -> { page--; rebuildWidgets(); }).active = page > 0;
            button(Component.literal("▶"), center + 110, y, 32, b -> { page++; rebuildWidgets(); }).active = page < last;
        }
        button(displayName(), center - 106, y, 212, b -> {
            var next = SpectatorDisplay.of((SpectatorPreferences.display().ordinal() + 1) % SpectatorDisplay.values().length);
            SpectatorPreferences.set(next);
            SpectatorLabels.set(font, b, displayName());
        }).setTooltip(Tooltip.create(text("display.hint")));
        backpack = button(text("spectator_backpack"), center - 142, y + 25, 140,
                b -> { if (SpectatorInventoryView.backpack()) SpectatorGui.show(minecraft, new SpectatorBackpackScreen(this)); });
        backpack.active = SpectatorInventoryView.backpack();
        backpack.setTooltip(Tooltip.create(text("backpack.hint")));
        button(text("detach"), center + 2, y + 25, 140, b -> { SpectatorClient.watch(null); onClose(); })
                .active = !SpectatorClient.mode().locked() && shown.camera() != null;
        button(Component.translatable("gui.done"), center - 106, y + 50, 212, b -> onClose());
    }
    @Override protected void drawOverlay(GuiGraphicsExtractor graphics, int mx, int my) {
        int center = width / 2;
        graphics.centeredText(font, title, center, top, 0xffffffff);
        graphics.centeredText(font, text("mode." + shown.mode()), center, top + 14, 0xff9ed8f0);
        if (shown.targets().isEmpty()) graphics.centeredText(font, text("empty"), center, top + 29 + rows * 11, 0xffaaaaaa);
        if (shown.targets().size() > rows * 2) {
            int total = (shown.targets().size() - 1) / (rows * 2) + 1;
            graphics.centeredText(font, (page + 1) + " / " + total, center, top + 112 + rows * 23, 0xffaaaaaa);
        }
    }
    @Override public void tick() {
        if (!SpectatorClient.active()) { onClose(); return; }
        if (!shown.equals(SpectatorClient.view)) rebuildWidgets();
        backpack.active = SpectatorInventoryView.backpack();
    }
    @Override public boolean isPauseScreen() { return false; }
}
