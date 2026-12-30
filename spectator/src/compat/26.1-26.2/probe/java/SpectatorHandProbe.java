import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.level.GameType;

final class SpectatorHandProbe {
    static void check() throws Exception {
        SpectatorClientProbe.hook(ItemInHandRenderer.class, "bingoSpectator$extractHands");
        SpectatorClientProbe.hook(ItemInHandRenderer.class, "bingoSpectator$map");
        var renderer = SpectatorClientProbe.fixture(GameRenderer.class);
        var mode = SpectatorClientProbe.fixture(MultiPlayerGameMode.class);
        SpectatorClientProbe.set(MultiPlayerGameMode.class, mode, "localPlayerMode", GameType.SPECTATOR);
        var gate = SpectatorClientProbe.hook(GameRenderer.class, "bingoSpectator$allowHandPass");
        if (gate.invoke(renderer, mode) != GameType.SPECTATOR || mode.getPlayerMode() != GameType.SPECTATOR)
            throw new AssertionError("Detached spectator hand pass changed the game mode");
    }
}
