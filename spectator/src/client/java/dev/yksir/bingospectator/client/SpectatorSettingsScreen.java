package dev.yksir.bingospectator.client;

import dev.yksir.bingospectator.SpectatorDisplay;
import dev.yksir.bingospectator.SpectatorMod;
import dev.yksir.bingospectator.SpectatorSettingsPayload;
import dev.yksir.bingospectator.core.SpectatorMode;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shared by the lobby and Mod Menu. Personal preferences work even on vanilla servers. */
public final class SpectatorSettingsScreen extends SpectatorScreen {
    private static final int BLUE = 0xff8adcf7, MINT = 0xff92ebbf, MUTED = 0xffbdc9d5, RED = 0xffffad98;
    private final Screen parent;
    private final boolean local;
    private final EnumMap<SpectatorMode, Button> modes = new EnumMap<>(SpectatorMode.class);
    private final EnumMap<SpectatorDisplay, Button> displays = new EnumMap<>(SpectatorDisplay.class);
    private SpectatorMode mode;
    private boolean editable, waiting, modeError, displayError;
    private int left, top, span;

    private SpectatorSettingsScreen(Screen parent, boolean local, SpectatorMode mode, boolean editable) {
        super(text("settings.title"));
        this.parent = parent;
        this.local = local;
        this.mode = mode;
        this.editable = editable;
    }

    public static Screen fromModMenu(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() == null && !client.hasSingleplayerServer())
            return new SpectatorSettingsScreen(parent, true, SpectatorMod.localDefault(), true);
        var screen = new SpectatorSettingsScreen(parent, false, null, false);
        if (client.getConnection() != null && ClientPlayNetworking.canSend(SpectatorSettingsPayload.Request.TYPE)) {
            screen.waiting = true;
            ClientPlayNetworking.send(new SpectatorSettingsPayload.Request(null));
        }
        return screen;
    }

    static void receive(Minecraft client, SpectatorSettingsPayload packet) {
        if (client.getConnection() == null) return;
        Screen parent = SpectatorGui.screen(client);
        if (parent instanceof SpectatorSettingsScreen screen && !screen.local) {
            boolean layoutChanged = screen.editable != packet.editable();
            screen.waiting = false;
            screen.mode = packet.mode();
            screen.modeError = packet.failed();
            screen.editable = packet.editable();
            if (layoutChanged) screen.rebuildWidgets();
            else screen.updateLabels();
        } else if (packet.open() && client.player != null) {
            SpectatorGui.show(client, new SpectatorSettingsScreen(parent, false, packet.mode(), packet.editable()));
        }
    }

    private static Component text(String key) { return Component.translatable("bingo_spectator." + key); }
    private static String displayKey(SpectatorDisplay choice) {
        return "display." + choice.name().toLowerCase(Locale.ROOT);
    }
    private static Component choice(String key, boolean selected, int tint) {
        return selected ? Component.literal("✓ ").append(text(key)).withColor(tint & 0xffffff) : text(key);
    }
    private void updateLabels() {
        modes.forEach((option, button) -> {
            SpectatorLabels.set(font, button, choice("settings." + option.id, mode == option, BLUE));
            button.active = editable && !waiting;
        });
        displays.forEach((option, button) -> SpectatorLabels.set(font, button,
                choice(displayKey(option), SpectatorPreferences.display() == option, MINT)));
    }
    private void select(SpectatorMode option) {
        if (!editable || waiting || mode == option) return;
        if (local) {
            if (minecraft.getConnection() != null || minecraft.hasSingleplayerServer()) return;
            try {
                SpectatorMod.localDefault(option);
                mode = option;
                modeError = false;
            } catch (IOException ex) {
                SpectatorClient.LOG.warn("Could not save spectator default", ex);
                modeError = true;
            }
        } else if (minecraft.getConnection() != null && ClientPlayNetworking.canSend(SpectatorSettingsPayload.Request.TYPE)) {
            waiting = true;
            ClientPlayNetworking.send(new SpectatorSettingsPayload.Request(option));
        }
        updateLabels();
    }
    private Button button(int rowY, int column, int columns, String hint, Button.OnPress action) {
        int unit = (span - 16) / columns;
        var button = addRenderableWidget(Button.builder(Component.empty(), action)
                .bounds(left + 10 + column * unit, top + rowY, unit - 4, 20).build());
        button.setTooltip(Tooltip.create(text(hint)));
        return button;
    }
    @Override protected void init() {
        span = Math.min(width - 20, 364);
        left = (width - span) / 2;
        top = (height - 208) / 2;
        modes.clear();
        displays.clear();
        if (editable) {
            for (var option : SpectatorMode.values())
                modes.put(option, button(39, option.ordinal(), 3, "mode." + option.id, b -> select(option)));
        }
        for (var option : SpectatorDisplay.values()) {
            displays.put(option, button(111 + option.ordinal() / 2 * 24, option.ordinal() % 2, 2,
                    "display.hint", b -> {
                        displayError = !SpectatorPreferences.set(option);
                        updateLabels();
                    }));
        }
        updateLabels();
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 90, top + 188, 180, 20).build());
    }
    private void section(GuiGraphicsExtractor g, int y, int h, int color, String name, String scope) {
        int right = left + span;
        g.fill(left, y, right, y + h, 0xd8131d28);
        g.fill(left, y, left + 2, y + h, color);
        g.text(font, text("settings." + name), left + 10, y + 7, color);
        var label = text("settings." + scope);
        g.text(font, label, right - 10 - font.width(label), y + 7, MUTED);
    }
    @Override protected void drawPanel(GuiGraphicsExtractor g) {
        int center = width / 2;
        g.centeredText(font, title, center, top, 0xffffffff);
        section(g, top + 18, 64, BLUE, "policy", local ? "local" : editable ? "server" : "read_only");
        if (!editable) {
            var label = mode == null ? text(waiting ? "settings.loading" : "settings.unsupported")
                    : text("settings." + mode.id);
            g.centeredText(font, label, center, top + 44, BLUE);
        }
        String hint = modeError ? "settings.failed" : waiting && mode != null ? "settings.loading"
                : mode == null ? "settings.personal_only" : "settings.hint." + mode.id;
        g.centeredText(font, SpectatorLabels.fit(font, text(hint), span - 20), center, top + 66, modeError ? RED : MUTED);
        section(g, top + 90, 88, MINT, "display", "personal");
        var description = text(displayError ? "settings.failed" : "settings." + displayKey(SpectatorPreferences.display()));
        g.centeredText(font, SpectatorLabels.fit(font, description, span - 20), center, top + 162, displayError ? RED : MUTED);
    }
    @Override public void onClose() { SpectatorGui.show(minecraft, parent); }
    @Override public boolean isPauseScreen() { return false; }
}
