import dev.yksir.bingospectator.*;
import dev.yksir.bingospectator.client.*;
import dev.yksir.bingospectator.core.SpectatorMode;
import java.lang.reflect.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.*;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.spectator.categories.TeleportToPlayerMenuCategory;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.player.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs after Fabric transforms the target classes and before Minecraft creates its window. */
public final class SpectatorClientProbe implements ClientModInitializer {
    private static Method hook(Class<?> target, String name) {
        Method method = Arrays.stream(target.getDeclaredMethods()).filter(m -> m.getName().contains(name))
                .findFirst().orElseThrow(() -> new AssertionError(target.getName() + " missing " + name));
        method.setAccessible(true);
        return method;
    }
    private static void set(Class<?> type, Object owner, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }
    private static <T> T fixture(Class<T> type) throws Exception {
        // Bypass world, display and network constructors in this isolated test process.
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field access = unsafe.getDeclaredField("theUnsafe");
        access.setAccessible(true);
        return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(access.get(null), type));
    }
    private static final class Viewer extends ServerPlayer {
        ServerLevel dimension;
        Entity watching;
        int transfers;
        private Viewer() { super(null, null, null, null); }
        @Override public ServerLevel level() { return dimension; }
        @Override public Entity getCamera() { return watching; }
        @Override public boolean teleportTo(ServerLevel level, double x, double y, double z,
                                            Set<Relative> relative, float yaw, float pitch, boolean resetCamera) {
            if (resetCamera || !relative.isEmpty() || x != 12 || y != 71 || z != -24)
                throw new AssertionError("Invalid portal camera transfer");
            transfers++;
            dimension = level;
            return true;
        }
    }
    private static void portal() throws Exception {
        var viewer = fixture(Viewer.class);
        var target = fixture(Viewer.class);
        viewer.dimension = target.dimension = fixture(ServerLevel.class);
        viewer.watching = target;
        set(Entity.class, target, "position", new Vec3(12, 71, -24));
        Method follow = hook(ManhuntSpectating.class, "followDimension");
        if ((boolean) follow.invoke(null, viewer, target)) throw new AssertionError("Unnecessary same-world transfer");
        target.dimension = fixture(ServerLevel.class);
        if (!(boolean) follow.invoke(null, viewer, target) || viewer.dimension != target.dimension
                || (boolean) follow.invoke(null, viewer, target) || viewer.transfers != 1)
            throw new AssertionError("Observer did not follow portal exactly once");
        viewer.watching = viewer;
        target.dimension = fixture(ServerLevel.class);
        if ((boolean) follow.invoke(null, viewer, target)) throw new AssertionError("Detached observer followed old target");
    }
    private static void camera() throws Exception {
        var target = fixture(RemotePlayer.class);
        var id = UUID.randomUUID();
        target.setUUID(id);
        var camera = new Camera();
        set(Camera.class, camera, "entity", target);
        set(SpectatorCameraSync.class, null, "attached", target);
        SpectatorClient.view = new SpectatorStatePayload(true, "attached", List.of(new SpectatorStatePayload.Target(id, "Alex")), id);
        var apply = hook(Camera.class, "bingoSpectator$directAngles");
        var ci = new CallbackInfo("alignWithEntity", false);
        SpectatorCameraSync.receive(new ManhuntCameraPayload(id, 10L, 37.12345f, -12.3456f), System.nanoTime());
        apply.invoke(camera, .5f, ci);
        if (Math.abs(camera.yRot() - 37.12345f) > .00001 || Math.abs(camera.xRot() + 12.3456f) > .00001)
            throw new AssertionError("Camera lost authoritative angles");
        var client = fixture(Minecraft.class);
        var renderer = fixture(GameRenderer.class);
        set(GameRenderer.class, renderer, "mainCamera", camera);
        set(Minecraft.class, client, "gameRenderer", renderer);
        hook(ClientPacketListener.class, "bingoSpectator$keepAttachedCamera").invoke(fixture(ClientPacketListener.class), client, target);
        if (camera.entity() != target) throw new AssertionError("Duplicate camera packet changed entity");
        set(Camera.class, camera, "detached", true);
        SpectatorCameraSync.receive(new ManhuntCameraPayload(id, 20L, 18f, 30f), System.nanoTime());
        apply.invoke(camera, .5f, ci);
        if (camera.yRot() == 18f) throw new AssertionError("Detached camera overridden");
        set(Camera.class, camera, "detached", false);
        SpectatorClient.view = new SpectatorStatePayload(true, "normal", List.of(), null);
        apply.invoke(camera, .5f, ci);
        if (camera.yRot() == 18f) throw new AssertionError("Free camera overridden");
        SpectatorCameraSync.nativeCameraChanged();
        SpectatorClient.view = new SpectatorStatePayload(true, "hybrid", List.of(), null);
        apply.invoke(camera, .5f, ci);
        if (camera.yRot() == 18f) throw new AssertionError("Old camera pose leaked");
        SpectatorCameraSync.reset(client);
    }
    private static void hands() throws Exception {
        var parent = new PlayerRenderState();
        var access = (SpectatorHandsAccess) parent;
        var view = access.bingoSpectator$cachedHands();
        view.hasPlayer = true;
        view.avatarRenderState = view.avatarSnapshot;
        access.bingoSpectator$handsVisible(true);
        var renderer = fixture(GameRenderer.class);
        var mode = fixture(MultiPlayerGameMode.class);
        set(MultiPlayerGameMode.class, mode, "localPlayerMode", GameType.SPECTATOR);
        set(SpectatorPreferences.class, null, "display", SpectatorDisplay.HANDS_HUD);
        var select = hook(GameRenderer.class, "bingoSpectator$targetHands");
        var gate = hook(GameRenderer.class, "bingoSpectator$allowHandPass");
        var camera = new CameraRenderState();
        if (select.invoke(renderer, parent) != view || gate.invoke(renderer, mode, camera, view, null) != GameType.SURVIVAL)
            throw new AssertionError("Spectator hands were blocked");
        if (mode.getPlayerMode() != GameType.SPECTATOR || gate.invoke(renderer, mode, camera, parent, null) != GameType.SPECTATOR)
            throw new AssertionError("Hand pass changed real game mode");
        parent.reset();
        if (select.invoke(renderer, parent) != parent || access.bingoSpectator$visibleHands() != null || view.hasPlayer
                || access.bingoSpectator$cachedHands() != view) throw new AssertionError("Hand snapshot leaked or reallocated");
    }
    private static void settings() throws Exception {
        if (FabricLoader.getInstance().getEntrypoints("bingo:observer_settings", java.util.function.Consumer.class)
                .stream().noneMatch(SpectatorSettingsEntry.class::isInstance)) throw new AssertionError("Missing lobby entrypoint");
        var constructor = SpectatorSettingsScreen.class.getDeclaredConstructor(Screen.class, boolean.class,
                SpectatorMode.class, boolean.class);
        constructor.setAccessible(true);
        var init = SpectatorSettingsScreen.class.getDeclaredMethod("init");
        init.setAccessible(true);
        for (int width : List.of(320, 480)) {
            for (var screen : List.of(SpectatorSettingsScreen.fromModMenu(null),
                    constructor.newInstance(null, false, SpectatorMode.HYBRID, true),
                    constructor.newInstance(null, false, SpectatorMode.NORMAL, false),
                    constructor.newInstance(null, false, null, false))) {
                int height = width == 320 ? 240 : 270;
                set(Screen.class, screen, "width", width);
                set(Screen.class, screen, "height", height);
                init.invoke(screen);
                var buttons = screen.children().stream().map(Button.class::cast).toList();
                var editable = SpectatorSettingsScreen.class.getDeclaredField("editable");
                editable.setAccessible(true);
                if (screen.isPauseScreen() || buttons.size() != (editable.getBoolean(screen) ? 8 : 5))
                    throw new AssertionError("Incorrect spectator controls");
                for (Button b : buttons) {
                    if (b.getX() < 0 || b.getY() < 0 || b.getX() + b.getWidth() > width || b.getY() + b.getHeight() > height)
                        throw new AssertionError("Spectator button off screen");
                    for (Button other : buttons)
                        if (other != b && b.getX() < other.getX() + other.getWidth() && other.getX() < b.getX() + b.getWidth()
                                && b.getY() < other.getY() + other.getHeight() && other.getY() < b.getY() + b.getHeight())
                            throw new AssertionError("Overlapping spectator buttons");
                }
            }
        }
        System.out.println("SPECTATOR_SETTINGS_OK lobby, offline, admin, read-only, vanilla, 320x240 and 480x270");
    }
    @Override public void onInitializeClient() {
        if (!Boolean.getBoolean("bingo.spectator.probe")) return;
        try {
            var commands = Commands.createVanilla(Commands.CommandSelection.INTEGRATED, Commands.createValidationContext());
            var root = commands.suggestionBox().dumpReport().getAsJsonObject().getAsJsonObject("children");
            if (!root.has("bingospectator") || !root.getAsJsonObject("bingospectator").getAsJsonObject("children").has("mode"))
                throw new AssertionError("Missing /bingospectator mode in integrated server command tree");
            System.out.println("SPECTATOR_COMMANDS_OK INTEGRATED");
            settings();
            hook(ServerPlayer.class, "bingospectator$aliveCamera");
            hook(ServerGamePacketListenerImpl.class, "bingospectator$noFreeFlight");
            hook(ServerGamePacketListenerImpl.class, "bingospectator$attachInstead");
            hook(KeyboardInput.class, "bingoSpectator$attachedOnly");
            hook(LevelExtractor.class, "bingoSpectator$extractHands");
            hook(Hud.class, "bingoSpectator$targetHud");
            hook(Minecraft.class, "bingoSpectator$viewInventory");
            hook(TeleportToPlayerMenuCategory.class, "bingoSpectator$teamOnly");
            portal();
            camera();
            hands();
            System.out.println("SPECTATOR_PROBE_OK input, HUD, inventory, camera, portal, hand pass, target menu and server controls");
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }
}
