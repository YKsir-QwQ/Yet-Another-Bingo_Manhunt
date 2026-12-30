package dev.yksir.bingomanhunt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class Screens {
    private Screens() {}
    static Screen current() { return Minecraft.getInstance().gui.screen(); }
    static void open(Screen screen) { Minecraft.getInstance().gui.setScreen(screen); }
}
