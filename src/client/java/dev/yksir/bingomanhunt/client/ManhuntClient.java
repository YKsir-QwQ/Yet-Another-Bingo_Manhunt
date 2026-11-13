package dev.yksir.bingomanhunt.client;

import com.google.gson.*;
import dev.yksir.bingomanhunt.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import java.util.*;

public final class ManhuntClient implements ClientModInitializer {
    public static ManhuntRuntime.View view;
    private static final Gson GSON = new Gson();
    private static final Map<String, String> pendingSettings = new LinkedHashMap<>();
    @Override public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("bingo_manhunt", "tracking"), (graphics, delta) -> {
            if (view == null || !view.enabled() || !view.showTrackingBar() || !view.phase().equals("PLAYING")) return;
            var client = Minecraft.getInstance();
            String text = view.role().equals("hunter") ? "追踪：" + view.tracking() : view.role().equals("eliminated") ? "你已被淘汰 · 旁观中" : "猎物 · 完成 Bingo 即可获胜";
            graphics.text(client.font, Component.literal(text), (client.getWindow().getGuiScaledWidth() - client.font.width(text)) / 2,
                    client.getWindow().getGuiScaledHeight() - 64, 0xffffd966, true);
        });
        ClientPlayNetworking.registerGlobalReceiver(ManhuntPayload.TYPE, (packet, context) -> context.client().execute(() -> {
            view = GSON.fromJson(packet.json(), ManhuntRuntime.View.class);
            if (hasYacl()) ManhuntYaclConfig.onServerState();
            if (view.openSelector()) context.client().gui.setScreen(new TargetSelectionScreen(context.client().gui.screen()));
            else if (view.openOptions()) {
                try { context.client().gui.setScreen(openConfig(context.client().gui.screen(), view.configTab())); }
                catch (RuntimeException e) {
                    ManhuntMod.LOG.error("Could not open the Bingo Manhunt config tab", e);
                    if (context.client().player != null) context.client().player.sendSystemMessage(
                            Component.literal("无法打开猎人配置：" + e.getMessage()));
                }
            }
        }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { view = null; pendingSettings.clear(); });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (hasYacl()) ManhuntYaclConfig.focusIfRequested(client.gui.screen());
            if (pendingSettings.isEmpty() || client.getConnection() == null) return;
            JsonObject changes = new JsonObject(); pendingSettings.forEach(changes::addProperty); pendingSettings.clear();
            JsonObject request = new JsonObject(); request.addProperty("action", "configure"); request.add("changes", changes);
            ClientPlayNetworking.send(new ManhuntPayload(GSON.toJson(request)));
        });
    }
    public static void send(String action, String key, String value) {
        JsonObject request = new JsonObject(); request.addProperty("action", action); request.addProperty(key, value);
        ClientPlayNetworking.send(new ManhuntPayload(GSON.toJson(request)));
    }
    public static void command(String command) {
        var connection = Minecraft.getInstance().getConnection(); if (connection != null) connection.sendCommand(command);
    }
    public static void configure(String setting, String value) {
        pendingSettings.put(setting, value);
    }
    private static boolean hasYacl() { return FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3"); }
    public static Screen openConfig(Screen parent) { return openConfig(parent, "mode"); }
    public static Screen openConfig(Screen parent, String tab) {
        if (hasYacl()) return ManhuntYaclConfig.open(parent, tab);
        return new AlertScreen(() -> Minecraft.getInstance().gui.setScreen(parent),
                Component.translatable("bingo_manhunt.config"), Component.translatable("bingo_manhunt.missing_yacl"));
    }
    /** Appends to Bingo's own info panel; the target distance follows the existing layout settings. */
    public static List<Object> info(List<?> original) {
        var result = new ArrayList<Object>(original);
        if (view == null || !view.enabled() || !view.showTrackingBar() || !view.phase().equals("PLAYING") || view.tracking().isEmpty()) return result;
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
