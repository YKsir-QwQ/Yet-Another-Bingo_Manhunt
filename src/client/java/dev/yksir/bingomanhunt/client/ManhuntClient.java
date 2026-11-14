package dev.yksir.bingomanhunt.client;

import com.google.gson.*;
import dev.yksir.bingomanhunt.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class ManhuntClient implements ClientModInitializer {
    public static ManhuntRuntime.View view;
    private static final Gson GSON = new Gson();
    private static final Map<String, String> pendingSettings = new LinkedHashMap<>();
    @Override public void onInitializeClient() {
        SpectatorPreferences.load();
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SpectatorPreferences.send());
        ClientPlayNetworking.registerGlobalReceiver(ManhuntSpectatorInventoryPayload.TYPE, (packet, context) -> {
            long received = System.nanoTime();
            context.client().execute(() -> SpectatorInventoryView.receive(packet, received));
        });
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (ManhuntKeepItems.marked(stack) || ManhuntMod.TRACKER != null && ManhuntRuntime.isCompass(stack))
                lines.add(Component.translatable("bingo_manhunt.starting_item.hint").withColor(0xaaaaaa));
        });
        ClientPlayNetworking.registerGlobalReceiver(ManhuntPayload.TYPE, (packet, context) -> context.client().execute(() -> {
            view = GSON.fromJson(packet.json(), ManhuntRuntime.View.class);
            ManhuntRuntime.clientCompassSlot(view.compassSlot());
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
        ClientPlayNetworking.registerGlobalReceiver(ManhuntCameraPayload.TYPE, (packet, context) -> {
            long received = System.nanoTime();
            context.client().execute(() -> SpectatorCameraSync.receive(packet, received));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { view = null; ManhuntRuntime.clientCompassSlot(9); pendingSettings.clear(); ManhuntCards.reset(); SpectatorCameraSync.reset(); });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            SpectatorCameraSync.tick(client);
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
}
