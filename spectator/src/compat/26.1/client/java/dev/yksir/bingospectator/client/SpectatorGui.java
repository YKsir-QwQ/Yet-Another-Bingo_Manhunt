package dev.yksir.bingospectator.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;

public final class SpectatorGui {
    private SpectatorGui() {}
    public static Class<?> hudType() { return Gui.class; }
    public static Screen screen(Minecraft mc) { return mc.screen; }
    public static void show(Minecraft mc, Screen screen) { mc.setScreen(screen); }
    static net.minecraft.client.Camera camera(Minecraft mc) { return mc.gameRenderer.getMainCamera(); }
    static boolean menuActive(Minecraft mc) { return mc.gui.getSpectatorGui().isMenuActive(); }
}
