package dev.yksir.bingomanhunt;

import java.util.*;
import me.jfenn.bingo.common.card.data.ObjectiveData;
import me.jfenn.bingo.common.card.data.ObjectiveDataReference;
import me.jfenn.bingo.common.data.ScopedData;
import static dev.yksir.bingomanhunt.BingoAccess.call;

/** Filter the actual Bingo objective definitions, including inline and named datapack references. */
public final class DeathObjectives {
    private DeathObjectives() {}

    public static boolean preyOptions(Object options) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null || !runtime.enabled()) return false;
        // BingoCards.factionOptions fixes the seed index for the whole faction chain.
        if (BingoCards.MODERN) return (int) call(options, "getSeedIndex") == 1;
        Object prey = BingoBridge.available() ? BingoBridge.activeCard(BingoBridge.PREY) : null;
        return prey != null && options == call(prey, "getOptions");
    }

    static boolean restricted(boolean prey) {
        var runtime = ManhuntRuntime.current();
        return runtime != null && (runtime.data.hardcore || runtime.enabled() && prey);
    }

    public static Set<String> exclude(ScopedData data, boolean prey, Set<String> excluded) {
        if (!restricted(prey)) return excluded;
        var definitions = data.getObjectives();
        boolean hardcore = ManhuntRuntime.current().data.hardcore;
        Set<String> result = excluded;
        for (var entry : definitions.entrySet()) {
            if (excluded.contains(entry.getKey()) || !deathRelated(entry.getValue(), definitions, hardcore, null)) continue;
            if (result == excluded) result = new HashSet<>(excluded);
            result.add(entry.getKey());
        }
        return result;
    }

    public static boolean blocked(ScopedData data, boolean prey, String id) {
        if (!restricted(prey)) return false;
        var definitions = data.getObjectives();
        return deathRelated(definitions.get(id), definitions, ManhuntRuntime.current().data.hardcore, null);
    }

    private static boolean deathRelated(ObjectiveData objective, Map<String, ObjectiveData> definitions,
                                        boolean hardcore, Set<ObjectiveData> visited) {
        if (objective == null) return false;
        if (objective instanceof ObjectiveData.Stats stat) {
            return "minecraft:killed_by".equals(stat.getStatType())
                    || "minecraft:custom".equals(stat.getStatType()) && "minecraft:deaths".equals(stat.getStatName());
        }
        // "Never get killed by ..." does not require a death, but hardcore excludes it too.
        if (!hardcore && objective instanceof ObjectiveData.Inverse) return false;
        var children = objective.getInnerObjectives();
        if (children.isEmpty()) return false;
        // Resolve each branch once, even for cyclic references in a custom datapack.
        if (visited == null) visited = Collections.newSetFromMap(new IdentityHashMap<>());
        if (!visited.add(objective)) return false;
        for (var child : children) {
            ObjectiveData nested = child instanceof ObjectiveDataReference.Inline inline ? inline.getData()
                    : child instanceof ObjectiveDataReference.Id ref ? definitions.get(ref.getId()) : null;
            if (deathRelated(nested, definitions, hardcore, visited)) return true;
        }
        return false;
    }
}
