package dev.yksir.bingomanhunt;

import java.lang.reflect.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.slf4j.LoggerFactory;
import static dev.yksir.bingomanhunt.BingoAccess.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import com.google.gson.*;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.mixin.GoalOptionsMixin;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import me.jfenn.bingo.common.data.ScopedData;
import net.minecraft.network.chat.Component;

/** Real Bingo state, presets, roster service and serializers; only the Minecraft platform is simulated. */
final class BingoLobbyIntegrationTest {
    private Object state, options, service;
    private Game game;
    @TempDir Path directory;
    private ManhuntRuntime previous;
    private boolean installedRuntime;
    private Path previousRulesFile;
    private final Map<UUID, Object> handles = new LinkedHashMap<>();
    private final Map<Object, Object> scoreboard = new HashMap<>();
    private final ScopedData scopedData = new ScopedData();
    private final List<Set<?>> drawExclusions = new ArrayList<>();

    @BeforeEach void lobby() throws Exception {
        previousRulesFile = ManhuntRules.file; ManhuntRules.file = directory.resolve("remembered-rules.json");
        state = decode("me.jfenn.bingo.common.state.BingoState", "{\"options\":{},\"isLobbyMode\":true}");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PREGAME"));
        options = call(state, "getOptions");
        Object defaults = BingoCards.options(options).getFirst();
        addCard(card(UUID.randomUUID(), defaults));
        addCard(card(UUID.randomUUID(), defaults));
        Object text = proxy("me.jfenn.bingo.platform.text.IText", (p, m, a) -> m.getReturnType().isInstance(p) ? p : null);
        Object textFactory = proxy("me.jfenn.bingo.platform.text.ITextFactory", (p, m, a) -> text);
        Object provider = make("me.jfenn.bingo.common.text.TextProvider", LoggerFactory.getLogger("bingo-test"), textFactory);
        Object data = scopedData;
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
                permissions());
        game = new Game(service);
        BingoBridge.attach(new Fixture(state, options, playerManager, game, new Cards(), new Objectives(), eventBus));
    }
    private static Object permissions() throws ClassNotFoundException {
        if (!BingoCards.MODERN) return proxy("me.jfenn.bingo.integrations.permissions.IPermissionsApi", (p, m, a) -> true);
        Object node = proxy("me.jfenn.bingo.platform.permission.IPermissionNode", (p, m, a) -> switch (m.getName()) {
            case "path" -> p;
            case "check" -> true;
            default -> null;
        });
        return make("me.jfenn.bingo.common.Permissions",
                proxy("me.jfenn.bingo.platform.permission.IPermissionManager", (p, m, a) -> node));
    }
    private void addCard(Object card) {
        // Bingo 3 returns a snapshot of its cards, so mutations must go through BingoState.
        if (BingoCards.MODERN) call(state, "upsertCard", card);
        else list(state, "getCards").add(card);
    }
    private void resetCardOptions(Object... values) {
        if (BingoCards.MODERN) {
            var byId = new LinkedHashMap<UUID, Object>();
            for (Object value : values) byId.put(UUID.randomUUID(), value);
            call(options, "setCardOptions", byId);
        } else call(options, "setCards", new ArrayList<>(List.of(values)));
    }
    private Object setGoal(Object card, Object goal) {
        Object updated = BingoCards.withOptions(card, BingoCards.withGoal(call(card, "getOptions"), goal));
        BingoCards.replace(state, card, updated);
        return updated;
    }
    private void enableMode(Object card, String mode) {
        Object options = call(card, "getOptions");
        if (BingoCards.MODERN)
            BingoCards.replace(state, card, BingoCards.withOptions(card, call(options, "with" + mode, true)));
        else call(options, "set" + mode, true);
    }
    @AfterEach void detach() throws Exception {
        ManhuntRules.file = previousRulesFile;
        BingoBridge.detach();
        if (installedRuntime) setCurrent(previous);
    }
    private void setCurrent(ManhuntRuntime runtime) throws Exception {
        Field field = ManhuntRuntime.class.getDeclaredField("current"); field.setAccessible(true); field.set(null, runtime);
    }
    private ManhuntRuntime hunterMode() throws Exception {
        UUID hunter = player("Hunter"), prey = player("Prey");
        BingoBridge.join(hunter, BingoBridge.HUNTERS); BingoBridge.join(prey, BingoBridge.PREY);
        previous = ManhuntRuntime.current(); installedRuntime = true;
        var runtime = new GsonBuilder().setExclusionStrategies(new ExclusionStrategy() {
            public boolean shouldSkipClass(Class<?> type) { return false; }
            public boolean shouldSkipField(FieldAttributes field) { return field.getDeclaringClass() == ManhuntRuntime.class && !field.getName().equals("data"); }
        }).create().fromJson("{\"data\":{\"enabled\":true}}", ManhuntRuntime.class);
        runtime.match = new ManhuntMatch(Set.of(hunter), Set.of(prey)); runtime.data.game = BingoBridge.gameId();
        runtime.data.hunterItems = List.of(); runtime.data.preyItems = List.of(); runtime.data.loadoutDefaultsVersion = 1;
        Field path = ManhuntRuntime.class.getDeclaredField("path"); path.setAccessible(true); path.set(runtime, directory.resolve("bingo-manhunt.json"));
        setCurrent(runtime); BingoBridge.configureCards(); return runtime;
    }
    @Test void enteringTheHuntResetsOnlyNativeOptionPagesAndPreservesStartWarnings() throws Exception {
        var runtime = hunterMode();
        String menu = "me.jfenn.bingo.common.menu.MenuState$";
        for (String nativePage : List.of("Features", "Items", "Goal", "ResetPrompt")) {
            Object page = singleton(menu + nativePage);
            call(state, "setMenu", page);
            runtime.data.enabled = false;
            runtime.restoreRules();
            assertSame(page, call(state, "getMenu"));
            runtime.data.enabled = true;
            runtime.restoreRules();
            assertSame(singleton(menu + "Root"), call(state, "getMenu"));
        }
        Object warnings = make(menu + "Warnings", List.of());
        call(state, "setMenu", warnings);
        runtime.restoreRules();
        assertSame(warnings, call(state, "getMenu"));
    }
    @Test void retiredWinConditionsDoNotOverrideFactionQuotasOrChangeNormalBingo() throws Exception {
        var runtime = hunterMode();
        runtime.data.preyCards = 4;
        for (String kind : List.of("Infinite", "ReplaceGoals")) {
            var special = singleton("me.jfenn.bingo.api.options.BingoWinCondition$" + kind);
            call(options, "setWinCondition", special);
            String ordinary = BingoBridge.snapshotOptions();
            runtime.data.rulesOptions = ordinary;
            runtime.restoreRules();
            assertEquals(4, call(call(options, "getWinCondition"), "getCards"));
            assertEquals(4, runtime.data.preyCards);
            BingoBridge.restoreOptions(ordinary);
            assertEquals(kind, call(options, "getWinCondition").getClass().getSimpleName());
        }
    }
    @Test void sharedSpawnIgnoresAnUnavailableSavedHunterDimension() throws Exception {
        var runtime = hunterMode();
        runtime.data.hunterDimension = "test:removed_dimension";
        runtime.data.spawnRange = "same";
        assertNull(runtime.validateRoleSettings());
        runtime.data.spawnRange = "200_400";
        assertNotNull(runtime.validateRoleSettings());
    }
    @Test void independentGoalsAndTimerAndWinConditionSurviveDifficultyRegeneration() throws Exception {
        hunterMode();
        Object goal = make("me.jfenn.bingo.api.options.BingoGoal$Items", 17);
        BingoBridge.syncGoal(setGoal(BingoBridge.cards().get(1), goal));
        call(options, "setTimeLimit", Duration.ofMinutes(30));
        Object condition = make("me.jfenn.bingo.api.options.BingoWinCondition$Cards", 3); call(options, "setWinCondition", condition);
        BingoBridge.configureCards();
        assertEquals("items:25", ManhuntGoals.fromNative(call(call(BingoBridge.cards().getFirst(), "getOptions"), "getGoal")));
        assertEquals("items:17", ManhuntGoals.fromNative(call(call(BingoBridge.cards().get(1), "getOptions"), "getGoal")));
        assertEquals(Duration.ofMinutes(30), call(options, "getTimeLimit")); assertSame(condition, call(options, "getWinCondition"));
        assertEquals("FirstWin", call(options, "getEndGameWhen").getClass().getSimpleName());
    }
    @Test void startingNextRoundRegeneratesFactionCardsAndPassesStartValidation() throws Exception {
        var runtime = hunterMode(); runtime.data.hunterDifficulty = "hard";
        var previous = BingoBridge.cards().stream().map(card -> call(card, "getId")).toList();
        call(state, "setGameId", UUID.randomUUID());
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "STARTING_NEXT_ROUND"));
        assertFalse(BingoBridge.lobby()); assertTrue(BingoBridge.preparingRound()); assertNull(BingoBridge.validateStart());
        assertEquals(2, BingoBridge.cards().size());
        assertNotEquals(previous.getFirst(), call(BingoBridge.activeCard(BingoBridge.HUNTERS), "getId"));
        assertEquals(dev.yksir.bingomanhunt.core.BingoDifficulty.preset("hard"), call(call(BingoBridge.activeCard(BingoBridge.HUNTERS), "getOptions"), "getItemDistribution"));
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING")); assertNotNull(BingoBridge.validateStart());
    }
    @Test void countdownLocksSelectedTeamsAndKeepsLatecomersOutsideTheParticipantRoster() throws Exception {
        var runtime = hunterMode();
        UUID unassigned = player("Unassigned");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "STARTING"));
        BingoBridge.rememberParticipants(); assertFalse(runtime.data.participantsLocked);
        UUID late = player("LateJoiner");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        BingoBridge.rememberParticipants();
        assertTrue(runtime.data.participantsLocked); assertEquals(2, runtime.data.participants.size());
        assertFalse(runtime.isParticipant(unassigned)); assertFalse(runtime.isParticipant(late));
        assertTrue(runtime.match.prey().stream().allMatch(runtime::isParticipant));
        var reloaded = new Gson().fromJson(new Gson().toJson(runtime.data), ManhuntRuntime.Saved.class);
        assertEquals(runtime.data.participants, reloaded.participants); assertEquals(runtime.data.participantsGame, reloaded.participantsGame);
    }
    @Test void rosterTracksLastSecondJoinsEliminationAndReconnection() throws Exception {
        var runtime = hunterMode(); UUID unassigned = player("Unassigned");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "STARTING")); BingoBridge.rememberParticipants();
        UUID lastSecond = player("JoinedDuringCountdown"); call(service, "joinTeam", handles.get(lastSecond), BingoBridge.team(BingoBridge.HUNTERS));
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        assertFalse(runtime.outOfPlay(lastSecond), "The PLAYING callback must see teams chosen during the countdown");
        BingoBridge.rememberParticipants();
        UUID participant = runtime.match.hunters().iterator().next();
        assertTrue(runtime.outOfPlay(unassigned)); assertFalse(runtime.outOfPlay(participant));
        UUID late = player("LateJoiner"); assertTrue(runtime.outOfPlay(late));
        runtime.data.eliminatedPlayers.add(participant); assertTrue(runtime.outOfPlay(participant));
        runtime.data.eliminatedPlayers.remove(participant); assertFalse(runtime.outOfPlay(participant), "A reconnect keeps its participating identity");
    }
    @Test void onlyEliminatedParticipantsObserveTheCurrentRoundAcrossReloads() throws Exception {
        var runtime = hunterMode();
        UUID prey = runtime.match.prey().iterator().next(), teammate = player("SecondPrey");
        BingoBridge.join(teammate, BingoBridge.PREY);
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        runtime.match = null; runtime.ensureMatch(); BingoBridge.rememberParticipants();
        assertTrue(runtime.registerDeath(prey));
        assertEquals(ManhuntMatch.Winner.NONE, runtime.match.winner());
        assertEquals(ManhuntRuntime.RoundStatus.ELIMINATED, runtime.roundStatus(prey));
        assertEquals(ManhuntRuntime.RoundStatus.ACTIVE, runtime.roundStatus(teammate));
        assertEquals(ManhuntRuntime.RoundStatus.UNASSIGNED, runtime.roundStatus(player("LateJoiner")));
        assertNull(runtime.teammateTeam(prey, teammate), "Observers cannot use team teleport");
        runtime.save();
        runtime.data = new Gson().fromJson(java.nio.file.Files.readString(directory.resolve("bingo-manhunt.json")), ManhuntRuntime.Saved.class);
        runtime.match = null;
        assertEquals(ManhuntRuntime.RoundStatus.ELIMINATED, runtime.roundStatus(prey), "Reconnect before first tick");
        runtime.ensureMatch();
        assertEquals(ManhuntRuntime.RoundStatus.ELIMINATED, runtime.roundStatus(prey));
        for (String phase : List.of("POSTGAME", "PREGAME")) {
            call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", phase));
            assertFalse(runtime.outOfPlay(prey), "Bingo controls the game mode in " + phase);
        }
    }
    @Test void hardcoreDeathEnablesObservationButAnOrdinaryRespawnDoesNot() throws Exception {
        var runtime = hunterMode(); UUID hunter = runtime.match.hunters().iterator().next();
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        BingoBridge.rememberParticipants();
        assertFalse(runtime.registerDeath(hunter));
        assertEquals(ManhuntRuntime.RoundStatus.ACTIVE, runtime.roundStatus(hunter));
        runtime.data.hardcore = true;
        assertTrue(runtime.registerDeath(hunter));
        assertEquals(ManhuntRuntime.RoundStatus.ELIMINATED, runtime.roundStatus(hunter));
    }
    @Test void hunterCardsCycleWithoutLimitAndSealThePreyCardExactlyOncePerBoard() throws Exception {
        var runtime = hunterMode();
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        Object hunter = BingoBridge.team(BingoBridge.HUNTERS), prey = BingoBridge.activeCard(BingoBridge.PREY);
        runtime.match.configureSeals(15, false, false);
        assertTrue(runtime.match.preyCapture(0));
        for (int round = 1; round <= 4; round++) {
            Object card = BingoBridge.activeCard(BingoBridge.HUNTERS);
            assertSame(card, BingoBridge.cards().getFirst());
            assertEquals("items:25", ManhuntGoals.fromNative(call(call(card, "getOptions"), "getGoal")));
            BingoBridge.beforeObjectives(card);
            for (int i = 0; i < 24; i++) assertTrue(runtime.match.hunterCapture(i));
            assertTrue(BingoBridge.factionCardCompleted(hunter, card, true, null));
            BingoBridge.advanceFactionCards();
            assertSame(card, BingoBridge.activeCard(BingoBridge.HUNTERS));
            if (round == 1) assertFalse(runtime.match.sealed(0));
            assertTrue(runtime.match.hunterCapture(24));
            assertTrue(BingoBridge.factionCardCompleted(hunter, card, true, null));
            for (int i = 0; i < 25; i++) assertEquals(12000, runtime.match.remainingTicks(i));
            runtime.match.tick();
            assertTrue(BingoBridge.factionCardCompleted(hunter, card, true, null));
            BingoBridge.advanceFactionCards();
            Object next = BingoBridge.activeCard(BingoBridge.HUNTERS);
            assertNotEquals(call(card, "getId"), call(next, "getId"));
            assertTrue(BingoBridge.factionCardCompleted(hunter, card, true, null));
            BingoBridge.advanceFactionCards();
            assertSame(next, BingoBridge.activeCard(BingoBridge.HUNTERS));
            assertSame(prey, BingoBridge.activeCard(BingoBridge.PREY));
            assertEquals(round, call(hunter, "countCards"));
            assertFalse((boolean) call(hunter, "isFinished"));
            assertEquals(0, runtime.match.items(ManhuntMatch.Role.HUNTER));
            assertTrue(runtime.match.completed(ManhuntMatch.Role.PREY, 0));
            assertFalse(runtime.match.effective(0));
            assertEquals(11999, runtime.match.remainingTicks(0));
            assertEquals(ManhuntMatch.Winner.NONE, runtime.match.winner());
        }
    }
    private static final String CHALLENGE = "yet-another-minecraft-bingo:challenge/";
    private static final String DEATHS = CHALLENGE + "stat_custom_deaths", WARDEN = CHALLENGE + "stat_killed_by_warden";
    private static final String INVERSE = CHALLENGE + "never_killed_by_zombie", MOB_KILL = CHALLENGE + "stat_killed_zombie";
    private void loadDeathGoals() throws Exception {
        var definitions = new LinkedHashMap<String, Object>();
        for (String name : List.of("stat_custom_deaths", "stat_killed_by_warden", "never_killed_by_zombie",
                "never_killed_by_creeper", "never_killed_by_skeleton", "stat_killed_zombie")) {
            String path = "/data/yet-another-minecraft-bingo/yet-another-minecraft-bingo/objectives/challenge/" + name + ".json";
            try (var stream = getClass().getResourceAsStream(path)) {
                assertNotNull(stream, path);
                definitions.put(CHALLENGE + name, decode("me.jfenn.bingo.common.card.data.ObjectiveData",
                        new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)));
            }
        }
        call(scopedData, "setObjectives", definitions);
    }
    @Test void preyRerollsExcludeRequiredDeathsAndHardcoreExcludesEvenInverseDeathsForBothTeams() throws Exception {
        loadDeathGoals();
        var runtime = hunterMode();
        var deathOnly = Set.of(DEATHS, WARDEN);
        var allDeath = Set.of(DEATHS, WARDEN, INVERSE, CHALLENGE + "never_killed_by_skeleton", CHALLENGE + "never_killed_by_creeper");
        for (boolean hardcore : List.of(false, true, false)) {
            boolean toggle = runtime.data.hardcore != hardcore;
            runtime.data.hardcore = hardcore;
            if (toggle) assertTrue(BingoBridge.rerollFromLobby());
            var hunter = drawExclusions.get(drawExclusions.size() - 2);
            var prey = drawExclusions.getLast();
            assertEquals(hardcore ? allDeath : Set.of(), hunter);
            assertTrue(prey.containsAll(hardcore ? allDeath : deathOnly));
            assertEquals(hardcore, prey.contains(INVERSE));
            assertTrue(prey.contains("test_0"), "Keep the opposing board's exclusions");
            assertFalse(prey.contains(MOB_KILL));
            assertFalse(hunter.contains(MOB_KILL));
            for (var card : BingoBridge.cards()) {
                assertEquals(25, list(card, "getEntries").size());
                assertEquals(BingoBridge.role(card) == ManhuntMatch.Role.PREY, DeathObjectives.preyOptions(call(card, "getOptions")));
            }
        }
    }
    private Object withDeathGoals(Object card) {
        var entries = new ArrayList<>(list(card, "getEntries"));
        for (String goal : List.of(DEATHS, WARDEN, INVERSE, MOB_KILL)) {
            entries.addFirst(make("me.jfenn.bingo.common.card.BingoCardEntry", goal, null, null, null));
            entries.removeLast();
        }
        var updated = cardWithObjectives(card, entries, Map.of());
        BingoCards.replace(state, card, updated);
        return updated;
    }
    @Test void lobbyToggleReplacesOnlyBlockedCellsAndKeepsTeamAssignmentsInEitherMode() throws Exception {
        loadDeathGoals();
        var runtime = hunterMode();
        var hunter = withDeathGoals(BingoBridge.activeCard(BingoBridge.HUNTERS));
        var prey = withDeathGoals(BingoBridge.activeCard(BingoBridge.PREY));
        runtime.rememberRules();
        assertSame(hunter, BingoBridge.activeCard(BingoBridge.HUNTERS));
        assertEquals(INVERSE, call(list(BingoBridge.activeCard(BingoBridge.PREY), "getEntries").get(1), "getObjectiveId"));
        assertEquals("safe_2", call(list(BingoBridge.activeCard(BingoBridge.PREY), "getEntries").get(2), "getObjectiveId"));
        runtime.data.hardcore = true;
        runtime.rememberRules();
        for (var original : List.of(hunter, prey)) {
            var updated = BingoBridge.activeCard(original == hunter ? BingoBridge.HUNTERS : BingoBridge.PREY);
            assertEquals(call(original, "getId"), call(updated, "getId"));
            var entries = list(updated, "getEntries");
            assertEquals(25, entries.size());
            assertEquals(MOB_KILL, call(entries.getFirst(), "getObjectiveId"));
            for (int i = 1; i <= 3; i++) assertEquals("safe_" + i, call(entries.get(i), "getObjectiveId"));
            assertSame(list(original, "getEntries").get(4), entries.get(4));
        }
        runtime.data.enabled = false;
        runtime.data.hardcore = false;
        for (var card : List.copyOf(BingoBridge.cards())) withDeathGoals(card);
        var ordinary = List.copyOf(BingoBridge.cards());
        assertNull(BingoBridge.validateStart());
        assertEquals(ordinary, BingoBridge.cards());
        var originalExclusions = Set.of("already_drawn");
        assertSame(originalExclusions, DeathObjectives.exclude(scopedData, true, originalExclusions));
        runtime.data.hardcore = true;
        assertNull(BingoBridge.validateStart());
        for (var card : BingoBridge.cards()) {
            var entries = list(card, "getEntries");
            assertEquals(25, entries.size());
            for (int i = 1; i <= 3; i++) assertEquals("safe_" + i, call(entries.get(i), "getObjectiveId"));
        }
    }
    @Test void hardcoreHunterRetryNeverRestoresDeathGoalsWhenTheRemainingPoolRunsOut() throws Exception {
        loadDeathGoals();
        var runtime = hunterMode();
        runtime.data.hardcore = true;
        var hunter = BingoBridge.team(BingoBridge.HUNTERS);
        var first = BingoBridge.activeCard(BingoBridge.HUNTERS);
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        for (int i = 0; i < 25; i++) runtime.match.hunterCapture(i);
        assertTrue(BingoBridge.factionCardCompleted(hunter, first, true, null));
        emptyObjectivePool = true;
        drawExclusions.clear();
        BingoBridge.advanceFactionCards();
        assertEquals(2, drawExclusions.size());
        for (var draw : drawExclusions) assertTrue(draw.containsAll(Set.of(DEATHS, WARDEN, INVERSE)));
        assertTrue(drawExclusions.getFirst().contains("test_0"));
        assertFalse(drawExclusions.getLast().contains("test_0"));
        assertEquals(25, list(BingoBridge.activeCard(BingoBridge.HUNTERS), "getEntries").size());
    }
    @Test void aDepletedPoolRetriesWithoutExclusionsAndAllFreeBoardsCannotAutoCycle() throws Exception {
        var runtime = hunterMode();
        Object hunter = BingoBridge.team(BingoBridge.HUNTERS);
        Object first = BingoBridge.activeCard(BingoBridge.HUNTERS);
        emptyObjectivePool = true;
        var empty = new Cards().generate((UUID) call(first, "getId"), 0, call(first, "getOptions"), Set.of("all"));
        BingoCards.replace(state, first, empty);
        assertEquals(net.minecraft.network.chat.Component.translatable("bingo_manhunt.start.tasks"), BingoBridge.validateStart());
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        for (int i = 0; i < 25; i++) runtime.match.hunterCapture(i);
        assertTrue(BingoBridge.factionCardCompleted(hunter, empty, true, null));
        BingoBridge.advanceFactionCards();
        assertSame(empty, BingoBridge.activeCard(BingoBridge.HUNTERS));
        assertEquals(0, call(hunter, "countCards"));
        BingoCards.replace(state, empty, first);
        assertTrue(BingoBridge.factionCardCompleted(hunter, first, true, null));
        BingoBridge.advanceFactionCards();
        assertEquals(2, emptyDraws);
        var next = BingoBridge.activeCard(BingoBridge.HUNTERS);
        assertNotEquals(call(first, "getId"), call(next, "getId"));
        assertEquals("test_0", call(list(next, "getEntries").getFirst(), "getObjectiveId"));
    }
    @Test void preyMultipleCardsAdvanceSeparatelyAndOnlyFinalCardDelegatesVictoryToBingo() throws Exception {
        loadDeathGoals();
        var runtime = hunterMode(); runtime.data.preyCards = 2; BingoBridge.useFactionCards();
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        Object prey = BingoBridge.team(BingoBridge.PREY), hunter = BingoBridge.activeCard(BingoBridge.HUNTERS);
        Object first = BingoBridge.activeCard(BingoBridge.PREY); BingoBridge.beforeObjectives(first);
        for (int i = 0; i < 5; i++) runtime.match.preyCapture(i);
        assertTrue(BingoBridge.factionCardCompleted(prey, first, true, null));
        assertFalse(BingoBridge.preyHasWon(), "A queued first card must not be counted again at the timeout boundary");
        BingoBridge.advanceFactionCards();
        Object second = BingoBridge.activeCard(BingoBridge.PREY);
        assertTrue(drawExclusions.getLast().containsAll(Set.of(DEATHS, WARDEN)));
        assertNotEquals(call(first, "getId"), call(second, "getId")); assertSame(hunter, BingoBridge.activeCard(BingoBridge.HUNTERS));
        assertEquals(1, call(prey, "countCards")); assertFalse(runtime.match.completed(ManhuntMatch.Role.PREY, 0));
        assertFalse(BingoBridge.factionCardCompleted(prey, second, true, null));
    }
    @Test void hunterDeathRespawnSearchUsesFourToSixHundredBlocksWithoutChangingTeamSpawns() throws Exception {
        hunterMode(); var fixture = new SpawnFixture();
        Object center = make("me.jfenn.bingo.platform.block.BlockPosition", -123, 70, 247);
        Object point = ManhuntSpawns.respawnPoint(fixture, new World("minecraft:the_end"), center, 555).join();
        double distance = Math.hypot((int) call(point, "getX") + 123, (int) call(point, "getZ") - 247);
        assertTrue(distance >= 400 && distance <= 600); assertTrue(fixture.updated.isEmpty());
        assertEquals(Set.of("minecraft:the_end"), fixture.spreadPlayersFactory.searched);
    }
    @Test void nativeModeCommandCannotEnableLockoutDuringAHunt() throws Exception {
        var runtime = hunterMode();
        var hook = new GoalOptionsMixin() {};
        Object card = BingoBridge.cards().getFirst();
        for (boolean hunt : List.of(false, true)) {
            runtime.data.enabled = hunt;
            for (String mode : List.of("LockoutMode", "InventoryMode", "HiddenItemsMode", "ConsumeItemsMode")) {
                var ci = new CallbackInfo(BingoVersion.CARD_MODE, true);
                if (BingoCards.MODERN) {
                    Object update = call(call(card, "getOptions"), "with" + mode, true);
                    call(hook, "manhunt$blockLockout", card, update, ci);
                } else {
                    Object property = proxy("kotlin.reflect.KMutableProperty1", (p, m, a) -> "is" + mode);
                    call(hook, "manhunt$blockLegacyLockout", card, property, null, ci);
                }
                assertEquals(hunt && mode.equals("LockoutMode"), ci.isCancelled(), mode);
            }
        }
    }
    @Test void staleLockoutIsRemovedWithoutRerollingOrChangingNormalBingo() throws Exception {
        var runtime = hunterMode();
        HuntCardMode.HIDDEN.toggle();
        var before = BingoBridge.cards().stream().map(card -> call(card, "getId")).toList();
        for (Object card : BingoBridge.cards()) enableMode(card, "LockoutMode");
        String ordinary = BingoBridge.snapshotOptions();
        runtime.data.rulesOptions = ordinary;
        runtime.restoreRules();
        assertNoLockout();
        enableMode(BingoBridge.cards().getFirst(), "LockoutMode");
        assertNull(BingoBridge.validateStart());
        assertNoLockout();
        enableMode(BingoBridge.cards().getLast(), "LockoutMode");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        BingoBridge.applyFactionGoals();
        assertNoLockout();
        assertEquals(before, BingoBridge.cards().stream().map(card -> call(card, "getId")).toList());
        assertTrue(HuntCardMode.HIDDEN.enabled());
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PREGAME"));
        runtime.data.enabled = false;
        BingoBridge.restoreOptions(ordinary);
        for (Object card : BingoBridge.cards()) assertEquals(true, call(call(card, "getOptions"), "isLockoutMode"));
    }
    private void assertNoLockout() {
        for (Object card : BingoBridge.cards()) assertEquals(false, call(call(card, "getOptions"), "isLockoutMode"));
        for (Object saved : BingoCards.options(options)) assertEquals(false, call(saved, "isLockoutMode"));
    }
    @Test void specialModesApplyToBothCardsAndSurviveRerollsAndRuleRestoration() throws Exception {
        var runtime = hunterMode();
        var before = BingoBridge.cards().stream().map(card -> call(card, "getId")).toList();
        HuntCardMode.INVENTORY.toggle();
        HuntCardMode.HIDDEN.toggle();
        assertTrue(HuntCardMode.INVENTORY.enabled());
        assertTrue(HuntCardMode.HIDDEN.enabled());
        assertFalse(HuntCardMode.CONSUME.enabled());
        HuntCardMode.CONSUME.toggle();
        assertEquals(before, BingoBridge.cards().stream().map(card -> call(card, "getId")).toList());
        assertTrue(HuntCardMode.CONSUME.enabled());
        assertTrue(HuntCardMode.HIDDEN.enabled());
        assertFalse(HuntCardMode.INVENTORY.enabled());
        assertTrue(BingoBridge.rerollFromLobby());
        assertTrue(HuntCardMode.CONSUME.enabled());
        HuntCardMode.INVENTORY.toggle();
        assertFalse(HuntCardMode.CONSUME.enabled());
        String saved = runtime.data.rulesOptions;
        HuntCardMode.HIDDEN.toggle();
        assertFalse(HuntCardMode.HIDDEN.enabled());
        BingoBridge.applyRules(saved); BingoBridge.configureCards();
        for (Object card : BingoBridge.cards()) {
            Object opts = call(card, "getOptions");
            assertEquals(true, call(opts, "isHiddenItemsMode"));
            assertEquals(true, call(opts, "isInventoryMode"));
            assertEquals(false, call(opts, "isConsumeItemsMode"));
            assertEquals(false, call(opts, "isLockoutMode"));
        }
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        assertThrows(IllegalStateException.class, HuntCardMode.HIDDEN::toggle);
    }
    @Test void inventoryObjectiveLossWithdrawsScoreOnBothSidesWithoutRenewingTheSeal() throws Exception {
        var runtime = hunterMode(); HuntCardMode.INVENTORY.toggle();
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        for (String faction : List.of(BingoBridge.PREY, BingoBridge.HUNTERS)) {
            Object original = BingoBridge.activeCard(faction);
            var objectives = new LinkedHashMap<String, Object>();
            Object data = decode("me.jfenn.bingo.common.card.data.ObjectiveData$Item", "{\"item\":\"minecraft:stone\"}");
            for (int i = 0; i < 25; i++) objectives.put("test_" + i, make("me.jfenn.bingo.common.card.objective.BingoObjective$ItemEntry", "test_" + i, data, 1));
            Object card = cardWithObjectives(original, call(original, "getEntries"), objectives);
            BingoCards.replace(state, original, card);
            var held = map(objectives.get("test_0"), "getTeamsAchieved");
            var role = BingoBridge.role(card);
            held.put(key(faction), java.time.Instant.EPOCH);
            BingoBridge.beforeObjectives(card); BingoBridge.afterObjectives(card);
            assertEquals(1, runtime.match.items(role));
            held.clear(); runtime.match.tick();
            BingoBridge.beforeObjectives(card); BingoBridge.afterObjectives(card);
            assertEquals(0, runtime.match.items(role));
            held.put(key(faction), java.time.Instant.EPOCH);
            BingoBridge.beforeObjectives(card); BingoBridge.afterObjectives(card);
            assertEquals(1, runtime.match.items(role));
        }
        assertEquals(11999, runtime.match.remainingTicks(0));
    }
    @Test void explicitOffDisablesAModeEvenOnMismatchedCards() throws Exception {
        hunterMode();
        enableMode(BingoBridge.cards().get(1), "InventoryMode");
        assertFalse(HuntCardMode.INVENTORY.enabled());
        HuntCardMode.INVENTORY.set(false);
        for (var card : BingoBridge.cards()) assertEquals(false, call(call(card, "getOptions"), "isInventoryMode"));
    }
    @Test void cardModesAndFiltersSurviveRerollAndDifficultyChanges() throws Exception {
        var runtime = hunterMode();
        String oldFilter = call(call(BingoBridge.cards().getFirst(), "getOptions"), "getItemFilter").toString();
        enableMode(BingoBridge.cards().getFirst(), "HiddenItemsMode");
        enableMode(BingoBridge.cards().get(1), "InventoryMode");
        runtime.data.hunterDifficulty = "hard";
        assertTrue(BingoBridge.rerollFromLobby());
        assertEquals(true, call(call(BingoBridge.cards().getFirst(), "getOptions"), "isHiddenItemsMode"));
        assertEquals(true, call(call(BingoBridge.cards().get(1), "getOptions"), "isInventoryMode"));
        assertEquals(oldFilter, call(call(BingoBridge.cards().getFirst(), "getOptions"), "getItemFilter").toString());
    }
    @Test void rememberedRulesRestoreAfterResetAndAcrossDisposableWorldsWithoutMatchProgress() throws Exception {
        var runtime = hunterMode();
        runtime.data.dizzy = true; runtime.data.shuffleMinutes = 3; runtime.data.spawnRange = "500";
        runtime.data.hunterRespawnNearPrey = true;
        runtime.data.teamTeleport = true; runtime.data.teamChest = true; runtime.data.teamChestSize = 18;
        runtime.data.offlineDeathMinutes = 7; runtime.data.fullSealSeconds = 421;
        runtime.data.preyCards = 3; BingoBridge.useFactionCards();
        runtime.data.chestContents.put("prey", List.of("match-only-inventory"));
        runtime.data.participants.add(UUID.randomUUID());
        runtime.data.hunterCounts = List.of(1, 2, 3, 4, 15); runtime.data.preyCounts = List.of(5, 5, 5, 5, 5);
        call(options, "setTimeLimit", Duration.ofMinutes(42)); call(options, "setNightVision", true);
        Object goal = make("me.jfenn.bingo.api.options.BingoGoal$Items", 18);
        BingoBridge.syncGoal(setGoal(BingoBridge.cards().get(1), goal));
        enableMode(BingoBridge.cards().getFirst(), "ConsumeItemsMode");
        runtime.rememberRules();
        call(state, "reset"); call(options, "setTimeLimit", (Object) null); call(options, "setNightVision", false);
        resetCardOptions(newOptionsForTest());
        BingoBridge.restoreRulesAfterReset(); BingoBridge.cardsReset();
        assertEquals(Duration.ofMinutes(42), call(options, "getTimeLimit")); assertEquals(true, call(options, "isNightVision"));
        assertEquals(true, call(call(BingoBridge.cards().getFirst(), "getOptions"), "isConsumeItemsMode"));
        assertEquals(18, call(call(call(BingoBridge.cards().get(1), "getOptions"), "getGoal"), "getItems"));
        var nextWorld = new ManhuntRuntime.Saved(); ManhuntRules.load().apply(nextWorld);
        assertFalse(nextWorld.enabled); assertNull(nextWorld.snapshot); assertNull(nextWorld.game); assertNull(nextWorld.hunters);
        assertTrue(nextWorld.dizzy); assertEquals(3, nextWorld.shuffleMinutes); assertEquals("500", nextWorld.spawnRange);
        assertTrue(nextWorld.hunterRespawnNearPrey);
        assertTrue(nextWorld.teamTeleport); assertTrue(nextWorld.teamChest); assertEquals(18, nextWorld.teamChestSize);
        assertEquals(7, nextWorld.offlineDeathMinutes); assertEquals(421, nextWorld.fullSealSeconds);
        assertEquals(3, nextWorld.preyCards);
        assertTrue(nextWorld.chestContents.isEmpty()); assertTrue(nextWorld.participants.isEmpty());
        assertFalse(java.nio.file.Files.readString(ManhuntRules.file).contains("match-only-inventory"));
        assertEquals(runtime.data.hunterCounts, nextWorld.hunterCounts); assertEquals(runtime.data.preyCounts, nextWorld.preyCounts);
        runtime.data = nextWorld; runtime.data.enabled = true; runtime.restoreRules(); BingoBridge.configureCards();
        assertEquals(Duration.ofMinutes(42), call(options, "getTimeLimit"));
        assertEquals(List.of(1, 2, 3, 4, 15), call(call(BingoBridge.cards().getFirst(), "getOptions"), "getItemDistribution"));
    }
    @Test void mainMenuEditsApplyToNewWorldsWithoutReplacingOtherRememberedSettings() {
        var defaults = new ManhuntDefaults.Settings();
        defaults.upgradeDefaultLoadout();
        var previousWorld = new ManhuntRuntime.Saved();
        previousWorld.upgradeDefaultLoadout();
        previousWorld.offlineDeathMinutes = 9;
        previousWorld.sealSeconds = 777;
        previousWorld.fullSealSeconds = 421;
        previousWorld.hunterCounts = List.of(1, 2, 3, 4, 15);
        previousWorld.hunterItems = List.of("minecraft:bread 9");
        previousWorld.rulesOptions = BingoBridge.snapshotOptions();
        previousWorld.locatorBar = false;
        ManhuntRules.save(previousWorld);
        var writes = new ArrayList<Integer>();
        var editor = new ManhuntDefaults.Editor(defaults, () -> writes.add(defaults.offlineDeathMinutes));
        assertEquals(9, editor.values().offlineDeathMinutes);
        assertEquals(421, editor.values().fullSealSeconds);
        editor.update(s -> s.offlineDeathMinutes = 5);
        editor.update(s -> s.fullSealSeconds = 901);
        assertEquals(List.of(5, 5), writes);
        assertEquals(901, defaults.fullSealSeconds);
        assertEquals(ManhuntMatch.DEFAULT_SEAL_SECONDS, defaults.sealSeconds);
        var next = new ManhuntRuntime.Saved();
        ManhuntRules.load().apply(next);
        next.upgradeDefaultLoadout();
        assertEquals(5, next.offlineDeathMinutes);
        assertEquals(901, next.fullSealSeconds);
        assertEquals(777, next.sealSeconds);
        assertEquals(previousWorld.hunterCounts, next.hunterCounts);
        assertEquals(previousWorld.hunterItems, next.hunterItems);
        assertEquals(previousWorld.rulesOptions, next.rulesOptions);
        assertEquals(previousWorld.locatorBar, next.locatorBar);
        assertEquals(421, previousWorld.fullSealSeconds);
    }
    @Test void mainMenuBeforeFirstLobbyUpdatesOnlyBaseSettings() {
        var defaults = new ManhuntDefaults.Settings();
        defaults.upgradeDefaultLoadout();
        var editor = new ManhuntDefaults.Editor(defaults, () -> {});
        assertSame(defaults, editor.values());
        editor.update(s -> s.sealSeconds = 300);
        assertEquals(300, defaults.sealSeconds);
        assertFalse(java.nio.file.Files.exists(ManhuntRules.file));
    }
    @Test void rememberedRulesMigrateTheOldTimeoutOnceAndAllowAnExplicitFiveMinutesLater() throws Exception {
        java.nio.file.Files.writeString(ManhuntRules.file, """
                {"settings":{"loadoutDefaultsVersion":3,"sealDefaultsVersion":1,"offlineDeathMinutes":5}}
                """);
        var migrated = new ManhuntRuntime.Saved();
        ManhuntRules.load().apply(migrated);
        assertEquals(15, migrated.offlineDeathMinutes);
        assertEquals(600, migrated.fullSealSeconds);
        migrated.offlineDeathMinutes = 5;
        ManhuntRules.save(migrated);
        var restored = new ManhuntRuntime.Saved();
        ManhuntRules.load().apply(restored);
        restored.upgradeDefaultLoadout();
        assertEquals(5, restored.offlineDeathMinutes);
    }
    private Object newOptionsForTest() { return construct("me.jfenn.bingo.common.options.BingoCardOptions", new Class<?>[]{}); }
    private ManhuntRuntime normalSharedCard() throws Exception {
        var runtime = hunterMode(); runtime.data.enabled = false; runtime.match = null;
        var sealsField = ManhuntRuntime.class.getDeclaredField("teamSeals"); sealsField.setAccessible(true); sealsField.set(runtime, new BingoTeamSeals(runtime));
        Object original = BingoBridge.cards().getFirst(); Map<String, Object> objectives = new LinkedHashMap<>();
        Object data = decode("me.jfenn.bingo.common.card.data.ObjectiveData$Item", "{\"item\":\"minecraft:stone\"}");
        for (int i = 0; i < 25; i++) objectives.put("test_" + i, make("me.jfenn.bingo.common.card.objective.BingoObjective$ItemEntry", "test_" + i, data, 1));
        Object card = cardWithObjectives(original, call(original, "getEntries"), objectives);
        BingoCards.replace(state, original, card);
        card = setGoal(card, make("me.jfenn.bingo.api.options.BingoGoal$Lines", 1));
        for (Object team : BingoBridge.teams()) call(team, "setState", make("me.jfenn.bingo.common.team.TeamState$Playing", call(card, "getId")));
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING")); runtime.teamSeals.tick();
        return runtime;
    }
    private Object key(String team) { return map(state, "getTeams").keySet().stream().filter(key -> team.equals(teamKeyId(key))).findFirst().orElseThrow(); }
    @Test void upstreamVoiceControllerAssignsActualManhuntTeams() throws Exception {
        var runtime = hunterMode();
        UUID teammate = player("Hunter2");
        BingoBridge.join(teammate, BingoBridge.HUNTERS);
        String voice = "me.jfenn.bingo.integrations.voice.";
        Map<UUID, String> assigned = new HashMap<>();
        Object api = proxy(voice + "IVoiceApi", (p, method, args) -> switch (method.getName()) {
            case "isInstalled" -> true;
            case "createGroup" -> proxy(voice + "IGroupHandle", (group, action, players) -> {
                if (action.getName().equals("addPlayer"))
                    assigned.put((UUID) call(players[0], "getUuid"), (String) call(args[0], "getName"));
                return null;
            });
            default -> null;
        });
        Object config = make(voice + "VoiceConfig");
        Object settings = proxy("me.jfenn.bingo.platform.config.IConfigManager",
                (p, m, a) -> m.getName().equals("read") ? config : null);
        Object players = proxy("me.jfenn.bingo.platform.IPlayerManager",
                (p, m, a) -> m.getName().equals("getPlayers") ? List.copyOf(handles.values()) : null);
        Object handle = proxy("me.jfenn.bingo.platform.event.ICallbackHandle", (p,m,a) -> null);
        Object bus = proxy("me.jfenn.bingo.platform.event.IEventBus", (p,m,a) -> handle);
        Object events = make("me.jfenn.bingo.common.event.ScopedEvents", LoggerFactory.getLogger("voice-test"), bus);
        Object controller = make(voice + "VoiceGroupController", settings, players, api, state, service, events, bus);
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        call(controller, "onStateChange");
        assertEquals(handles.keySet(), assigned.keySet());
        assertEquals(assigned.get(runtime.match.hunters().iterator().next()), assigned.get(teammate));
        assertNotEquals(assigned.get(runtime.match.prey().iterator().next()), assigned.get(teammate));
    }
    @Test void sealedObjectivesKeepPartialProgressAndDoNotRecordFirstCompletion() throws Exception {
        normalSharedCard();
        Object objective = map(BingoBridge.cards().getFirst(), "getObjectives").get("test_0");
        Object red = key(BingoBridge.HUNTERS), blue = key(BingoBridge.PREY);
        var progress = map(objective, BingoCards.MODERN ? "getTeamsCount" : "getTeamsProgress");
        @SuppressWarnings("unchecked") var once = (Set<Object>) call(objective, "getTeamsOnceAchieved");
        @SuppressWarnings("unchecked") var seen = (Set<Object>) call(objective, "getTeamsSeen");
        Object before = BingoCards.MODERN ? (Object) 3 : 0.6f;
        Object after = BingoCards.MODERN ? (Object) 5 : 1.0f;
        progress.put(red, before);
        var shared = new ObjectiveSnapshot(objective, BingoBridge.HUNTERS);
        progress.put(red, after); progress.put(blue, after);
        once.addAll(List.of(red, blue)); seen.addAll(List.of(red, blue));
        shared.restore(objective);
        assertEquals(Map.of(red, before, blue, after), progress);
        assertEquals(Set.of(blue), once); assertEquals(Set.of(blue), seen);
        var faction = new ObjectiveSnapshot(objective, null);
        progress.clear(); once.clear(); seen.clear();
        faction.restore(objective);
        assertEquals(Map.of(red, before, blue, after), progress);
        assertEquals(Set.of(blue), once); assertEquals(Set.of(blue), seen);
        var free = make("me.jfenn.bingo.common.card.objective.BingoObjective$FreeSpace");
        new ObjectiveSnapshot(free, null).restore(free);
    }
    @Test void normalTeamTpSealsOnlyItsOwnTeamAndRestoresExistingCompletionsOnExpiry() throws Exception {
        var runtime = normalSharedCard(); Object card = BingoBridge.cards().getFirst(); var objectives = map(card, "getObjectives");
        Object red = key(BingoBridge.HUNTERS), blue = key(BingoBridge.PREY);
        for (int i = 0; i < 5; i++) {
            map(objectives.get("test_" + i), "getTeamsAchieved").put(red, java.time.Instant.EPOCH);
            map(objectives.get("test_" + i), "getTeamsAchieved").put(blue, java.time.Instant.EPOCH);
        }
        runtime.teamSeals.seal(BingoBridge.HUNTERS, card, 0, 600); runtime.teamSeals.seal(BingoBridge.HUNTERS, card, 5, 600);
        Object score = BingoBridge.score(card, BingoBridge.team(BingoBridge.HUNTERS));
        assertEquals(4, call(score, "getItems")); assertEquals(0, call(score, "getLines"));
        assertEquals(1, call(call(card, "getTeamScore", BingoBridge.team(BingoBridge.PREY)), "getLines"));
        BingoBridge.beforeObjectives(card);
        map(objectives.get("test_0"), "getTeamsAchieved").remove(red);
        map(objectives.get("test_5"), "getTeamsAchieved").put(red, java.time.Instant.EPOCH);
        map(objectives.get("test_5"), "getTeamsAchieved").put(blue, java.time.Instant.EPOCH);
        BingoBridge.afterObjectives(card);
        assertTrue(map(objectives.get("test_0"), "getTeamsAchieved").containsKey(red));
        assertFalse(map(objectives.get("test_5"), "getTeamsAchieved").containsKey(red));
        assertTrue(map(objectives.get("test_5"), "getTeamsAchieved").containsKey(blue));
        assertEquals(600, runtime.teamSeals.view().get(BingoBridge.HUNTERS)[0]);
        runtime.data.utilityTicks += 12000; runtime.teamSeals.tick();
        assertNull(BingoBridge.score(card, BingoBridge.team(BingoBridge.HUNTERS)));
        assertEquals(1, call(call(card, "getTeamScore", BingoBridge.team(BingoBridge.HUNTERS)), "getLines"));
    }
    @Test void ordinaryTeamSelectionAndTpRejectSelfAndOpponents() throws Exception {
        var runtime = normalSharedCard(); UUID one = BingoBridge.players(BingoBridge.HUNTERS).iterator().next();
        UUID other = player("Teammate"); call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PREGAME"));
        BingoBridge.join(other, BingoBridge.HUNTERS);
        assertEquals(BingoBridge.HUNTERS, runtime.teammateTeam(one, other));
        assertNull(runtime.teammateTeam(one, one));
        assertNull(runtime.teammateTeam(one, BingoBridge.players(BingoBridge.PREY).iterator().next()));
        runtime.data.eliminatedPlayers.add(other); assertNull(runtime.teammateTeam(one, other));
    }
    @Test void teamTpCooldownIsSharedAndExpiresAtExactlyFiveMinutes() throws Exception {
        var runtime = normalSharedCard();
        UUID one = BingoBridge.players(BingoBridge.HUNTERS).iterator().next(), two = player("SecondHunter");
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PREGAME")); BingoBridge.join(two, BingoBridge.HUNTERS);
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        var teleports = new java.util.concurrent.atomic.AtomicInteger(); var seals = new java.util.concurrent.atomic.AtomicInteger();
        java.util.function.BooleanSupplier teleport = () -> { teleports.incrementAndGet(); return true; };
        runtime.performTeamTeleport(BingoBridge.HUNTERS, teleport, seals::incrementAndGet);
        assertEquals(300, runtime.teamTeleportCooldownFor(one)); assertEquals(300, runtime.teamTeleportCooldownFor(two));
        assertEquals(0, runtime.teamTeleportCooldownFor(BingoBridge.players(BingoBridge.PREY).iterator().next()));
        assertThrows(IllegalStateException.class, () -> runtime.performTeamTeleport(runtime.teammateTeam(two, one), teleport, seals::incrementAndGet));
        assertEquals(1, teleports.get()); assertEquals(1, seals.get(), "A rejected request must not charge another seal");
        runtime.data.utilityTicks += 5999;
        assertEquals(1, runtime.teamTeleportCooldownFor(two));
        assertThrows(IllegalStateException.class, () -> runtime.performTeamTeleport(BingoBridge.HUNTERS, teleport, seals::incrementAndGet));
        runtime.data.utilityTicks++;
        assertEquals(0, runtime.teamTeleportCooldownFor(one));
        runtime.performTeamTeleport(BingoBridge.HUNTERS, teleport, seals::incrementAndGet);
        assertEquals(2, teleports.get()); assertEquals(2, seals.get()); assertEquals(300, runtime.teamTeleportCooldownFor(two));
    }
    @Test void failedTeamTpDoesNotStartCooldownOrSealTheBoard() throws Exception {
        var runtime = normalSharedCard(); var seals = new java.util.concurrent.atomic.AtomicInteger();
        assertThrows(IllegalStateException.class, () -> runtime.performTeamTeleport(BingoBridge.HUNTERS, () -> false, seals::incrementAndGet));
        assertThrows(IllegalArgumentException.class, () -> runtime.performTeamTeleport(BingoBridge.HUNTERS, () -> { throw new IllegalArgumentException("Target unavailable"); }, seals::incrementAndGet));
        assertTrue(runtime.data.teamTeleportReadyAt.isEmpty()); assertEquals(0, seals.get());
        runtime.performTeamTeleport(BingoBridge.HUNTERS, () -> true, seals::incrementAndGet);
        assertEquals(300, runtime.teamTeleportCooldownSeconds(BingoBridge.HUNTERS)); assertEquals(1, seals.get());
    }
    @Test void normalTeamTpKeepsItsTenMinuteSealAndDoesNotBlockOtherTeams() throws Exception {
        var runtime = normalSharedCard(); Object card = BingoBridge.activeCard(BingoBridge.HUNTERS);
        runtime.performTeamTeleport(BingoBridge.HUNTERS, () -> true, () -> runtime.teamSeals.seal(BingoBridge.HUNTERS, card, 0, 600));
        assertEquals(600, runtime.teamSeals.view().get(BingoBridge.HUNTERS)[0]);
        runtime.performTeamTeleport(BingoBridge.PREY, () -> true, () -> runtime.teamSeals.seal(BingoBridge.PREY, card, 1, 600));
        assertEquals(600, runtime.teamSeals.view().get(BingoBridge.PREY)[1]);
        assertEquals(300, runtime.teamTeleportCooldownSeconds(BingoBridge.HUNTERS)); assertEquals(300, runtime.teamTeleportCooldownSeconds(BingoBridge.PREY));
        runtime.data.utilityTicks += 6000; runtime.teamSeals.tick();
        assertTrue(runtime.data.teamTeleportReadyAt.isEmpty());
        assertEquals(300, runtime.teamSeals.view().get(BingoBridge.HUNTERS)[0], "Cooldown expiry must not remove the longer TP seal");
    }
    @Test void teamTpCooldownPersistsWithinTheRoundPausesInTheLobbyAndClearsForTheNextGame() throws Exception {
        var runtime = normalSharedCard();
        runtime.performTeamTeleport(BingoBridge.HUNTERS, () -> true, () -> {}); runtime.data.utilityTicks += 1200; runtime.save();
        runtime.data = new Gson().fromJson(java.nio.file.Files.readString(directory.resolve("bingo-manhunt.json")), ManhuntRuntime.Saved.class);
        runtime.teamSeals.checkRound(); assertEquals(240, runtime.teamTeleportCooldownSeconds(BingoBridge.HUNTERS));
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PREGAME"));
        for (int i = 0; i < 100; i++) runtime.teamSeals.tick();
        assertEquals(240, runtime.teamTeleportCooldownSeconds(BingoBridge.HUNTERS));
        runtime.rememberRules();
        var nextWorld = new ManhuntRuntime.Saved(); ManhuntRules.load().apply(nextWorld);
        assertTrue(nextWorld.teamTeleportReadyAt.isEmpty(), "Temporary cooldowns do not belong in remembered rules");
        runtime.data.utilityGame = UUID.randomUUID(); runtime.teamSeals.checkRound();
        assertEquals(0, runtime.teamTeleportCooldownSeconds(BingoBridge.HUNTERS)); assertTrue(runtime.data.teamTeleportReadyAt.isEmpty());
    }
    @Test void hunterAndPreyHaveIndependentCooldownsAndKeepTheFactionSealPenalty() throws Exception {
        var runtime = hunterMode();
        Field seals = ManhuntRuntime.class.getDeclaredField("teamSeals"); seals.setAccessible(true); seals.set(runtime, new BingoTeamSeals(runtime));
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        runtime.performTeamTeleport(BingoBridge.HUNTERS, () -> true, () -> runtime.match.sealTeamSlot(ManhuntMatch.Role.HUNTER, 0, 600));
        assertEquals(0, runtime.teamTeleportCooldownSeconds(BingoBridge.PREY));
        runtime.performTeamTeleport(BingoBridge.PREY, () -> true, () -> runtime.match.sealTeamSlot(ManhuntMatch.Role.PREY, 1, 600));
        assertEquals(12000, runtime.match.remainingTicks(ManhuntMatch.Role.HUNTER, 0));
        assertEquals(12000, runtime.match.remainingTicks(ManhuntMatch.Role.PREY, 1));
        assertEquals(300, runtime.teamTeleportCooldownSeconds(BingoBridge.HUNTERS)); assertEquals(300, runtime.teamTeleportCooldownSeconds(BingoBridge.PREY));
    }
    @Test void aTpSealOnOneFreeSpaceDoesNotSealOtherFreeSpacesWithTheSameObjectiveId() throws Exception {
        var runtime = normalSharedCard(); Object original = BingoBridge.cards().getFirst();
        Object free = make("me.jfenn.bingo.common.card.objective.BingoObjective$FreeSpace");
        String id = (String) call(free, "getId");
        var entries = new ArrayList<>(list(original, "getEntries")); var objectives = new HashMap<>(map(original, "getObjectives"));
        objectives.put(id, free);
        entries.set(0, make("me.jfenn.bingo.common.card.BingoCardEntry", id, null, null, null));
        entries.set(1, make("me.jfenn.bingo.common.card.BingoCardEntry", id, null, null, null));
        Object card = cardWithObjectives(original, entries, objectives);
        BingoCards.replace(state, original, card); runtime.teamSeals.seal(BingoBridge.HUNTERS, card, 0, 600);
        long[] seals = runtime.teamSeals.view().get(BingoBridge.HUNTERS);
        assertEquals(600, seals[0]); assertEquals(0, seals[1]);
        assertEquals(1, call(BingoBridge.score(card, BingoBridge.team(BingoBridge.HUNTERS)), "getItems"));
        assertEquals(2, call(call(card, "getTeamScore", BingoBridge.team(BingoBridge.PREY)), "getItems"));
    }
    @Test void fullyEliminatedHardcoreTeamRetainsObjectivesAndCanWinAtTheDeadline() throws Exception {
        var runtime = normalSharedCard(); runtime.data.hardcore = true;
        runtime.data.eliminatedPlayers.addAll(BingoBridge.players(BingoBridge.HUNTERS));
        Object card = BingoBridge.cards().getFirst(), red = key(BingoBridge.HUNTERS), objective = map(card, "getObjectives").get("test_0");
        map(objective, "getTeamsAchieved").put(red, java.time.Instant.EPOCH);
        BingoBridge.beforeObjectives(card); map(objective, "getTeamsAchieved").clear(); BingoBridge.afterObjectives(card);
        assertTrue(map(objective, "getTeamsAchieved").containsKey(red));
        call(BingoBridge.team(BingoBridge.HUNTERS), "setCurrentScore", make("me.jfenn.bingo.common.team.TeamScore", 7, 0, 0));
        call(BingoBridge.team(BingoBridge.PREY), "setCurrentScore", make("me.jfenn.bingo.common.team.TeamScore", 6, 0, 0));
        BingoBridge.resolveHardcoreTimeout(singleton("me.jfenn.bingo.common.game.GameEndReason$Timer"));
        assertTrue((boolean) call(BingoBridge.team(BingoBridge.HUNTERS), "isFinished")); assertTrue(BingoBridge.hardcoreTimerWinner());
    }
    @Test void hardcoreHuntersStillWinByTimeoutAfterTheirEntireTeamDies() throws Exception {
        var runtime = hunterMode(); runtime.data.hardcore = true; runtime.data.eliminatedPlayers.addAll(runtime.match.hunters());
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        Object timer = singleton("me.jfenn.bingo.common.game.GameEndReason$Timer");
        BingoBridge.resolveHardcoreTimeout(timer); assertTrue(BingoBridge.timeout(timer));
        assertEquals(ManhuntMatch.Winner.HUNTERS, runtime.match.winner());
    }
    private void beginHardcore(ManhuntRuntime runtime) {
        runtime.data.hardcore = true;
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        BingoBridge.rememberParticipants();
    }
    private void scores(int hunters, int prey) {
        call(BingoBridge.team(BingoBridge.HUNTERS), "setCurrentScore", make("me.jfenn.bingo.common.team.TeamScore", hunters, 0, 0));
        call(BingoBridge.team(BingoBridge.PREY), "setCurrentScore", make("me.jfenn.bingo.common.team.TeamScore", prey, 0, 0));
    }
    @Test void allHardcoreParticipantsEliminatedEndsImmediatelyAndUnassignedPlayersDoNotBlockIt() throws Exception {
        var runtime = normalSharedCard(); UUID unassigned = player("Unassigned");
        beginHardcore(runtime); scores(7, 6);
        assertFalse(runtime.data.participants.contains(unassigned));
        runtime.data.eliminatedPlayers.addAll(BingoBridge.players(BingoBridge.HUNTERS));
        assertFalse(runtime.settleHardcoreAllOut(), "One surviving team must continue, including disconnected participants");
        runtime.data.eliminatedPlayers.addAll(BingoBridge.players(BingoBridge.PREY));
        assertTrue(runtime.settleHardcoreAllOut());
        assertEquals("POSTGAME", BingoBridge.phase()); assertEquals(1, game.endReasons.size());
        assertEquals("Stalemate", game.endReasons.getFirst().getClass().getSimpleName());
        assertEquals(BingoBridge.HUNTERS, runtime.data.hardcoreAllOutWinner);
        assertEquals(7, call(call(BingoBridge.team(BingoBridge.HUNTERS), "getCurrentScore"), "getItems"));
        assertFalse(runtime.settleHardcoreAllOut(), "Do not settle the same round twice");
    }
    @Test void allOutAwardsHuntersEvenWhenPreyLeadOnTheBoard() throws Exception {
        var runtime = hunterMode(); beginHardcore(runtime); scores(5, 6);
        runtime.data.eliminatedPlayers.addAll(runtime.data.participants);
        runtime.match.die(runtime.match.prey().iterator().next());
        assertEquals(ManhuntMatch.Winner.HUNTERS, runtime.match.winner());
        runtime.settleDeaths();
        assertEquals(BingoBridge.HUNTERS, runtime.data.hardcoreAllOutWinner);
        assertNull(BingoBridge.hunterEliminationMessage(singleton("me.jfenn.bingo.common.game.GameEndReason$Bingo")));
        assertTrue((boolean) call(BingoBridge.team(BingoBridge.HUNTERS), "isFinished"));
        assertFalse((boolean) call(BingoBridge.team(BingoBridge.PREY), "isFinished"));
        assertEquals(0, call(BingoBridge.team(BingoBridge.HUNTERS), "countCards"));
        assertEquals(1, game.endReasons.size());
    }
    @Test void allOutAtTheTimeoutBoundaryStillAwardsHuntersDespiteTiedScores() throws Exception {
        var runtime = hunterMode(); beginHardcore(runtime); scores(6, 6);
        for (UUID id : runtime.data.participants) runtime.registerDeath(id);
        assertTrue(BingoBridge.timeout(singleton("me.jfenn.bingo.common.game.GameEndReason$Timer")));
        runtime.settleDeaths();
        assertEquals(BingoBridge.HUNTERS, runtime.data.hardcoreAllOutWinner);
        assertEquals(ManhuntMatch.Winner.HUNTERS, runtime.match.winner());
        assertEquals(1, game.endReasons.size());
    }
    @Test void consecutiveNormalHardcoreRoundsCanEachSettleOnce() throws Exception {
        var runtime = normalSharedCard(); beginHardcore(runtime); scores(6, 6);
        runtime.data.eliminatedPlayers.addAll(runtime.data.participants);
        assertTrue(runtime.settleHardcoreAllOut()); assertNull(runtime.data.hardcoreAllOutWinner);
        assertTrue(BingoBridge.teams().stream().noneMatch(team -> (boolean) call(team, "isFinished")));
        assertEquals(1, game.endReasons.size()); assertTrue(BingoBridge.hardcoreAllOut());
        call(state, "setGameId", UUID.randomUUID());
        call(state, "setEndedAt", (Object) null);
        beginHardcore(runtime);
        assertFalse(runtime.data.hardcoreAllOut); assertNull(runtime.data.hardcoreAllOutWinner);
        assertTrue(runtime.data.eliminatedPlayers.isEmpty());
        assertFalse(runtime.settleHardcoreAllOut());
        scores(4, 9);
        for (UUID id : runtime.data.participants) assertTrue(runtime.registerDeath(id));
        assertTrue(runtime.settleHardcoreAllOut());
        assertEquals(BingoBridge.PREY, runtime.data.hardcoreAllOutWinner);
        assertFalse(runtime.settleHardcoreAllOut());
        assertEquals(2, game.endReasons.size());
    }
    @Test void allOutSettlementRequiresHardcoreAndANonemptyRoster() throws Exception {
        var runtime = normalSharedCard(); beginHardcore(runtime);
        runtime.data.eliminatedPlayers.addAll(runtime.data.participants); runtime.data.hardcore = false;
        assertFalse(runtime.settleHardcoreAllOut());
        runtime.data.hardcore = true; runtime.data.participants.clear(); assertFalse(runtime.settleHardcoreAllOut());
        assertTrue(game.endReasons.isEmpty());
    }
    @Test void offlineTimeoutUsesTheSameEliminationRulesAndCanFinishAnAllOutMatch() throws Exception {
        var runtime = hunterMode(); beginHardcore(runtime); scores(7, 6);
        for (UUID id : runtime.data.participants) runtime.data.offlineTicks.put(id, 17_999L);
        var expired = dev.yksir.bingomanhunt.core.OfflineDeathClock.tick(runtime.data.offlineTicks, runtime.data.participants, Set.of(), Set.of(), runtime.data.offlineDeathMinutes);
        assertEquals(runtime.data.participants, expired);
        for (UUID id : expired) assertTrue(runtime.registerDeath(id));
        runtime.settleDeaths();
        assertEquals("POSTGAME", BingoBridge.phase()); assertEquals(BingoBridge.HUNTERS, runtime.data.hardcoreAllOutWinner);
    }
    @Test void lastPreyDeathExplainsTheWinWithoutClaimingTheHuntersCompletedACard() throws Exception {
        var runtime = hunterMode();
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        BingoBridge.rememberParticipants();
        Object bingo = singleton("me.jfenn.bingo.common.game.GameEndReason$Bingo");
        assertNull(BingoBridge.hunterEliminationMessage(bingo));
        assertTrue(runtime.registerDeath(runtime.match.prey().iterator().next()));
        BingoBridge.huntersWin();
        assertEquals(List.of(bingo), game.endReasons);
        assertEquals(Component.translatable("bingo_manhunt.elimination_win"),
                BingoBridge.hunterEliminationMessage(game.endReasons.getFirst()));
        assertNull(BingoBridge.hunterEliminationMessage(singleton("me.jfenn.bingo.common.game.GameEndReason$Timer")));
        runtime.data.enabled = false;
        assertNull(BingoBridge.hunterEliminationMessage(bingo));
        runtime.data.enabled = true;
        call(state, "setGameId", UUID.randomUUID());
        assertNull(BingoBridge.hunterEliminationMessage(bingo));
    }
    @Test void oldFreeRespawnOptionCannotPreventElimination() throws Exception {
        var runtime = hunterMode(); UUID prey = runtime.match.prey().iterator().next();
        assertThrows(IllegalArgumentException.class, () -> runtime.configure(Map.of("preyFreeRespawn", "true")));
        assertTrue(runtime.registerDeath(prey));
        assertTrue(runtime.eliminated(prey));
        assertEquals(ManhuntMatch.Winner.HUNTERS, runtime.match.winner());
    }
    @Test void preyGoalIsRememberedWhileHunterGoalStaysFixed() throws Exception {
        var runtime = hunterMode();
        assertEquals("items:25", ManhuntGoals.fromNative(call(call(BingoBridge.activeCard(BingoBridge.HUNTERS), "getOptions"), "getGoal")));
        assertEquals("lines:1", ManhuntGoals.fromNative(call(call(BingoBridge.activeCard(BingoBridge.PREY), "getOptions"), "getGoal")));
        BingoBridge.syncGoal(setGoal(BingoBridge.activeCard(BingoBridge.PREY), ManhuntGoals.nativeGoal("lines:3")));
        assertEquals("lines:3", runtime.data.preyGoal);
        BingoBridge.syncGoal(setGoal(BingoBridge.activeCard(BingoBridge.HUNTERS), ManhuntGoals.nativeGoal("items:18")));
        assertEquals("items:25", ManhuntGoals.fromNative(call(call(BingoBridge.activeCard(BingoBridge.HUNTERS), "getOptions"), "getGoal")));
        BingoBridge.configureCards(); runtime.rememberRules();
        var saved = new ManhuntRuntime.Saved(); ManhuntRules.load().apply(saved);
        assertEquals("lines:3", saved.preyGoal);
    }
    @Test void stoppedCallbackDoesNotRecreateABingoSaveDeletedByUpstream() throws Exception {
        var runtime = hunterMode(); runtime.save();
        java.nio.file.Files.delete(directory.resolve("bingo-manhunt.json"));
        ManhuntRuntime.stop();
        assertFalse(java.nio.file.Files.exists(directory.resolve("bingo-manhunt.json")));
        assertNull(ManhuntRuntime.current());
    }
    @Test void rerollRefreshesBothIndependentDifficultiesWithoutChangingTargetOrTimer() throws Exception {
        var runtime = hunterMode(); runtime.data.hunterDifficulty = "hard"; runtime.data.preyDifficulty = "easy";
        Object goal = make("me.jfenn.bingo.api.options.BingoGoal$Items", 13);
        BingoBridge.syncGoal(setGoal(BingoBridge.cards().get(1), goal));
        call(options, "setTimeLimit", Duration.ofMinutes(45));
        var old = BingoBridge.cards().stream().map(card -> call(card, "getId")).toList();
        assertTrue(BingoBridge.rerollFromLobby());
        for (int i = 0; i < 2; i++) {
            Object card = BingoBridge.cards().get(i); assertNotEquals(old.get(i), call(card, "getId"));
            assertTrue((boolean) call(card, "isInitialized"));
            assertEquals(i == 0 ? "items:25" : "items:13", ManhuntGoals.fromNative(call(call(card, "getOptions"), "getGoal")));
        }
        assertEquals(dev.yksir.bingomanhunt.core.BingoDifficulty.preset("hard"), call(call(BingoBridge.cards().get(0), "getOptions"), "getItemDistribution"));
        assertEquals(dev.yksir.bingomanhunt.core.BingoDifficulty.preset("easy"), call(call(BingoBridge.cards().get(1), "getOptions"), "getItemDistribution"));
        assertEquals(Duration.ofMinutes(45), call(options, "getTimeLimit"));
        assertEquals(2, game.optionsService.cardViewService.cleared); assertEquals(2, game.optionsService.cardViewService.refreshed);
    }
    @Test void timeoutAwardsHuntersEvenWithZeroTasksAndMultiCardOrInfiniteGoals() throws Exception {
        var runtime = hunterMode(); call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        Object condition = staticField("me.jfenn.bingo.api.options.BingoWinCondition$Infinite", "INSTANCE");
        call(options, "setWinCondition", condition);
        Object timer = singleton("me.jfenn.bingo.common.game.GameEndReason$Timer");
        assertTrue(BingoBridge.timeout(timer));
        assertTrue((boolean) call(BingoBridge.team(BingoBridge.HUNTERS), "isFinished"));
        assertEquals(ManhuntMatch.Winner.HUNTERS, runtime.match.winner()); assertTrue(runtime.match.timedOut());
        assertEquals(0, runtime.match.items(ManhuntMatch.Role.HUNTER)); assertSame(condition, call(options, "getWinCondition"));
        assertEquals(List.of(timer), game.endReasons);
        assertNull(BingoBridge.hunterEliminationMessage(timer));
        assertFalse(BingoBridge.timeout(timer), "Do not finalize a timeout twice");
    }
    @Test void configuredLineCountAndCardCountDetermineWhetherPreyBeatTheDeadline() throws Exception {
        var runtime = hunterMode();
        Object card = BingoBridge.cards().get(1), prey = BingoBridge.team(BingoBridge.PREY);
        card = setGoal(card, make("me.jfenn.bingo.api.options.BingoGoal$Lines", 2));
        call(options, "setWinCondition", make("me.jfenn.bingo.api.options.BingoWinCondition$Cards", 2));
        for (int i = 0; i < 5; i++) runtime.match.preyCapture(i);
        assertFalse(BingoBridge.preyHasWon(), "One line does not satisfy the configured two lines");
        for (int i = 5; i < 10; i++) runtime.match.preyCapture(i);
        assertFalse(BingoBridge.preyHasWon(), "The second required card has not yet been earned");
        list(prey, "getCompletedCards").add(make("me.jfenn.bingo.common.team.TeamCompletedCard",
                card(UUID.randomUUID(), call(card, "getOptions")), java.time.Instant.EPOCH, true, null, call(prey, "getScore")));
        assertTrue(BingoBridge.preyHasWon());
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        assertTrue(BingoBridge.timeout(singleton("me.jfenn.bingo.common.game.GameEndReason$Timer")));
        assertEquals(ManhuntMatch.Winner.PREY, runtime.match.winner()); assertFalse(runtime.match.timedOut());
        assertEquals("Bingo", game.endReasons.getFirst().getClass().getSimpleName());
        assertNull(BingoBridge.hunterEliminationMessage(game.endReasons.getFirst()));
    }
    @Test void aSealedLineCannotBeatTheDeadlineAndNativeCardProgressionKeepsItsAssignment() throws Exception {
        var runtime = hunterMode();
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        call(options, "setWinCondition", make("me.jfenn.bingo.api.options.BingoWinCondition$Cards", 1));
        BingoBridge.beforeObjectives(BingoBridge.cards().get(0)); BingoBridge.beforeObjectives(BingoBridge.cards().get(1));
        for (int i = 0; i < 5; i++) runtime.match.preyCapture(i);
        runtime.match.hunterCapture(0); assertFalse(BingoBridge.preyHasWon());
        Object next = card(UUID.randomUUID(), call(BingoBridge.cards().get(1), "getOptions"));
        List<Object> entries = list(next, "getEntries");
        for (int i = 0; i < 25; i++) entries.set(i, make("me.jfenn.bingo.common.card.BingoCardEntry", "next_" + i, null, null, null));
        addCard(next);
        call(BingoBridge.team(BingoBridge.PREY), "setState", make("me.jfenn.bingo.common.team.TeamState$Playing", call(next, "getId")));
        call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "PLAYING"));
        BingoBridge.assignCards(); assertSame(next, BingoBridge.activeCard(BingoBridge.PREY));
        BingoBridge.beforeObjectives(next);
        assertEquals(0, runtime.match.items(ManhuntMatch.Role.PREY)); assertEquals(0, runtime.match.remainingTicks(0));
        assertTrue(runtime.match.completed(ManhuntMatch.Role.HUNTER, 0));
    }
    @Test void normalModeGoalsAreNotSynchronized() {
        Object first = BingoBridge.cards().get(0), previous = BingoBridge.cards().get(1);
        Object second = card((UUID) call(previous, "getId"), newOptionsForTest());
        BingoCards.replace(state, previous, second);
        Object original = call(call(second, "getOptions"), "getGoal");
        BingoBridge.syncGoal(setGoal(first, make("me.jfenn.bingo.api.options.BingoGoal$Items", 13)));
        assertSame(original, call(call(BingoBridge.cards().get(1), "getOptions"), "getGoal"));
    }

    @Test void dizzyReordersActualEntriesWithoutReplacingObjectiveProgressOrMetadata() throws Exception {
        Object original = card(UUID.randomUUID(), BingoCards.options(options).getFirst());
        Object data = decode("me.jfenn.bingo.common.card.data.ObjectiveData$Item", "{\"item\":\"minecraft:stone\"}");
        Object objective = make("me.jfenn.bingo.common.card.objective.BingoObjective$ItemEntry", "test_0", data, 5);
        Object key = Arrays.stream(Class.forName("me.jfenn.bingo.common.team.BingoTeamKey").getMethods())
                .filter(m -> m.getName().equals("box-impl")).findFirst().orElseThrow().invoke(null, BingoBridge.PREY);
        // Bingo 3 stores a raw count on each numeric objective instead of a shared progress fraction.
        String progress = BingoCards.MODERN ? "getTeamsCount" : "getTeamsProgress";
        Object partial = BingoCards.MODERN ? (Object) 3 : 0.6f;
        map(objective, progress).put(key, partial);
        map(objective, "getTeamsAchieved").put(key, java.time.Instant.EPOCH);
        Map<String, Object> objectives = new HashMap<>(); objectives.put("test_0", objective);
        Object next = card(UUID.randomUUID(), newOptionsForTest());
        original = makeCard((UUID) call(original, "getId"), next, 12345L, call(original, "getEntries"),
                objectives, call(original, "getOptions"), 987);
        assertEquals(call(next, "getId"), call(original, "getNextCardId"));
        if (BingoCards.MODERN) call(original, "setSeedModifications", 7);
        call(original, "setInitialized", true);
        int[] order = dev.yksir.bingomanhunt.core.ManhuntMatch.shuffleOrder(new Random(19));
        Object shuffled = BingoBridge.reorderedCard(original, order);
        for (String property : List.of("Id", "NextCardId", "Seed", "Ticks"))
            assertEquals(call(original, "get" + property), call(shuffled, "get" + property));
        if (BingoCards.MODERN) assertEquals(7, call(shuffled, "getSeedModifications"));
        assertSame(objectives, call(shuffled, "getObjectives"));
        assertSame(call(original, "getOptions"), call(shuffled, "getOptions"));
        assertTrue((boolean) call(shuffled, "isInitialized"));
        for (int i = 0; i < 25; i++) assertSame(list(original, "getEntries").get(order[i]), list(shuffled, "getEntries").get(i));
        assertEquals(partial, map(objective, progress).get(key));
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
        resetCardOptions(newOptionsForTest(), newOptionsForTest());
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
            Object preyPos = call(BingoBridge.team(BingoBridge.PREY), "getSpawnpoint"), hunterPos = call(BingoBridge.team(BingoBridge.HUNTERS), "getSpawnpoint");
            assertTrue(dev.yksir.bingomanhunt.core.SpawnRing.safeDistance((int) call(preyPos, "getX"), (int) call(preyPos, "getZ"),
                    (int) call(hunterPos, "getX"), (int) call(hunterPos, "getZ")), "Native chunk spacing cannot override the 300–500 block radius");
        }
        settings.preyDimension = "missing:dimension";
        assertThrows(IllegalStateException.class, () -> ManhuntSpawns.configuredWorld(new SpawnFixture(), BingoBridge.team(BingoBridge.PREY), settings));
    }
    @Test void everySpawnPresetRespectsItsRadiusAndSharedLocationUsesPreyDimension() throws Exception {
        UUID hunter = player("Hunter"), prey = player("Prey");
        BingoBridge.join(hunter, BingoBridge.HUNTERS); BingoBridge.join(prey, BingoBridge.PREY);
        var settings = new ManhuntRuntime.Saved(); settings.hunterDimension = "minecraft:the_nether"; settings.preyDimension = "minecraft:the_end";
        for (var range : dev.yksir.bingomanhunt.core.SpawnRing.Preset.values()) {
            settings.spawnRange = range.id;
            var service = new SpawnFixture(); ManhuntSpawns.createSpawnpoints(service, settings).join();
            Object a = call(BingoBridge.team(BingoBridge.PREY), "getSpawnpoint"), b = call(BingoBridge.team(BingoBridge.HUNTERS), "getSpawnpoint");
            assertTrue(dev.yksir.bingomanhunt.core.SpawnRing.safeDistance((int) call(a, "getX"), (int) call(a, "getZ"), (int) call(b, "getX"), (int) call(b, "getZ"), range), range.id);
            if (range == dev.yksir.bingomanhunt.core.SpawnRing.Preset.SAME)
                assertEquals("minecraft:the_end", call(ManhuntSpawns.configuredWorld(service, BingoBridge.team(BingoBridge.HUNTERS), settings), "getIdentifier"));
        }
    }
    @Test void unsafeTerrainDoesNotFallBackOutsideTheSelectedRange() throws Exception {
        UUID hunter = player("Hunter"), prey = player("Prey");
        BingoBridge.join(hunter, BingoBridge.HUNTERS); BingoBridge.join(prey, BingoBridge.PREY);
        var settings = new ManhuntRuntime.Saved(); settings.hunterDimension = "minecraft:the_nether"; settings.preyDimension = "minecraft:the_end";
        var service = new SpawnFixture(); service.spreadPlayersFactory.reject = true;
        assertThrows(CompletionException.class, () -> ManhuntSpawns.createSpawnpoints(service, settings).join());
        assertFalse(service.updated.contains(BingoBridge.HUNTERS));
    }
    @Test void safeSpawnCallsMatchTheActualPackBinary() throws Exception {
        Class<?> spread = Class.forName("me.jfenn.bingo.common.spawn.SpreadPlayers");
        Class<?> chunk = Class.forName("me.jfenn.bingo.platform.block.ChunkPosition"), loaded = Class.forName("me.jfenn.bingo.platform.world.IChunk"), pos = Class.forName("me.jfenn.bingo.platform.block.BlockPosition");
        assertNotNull(spread.getDeclaredMethod("processChunkCoords", chunk));
        assertNotNull(spread.getDeclaredMethod("processChunk", chunk, loaded));
        assertEquals(boolean.class, spread.getDeclaredMethod("isValidSpawn", loaded, pos).getReturnType());
    }
    public record World(String identifier) {
        public String getIdentifier() { return identifier; }
        public CompletableFuture<Object> getChunkAsync(Object chunk) { return CompletableFuture.completedFuture(new Chunk()); }
        public boolean getHasCeiling() { return false; }
        public Object getBiome(Object pos) { return "safe"; }
    }
    public static final class Chunk { public Height getHeightmap(Object type) { return new Height(); } }
    public static final class Height { public int get(int x, int z) { return 71; } }
    public static final class Biomes { public boolean contains(Object biome) { return false; } }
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
        boolean reject;
        public Search forWorld(World world, long seed) { searched.add(world.identifier()); Search search = new Search(); search.reject = reject; return search; }
    }
    public final class Search {
        boolean reject;
        final Biomes invalidSpawnBiomes = new Biomes();
        public boolean isValidSpawn(Object chunk, Object ground) { return true; }
        public CompletableFuture<Object> findSpawnPosAsync(Object chunk) { return CompletableFuture.completedFuture(make("me.jfenn.bingo.platform.block.BlockPosition", 1, 70, 1)); }
        public Object processChunkCoords(Object chunk) { return reject ? "unsafe" : new Success(null); }
        public Success processChunk(Object chunk, Object loaded) {
            return new Success(make("me.jfenn.bingo.platform.block.BlockPosition", (int) call(chunk, "getX") * 16 + 8, 70, (int) call(chunk, "getZ") * 16 + 8));
        }
        public CompletableFuture<Map<Object, Object>> spreadAsync(List<Object> teams, int distance) {
            Map<Object, Object> positions = new HashMap<>();
            map(state, "getTeams").forEach((key, team) -> {
                if (teams.contains(team)) positions.put(key, make("me.jfenn.bingo.platform.block.BlockPosition", 1, 70, 1));
            });
            return CompletableFuture.completedFuture(positions);
        }
    }
    public record Success(Object result) { public Object getResult() { return result; } }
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
        return makeCard(id, null, 1L, entries, Map.of(), options, 0);
    }
    private static Object cardWithObjectives(Object original, Object entries, Map<?, ?> objectives) {
        return makeCard((UUID) call(original, "getId"), null, 1L, entries, objectives, call(original, "getOptions"), 0);
    }
    private static Object makeCard(UUID id, Object next, long seed, Object entries, Map<?, ?> objectives, Object options, int ticks) {
        String type = "me.jfenn.bingo.common.card.BingoCard";
        if (!BingoCards.MODERN)
            return make(type, id, next == null ? null : call(next, "getId"), seed, entries, objectives, options, ticks);
        Object card = make(type, id, seed, entries, objectives, options, ticks, 0);
        return next == null ? card : call(card, "withNextCard", next);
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
    private record Fixture(Object state, Object options, Object playerManager, Object gameService, Object cardService, Object objectiveManager, Object eventBus) {
        public void onCardCompleted(Object team, Object card, boolean winner, Object stalemate) {
            list(team, "getCompletedCards").add(make("me.jfenn.bingo.common.team.TeamCompletedCard", card,
                    java.time.Instant.now(), winner, null, call(team, "getScore")));
            Object condition = call(options, "getWinCondition");
            if (condition.getClass().getSimpleName().equals("Cards") && (int) call(team, "countCards") >= (int) call(condition, "getCards"))
                call(team, "setState", make("me.jfenn.bingo.common.team.TeamState$Finished", java.time.Instant.now()));
        }
    }
    public final class Game {
        final Object teamService;
        final List<Object> endReasons = new ArrayList<>();
        final ViewOptions optionsService = new ViewOptions();
        Game(Object service) { teamService = service; }
        public void end(Object reason) {
            endReasons.add(reason); call(state, "setEndedAt", java.time.Instant.now());
            call(state, "setState", staticField("me.jfenn.bingo.api.state.GameState", "POSTGAME"));
        }
    }
    public final class ViewOptions { final Views cardViewService = new Views(); }
    public final class Views {
        int cleared, refreshed;
        public void sendClearDisplayPacket(Object player) { cleared++; }
        public void sendUpdatePackets(Object player) { refreshed++; }
    }
    public final class Objectives { public void init(Object card) { call(card, "setInitialized", true); } }
    private boolean emptyObjectivePool;
    private int emptyDraws;
    public final class Cards {
        private final ScopedData data = scopedData;
        public Object generate(UUID id, long seed, Object options, Set<?> excluded) {
            drawExclusions.add(Set.copyOf(excluded));
            var generated = card(id, options);
            if (!emptyObjectivePool || !excluded.contains("all") && !excluded.contains("test_0")) return generated;
            emptyDraws++;
            var free = make("me.jfenn.bingo.common.card.objective.BingoObjective$FreeSpace");
            var tile = make("me.jfenn.bingo.common.card.BingoCardEntry", call(free, "getId"), null, null, null);
            return cardWithObjectives(generated, Collections.nCopies(25, tile), Map.of(call(free, "getId"), free));
        }
        public Object replaceEntries(Object original, long seed, List<?> replace, Set<?> excluded) {
            var entries = new ArrayList<>(list(original, "getEntries"));
            for (var entry : replace) {
                assertTrue(excluded.contains(call(entry, "getObjectiveId")));
                int index = entries.indexOf(entry);
                entries.set(index, make("me.jfenn.bingo.common.card.BingoCardEntry", "safe_" + index, null, null, null));
            }
            var updated = cardWithObjectives(original, entries, Map.of());
            BingoCards.replace(state, original, updated);
            return updated;
        }
        public void createInitialCards() {
            list(state, "getCards").clear();
            for (Object opts : list(options, "getCards")) addCard(card(UUID.randomUUID(), opts));
            call(state, "resetTeamCards");
        }
        public void createInitialCards(Object transform) {
            call(state, "removeAllCards");
            map(options, "getCardOptions").forEach((id, opts) -> {
                Object generated = card(UUID.randomUUID(), opts);
                addCard(call(transform, "invoke", id, generated));
            });
            call(state, "resetTeamCards");
        }
    }
}
