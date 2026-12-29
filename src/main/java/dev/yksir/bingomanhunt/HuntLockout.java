package dev.yksir.bingomanhunt;

import java.util.LinkedHashMap;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Clean saved hunt settings and live boards independently, preserving card IDs and progress. */
final class HuntLockout {
    private HuntLockout() {}

    static void clear(Object state) {
        Object settings = call(state, "getOptions");
        if (BingoCards.MODERN) {
            var original = map(settings, "getCardOptions");
            if (original.values().stream().anyMatch(HuntLockout::enabled)) {
                var updated = new LinkedHashMap<>(original);
                updated.replaceAll((id, options) -> enabled(options) ? call(options, "withLockoutMode", false) : options);
                call(settings, "setCardOptions", updated);
            }
        } else {
            for (Object options : BingoCards.options(settings)) call(options, "setLockoutMode", false);
        }
        for (Object card : list(state, "getCards")) {
            Object options = call(card, "getOptions");
            if (!enabled(options)) continue;
            if (BingoCards.MODERN)
                call(state, "upsertCard", BingoCards.withOptions(card, call(options, "withLockoutMode", false)));
            else call(options, "setLockoutMode", false);
        }
    }
    private static boolean enabled(Object options) { return (boolean) call(options, "isLockoutMode"); }
}
