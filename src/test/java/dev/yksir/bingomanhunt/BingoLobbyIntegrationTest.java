package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.slf4j.LoggerFactory;
import static dev.yksir.bingomanhunt.BingoAccess.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real Bingo state, presets, roster service and serializers; only the Minecraft platform is simulated. */
final class BingoLobbyIntegrationTest {
    private Object state, options, service;
    private final Map<UUID, Object> handles = new LinkedHashMap<>();
    private final Map<Object, Object> scoreboard = new HashMap<>();

    @BeforeEach void lobby() throws Exception {
        state = decode("me.jfenn.bingo.common.state.BingoState", "{\"options\":{},\"isLobbyMode\":true}");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PREGAME"));
        options = call(state, "getOptions");
        list(state, "getCards").add(card(UUID.randomUUID(), list(options, "getCards").getFirst()));
        list(state, "getCards").add(card(UUID.randomUUID(), list(options, "getCards").getFirst()));
        Object text = proxy("me.jfenn.bingo.platform.text.IText", (p, m, a) -> m.getReturnType().isInstance(p) ? p : null);
        Object textFactory = proxy("me.jfenn.bingo.platform.text.ITextFactory", (p, m, a) -> text);
        Object provider = make("me.jfenn.bingo.common.text.TextProvider", LoggerFactory.getLogger("bingo-test"), textFactory);
        Object data = make("me.jfenn.bingo.common.data.ScopedData");
        var presets = new LinkedHashMap<Object, Object>();
        for (String id : List.of(BingoBridge.HUNTERS, BingoBridge.PREY)) {
            Object key = Arrays.stream(Class.forName("me.jfenn.bingo.common.team.BingoTeamKey").getMethods())
                    .filter(m -> m.getName().equals("box-impl")).findFirst().orElseThrow().invoke(null, id);
            Object color = Class.forName("me.jfenn.bingo.platform.text.Formatting").getField("RED").get(null);
            Object preset = make("me.jfenn.bingo.common.team.BingoTeamPreset", text, false, null, color, null);
            presets.put(key, preset);
        }
        call(data, "setTeamPresets", presets);
        Object manager = proxy("me.jfenn.bingo.platform.ITeamManager", (p, m, a) -> switch (m.getName()) {
            case "createTeam" -> proxy("me.jfenn.bingo.platform.ITeamHandle", (t, tm, ta) -> tm.getName().equals("getName") ? a[0] : null);
            case "getPlayerTeam" -> scoreboard.get(a[0]);
            case "setPlayerTeam" -> { scoreboard.put(a[0], a[1]); yield null; }
            default -> null;
        });
        Object playerManager = proxy("me.jfenn.bingo.platform.IPlayerManager", (p, m, a) -> switch (m.getName()) {
            case "getPlayer" -> handles.get(a[0]);
            case "getPlayers" -> new ArrayList<>(handles.values());
            default -> null;
        });
        Object eventBus = proxy("me.jfenn.bingo.platform.event.IEventBus", (p, m, a) -> null);
        service = make("me.jfenn.bingo.common.team.TeamService", LoggerFactory.getLogger("bingo-test"), eventBus, state, data,
                manager, provider, playerManager, proxy("me.jfenn.bingo.platform.IMapService", (p, m, a) -> null),
                proxy("me.jfenn.bingo.integrations.permissions.IPermissionsApi", (p, m, a) -> true));
        BingoBridge.attach(new Fixture(state, options, playerManager, new Game(service), new Cards()));
    }
    @AfterEach void detach() { BingoBridge.detach(); }

    @Test void dizzyReordersActualEntriesWithoutReplacingObjectiveProgressOrMetadata() throws Exception {
        var original = card(UUID.randomUUID(), list(options, "getCards").getFirst());
        Object objective = make("me.jfenn.bingo.common.card.objective.BingoObjective$FreeSpace");
        Object key = Arrays.stream(Class.forName("me.jfenn.bingo.common.team.BingoTeamKey").getMethods())
                .filter(m -> m.getName().equals("box-impl")).findFirst().orElseThrow().invoke(null, BingoBridge.PREY);
        map(objective, "getTeamsProgress").put(key, 0.6f);
        map(objective, "getTeamsAchieved").put(key, java.time.Instant.EPOCH);
        Map<String, Object> objectives = new HashMap<>(); objectives.put("test_0", objective);
        original = make("me.jfenn.bingo.common.card.BingoCard", call(original, "getId"), UUID.randomUUID(),
                12345L, call(original, "getEntries"), objectives, call(original, "getOptions"), 987);
        call(original, "setInitialized", true);
        int[] order = dev.yksir.bingomanhunt.core.ManhuntMatch.shuffleOrder(new Random(19));
        Object shuffled = BingoBridge.reorderedCard(original, order);
        for (String property : List.of("Id", "NextCardId", "Seed", "Ticks"))
            assertEquals(call(original, "get" + property), call(shuffled, "get" + property));
        assertSame(objectives, call(shuffled, "getObjectives"));
        assertSame(call(original, "getOptions"), call(shuffled, "getOptions"));
        assertTrue((boolean) call(shuffled, "isInitialized"));
        for (int i = 0; i < 25; i++) assertSame(list(original, "getEntries").get(order[i]), list(shuffled, "getEntries").get(i));
        assertEquals(0.6f, map(objective, "getTeamsProgress").get(key));
        assertEquals(java.time.Instant.EPOCH, map(objective, "getTeamsAchieved").get(key));
    }

