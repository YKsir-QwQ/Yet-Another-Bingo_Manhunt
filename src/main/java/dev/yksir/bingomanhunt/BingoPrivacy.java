package dev.yksir.bingomanhunt;

import java.util.UUID;

/** Applied before Bingo creates packets, including history and spectator card views. */
public final class BingoPrivacy {
    private BingoPrivacy() {}
    public static boolean prey(UUID player) {
        var runtime = ManhuntRuntime.current();
        return runtime != null && runtime.enabled() && (
                runtime.match != null && runtime.match.prey().contains(player)
                || BingoBridge.available() && BingoBridge.players(BingoBridge.PREY).contains(player));
    }
    public static boolean hideCard(Object player, Object team) {
        return prey((UUID) BingoAccess.call(player, "getUuid"))
                && (team == null || BingoBridge.HUNTERS.equals(BingoBridge.teamId(team)));
    }
    public static boolean hunterCanSeePrey(Object player, Object team) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled() || team == null || !BingoBridge.PREY.equals(BingoBridge.teamId(team))) return false;
        UUID id = (UUID) BingoAccess.call(player, "getUuid");
        return runtime.match != null && runtime.match.hunters().contains(id)
                || BingoBridge.available() && BingoBridge.players(BingoBridge.HUNTERS).contains(id);
    }
    public static boolean hideMessage(Object player, Object message) {
        return prey((UUID) BingoAccess.call(player, "getUuid"))
                && BingoBridge.HUNTERS.equals(BingoAccess.teamKeyId(BingoAccess.call(message, "getTeam")));
    }
}
