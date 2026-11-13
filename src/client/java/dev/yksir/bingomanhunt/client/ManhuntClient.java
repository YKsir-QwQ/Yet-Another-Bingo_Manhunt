package dev.yksir.bingomanhunt.client;

import com.google.gson.*;
import dev.yksir.bingomanhunt.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import java.util.*;

public final class ManhuntClient implements ClientModInitializer {
    public static Object worldService;
    public static ManhuntRuntime.View view;
    private static final Gson GSON = new Gson();
    @Override public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("bingo_manhunt", "tracking"), (graphics, delta) -> {
            if (view == null || !view.enabled() || !view.showTrackingBar() || !view.phase().equals("PLAYING")) return;
            var client = Minecraft.getInstance();
            String text = view.role().equals("hunter") ? "追踪：" + view.tracking() : view.role().equals("eliminated") ? "你已被淘汰 · 旁观中" : "猎物 · 完成 Bingo 即可获胜";
            graphics.text(client.font, Component.literal(text), (client.getWindow().getGuiScaledWidth() - client.font.width(text)) / 2,
                    client.getWindow().getGuiScaledHeight() - 64, 0xffffd966, true);
        });
        ClientPlayNetworking.registerGlobalReceiver(ManhuntPayload.TYPE, (packet, context) -> context.client().execute(() -> {
            var previous = view;
            view = GSON.fromJson(packet.json(), ManhuntRuntime.View.class);
            if (!view.enabled()) return;
            if (view.openSelector()) context.client().gui.setScreen(new ManhuntScreen(context.client().gui.screen(), true));
            else if (view.phase().equals("PREGAME") && (previous == null || !previous.enabled() || !previous.phase().equals("PREGAME"))
                    && context.client().gui.screen() == null) context.client().gui.setScreen(new ManhuntScreen(null, false));
        }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> view = null);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof TitleScreen) {
                ManhuntRuntime.nextLobby = false; // Cancelled creation cannot accidentally mark a later world.
                Screens.getWidgets(screen).add(Button.builder(Component.translatable("bingo_manhunt.title"), button -> {
                    if (worldService == null) return;
                    ManhuntRuntime.nextLobby = true;
                    BingoAccess.call(worldService, "createBingoWorld");
                }).bounds(96, height - 70, 112, 20).build());
            }
            if (screen instanceof PauseScreen && view != null && view.enabled() && view.phase().equals("PREGAME"))
                Screens.getWidgets(screen).add(Button.builder(Component.translatable("bingo_manhunt.lobby"), button ->
                        client.gui.setScreen(new ManhuntScreen(screen, false))).bounds(10, 10, 150, 20).build());
        });
    }
    public static void send(String action, String key, String value) {
        JsonObject request = new JsonObject(); request.addProperty("action", action); request.addProperty(key, value);
        ClientPlayNetworking.send(new ManhuntPayload(GSON.toJson(request)));
    }
    public static void command(String command) {
        var connection = Minecraft.getInstance().getConnection(); if (connection != null) connection.sendCommand(command);
    }
    /** Appends to Bingo's own info panel; the target distance follows the existing layout settings. */
    public static List<Object> info(List<?> original) {
        var result = new ArrayList<Object>(original);
        if (view == null || !view.enabled() || !view.showTrackingBar() || view.tracking().isEmpty()) return result;
        result.add(BingoAccess.construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class}, Component.literal("追踪：" + view.tracking())));
        return result;
    }
    public static void seals(Object service, Object card) {
        if (view == null || !view.enabled() || !view.phase().equals("PLAYING")) return;
        Object key = BingoAccess.call(card, "getTeamKey");
        if (key == null || !BingoAccess.call(key, "getId").equals(BingoBridge.PREY)) return;
        for (int i = 0; i < 25; i++) if (view.seals()[i] > 0) {
            int x = 12 + (i % 5) * 20, y = 22 + (i / 5) * 20;
            BingoAccess.call(service, "overlayFill", x, y, x + 18, y + 18, 0xb0_991111);
            var text = BingoAccess.construct("me.jfenn.bingo.impl.TextImpl", new Class<?>[]{MutableComponent.class}, Component.literal(Long.toString(view.seals()[i])));
            BingoAccess.call(service, "drawText", text, x, y + 5, 0xffffeeee, true);
        }
    }
}