    @Test void joinsAndSwitchesAreVisibleToStartImmediately() throws Exception {
        UUID hunter = player("Hunter"), prey = player("Prey");
        BingoBridge.join(hunter, BingoBridge.HUNTERS);
        assertTrue(BingoBridge.players(BingoBridge.HUNTERS).contains(hunter));
        assertNotNull(BingoBridge.rosterError());
        BingoBridge.join(prey, BingoBridge.PREY);
        assertNull(BingoBridge.rosterError(), "Start must see both real Bingo rosters without another tick");
        assertEquals(Set.of(hunter), BingoBridge.players(BingoBridge.HUNTERS));
        assertEquals(Set.of(prey), BingoBridge.players(BingoBridge.PREY));
        assertEquals(call(BingoBridge.cards().get(1), "getId"), call(BingoBridge.team(BingoBridge.PREY), "getCardId"));
        BingoBridge.join(hunter, BingoBridge.PREY);
        assertTrue(BingoBridge.players(BingoBridge.HUNTERS).isEmpty());
        assertEquals(Set.of(hunter, prey), BingoBridge.players(BingoBridge.PREY));
        assertNotNull(BingoBridge.rosterError(), "A genuinely empty faction must still block Start");
    }
    @Test void startReconcilesScoreboardChangesAndRejectsUnknownRoles() throws Exception {
        UUID hunter = player("Hunter"), prey = player("Prey");
        BingoBridge.join(hunter, BingoBridge.HUNTERS); BingoBridge.join(prey, BingoBridge.PREY);
        call(BingoBridge.team(BingoBridge.HUNTERS), "removePlayer", hunter);
        assertNull(BingoBridge.rosterError(), "Existing native membership repairs a stale Bingo roster");
        assertThrows(IllegalArgumentException.class, () -> BingoBridge.join(hunter, "red"));
        scoreboard.remove(handles.get(hunter));
        assertNotNull(BingoBridge.rosterError(), "Leaving the native scoreboard removes stale membership");
    }
    @Test void cancellingRestoresChangedOptionsAndCardsButPreservesOtherChanges() {
        call(options, "setTeamAutoShuffle", true);
        call(options, "setTimeLimit", Duration.ofMinutes(42));
        String saved = BingoBridge.snapshotOptions();
        call(options, "setTeamAutoShuffle", false); call(options, "setTimeLimit", (Object) null);
        call(options, "setCards", new ArrayList<>(List.of(make("me.jfenn.bingo.common.options.BingoCardOptions"), make("me.jfenn.bingo.common.options.BingoCardOptions"))));
        call(options, "setKeepInventory", true);
        BingoBridge.restoreOptions(saved);
        assertTrue((boolean) call(options, "getTeamAutoShuffle"));
        assertEquals(Duration.ofMinutes(42), call(options, "getTimeLimit"));
        assertTrue((boolean) call(options, "isKeepInventory"));
        assertEquals(1, BingoBridge.cards().size());
    }
    @Test void spawnSearchUsesEachFactionDimensionAndHandlesBothNativeKeyForms() throws Exception {
        UUID hunter = player("Hunter"), prey = player("Prey");
        BingoBridge.join(hunter, BingoBridge.HUNTERS); BingoBridge.join(prey, BingoBridge.PREY);
        var settings = new ManhuntRuntime.Saved();
        settings.hunterDimension = "minecraft:the_nether"; settings.preyDimension = "minecraft:the_end";
        for (int distance : List.of(0, 25)) {
            call(options, "setSpawnDistance", distance);
            var spawn = new SpawnFixture();
            assertEquals(settings.hunterDimension, call(ManhuntSpawns.configuredWorld(spawn, BingoBridge.team(BingoBridge.HUNTERS), settings), "getIdentifier"));
            assertEquals(settings.preyDimension, call(ManhuntSpawns.configuredWorld(spawn, BingoBridge.team(BingoBridge.PREY), settings), "getIdentifier"));
            ManhuntSpawns.createSpawnpoints(spawn, settings).join();
            assertEquals(Set.of("minecraft:the_nether", "minecraft:the_end"), spawn.spreadPlayersFactory.searched);
            assertEquals(Set.of(BingoBridge.HUNTERS, BingoBridge.PREY), spawn.updated, "Both boxed and unboxed native team keys must update spawnpoints");
        }
        settings.preyDimension = "missing:dimension";
        assertThrows(IllegalStateException.class, () -> ManhuntSpawns.configuredWorld(new SpawnFixture(), BingoBridge.team(BingoBridge.PREY), settings));
    }
    public record World(String identifier) { public String getIdentifier() { return identifier; } }
    public final class Worlds {
        public List<World> listWorlds() { return List.of(new World("minecraft:the_nether"), new World("minecraft:the_end")); }
        public long getSeed() { return 42L; }
    }
    public final class SpawnFixture {
        final Object options = BingoLobbyIntegrationTest.this.options;
        final Worlds serverWorldFactory = new Worlds();
        final SearchFactory spreadPlayersFactory = new SearchFactory();
        final Executor serverTaskExecutor = Runnable::run;
        final Set<String> updated = new HashSet<>();
        public void onSpawnpointUpdated(Object team, Object pos) { call(team, "setSpawnpoint", pos); updated.add(BingoBridge.teamId(team)); }
    }
    public final class SearchFactory {
        final Set<String> searched = new HashSet<>();
        public Search forWorld(World world, long seed) { searched.add(world.identifier()); return new Search(); }
    }
    public final class Search {
        public CompletableFuture<Object> findSpawnPosAsync(Object chunk) { return CompletableFuture.completedFuture(make("me.jfenn.bingo.platform.block.BlockPosition", 1, 70, 1)); }
        public CompletableFuture<Map<Object, Object>> spreadAsync(List<Object> teams, int distance) {
            Map<Object, Object> positions = new HashMap<>();
            map(state, "getTeams").forEach((key, team) -> {
                if (teams.contains(team)) positions.put(key, make("me.jfenn.bingo.platform.block.BlockPosition", 1, 70, 1));
            });
            return CompletableFuture.completedFuture(positions);
        }
    }
    @Test void nativePageBranchesDisposeBothChildrenAndKeepOriginalCallbacks() throws Exception {
        Object koin = make("me.jfenn.bingo.koin.core.Koin");
        Object scope = call(call(koin, "getScopeRegistry"), "getRootScope");
        Object component = make("me.jfenn.bingo.common.menu.MenuComponent", scope);
        int[] closed = {0, 0};
        var function = Class.forName("kotlin.jvm.functions.Function1");
        Object originalClose = Proxy.newProxyInstance(function.getClassLoader(), new Class<?>[]{function}, (p, m, a) -> {
            if (m.getName().equals("invoke")) { closed[0]++; return singleton("kotlin.Unit"); }
            return null;
        });
        call(component, "getOnDespawn").getClass().getMethod("invoke", function).invoke(call(component, "getOnDespawn"), originalClose);
        NativeLobbyUi.branchWhole(component, () -> true, replacement -> {
            try {
                Object replacementClose = Proxy.newProxyInstance(function.getClassLoader(), new Class<?>[]{function}, (p, m, a) -> {
                    if (m.getName().equals("invoke")) { closed[1]++; return singleton("kotlin.Unit"); }
                    return null;
                });
                Object event = call(replacement, "getOnDespawn"); event.getClass().getMethod("invoke", function).invoke(event, replacementClose);
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        });
        call(component, "despawn");
        assertArrayEquals(new int[]{1, 1}, closed, "Leaving the menu must clean both pages without losing original lifecycle callbacks");
    }
    private UUID player(String name) throws Exception {
        UUID id = UUID.randomUUID();
        Object profile = make("me.jfenn.bingo.platform.player.PlayerProfile", id, name);
        handles.put(id, proxy("me.jfenn.bingo.platform.IPlayerHandle", (p, m, a) -> switch (m.getName()) {
            case "getUuid" -> id;
            case "getProfile" -> profile;
            case "getPlayerName" -> name;
            default -> null;
        }));
        return id;
    }
    private static Object decode(String type, String json) {
        return call(staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson"), "decodeFromString",
                call(staticField(type, "Companion"), "serializer"), json);
    }
    private static Object card(UUID id, Object options) {
        var entries = new ArrayList<Object>();
        for (int i = 0; i < 25; i++) entries.add(make("me.jfenn.bingo.common.card.BingoCardEntry", "test_" + i, null, null, null));
        return make("me.jfenn.bingo.common.card.BingoCard", id, null, 1L, entries, Map.of(), options, 0);
    }
    private static Object make(String name, Object... args) {
        try {
            for (Constructor<?> constructor : Class.forName(name).getConstructors()) {
                if (constructor.getParameterCount() != args.length) continue;
                try { return constructor.newInstance(args); }
                catch (IllegalArgumentException ignored) {}
            }
            throw new IllegalStateException("No constructor: " + name);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(name, e); }
    }
    private static Object proxy(String name, InvocationHandler handler) throws ClassNotFoundException {
        Class<?> type = Class.forName(name);
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p, m, a) -> switch (m.getName()) {
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == a[0];
            case "toString" -> "TestPlatform(" + name + ")";
            default -> handler.invoke(p, m, a);
        });
    }
    private record Fixture(Object state, Object options, Object playerManager, Object gameService, Object cardService) {}
    private record Game(Object teamService) {}
    public final class Cards {
        public void createInitialCards() {
            BingoBridge.cards().clear();
            for (Object opts : list(options, "getCards")) BingoBridge.cards().add(card(UUID.randomUUID(), opts));
            call(state, "resetTeamCards");
        }
    }
}
