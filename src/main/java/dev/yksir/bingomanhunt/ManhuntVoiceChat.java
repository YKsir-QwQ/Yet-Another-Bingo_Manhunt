package dev.yksir.bingomanhunt;

import net.fabricmc.loader.api.FabricLoader;

/** Keep optional API classes outside the main class-loading path when Voice Chat is absent. */
public final class ManhuntVoiceChat {
    private ManhuntVoiceChat() {}
    public static void tick() {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) return;
        try { dev.yksir.bingomanhunt.integration.VoicechatIntegration.tick(); }
        catch (RuntimeException e) { ManhuntMod.LOG.error("Cannot synchronize Bingo voice groups", e); }
    }
    public static void end() {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) return;
        try { dev.yksir.bingomanhunt.integration.VoicechatIntegration.end(); }
        catch (RuntimeException e) { ManhuntMod.LOG.error("Cannot close Bingo voice groups", e); }
    }
}
