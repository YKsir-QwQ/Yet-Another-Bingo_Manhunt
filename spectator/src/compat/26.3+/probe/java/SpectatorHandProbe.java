import dev.yksir.bingospectator.*;
import dev.yksir.bingospectator.client.*;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.world.level.GameType;

final class SpectatorHandProbe {
    static void check() throws Exception {
        SpectatorClientProbe.hook(LevelExtractor.class, "bingoSpectator$extractHands");
        var parent = new PlayerRenderState();
        var access = (SpectatorHandsAccess) parent;
        var view = access.bingoSpectator$cachedHands();
        view.hasPlayer = true;
        view.avatarRenderState = view.avatarSnapshot;
        access.bingoSpectator$handsVisible(true);
        var renderer = SpectatorClientProbe.fixture(GameRenderer.class);
        var mode = SpectatorClientProbe.fixture(MultiPlayerGameMode.class);
        SpectatorClientProbe.set(MultiPlayerGameMode.class, mode, "localPlayerMode", GameType.SPECTATOR);
        SpectatorClientProbe.set(SpectatorPreferences.class, null, "display", SpectatorDisplay.HANDS_HUD);
        var select = SpectatorClientProbe.hook(GameRenderer.class, "bingoSpectator$targetHands");
        var gate = SpectatorClientProbe.hook(GameRenderer.class, "bingoSpectator$allowHandPass");
        var camera = new CameraRenderState();
        if (select.invoke(renderer, parent) != view || gate.invoke(renderer, mode, camera, view, null) != GameType.SURVIVAL)
            throw new AssertionError("Spectator hands were blocked");
        if (mode.getPlayerMode() != GameType.SPECTATOR || gate.invoke(renderer, mode, camera, parent, null) != GameType.SPECTATOR)
            throw new AssertionError("Hand pass changed real game mode");
        parent.reset();
        if (select.invoke(renderer, parent) != parent || access.bingoSpectator$visibleHands() != null || view.hasPlayer
                || access.bingoSpectator$cachedHands() != view) throw new AssertionError("Hand snapshot leaked or reallocated");
    }
}
