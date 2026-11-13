package dev.yksir.bingomanhunt.integration;

import de.maxhenkel.voicechat.api.*;
import de.maxhenkel.voicechat.api.events.*;
import dev.yksir.bingomanhunt.*;
import java.util.*;

public final class VoicechatIntegration implements VoicechatPlugin {
    private static volatile VoicechatServerApi api;
    private static VoiceGroupSession session;
    private static UUID round;
    @Override public String getPluginId() { return "bingo_manhunt"; }
    @Override public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, event -> api = event.getVoicechat());
        registration.registerEvent(VoicechatServerStoppedEvent.class, event -> { api = null; session = null; round = null; });
        registration.registerEvent(PlayerConnectedEvent.class, event -> {
            var runtime = ManhuntRuntime.current(); if (runtime == null) return;
            UUID player = event.getConnection().getPlayer().getUuid();
            runtime.server.execute(() -> { if (session != null) session.reconnect(player); tick(); });
        });
    }
    public static void tick() {
        if (api == null || !BingoBridge.available()) return;
        var runtime = ManhuntRuntime.current(); if (runtime == null) return;
        if (!BingoBridge.phase().equals("PLAYING")) { end(); return; }
        if (!BingoBridge.gameId().equals(round)) { end(); round = BingoBridge.gameId(); session = new VoiceGroupSession(api); }
        Map<String, String> names = new HashMap<>(); Map<UUID, String> members = new HashMap<>();
        for (Object team : BingoBridge.teams()) {
            String id = BingoBridge.teamId(team);
            String display = runtime.enabled() && id.equals(BingoBridge.HUNTERS) ? "猎人"
                    : runtime.enabled() && id.equals(BingoBridge.PREY) ? "猎物" : BingoBridge.teamName(team);
            names.put(id, display);
            for (UUID player : BingoBridge.players(id)) if (runtime.isParticipant(player)) members.put(player, id);
        }
        names.put("bingo_manhunt_spectators", "观战群组");
        for (var player : runtime.server.getPlayerList().getPlayers())
            if (!runtime.isParticipant(player.getUUID()) && player.isSpectator()) members.put(player.getUUID(), "bingo_manhunt_spectators");
        session.sync(names, members);
    }
    public static void end() { if (session != null) session.end(); session = null; round = null; }
}
