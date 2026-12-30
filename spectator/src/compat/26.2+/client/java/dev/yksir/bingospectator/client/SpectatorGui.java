package dev.yksir.bingospectator.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.Screen;

public final class SpectatorGui {
    private SpectatorGui() {}
    public static Class<?> hudType() { return Hud.class; }
    public static Screen screen(Minecraft mc) { return mc.gui.screen(); }
    public static void show(Minecraft mc, Screen screen) { mc.gui.setScreen(screen); }
    static net.minecraft.client.Camera camera(Minecraft mc) { return mc.gameRenderer.mainCamera(); }
    static boolean menuActive(Minecraft mc) { return mc.gui.hud.getSpectatorGui().isMenuActive(); }
}
