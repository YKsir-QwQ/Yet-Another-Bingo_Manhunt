package dev.yksir.bingospectator.client;

import com.google.gson.*;
import dev.yksir.bingospectator.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class SpectatorPreferences {
    private static SpectatorDisplay display = SpectatorDisplay.HANDS_HUD;
    private SpectatorPreferences() {}
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("bingo-spectator-client.json"); }
    public static SpectatorDisplay display() { return display; }
    public static void load() {
        if (!Files.exists(path())) return;
        try { display = SpectatorDisplay.valueOf(JsonParser.parseString(Files.readString(path())).getAsJsonObject().get("spectatorDisplay").getAsString()); }
        catch (Exception e) { SpectatorClient.LOG.warn("Could not read spectator display preference; using default", e); display = SpectatorDisplay.HANDS_HUD; }
    }
    public static boolean set(SpectatorDisplay value) {
        try {
            Files.createDirectories(path().getParent());
            JsonObject json = new JsonObject(); json.addProperty("spectatorDisplay", value.name());
            Files.writeString(path(), new GsonBuilder().setPrettyPrinting().create().toJson(json));
        } catch (Exception e) {
            SpectatorClient.LOG.warn("Could not save spectator display preference", e);
            return false;
        }
        display = value; SpectatorInventoryView.clear();
        send();
        return true;
    }
    public static void send() {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (client != null && client.getConnection() != null && ClientPlayNetworking.canSend(ManhuntSpectatorOptionsPayload.TYPE))
            ClientPlayNetworking.send(new ManhuntSpectatorOptionsPayload(display.ordinal()));
    }
}
