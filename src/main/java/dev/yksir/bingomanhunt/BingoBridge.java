package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.ManhuntMatch;
import dev.yksir.bingomanhunt.core.ManhuntMatch.Role;
import java.util.*;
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
    private static final IdentityHashMap<Object, Map<String, Object>> blocked = new IdentityHashMap<>();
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
    public static Object playerTeam(UUID player) {
        if (!available()) return null;
        Object handle = call(field(checker, "playerManager"), "getPlayer", player);
        return handle == null ? null : call(teamService(), "getPlayerTeam", handle);
    }
    public static String teamName(Object team) {
        return call(team, "getName", field(checker, "text"), false, false, false, null).toString();
    }
    public static void selectSpectator(UUID player) {
        requireLobby();
        if (!mayJoin(player)) throw new IllegalStateException("没有选择观战的权限");
        joinSpectator(player);
        refreshRosters(); optionsChanged(); ManhuntRuntime.current().broadcast();
    }
    public static void joinSpectator(UUID player) {
        Object handle = call(field(checker, "playerManager"), "getPlayer", player);
        if (handle != null) call(teamService(), "joinSpectators", handle);
    }
    public static boolean selectedSpectator(UUID player) {
        return available() && ((Set<?>) call(state(), "getPlayersSpectatingIds")).contains(player);
    }
    public static void rememberParticipants() {
        var runtime = ManhuntRuntime.current(); if (runtime == null || !available()) return;
        if (!gameId().equals(runtime.data.participantsGame)) {
            runtime.data.hardcoreAllOut = false; runtime.data.hardcoreAllOutWinner = null;
            runtime.data.offlineTicks.clear(); runtime.data.pendingOfflineDeaths.clear(); runtime.data.participantNames.clear();
        }
        Set<UUID> participants = new HashSet<>();
        for (Object team : teams()) participants.addAll(players(teamId(team)));
        participants.removeIf(BingoBridge::selectedSpectator);
        runtime.data.participantsGame = gameId(); runtime.data.participants = participants;
        runtime.data.participantsLocked = phase().equals("PLAYING"); runtime.save();
    }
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
        for (String property : List.of("Cards", "WinCondition", "EndGameWhen", "StalemateBehavior", "TeamAutoShuffle", "TimeLimit"))
            call(options, "set" + property, call(previous, "get" + property));
        for (String property : List.of("PlayerKit", "TeamKit"))
            call(options, "set" + property, call(previous, "is" + property));
        configuredGame = null;
        call(field(checker, "cardService"), "createInitialCards");
    }
    public static void configureCards() {
        var runtime = ManhuntRuntime.current();
        if (configuring || runtime == null || !runtime.enabled() || !preparingRound()) return;
        configuring = true;
        try {
            Object options = field(checker, "options");
            List<Object> previous = list(options, "getCards");
            Object hunterOptions = previous.isEmpty() ? newOptions(runtime.data.hunterDifficulty, runtime.data.hunterCounts) : copyCardOptions(previous.getFirst());
            Object preyOptions = previous.isEmpty() ? newOptions(runtime.data.preyDifficulty, runtime.data.preyCounts) : copyCardOptions(previous.get(Math.min(1, previous.size() - 1)));
            call(hunterOptions, "setItemDistribution", runtime.counts("hunter"));
            call(preyOptions, "setItemDistribution", runtime.counts("prey"));
            call(hunterOptions, "setGoal", ManhuntGoals.nativeGoal(runtime.data.hunterGoal));
            call(preyOptions, "setGoal", ManhuntGoals.nativeGoal(runtime.data.preyGoal));
            call(hunterOptions, "setLockoutMode", false); call(preyOptions, "setLockoutMode", false);
            // Start with one independent card per faction; native multi-card play may append cards.
            call(options, "setCards", new ArrayList<>(List.of(hunterOptions, preyOptions)));
        } finally { configuring = false; }
        configureCardsInternal();
    }
    private static void configureCardsInternal() {
        Object options = field(checker, "options");
        call(options, "setEndGameWhen", singleton("me.jfenn.bingo.api.options.EndWhen$FirstWin"));
        call(options, "setStalemateBehavior", staticField("me.jfenn.bingo.api.options.StalemateBehavior", "NOTHING"));
        call(options, "setTeamAutoShuffle", false);
        call(options, "setPlayerKit", false); call(options, "setTeamKit", false);
        Object service = field(checker, "cardService");
        List<Object> cardOptions = list(options, "getCards");
        long seed = (long) call(state(), "getRandomSeed");
        Object hunter = call(service, "generate", UUID.randomUUID(), seed, cardOptions.get(0), Set.of());
        Set<String> exclude = new HashSet<>();
        for (Object entry : list(hunter, "getEntries")) exclude.add((String) call(entry, "getObjectiveId"));
        Object prey = call(service, "generate", UUID.randomUUID(), seed + 31, cardOptions.get(1), exclude);
        cards().clear(); cards().add(hunter); cards().add(prey);
        for (Object card : cards()) call(field(checker, "objectiveManager"), "init", card);
        // Hunt objectives are processed first: a simultaneous capture seals before prey scoring.
        assignCards(); configuredGame = gameId();
    }
    static Object newOptions(String difficulty, List<Integer> custom) {
        Object options = construct("me.jfenn.bingo.common.options.BingoCardOptions", new Class<?>[]{});
        call(options, "setItemDistribution", dev.yksir.bingomanhunt.core.BingoDifficulty.effective(difficulty, custom));
        return options;
    }
    public static void assignCards() {
        if (cards().size() < 2) throw new IllegalStateException("Manhunt requires two independent Bingo cards");
        if (phase().equals("PLAYING")) return; // Preserve native multi-card progression and restored assignments.
        for (String id : List.of(HUNTERS, PREY)) {
            Object team = team(id); if (team == null) continue;
            UUID cardId = (UUID) call(cards().get(id.equals(HUNTERS) ? 0 : 1), "getId");
            call(team, "setState", construct("me.jfenn.bingo.common.team.TeamState$Playing", new Class<?>[]{UUID.class}, cardId));
        }
    }
    public static String validateStart() {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled()) return null;
        if (!preparingRound() || !(boolean) call(state(), "isLobbyMode")) return "请在 Bingo 大厅中开始猎人游戏";
        String error = rosterError();
        if (error != null) return error;
        String settingsError = runtime.validateRoleSettings();
        if (settingsError != null) return settingsError;
        runtime.rememberRules();
        if (!Objects.equals(configuredGame, gameId())) configureCards();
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
            runtime.server.getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.literal("所选猎人出生范围内未找到安全位置，已返回大厅；请更换范围、维度或种子。"), false);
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
        Object goal = call(call(changedCard, "getOptions"), "getGoal");
        var role = role(changedCard);
        if (role == null) return;
        var data = ManhuntRuntime.current().data;
        if (role == Role.HUNTER) data.hunterGoal = ManhuntGoals.fromNative(goal); else data.preyGoal = ManhuntGoals.fromNative(goal);
        applyFactionGoals();
    }
    public static void applyFactionGoals() {
        if (!ManhuntSpawns.active() || !available()) return;
        var data = ManhuntRuntime.current().data;
        for (Object card : cards()) {
            Role role = role(card); if (role != null) call(call(card, "getOptions"), "setGoal", ManhuntGoals.nativeGoal(role == Role.HUNTER ? data.hunterGoal : data.preyGoal));
        }
        List<Object> options = list(field(checker, "options"), "getCards");
        if (options.size() >= 2) {
            call(options.get(0), "setGoal", ManhuntGoals.nativeGoal(data.hunterGoal));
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
        Object result = construct("me.jfenn.bingo.common.card.BingoCard", new Class<?>[]{UUID.class, UUID.class,
                        long.class, List.class, Map.class, call(card, "getOptions").getClass(), int.class},
                call(card, "getId"), call(card, "getNextCardId"), call(card, "getSeed"), reordered,
                call(card, "getObjectives"), call(card, "getOptions"), call(card, "getTicks"));
        call(result, "setInitialized", call(card, "isInitialized"));
        return result;
    }
    public static void shuffleCards(ManhuntMatch match) {
        Object oldHunter = activeCard(HUNTERS), oldPrey = activeCard(PREY);
        if (oldHunter == null || oldPrey == null) return;
        var random = java.util.concurrent.ThreadLocalRandom.current();
        int[] hunters = ManhuntMatch.shuffleOrder(random), prey = ManhuntMatch.shuffleOrder(random);
        Object hunterCard = reorderedCard(oldHunter, hunters);
        Object preyCard = reorderedCard(oldPrey, prey);
        match.permute(hunters, prey);
        cards().set(cards().indexOf(oldHunter), hunterCard); cards().set(cards().indexOf(oldPrey), preyCard);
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
            Map<String, Object> snapshot = new HashMap<>();
            for (String property : List.of("Players", "PlayersHolding", "TeamsAchieved", "TeamsLost", "TeamsProgress"))
                snapshot.put(property, new HashMap<>(map(objective, "get" + property)));
            blocked.put(objective, snapshot);
        }
    }
    public static void afterObjectives(Object card) {
        var normal = ManhuntRuntime.current();
        if (normal != null && normal.teamSeals != null) normal.teamSeals.after();
        if (normal != null && !normal.enabled()) return;
        var match = match(); if (match == null) return;
        Role role = role(card); if (role == null) return;
        blocked.forEach((objective, snapshot) -> snapshot.forEach((property, value) -> call(objective, "set" + property, value)));
        blocked.clear();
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
        Object leader = call(singleton("me.jfenn.bingo.common.scoring.ScoreService"), "getLeadingByItems", state(), false);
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
        if (deathVictory || match() == null) return false;
        String faction = teamId(team);
        boolean hunter = HUNTERS.equals(faction);
        if (!hunter && !PREY.equals(faction)) return false;
        Object condition = call(field(checker, "options"), "getWinCondition");
        String kind = condition.getClass().getSimpleName();
        int completed = (int) call(team, "countCards");
        int quota = hunter ? ManhuntRuntime.current().data.hunterCards : kind.equals("Cards") ? (int) call(condition, "getCards") : 1;
        List<Object> history = list(team, "getCompletedCards");
        UUID cardId = (UUID) call(card, "getId");
        boolean recorded = history.stream().anyMatch(record -> cardId.equals(call(call(record, "getCard"), "getId")));
        if (!hunter && (!winner || (!kind.equals("Infinite") && completed + (recorded ? 0 : 1) >= quota))) return false;
        if (!winner) return hunter;
        if (!recorded) {
            Object snapshot = call(card, "copy"); call(field(checker, "objectiveManager"), "init", snapshot);
            Object now = call(state(), "getUpdatedAt"); if (now == null) now = java.time.Instant.now();
            Object record = construct("me.jfenn.bingo.common.team.TeamCompletedCard", new Class<?>[]{card.getClass(), java.time.Instant.class,
                    boolean.class, type("me.jfenn.bingo.common.scoring.StalemateReason"), type("me.jfenn.bingo.common.team.TeamScore")},
                    snapshot, now, true, stalemate, call(team, "getScore"));
            history.add(record);
            ManhuntRuntime.current().save();
        }
        if (!hunter || (int) call(team, "countCards") < quota) pendingFactionCards.put(faction, cardId);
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
            Object next = call(field(checker, "cardService"), "generate", UUID.randomUUID(), (long) call(previous, "getSeed") + 1,
                    copyCardOptions(call(previous, "getOptions")), exclude);
            call(field(checker, "objectiveManager"), "init", next);
            cards().set(cards().indexOf(previous), next);
            call(team, "setState", construct("me.jfenn.bingo.common.team.TeamState$Playing", new Class<?>[]{UUID.class}, call(next, "getId")));
            Role role = entry.getKey().equals(HUNTERS) ? Role.HUNTER : Role.PREY;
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
