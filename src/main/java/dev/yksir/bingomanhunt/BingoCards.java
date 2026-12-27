package dev.yksir.bingomanhunt;

import java.util.*;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Bingo 2 exposes mutable lists. Bingo 3 stores immutable card options and a UUID-keyed board map. */
final class BingoCards {
    private BingoCards() {}
    static final boolean MODERN = BingoVersion.MODERN;

    static List<Object> options(Object options) {
        return MODERN ? new ArrayList<>(map(options, "getCardOptions").values()) : list(options, "getCards");
    }
    static Object withGoal(Object options, Object goal) {
        if (!MODERN) {
            call(options, "setGoal", goal);
            return options;
        }
        return call(options, "copy", call(options, "getSeedIndex"), goal, call(options, "getItemDistribution"),
                call(options, "getItemFilter"), call(options, "getNextCardId"), call(options, "isLockoutMode"),
                call(options, "isInventoryMode"), call(options, "isHiddenItemsMode"), call(options, "isConsumeItemsMode"));
    }
    static Object withDistribution(Object options, List<Integer> counts) {
        if (MODERN) return call(options, "withItemDistribution", counts);
        call(options, "setItemDistribution", counts);
        return options;
    }
    static Object factionOptions(Object options, int index, Object goal, List<Integer> counts) {
        // A faction always gets its own chain. Never follow a link from an ordinary Bingo board.
        if (MODERN) return call(options, "copy", index, goal, counts, call(options, "getItemFilter"), null, false,
                call(options, "isInventoryMode"), call(options, "isHiddenItemsMode"), call(options, "isConsumeItemsMode"));
        call(options, "setLockoutMode", false);
        return withGoal(withDistribution(options, counts), goal);
    }

    static Object withOptions(Object card, Object options) {
        return copy(card, list(card, "getEntries"), options);
    }
    static Object copy(Object card, List<Object> entries, Object options) {
        Object result = MODERN
                ? call(card, "copy", call(card, "getId"), call(card, "getSeed"), entries, call(card, "getObjectives"),
                        options, call(card, "getTicks"), call(card, "getSeedModifications"))
                : construct("me.jfenn.bingo.common.card.BingoCard", new Class<?>[]{UUID.class, UUID.class,
                        long.class, List.class, Map.class, options.getClass(), int.class},
                        call(card, "getId"), call(card, "getNextCardId"), call(card, "getSeed"), entries,
                        call(card, "getObjectives"), options, call(card, "getTicks"));
        call(result, "setInitialized", call(card, "isInitialized"));
        return result;
    }
    static void replaceAll(Object state, List<Object> cards) {
        if (MODERN) {
            call(state, "removeAllCards");
            for (Object card : cards) call(state, "upsertCard", card);
            if (!BingoBridge.phaseOf(call(state, "getState")).equals("PLAYING")) {
                Map<UUID, Object> options = new LinkedHashMap<>();
                for (Object card : cards) options.put((UUID) call(card, "getId"), call(card, "getOptions"));
                call(call(state, "getOptions"), "setCardOptions", options);
            }
        } else {
            var target = list(state, "getCards");
            target.clear(); target.addAll(cards);
        }
    }
    static void replace(Object state, Object previous, Object next) {
        if (MODERN && call(previous, "getId").equals(call(next, "getId"))) {
            call(state, "upsertCard", next);
            Object options = call(state, "getOptions");
            Object id = call(next, "getId");
            if (!BingoBridge.phaseOf(call(state, "getState")).equals("PLAYING") && map(options, "getCardOptions").containsKey(id)) {
                var updated = new LinkedHashMap<>(map(options, "getCardOptions"));
                updated.put(id, call(next, "getOptions"));
                call(options, "setCardOptions", updated);
            }
            return;
        }
        var cards = new ArrayList<>(list(state, "getCards"));
        cards.set(cards.indexOf(previous), next);
        // Rebuild in place so hunters are processed before prey even when the card ID changes.
        replaceAll(state, cards);
    }
    static void syncTeam(Object state, Object team, UUID cardId) {
        call(team, "setState", construct("me.jfenn.bingo.common.team.TeamState$Playing", new Class<?>[]{UUID.class}, cardId));
        if (!MODERN || BingoBridge.phaseOf(call(state, "getState")).equals("PLAYING")) return;
        Object options = call(state, "getOptions");
        var assignments = new LinkedHashMap<>(map(options, "getTeamCards"));
        Object key = map(state, "getTeams").entrySet().stream().filter(e -> e.getValue() == team)
                .findFirst().orElseThrow().getKey();
        assignments.put(key, cardId);
        call(options, "setTeamCards", assignments);
    }
    static void restore(Object options, Object previous) {
        if (MODERN) {
            call(options, "setCardOptions", call(previous, "getCardOptions"));
            call(options, "setTeamCards", call(previous, "getTeamCards"));
        } else call(options, "setCards", call(previous, "getCards"));
    }
    static void createInitial(Object service) {
        if (MODERN) call(service, "createInitialCards", (kotlin.jvm.functions.Function2<UUID, Object, Object>) (id, card) -> card);
        else call(service, "createInitialCards");
    }
}
