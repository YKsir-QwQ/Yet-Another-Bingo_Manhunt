package dev.yksir.bingospectator.client;

import dev.yksir.bingospectator.*;
import dev.yksir.bingospectator.core.SpectatorMode;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** All controls are gated by the server's spectator state, including on vanilla servers. */
public final class SpectatorClient implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("bingo_spectator");
    private static final SpectatorStatePayload INACTIVE = new SpectatorStatePayload(false, "normal", List.of(), null);
    public static SpectatorStatePayload view = INACTIVE;
    public static SpectatorMode mode() { return SpectatorMode.parse(view.mode()); }
    public static boolean active() {
        var client = Minecraft.getInstance();
        return view.active() && client.player != null && client.player.isSpectator();
    }
    static void watch(UUID id) {
        if (!active() || !ClientPlayNetworking.canSend(SpectatorChoosePayload.TYPE)) return;
        if (id == null ? mode().locked() : view.targets().stream().noneMatch(target -> target.id().equals(id))) return;
        ClientPlayNetworking.send(new SpectatorChoosePayload(id));
    }
    @Override public void onInitializeClient() {
        SpectatorPreferences.load();
        var picker = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bingo_spectator.picker",
                InputConstants.KEY_O, KeyMapping.Category.SPECTATOR));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> SpectatorPreferences.send());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            view = INACTIVE;
            SpectatorCameraSync.reset(client);
        });
        ClientPlayNetworking.registerGlobalReceiver(SpectatorStatePayload.TYPE, (packet, context) ->
                context.client().execute(() -> {
                    view = packet;
                    if (!packet.active()) SpectatorCameraSync.tick(context.client());
                }));
        ClientPlayNetworking.registerGlobalReceiver(SpectatorSettingsPayload.TYPE, (packet, context) ->
                context.client().execute(() -> SpectatorSettingsScreen.receive(context.client(), packet)));
        ClientPlayNetworking.registerGlobalReceiver(ManhuntSpectatorInventoryPayload.TYPE, (packet, context) -> {
            long received = System.nanoTime();
            context.client().execute(() -> SpectatorInventoryView.receive(packet, received));
        });
        ClientPlayNetworking.registerGlobalReceiver(ManhuntCameraPayload.TYPE, (packet, context) -> {
            long received = System.nanoTime();
            context.client().execute(() -> SpectatorCameraSync.receive(packet, received));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            SpectatorCameraSync.tick(client);
            while (picker.consumeClick()) {
                if (active() && SpectatorGui.screen(client) == null)
                    SpectatorGui.show(client, new SpectatorPickerScreen());
            }
        });
    }
}
