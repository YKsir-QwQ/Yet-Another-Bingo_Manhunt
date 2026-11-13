package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.ManhuntMatch.Role;
import java.util.*;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Version-pinned integration. Original objective managers, card packets, lobby and results stay in use. */
public final class BingoBridge {
    public static final String HUNTERS = "bingo_red", PREY = "bingo_blue";
    private static Object checker;
    private static UUID configuredGame;
    private static boolean configuring;
    private static boolean deathVictory;
    private static final IdentityHashMap<Object, Map<String, Object>> blocked = new IdentityHashMap<>();
    private BingoBridge() {}
    public static void attach(Object instance) { checker = instance; configuredGame = null; }
    public static void detach() { checker = null; configuredGame = null; blocked.clear(); ManhuntSpawns.detach(); }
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
    public static void requireLobby() {
        if (!available()) throw new IllegalStateException("Bingo 尚未初始化");
        if (!(boolean) call(state(), "isLobbyMode")) throw new IllegalStateException("请先通过原 Bingo 入口进入大厅");
        if (!phase().equals("PREGAME")) throw new IllegalStateException("猎人游戏选项只能在赛前修改");
    }
    public static boolean mayConfigure(UUID player) {
        return hasPermission(player, "getCONFIGURE_GAME");
    }
    public static boolean mayJoin(UUID player) { return hasPermission(player, "getCOMMAND_JOIN"); }
    private static boolean hasPermission(UUID player, String getter) {
        if (!available()) return false;
        Object handle = call(field(checker, "playerManager"), "getPlayer", player);
        Object permission = call(singleton("me.jfenn.bingo.common.Permission"), getter);
        return handle != null && (boolean) call(field(checker, "permission"), "hasPermission", handle, permission);
    }
    private static Object teamService() { return field(field(checker, "gameService"), "teamService"); }
    /** Joins through Bingo's service on the server thread, without dispatching an asynchronous command. */
    public static void join(UUID uuid, String id) {
        requireLobby();
        if (!Set.of(HUNTERS, PREY).contains(id)) throw new IllegalArgumentException("无效的猎人游戏阵营");
        Object handle = call(field(checker, "playerManager"), "getPlayer", uuid);
        if (handle == null) throw new IllegalStateException("玩家不在当前 Bingo 服务器中");
        Object service = teamService();
        Object template = team(id);
        if (template == null) {
            Object preset = null;
            for (var entry : map(field(service, "data"), "getTeamPresets").entrySet())
                if (id.equals(teamKeyId(entry.getKey()))) preset = entry.getValue();
            if (preset == null) throw new IllegalStateException("Bingo 缺少阵营预设：" + id);
            template = call(staticField("me.jfenn.bingo.common.team.BingoTeam", "Companion"), "fromPreset", id, preset);
        }
        call(service, "joinTeam", handle, template);
        refreshRosters();
        Object actual = call(service, "getPlayerTeam", handle);
        if (actual == null || !id.equals(teamId(actual)) || !players(id).contains(uuid))
            throw new IllegalStateException("Bingo 未能保存选队，请重新选择阵营");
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
    static String rosterError() {
        refreshRosters();
        int hunters = players(HUNTERS).size(), prey = players(PREY).size();
        if (hunters == 0 || prey == 0) return "猎人和猎物阵营都至少需要一名玩家（猎人：" + hunters + "，猎物：" + prey + "）";
        for (Object t : teams())
            if (!List.of(HUNTERS, PREY).contains(teamId(t)) && !((Collection<?>) call(t, "getPlayers")).isEmpty())
                return "仅可加入红队（猎人）或蓝队（猎物），其他玩家请选择旁观";
        return null;
    }
    public static String snapshotOptions() {
        Object serializer = call(staticField("me.jfenn.bingo.common.options.BingoOptions", "Companion"), "serializer");
        return (String) call(staticCall("me.jfenn.bingo.common.utils.JsonKt", "getJson"), "encodeToString", serializer, field(checker, "options"));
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
        for (String property : List.of("Cards", "WinCondition", "EndGameWhen", "TeamAutoShuffle", "TimeLimit"))
            call(options, "set" + property, call(previous, "get" + property));
        for (String property : List.of("PlayerKit", "TeamKit"))
            call(options, "set" + property, call(previous, "is" + property));
        configuredGame = null;
        call(field(checker, "cardService"), "createInitialCards");
    }
    public static void configureCards() {
        var runtime = ManhuntRuntime.current();
        if (configuring || runtime == null || !runtime.enabled() || !available() || !phase().equals("PREGAME")) return;
        configuring = true;
        try {
            Object options = field(checker, "options");
            Object hunterOptions = newOptions(runtime.data.hunterDifficulty, runtime.data.hunterCounts);
            Object preyOptions = newOptions(runtime.data.preyDifficulty, runtime.data.preyCounts);
            // Exactly two independent cards, never lockout/inventory/replace-goals mode.
            call(options, "setCards", new ArrayList<>(List.of(hunterOptions, preyOptions)));
        } finally { configuring = false; }
        configureCardsInternal();
    }
    private static void configureCardsInternal() {
        Object options = field(checker, "options");
        call(options, "setWinCondition", construct("me.jfenn.bingo.api.options.BingoWinCondition$Cards", new Class<?>[]{int.class}, 1));
        call(options, "setEndGameWhen", singleton("me.jfenn.bingo.api.options.EndWhen$FirstWin"));
        call(options, "setTeamAutoShuffle", false);
        call(options, "setPlayerKit", false); call(options, "setTeamKit", false);
        call(options, "setTimeLimit", (Object) null);
        Object service = field(checker, "cardService");
        List<Object> cardOptions = list(options, "getCards");
        long seed = (long) call(state(), "getRandomSeed");
        Object hunter = call(service, "generate", UUID.randomUUID(), seed, cardOptions.get(0), Set.of());
        Set<String> exclude = new HashSet<>();
        for (Object entry : list(hunter, "getEntries")) exclude.add((String) call(entry, "getObjectiveId"));
        Object prey = call(service, "generate", UUID.randomUUID(), seed + 31, cardOptions.get(1), exclude);
        cards().clear(); cards().add(hunter); cards().add(prey);
        // Hunt objectives are processed first: a simultaneous capture seals before prey scoring.
        assignCards(); configuredGame = gameId();
    }
    static Object newOptions(String difficulty, List<Integer> custom) {
        Object options = construct("me.jfenn.bingo.common.options.BingoCardOptions", new Class<?>[]{});
        call(options, "setItemDistribution", dev.yksir.bingomanhunt.core.BingoDifficulty.effective(difficulty, custom));
        return options;
    }
    public static void assignCards() {
        if (cards().size() != 2) throw new IllegalStateException("Manhunt requires exactly two Bingo cards");
        for (String id : List.of(HUNTERS, PREY)) {
            Object team = team(id); if (team == null) continue;
            UUID cardId = (UUID) call(cards().get(id.equals(HUNTERS) ? 0 : 1), "getId");
            call(team, "setState", construct("me.jfenn.bingo.common.team.TeamState$Playing", new Class<?>[]{UUID.class}, cardId));
        }
    }
    public static String validateStart() {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled()) return null;
        if (!lobby()) return "请在 Bingo 大厅中开始猎人游戏";
        String error = rosterError();
        if (error != null) return error;
        String settingsError = runtime.validateRoleSettings();
        if (settingsError != null) return settingsError;
        if (!Objects.equals(configuredGame, gameId())) configureCards();
        Object options = field(checker, "options");
        call(options, "setTeamAutoShuffle", false); call(options, "setPlayerKit", false); call(options, "setTeamKit", false);
        assignCards(); return null;
    }
    public static void cardsReset() { configuredGame = null; configureCards(); }
    public static void optionsChanged() {
        call(field(checker, "eventBus"), "emit", singleton("me.jfenn.bingo.common.event.model.OptionsChangedEvent"), singleton("kotlin.Unit"));
    }
    /** Reorder existing entries and retain the original objective objects, including partial progress. */
    static Object reorderedCard(Object card, int[] order) {
        ManhuntMatch.validatePermutation(order);
        List<Object> entries = list(card, "getEntries");
        List<Object> reordered = new ArrayList<>(25);
        for (int i : order) reordered.add(entries.get(i));
        Object result = construct("me.jfenn.bingo.common.card.BingoCard", new Class<?>[]{UUID.class, UUID.class,
                        long.class, List.class, Map.class, call(card, "getOptions").getClass(), int.class},
                call(card, "getId"), call(card, "getNextCardId"), call(card, "getSeed"), reordered,
                call(card, "getObjectives"), call(card, "getOptions"), call(card, "getTicks"));
        call(result, "setInitialized", call(card, "isInitialized"));
        return result;
    }
    public static void shuffleCards(ManhuntMatch match) {
        var random = java.util.concurrent.ThreadLocalRandom.current();
        int[] hunters = ManhuntMatch.shuffleOrder(random), prey = ManhuntMatch.shuffleOrder(random);
        Object hunterCard = reorderedCard(cards().get(0), hunters);
        Object preyCard = reorderedCard(cards().get(1), prey);
        match.permute(hunters, prey);
        cards().set(0, hunterCard); cards().set(1, preyCard);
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
        var match = match();
        if (match == null || role(card) != Role.PREY) return;
        blocked.clear();
        List<Object> entries = list(card, "getEntries");
        Map<Object, Object> objectives = map(card, "getObjectives");
        for (int i = 0; i < 25; i++) if (match.sealed(i)) {
            Object objective = objectives.get(call(entries.get(i), "getObjectiveId"));
            Map<String, Object> snapshot = new HashMap<>();
            for (String property : List.of("Players", "PlayersHolding", "TeamsAchieved", "TeamsLost", "TeamsProgress"))
                snapshot.put(property, new HashMap<>(map(objective, "get" + property)));
            blocked.put(objective, snapshot);
        }
    }
    public static void afterObjectives(Object card) {
        var match = match(); if (match == null) return;
        Role role = role(card); if (role == null) return;
        if (role == Role.PREY) {
            blocked.forEach((objective, snapshot) -> snapshot.forEach((property, value) -> call(objective, "set" + property, value)));
            blocked.clear();
        }
        List<Object> entries = list(card, "getEntries");
        Map<Object, Object> objectives = map(card, "getObjectives");
        for (int i = 0; i < 25; i++) {
            Object objective = objectives.get(call(entries.get(i), "getObjectiveId"));
            if ((boolean) call(objective, "hasTeamAchieved", role == Role.HUNTER ? HUNTERS : PREY)) {
                if (role == Role.HUNTER) match.hunterCapture(i); else match.preyCapture(i);
            }
        }
    }
    public static Role role(Object card) {
        if (!available() || cards().size() != 2) return null;
        UUID id = (UUID) call(card, "getId");
        if (id.equals(call(cards().get(0), "getId"))) return Role.HUNTER;
        if (id.equals(call(cards().get(1), "getId"))) return Role.PREY;
        return null;
    }
    public static Object score(Object card, Object team) {
        var match = match(); if (match == null) return null;
        Role role = role(card); if (role == null) return null;
        if (!teamId(team).equals(role == Role.HUNTER ? HUNTERS : PREY)) return null;
        return construct("me.jfenn.bingo.common.team.TeamScore", new Class<?>[]{int.class, int.class, int.class},
                match.items(role), role == Role.PREY ? match.lines() : 0, 0);
    }
    public static void huntersWin() {
        Object hunter = team(HUNTERS);
        deathVictory = true;
        try {
            call(checker, "onCardCompleted", hunter, cards().getFirst(), true, null);
            call(field(checker, "gameService"), "end", singleton("me.jfenn.bingo.common.game.GameEndReason$Bingo"));
        } finally { deathVictory = false; }
    }
    public static boolean blockHunterBingo(Object team) {
        return !deathVictory && match() != null && teamId(team).equals(HUNTERS);
    }
    public static ManhuntMatch match() {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled() || !phase().equals("PLAYING")) return null;
        runtime.ensureMatch();
        return runtime.match;
    }
}
