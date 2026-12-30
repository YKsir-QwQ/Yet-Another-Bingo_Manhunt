package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.ManhuntMatch.Role;
import java.util.*;
import me.jfenn.bingo.common.card.objective.BingoObjective;
import me.jfenn.bingo.common.data.ScopedData;
import me.jfenn.bingo.common.menu.MenuState;
import me.jfenn.bingo.common.state.BingoState;
import net.minecraft.network.chat.Component;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Version-pinned integration. Original objective managers, card packets, lobby and results stay in use. */
public final class BingoBridge {
    public static final String HUNTERS = "bingo_red", PREY = "bingo_blue";
    private static Object checker;
    private static UUID configuredGame;
    private static boolean configuring;
    private static boolean deathVictory;
    private static boolean finishingTimeout;
    private static final Map<String, UUID> pendingFactionCards = new LinkedHashMap<>();
    private static final IdentityHashMap<Object, ObjectiveSnapshot> blocked = new IdentityHashMap<>();
    private BingoBridge() {}
    private static Class<?> type(String name) {
        try { return Class.forName(name); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }
    public static void attach(Object instance) {
        checker = instance; configuredGame = null;
        var runtime = ManhuntRuntime.current();
        if (runtime != null && phase().equals("PREGAME")) runtime.restoreRules();
    }
    public static void detach() { checker = null; configuredGame = null; blocked.clear(); pendingFactionCards.clear(); ManhuntSpawns.detach(); }
    public static boolean available() { return checker != null; }
    public static Object state() { return field(checker, "state"); }
    public static String phase() { return available() ? phaseOf(call(state(), "getState")) : "UNINITIALIZED"; }
    static String phaseOf(Object gameState) {
        return call(gameState, "getIdentifier").toString().toUpperCase(Locale.ROOT);
    }
    public static UUID gameId() { return (UUID) call(state(), "getGameId"); }
    public static List<Object> cards() { return list(state(), "getCards"); }
    public static Collection<Object> teams() { return map(state(), "getTeams").values(); }
    public static String teamId(Object team) { return (String) call(team, "getId"); }
    public static Object team(String id) { return teams().stream().filter(t -> teamId(t).equals(id)).findFirst().orElse(null); }
    public static Set<UUID> players(String id) {
        Object team = team(id);
        if (team == null) return Set.of();
        Set<UUID> ids = new HashSet<>();
        for (Object player : (Collection<?>) call(team, "getPlayers")) ids.add((UUID) call(player, "getUuid"));
        return ids;
    }
    public static boolean lobby() { return available() && phase().equals("PREGAME") && (boolean) call(state(), "isLobbyMode"); }
    public static boolean preparingRound() { return available() && Set.of("PREGAME", "STARTING_NEXT_ROUND").contains(phase()); }
    public static void requireLobby() {
        if (!available()) throw new IllegalStateException("bingo_manhunt.error.wait");
        if (!(boolean) call(state(), "isLobbyMode")) throw new IllegalStateException("bingo_manhunt.error.enter");
        if (!phase().equals("PREGAME")) throw new IllegalStateException("bingo_manhunt.error.pregame");
    }
    public static boolean mayConfigure(UUID player) { return hasPermission(player, "getOptions", "getCONFIGURE_GAME"); }
    public static boolean mayJoin(UUID player) { return hasPermission(player, "getTeamJoin", "getCOMMAND_JOIN"); }
    private static boolean hasPermission(UUID player, String node, String legacy) {
        if (!available()) return false;
        Object handle = call(field(checker, "playerManager"), "getPlayer", player);
        if (handle == null) return false;
        Object permissions = field(checker, "permission");
        if (BingoCards.MODERN) return (boolean) call(call(permissions, node), "check", handle);
        Object permission = call(singleton("me.jfenn.bingo.common.Permission"), legacy);
        return (boolean) call(permissions, "hasPermission", handle, permission);
    }
    private static Object teamService() { return field(field(checker, "gameService"), "teamService"); }
    public static Object playerTeam(UUID player) {
        if (!available()) return null;
        Object handle = call(field(checker, "playerManager"), "getPlayer", player);
        return handle == null ? null : call(teamService(), "getPlayerTeam", handle);
    }
    public static String teamName(Object team) {
        return call(team, "getName", field(checker, "text"), false, false, false, null).toString();
    }
    public static void rememberParticipants() {
        var runtime = ManhuntRuntime.current(); if (runtime == null || !available()) return;
        if (!gameId().equals(runtime.data.participantsGame)) runtime.resetRoundState();
        Set<UUID> participants = new HashSet<>();
        for (Object team : teams()) participants.addAll(players(teamId(team)));
        participants.removeAll((Set<?>) call(state(), "getPlayersSpectatingIds"));
        runtime.data.participantsGame = gameId(); runtime.data.participants = participants;
        runtime.data.participantsLocked = phase().equals("PLAYING"); runtime.save();
    }
    /** Joins through Bingo's service on the server thread, without dispatching an asynchronous command. */
    public static void join(UUID uuid, String id) {
        requireLobby();
        if (!Set.of(HUNTERS, PREY).contains(id)) throw new IllegalArgumentException("bingo_manhunt.error.team");
        Object handle = call(field(checker, "playerManager"), "getPlayer", uuid);
        if (handle == null) throw new IllegalStateException("bingo_manhunt.error.player");
        Object service = teamService();
        Object template = team(id);
        if (template == null) {
            Object preset = null;
            for (var entry : map(field(service, "data"), "getTeamPresets").entrySet())
                if (id.equals(teamKeyId(entry.getKey()))) preset = entry.getValue();
            if (preset == null) throw new IllegalStateException("bingo_manhunt.error.preset");
            template = call(staticField("me.jfenn.bingo.common.team.BingoTeam", "Companion"), "fromPreset", id, preset);
        }
        call(service, "joinTeam", handle, template);
        refreshRosters();
        Object actual = call(service, "getPlayerTeam", handle);
        if (actual == null || !id.equals(teamId(actual)) || !players(id).contains(uuid))
            throw new IllegalStateException("bingo_manhunt.error.join");
        assignCards();
    }
    /** Reconcile online scoreboard membership before validating Start, including vanilla /team changes. */
    public static void refreshRosters() {
        Object service = teamService();
        for (Object handle : (Collection<?>) call(field(checker, "playerManager"), "getPlayers")) {
            UUID uuid = (UUID) call(handle, "getUuid");
            Object actual = call(service, "getPlayerTeam", handle);
            for (Object candidate : teams())
                if (candidate != actual) call(candidate, "removePlayer", uuid);
            if (actual != null) call(actual, "addPlayer", call(handle, "getProfile"));
        }
    }
    static Component rosterError() {
        refreshRosters();
        int hunters = players(HUNTERS).size(), prey = players(PREY).size();
        if (hunters == 0 || prey == 0) return Component.translatable("bingo_manhunt.start.teams", hunters, prey);
        for (Object t : teams())
            if (!List.of(HUNTERS, PREY).contains(teamId(t)) && !((Collection<?>) call(t, "getPlayers")).isEmpty())
                return Component.translatable("bingo_manhunt.start.choose");
        return null;
    }
    public static String snapshotOptions() {
        Object serializer = call(staticField("me.jfenn.bingo.common.options.BingoOptions", "Companion"), "serializer");
        return (String) call(staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson"), "encodeToString", serializer, field(checker, "options"));
    }
    public static void applyRules(String saved) {
        Object serializer = call(staticField("me.jfenn.bingo.common.options.BingoOptions", "Companion"), "serializer");
        Object previous = call(staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson"), "decodeFromString", serializer, saved);
        call(field(checker, "options"), "copyFrom", previous);
        syncCardRequirement();
        applyFactionGoals();
    }
    public static void syncCardRequirement() {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled() || !available()) return;
        Object condition = call(field(checker, "options"), "getWinCondition");
        if (condition.getClass().getSimpleName().equals("Cards")) runtime.data.preyCards = Math.max(1, (int) call(condition, "getCards"));
        else useFactionCards(); // Old lobbies can still carry Infinite or ReplaceGoals.
    }
    /** Native subpages live outside the root component that Manhunt replaces. Keep start warnings intact. */
    static void enterHuntLobby() {
        if (!ManhuntSpawns.active() || !available() || !preparingRound()) return;
        HuntLockout.clear(state());
        useFactionCards();
        var bingo = (BingoState) state();
        var menu = bingo.getMenu();
        if (menu instanceof MenuState.Features || menu instanceof MenuState.Goal || menu instanceof MenuState.Items
                || menu instanceof MenuState.ResetPrompt) bingo.setMenu(MenuState.Root.INSTANCE);
    }
    public static void useFactionCards() {
        call(field(checker, "options"), "setWinCondition", construct("me.jfenn.bingo.api.options.BingoWinCondition$Cards", new Class<?>[]{int.class}, ManhuntRuntime.current().data.preyCards));
    }
    private static Object copyCardOptions(Object options) {
        Object serializer = call(staticField("me.jfenn.bingo.common.options.BingoCardOptions", "Companion"), "serializer");
        Object json = staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson");
        return call(json, "decodeFromString", serializer, call(json, "encodeToString", serializer, options));
    }
    public static void restoreOptions(String saved) {
        Object previous;
        if (saved == null) {
            // 0.1.2 did not retain pre-Manhunt settings. Restore only the fields that it replaced.
            previous = construct("me.jfenn.bingo.common.options.BingoOptions", new Class<?>[]{});
        } else {
            Object serializer = call(staticField("me.jfenn.bingo.common.options.BingoOptions", "Companion"), "serializer");
            previous = call(staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson"), "decodeFromString", serializer, saved);
        }
        Object options = field(checker, "options");
        BingoCards.restore(options, previous);
        for (String property : List.of("WinCondition", "EndGameWhen", "StalemateBehavior", "TeamAutoShuffle", "TimeLimit"))
            call(options, "set" + property, call(previous, "get" + property));
        for (String property : List.of("PlayerKit", "TeamKit"))
            call(options, "set" + property, call(previous, "is" + property));
        configuredGame = null;
        BingoCards.createInitial(field(checker, "cardService"));
    }
    public static void configureCards() {
        var runtime = ManhuntRuntime.current();
        if (configuring || runtime == null || !runtime.enabled() || !preparingRound()) return;
        configuring = true;
        try {
            Object options = field(checker, "options");
            List<Object> previous = BingoCards.options(options);
            Object hunterOptions = previous.isEmpty() ? newOptions(runtime.data.hunterDifficulty, runtime.data.hunterCounts) : copyCardOptions(previous.getFirst());
            Object preyOptions = previous.isEmpty() ? newOptions(runtime.data.preyDifficulty, runtime.data.preyCounts) : copyCardOptions(previous.get(Math.min(1, previous.size() - 1)));
            hunterOptions = BingoCards.factionOptions(hunterOptions, 0, ManhuntGoals.nativeGoal(ManhuntGoals.HUNTER), runtime.counts("hunter"));
            preyOptions = BingoCards.factionOptions(preyOptions, 1, ManhuntGoals.nativeGoal(runtime.data.preyGoal), runtime.counts("prey"));
            // Start with one independent card per faction; native multi-card play may append cards.
            var cardOptions = new ArrayList<>(List.of(hunterOptions, preyOptions));
            if (BingoCards.MODERN) call(options, "setTeamCards", new LinkedHashMap<>());
            else call(options, "setCards", cardOptions);
            configureCardsInternal(cardOptions);
        } finally { configuring = false; }
    }
    private static void configureCardsInternal(List<Object> cardOptions) {
        Object options = field(checker, "options");
        call(options, "setEndGameWhen", singleton("me.jfenn.bingo.api.options.EndWhen$FirstWin"));
        call(options, "setStalemateBehavior", staticField("me.jfenn.bingo.api.options.StalemateBehavior", "NOTHING"));
        call(options, "setTeamAutoShuffle", false);
        call(options, "setPlayerKit", false); call(options, "setTeamKit", false);
        long seed = (long) call(state(), "getRandomSeed");
        Object hunter = generateFactionCard(Role.HUNTER, seed, cardOptions.get(0), Set.of());
        Set<String> exclude = new HashSet<>();
        for (Object entry : list(hunter, "getEntries")) exclude.add((String) call(entry, "getObjectiveId"));
        Object prey = generateFactionCard(Role.PREY, seed + 31, cardOptions.get(1), exclude);
        BingoCards.replaceAll(state(), List.of(hunter, prey));
        for (Object card : cards()) call(field(checker, "objectiveManager"), "init", card);
        // Hunt objectives are processed first: a simultaneous capture seals before prey scoring.
        assignCards(); configuredGame = gameId();
    }
    private static Object generateFactionCard(Role role, long seed, Object options, Set<String> excluded) {
        Object service = field(checker, "cardService");
        // Use the explicit role even before team assignment, including Bingo 2 without seed indices.
        var filtered = DeathObjectives.exclude((ScopedData) field(service, "data"), role == Role.PREY, excluded);
        return call(service, "generate", UUID.randomUUID(), seed, options, filtered);
    }

    /** A lobby can have cards from before the hardcore switch or from an older save. */
    static void repairDeathGoals() {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled() && !runtime.data.hardcore || !preparingRound()) return;
        Object service = field(checker, "cardService");
        var data = (ScopedData) field(service, "data");
        boolean changed = false;
        for (Object card : List.copyOf(cards())) {
            boolean prey = runtime.enabled() && role(card) == Role.PREY;
            if (!DeathObjectives.restricted(prey)) continue;
            var invalid = list(card, "getEntries").stream()
                    .filter(entry -> DeathObjectives.blocked(data, prey, (String) call(entry, "getObjectiveId"))).toList();
            if (invalid.isEmpty()) continue;
            var excluded = new HashSet<String>();
            if (runtime.enabled()) for (Object other : cards()) {
                if (other == card) continue;
                for (Object entry : list(other, "getEntries")) excluded.add((String) call(entry, "getObjectiveId"));
            }
            // Bingo replaces only these cells, retaining card IDs, unaffected tiles and team assignments.
            Object updated = call(service, "replaceEntries", card, call(card, "getSeed"), invalid,
                    DeathObjectives.exclude(data, prey, excluded));
            call(field(checker, "objectiveManager"), "init", updated);
            changed = true;
        }
        if (changed) refreshCards();
    }
    static Object newOptions(String difficulty, List<Integer> custom) {
        Object options = construct("me.jfenn.bingo.common.options.BingoCardOptions", new Class<?>[]{});
        return BingoCards.withDistribution(options, dev.yksir.bingomanhunt.core.BingoDifficulty.effective(difficulty, custom));
    }
    public static void assignCards() {
        if (cards().size() < 2) throw new IllegalStateException("Manhunt requires two independent Bingo cards");
        if (phase().equals("PLAYING")) return; // Preserve native multi-card progression and restored assignments.
        for (String id : List.of(HUNTERS, PREY)) {
            Object team = team(id); if (team == null) continue;
            UUID cardId = (UUID) call(cards().get(id.equals(HUNTERS) ? 0 : 1), "getId");
            BingoCards.syncTeam(state(), team, cardId);
        }
    }
    private static final String FREE_SPACE = new BingoObjective.FreeSpace().getId();
    private static boolean onlyFreeSpaces(Object card) {
        return list(card, "getEntries").stream().allMatch(tile -> FREE_SPACE.equals(call(tile, "getObjectiveId")));
    }
    public static Component validateStart() {
        var runtime = ManhuntRuntime.current();
        repairDeathGoals();
        if (runtime == null || !runtime.enabled()) return null;
        if (!preparingRound() || !(boolean) call(state(), "isLobbyMode")) return Component.translatable("bingo_manhunt.start.lobby");
        Component error = rosterError();
        if (error != null) return error;
        Component settingsError = runtime.validateRoleSettings();
        if (settingsError != null) return settingsError;
        HuntLockout.clear(state());
        runtime.rememberRules();
        if (!Objects.equals(configuredGame, gameId())) configureCards();
        if (onlyFreeSpaces(cards().getFirst())) return Component.translatable("bingo_manhunt.start.tasks");
        Object options = field(checker, "options");
        call(options, "setTeamAutoShuffle", false); call(options, "setPlayerKit", false); call(options, "setTeamKit", false);
        call(options, "setEndGameWhen", singleton("me.jfenn.bingo.api.options.EndWhen$FirstWin"));
        call(options, "setStalemateBehavior", staticField("me.jfenn.bingo.api.options.StalemateBehavior", "NOTHING"));
        assignCards(); return null;
    }
    public static void cardsReset() { configuredGame = null; configureCards(); }
    public static void restoreRulesAfterReset() {
        pendingFactionCards.clear();
        var runtime = ManhuntRuntime.current();
        if (runtime != null && available()) {
            if (runtime.chests != null) runtime.chests.checkRound();
            runtime.restoreRules();
        }
    }
    public static boolean rerollFromLobby() {
        if (!ManhuntSpawns.active() || !lobby()) return false;
        call(state(), "resetSeed", java.util.concurrent.ThreadLocalRandom.current().nextLong());
        configureCards(); refreshCards(); optionsChanged(); ManhuntRuntime.current().save();
        return true;
    }
    public static void abortSpawn(Throwable error) {
        var runtime = ManhuntRuntime.current();
        ManhuntMod.LOG.error("Could not find Manhunt spawnpoints in the selected range", error);
        if (runtime != null && runtime.enabled() && available() && phase().equals("STARTING")) {
            runtime.server.getPlayerList().broadcastSystemMessage(Component.translatable("bingo_manhunt.start.spawn"), false);
            call(state(), "changeState", field(checker, "eventBus"), staticField("me.jfenn.bingo.api.state.GameState", "PREGAME"));
        }
    }
    public static void refreshCards() {
        Object views = field(field(field(checker, "gameService"), "optionsService"), "cardViewService");
        for (Object player : (Collection<?>) call(field(checker, "playerManager"), "getPlayers")) {
            call(views, "sendClearDisplayPacket", player); call(views, "sendUpdatePackets", player);
        }
    }
    public static void optionsChanged() {
        call(field(checker, "eventBus"), "emit", singleton("me.jfenn.bingo.common.event.model.OptionsChangedEvent"), singleton("kotlin.Unit"));
    }
    public static void syncGoal(Object changedCard) {
        if (!ManhuntSpawns.active() || !available() || !phase().equals("PREGAME")) return;
        // Bingo 3's OptionsService writes a replacement before its RETURN hook runs.
        if (BingoCards.MODERN) changedCard = call(state(), "getCard", call(changedCard, "getId"));
        if (changedCard == null) return;
        Object goal = call(call(changedCard, "getOptions"), "getGoal");
        var role = role(changedCard);
        if (role == null) return;
        var data = ManhuntRuntime.current().data;
        if (role == Role.PREY) data.preyGoal = ManhuntGoals.fromNative(goal);
        applyFactionGoals();
    }
    public static void applyFactionGoals() {
        if (!ManhuntSpawns.active() || !available()) return;
        if (phase().equals("PLAYING")) HuntLockout.clear(state());
        var data = ManhuntRuntime.current().data;
        for (Object card : cards()) {
            Role role = role(card); if (role == null) continue;
            Object goal = ManhuntGoals.nativeGoal(role == Role.HUNTER ? ManhuntGoals.HUNTER : data.preyGoal);
            Object current = call(card, "getOptions");
            if (goal.equals(call(current, "getGoal"))) continue;
            Object updated = BingoCards.withGoal(current, goal);
            if (BingoCards.MODERN) BingoCards.replace(state(), card, BingoCards.withOptions(card, updated));
        }
        if (BingoCards.MODERN) return;
        List<Object> options = BingoCards.options(field(checker, "options"));
        if (options.size() >= 2) {
            call(options.get(0), "setGoal", ManhuntGoals.nativeGoal(ManhuntGoals.HUNTER));
            call(options.get(1), "setGoal", ManhuntGoals.nativeGoal(data.preyGoal));
        }
    }
    public static Object activeCard(String faction) {
        Object team = team(faction);
        Object id = team == null ? null : call(team, "getCardId");
        return id == null ? null : cards().stream().filter(card -> id.equals(call(card, "getId"))).findFirst().orElse(null);
    }
    private static void rememberObjectives(Object card, Role role, boolean resetChanged) {
        var runtime = ManhuntRuntime.current();
        List<String> ids = list(card, "getEntries").stream().map(entry -> (String) call(entry, "getObjectiveId")).toList();
        List<String> previous = role == Role.HUNTER ? runtime.data.hunterObjectives : runtime.data.preyObjectives;
        UUID id = (UUID) call(card, "getId"), oldId = role == Role.HUNTER ? runtime.data.hunterCard : runtime.data.preyCard;
        if (resetChanged && previous != null && previous.size() == 25)
            for (int i = 0; i < 25; i++) if ((oldId != null && !id.equals(oldId)) || !ids.get(i).equals(previous.get(i))) runtime.match.resetSlot(role, i);
        if (role == Role.HUNTER) { runtime.data.hunterObjectives = ids; runtime.data.hunterCard = id; }
        else { runtime.data.preyObjectives = ids; runtime.data.preyCard = id; }
    }
    /** Reorder existing entries and retain the original objective objects, including partial progress. */
    static Object reorderedCard(Object card, int[] order) {
        ManhuntMatch.validatePermutation(order);
        List<Object> entries = list(card, "getEntries");
        List<Object> reordered = new ArrayList<>(25);
        for (int i : order) reordered.add(entries.get(i));
        return BingoCards.copy(card, reordered, call(card, "getOptions"));
    }
    public static void shuffleCards(ManhuntMatch match) {
        Object oldHunter = activeCard(HUNTERS), oldPrey = activeCard(PREY);
        if (oldHunter == null || oldPrey == null) return;
        var random = java.util.concurrent.ThreadLocalRandom.current();
        int[] hunters = ManhuntMatch.shuffleOrder(random), prey = ManhuntMatch.shuffleOrder(random);
        Object hunterCard = reorderedCard(oldHunter, hunters);
        Object preyCard = reorderedCard(oldPrey, prey);
        match.permute(hunters, prey);
        BingoCards.replace(state(), oldHunter, hunterCard); BingoCards.replace(state(), oldPrey, preyCard);
        rememberObjectives(hunterCard, Role.HUNTER, false); rememberObjectives(preyCard, Role.PREY, false);
        Object views = field(field(field(checker, "gameService"), "optionsService"), "cardViewService");
        for (String id : List.of(HUNTERS, PREY)) {
            Object team = team(id);
            if (team != null) call(views, "updateCard", team, false);
        }
        for (Object card : List.of(hunterCard, preyCard)) {
            Object event = construct("me.jfenn.bingo.common.event.model.CardShuffledEvent", new Class<?>[]{UUID.class}, call(card, "getId"));
            call(field(checker, "eventBus"), "emit", staticField(event.getClass().getName(), "Companion"), event);
        }
    }
    public static void beforeObjectives(Object card) {
        var runtime = ManhuntRuntime.current();
        if (runtime != null && runtime.teamSeals != null) runtime.teamSeals.before(card);
        if (runtime != null && !runtime.enabled()) return;
        var match = match();
        Role role = role(card);
        if (match == null || role == null) return;
        rememberObjectives(card, role, true);
        blocked.clear();
        List<Object> entries = list(card, "getEntries");
        Map<Object, Object> objectives = map(card, "getObjectives");
        for (int i = 0; i < 25; i++) if (match.sealed(role, i)) {
            Object objective = objectives.get(call(entries.get(i), "getObjectiveId"));
            blocked.put(objective, new ObjectiveSnapshot(objective, null));
        }
    }
    public static void afterObjectives(Object card) {
        var normal = ManhuntRuntime.current();
        if (normal != null && normal.teamSeals != null) normal.teamSeals.after();
        if (normal != null && !normal.enabled()) return;
        var match = match(); if (match == null) return;
        Role role = role(card); if (role == null) return;
        blocked.forEach((objective, snapshot) -> snapshot.restore(objective));
        blocked.clear();
        List<Object> entries = list(card, "getEntries");
        Map<Object, Object> objectives = map(card, "getObjectives");
        String faction = role == Role.HUNTER ? HUNTERS : PREY;
        boolean[] inventory = (boolean) call(call(card, "getOptions"), "isInventoryMode") ? new boolean[ManhuntMatch.SIZE] : null;
        for (int i = 0; i < ManhuntMatch.SIZE; i++) {
            Object objective = objectives.get(call(entries.get(i), "getObjectiveId"));
            boolean achieved = (boolean) call(objective, "hasTeamAchieved", faction);
            if (inventory != null) inventory[i] = achieved;
            else if (achieved) {
                if (role == Role.HUNTER) match.hunterCapture(i); else match.preyCapture(i);
            }
        }
        if (inventory != null) match.syncInventory(role, inventory);
    }
    public static Role role(Object card) {
        if (!available() || cards().size() < 2) return null;
        UUID id = (UUID) call(card, "getId");
        Object hunter = team(HUNTERS), prey = team(PREY);
        if (hunter != null && id.equals(call(hunter, "getCardId"))) return Role.HUNTER;
        if (prey != null && id.equals(call(prey, "getCardId"))) return Role.PREY;
        if (preparingRound() && ManhuntSpawns.active() && cards().size() == 2) {
            int index = cards().indexOf(card); if (index == 0) return Role.HUNTER; if (index == 1) return Role.PREY;
        }
        return null;
    }
    public static Object score(Object card, Object team) {
        var runtime = ManhuntRuntime.current();
        if (runtime != null && !runtime.enabled() && runtime.teamSeals != null) return runtime.teamSeals.score(card, team);
        var match = match(); if (match == null) return null;
        Role role = role(card); if (role == null) return null;
        if (!teamId(team).equals(role == Role.HUNTER ? HUNTERS : PREY)) return null;
        return construct("me.jfenn.bingo.common.team.TeamScore", new Class<?>[]{int.class, int.class, int.class},
                match.items(role), role == Role.PREY ? match.lines() : match.hunterLines(), call(team, "countCards"));
    }
    public static void huntersWin() {
        finishHunters(singleton("me.jfenn.bingo.common.game.GameEndReason$Bingo"));
    }
    private static void finishHunters(Object reason) {
        Object hunter = team(HUNTERS);
        Object options = field(checker, "options"), previous = call(options, "getWinCondition");
        deathVictory = true;
        try {
            // Death/timeout wins apply even if prey need several cards or play an infinite challenge.
            call(options, "setWinCondition", construct("me.jfenn.bingo.api.options.BingoWinCondition$Cards", new Class<?>[]{int.class}, 1));
            if (!(boolean) call(hunter, "isFinished")) call(checker, "onCardCompleted", hunter, activeCard(HUNTERS), true, null);
        } finally { call(options, "setWinCondition", previous); deathVictory = false; }
        call(field(checker, "gameService"), "end", reason);
    }
    static boolean preyHasWon() {
        Object prey = team(PREY);
        if (prey == null) return false;
        if ((boolean) call(prey, "isFinished")) return true;
        Object card = activeCard(PREY);
        if (card == null) return false;
        Object score = call(prey, "getPersistentScore");
        var match = ManhuntRuntime.current().match;
        Object goal = call(call(card, "getOptions"), "getGoal");
        boolean reached = goal.getClass().getSimpleName().equals("Lines")
                ? match.lines() + (int) call(score, "getLines") >= (int) call(goal, "getLines")
                : match.items(Role.PREY) + (int) call(score, "getItems") >= (int) call(goal, "getItems");
        Object condition = call(field(checker, "options"), "getWinCondition");
        if (!reached || condition.getClass().getSimpleName().equals("Infinite")) return false;
        int required = condition.getClass().getSimpleName().equals("Cards") ? (int) call(condition, "getCards") : 1;
        UUID current = (UUID) call(card, "getId");
        boolean recorded = list(prey, "getCompletedCards").stream().anyMatch(record -> current.equals(call(call(record, "getCard"), "getId")) && (boolean) call(record, "isWinner"));
        return (int) call(prey, "countCards") + (recorded ? 0 : 1) >= required;
    }
    public static boolean timeout(Object reason) {
        if (finishingTimeout || !ManhuntSpawns.active() || !available() || !phase().equals("PLAYING")
                || !reason.getClass().getSimpleName().equals("Timer") || call(state(), "getEndedAt") != null) return false;
        var runtime = ManhuntRuntime.current(); runtime.ensureMatch();
        if (runtime.settleHardcoreAllOut()) return true;
        runtime.match.timeout(preyHasWon()); runtime.save();
        finishingTimeout = true;
        try {
            if (runtime.match.winner() == ManhuntMatch.Winner.PREY) {
                Object prey = team(PREY);
                if (!(boolean) call(prey, "isFinished")) call(checker, "onCardCompleted", prey, activeCard(PREY), true, null);
                call(field(checker, "gameService"), "end", singleton("me.jfenn.bingo.common.game.GameEndReason$Bingo"));
            } else finishHunters(reason);
        } finally { finishingTimeout = false; }
        return true;
    }
    public static void resolveHardcoreTimeout(Object reason) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || runtime.enabled() || !runtime.data.hardcore || !phase().equals("PLAYING")
                || !reason.getClass().getSimpleName().equals("Timer") || call(state(), "getEndedAt") != null
                || teams().stream().anyMatch(team -> (boolean) call(team, "isFinished"))) return;
        Object leader = call(singleton("me.jfenn.bingo.common.scoring.ScoreService"), "getLeadingByItems", state(), false);
        if (leader != null) call(leader, "setState", construct("me.jfenn.bingo.common.team.TeamState$Finished", new Class<?>[]{java.time.Instant.class}, java.time.Instant.now()));
    }
    public static void finishHardcoreAllOut() {
        var runtime = ManhuntRuntime.current();
        // In a hunt the last prey death always settles the round, even when no hunter is alive.
        Object leader = runtime.enabled() ? team(HUNTERS)
                : call(singleton("me.jfenn.bingo.common.scoring.ScoreService"), "getLeadingByItems", state(), false);
        runtime.data.hardcoreAllOutWinner = leader == null ? null : teamId(leader);
        if (leader != null) call(leader, "setState", construct("me.jfenn.bingo.common.team.TeamState$Finished", new Class<?>[]{java.time.Instant.class}, java.time.Instant.now()));
        // Use a native non-forfeit ending; do not award a fake completed card or advance a faction board.
        call(field(checker, "gameService"), "end", singleton("me.jfenn.bingo.common.game.GameEndReason$Stalemate"));
    }
    public static boolean hardcoreAllOut() {
        var runtime = ManhuntRuntime.current();
        return runtime != null && runtime.data.hardcoreAllOut && gameId().equals(runtime.data.participantsGame);
    }
    public static Component hardcoreAllOutMessage() {
        var runtime = ManhuntRuntime.current();
        if (runtime.enabled()) return Component.translatable("bingo_manhunt.hardcore.all_out.hunters");
        String id = runtime.data.hardcoreAllOutWinner;
        return id == null ? Component.translatable("bingo_manhunt.hardcore.all_out.draw")
                : Component.translatable("bingo_manhunt.hardcore.all_out.win", teamName(team(id)));
    }
    public static boolean hardcoreTimerWinner() {
        var runtime = ManhuntRuntime.current();
        return runtime != null && !runtime.enabled() && runtime.data.hardcore && available()
                && teams().stream().anyMatch(team -> (boolean) call(team, "isFinished"));
    }
    public static boolean hunterTimeout() {
        var runtime = ManhuntRuntime.current();
        return runtime != null && runtime.enabled() && runtime.match != null && runtime.match.timedOut()
                && runtime.match.winner() == ManhuntMatch.Winner.HUNTERS;
    }
    /** Bingo records an elimination win as a completed card. Only replace the result text. */
    public static Component hunterEliminationMessage(Object reason) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled() || runtime.match == null || !available()
                || !gameId().equals(runtime.data.game) || hardcoreAllOut()
                || reason == null || !reason.getClass().getSimpleName().equals("Bingo")) return null;
        var match = runtime.match;
        return match.winner() == ManhuntMatch.Winner.HUNTERS && !match.timedOut() && match.livingPrey().isEmpty()
                ? Component.translatable("bingo_manhunt.elimination_win") : null;
    }
    public static boolean unsealedAchievement(Object objective, String team) {
        boolean achieved = (boolean) call(objective, "hasTeamAchieved", team);
        var runtime = ManhuntRuntime.current();
        if (runtime != null && !runtime.enabled() && runtime.teamSeals != null && runtime.teamSeals.sealed(objective, team)) return false;
        if (!achieved || !Set.of(PREY, HUNTERS).contains(team) || runtime == null || !runtime.enabled() || runtime.match == null) return achieved;
        Role faction = PREY.equals(team) ? Role.PREY : Role.HUNTER;
        Object card = activeCard(team); if (card == null) return achieved;
        List<Object> entries = list(card, "getEntries");
        for (int i = 0; i < entries.size(); i++)
            if (runtime.match.sealed(faction, i) && call(entries.get(i), "getObjectiveId").equals(call(objective, "getId"))) return false;
        return true;
    }
    public static boolean blockHunterBingo(Object team) {
        return !deathVictory && match() != null && teamId(team).equals(HUNTERS);
    }
    public static boolean factionCardCompleted(Object team, Object card, boolean winner, Object stalemate) {
        if (deathVictory) return false;
        var active = match();
        if (active == null) return false;
        String faction = teamId(team);
        boolean hunter = HUNTERS.equals(faction);
        if (!hunter && !PREY.equals(faction)) return false;
        Object condition = call(field(checker, "options"), "getWinCondition");
        String kind = condition.getClass().getSimpleName();
        int completed = (int) call(team, "countCards");
        int quota = kind.equals("Cards") ? (int) call(condition, "getCards") : 1;
        List<Object> history = list(team, "getCompletedCards");
        UUID cardId = (UUID) call(card, "getId");
        // A stale callback must not seal again or advance the replacement card.
        if (hunter && (!winner || !cardId.equals(call(team, "getCardId"))
                || active.items(Role.HUNTER) != ManhuntMatch.SIZE || onlyFreeSpaces(card))) return true;
        boolean recorded = history.stream().anyMatch(record -> cardId.equals(call(call(record, "getCard"), "getId")));
        if (!hunter && (!winner || (!kind.equals("Infinite") && completed + (recorded ? 0 : 1) >= quota))) return false;
        if (!recorded) {
            Object snapshot = call(card, BingoCards.MODERN ? "clone" : "copy");
            call(field(checker, "objectiveManager"), "init", snapshot);
            Object now = call(state(), "getUpdatedAt"); if (now == null) now = java.time.Instant.now();
            Object record = construct("me.jfenn.bingo.common.team.TeamCompletedCard", new Class<?>[]{card.getClass(), java.time.Instant.class,
                    boolean.class, type("me.jfenn.bingo.common.scoring.StalemateReason"), type("me.jfenn.bingo.common.team.TeamScore")},
                    snapshot, now, true, stalemate, call(team, "getScore"));
            history.add(record);
            // The hunter card is checked first. Seal before the prey card scores this tick.
            if (hunter) active.sealPreyBoard();
            ManhuntRuntime.current().save();
        }
        pendingFactionCards.put(faction, cardId);
        return true;
    }
    public static void advanceFactionCards() {
        if (pendingFactionCards.isEmpty()) return;
        Map<String, UUID> pending = new LinkedHashMap<>(pendingFactionCards); pendingFactionCards.clear();
        if (match() == null) return;
        Object prey = team(PREY); if (prey != null && (boolean) call(prey, "isFinished")) return;
        for (var entry : pending.entrySet()) {
            Object team = team(entry.getKey()), previous = activeCard(entry.getKey());
            if (team == null || previous == null || !entry.getValue().equals(call(previous, "getId"))) continue;
            Set<String> exclude = new HashSet<>();
            for (Object current : cards()) for (Object tile : list(current, "getEntries")) exclude.add((String) call(tile, "getObjectiveId"));
            Role role = entry.getKey().equals(HUNTERS) ? Role.HUNTER : Role.PREY;
            long nextSeed = (long) call(previous, "getSeed") + 1;
            Object next = generateFactionCard(role, nextSeed, copyCardOptions(call(previous, "getOptions")), exclude);
            // Small custom pools can be exhausted by excluding both live cards. Free spaces
            // score automatically, so never allow them to generate a chain of instant wins.
            if (role == Role.HUNTER && onlyFreeSpaces(next))
                next = generateFactionCard(role, nextSeed, copyCardOptions(call(previous, "getOptions")), Set.of());
            call(field(checker, "objectiveManager"), "init", next);
            BingoCards.replace(state(), previous, next);
            BingoCards.syncTeam(state(), team, (UUID) call(next, "getId"));
            for (int i = 0; i < 25; i++) ManhuntRuntime.current().match.resetSlot(role, i);
            rememberObjectives(next, role, false);
            call(team, "setCurrentScore", construct("me.jfenn.bingo.common.team.TeamScore", new Class<?>[]{int.class, int.class, int.class}, 0, 0, call(team, "countCards")));
            call(team, "setPersistentScore", construct("me.jfenn.bingo.common.team.TeamScore", new Class<?>[]{int.class, int.class, int.class}, 0, 0, 0));
            Object event = construct("me.jfenn.bingo.common.event.model.CardShuffledEvent", new Class<?>[]{UUID.class}, call(next, "getId"));
            call(field(checker, "eventBus"), "emit", staticField(event.getClass().getName(), "Companion"), event);
        }
        refreshCards(); ManhuntRuntime.current().save();
    }
    public static ManhuntMatch match() {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled() || !phase().equals("PLAYING")) return null;
        runtime.ensureMatch();
        return runtime.match;
    }
}
