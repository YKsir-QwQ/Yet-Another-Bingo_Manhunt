package dev.yksir.bingomanhunt;

import java.util.List;
import me.jfenn.bingo.generated.StringKey;
import static dev.yksir.bingomanhunt.BingoAccess.call;

/** Bingo's single-card menu cannot update both independent faction cards. */
enum HuntCardMode {
    INVENTORY("InventoryMode", StringKey.OptionsModeInventory, StringKey.OptionsModeInventoryTooltip),
    HIDDEN("HiddenItemsMode", StringKey.OptionsModeHiddenItems, StringKey.OptionsModeHiddenItemsTooltip),
    CONSUME("ConsumeItemsMode", StringKey.OptionsModeConsumeItems, StringKey.OptionsModeConsumeItemsTooltip);

    private final String property;
    final StringKey label, hint;

    HuntCardMode(String property, StringKey label, StringKey hint) {
        this.property = property;
        this.label = label;
        this.hint = hint;
    }

    boolean enabled() {
        if (!ManhuntSpawns.active() || !BingoBridge.available()) return false;
        var cards = BingoBridge.cards();
        return cards.size() == 2 && cards.stream().allMatch(card -> (boolean) call(call(card, "getOptions"), "is" + property));
    }

    void toggle() {
        set(!enabled());
    }

    void set(boolean next) {
        BingoBridge.requireLobby();
        if (!ManhuntSpawns.active()) return;
        var cards = List.copyOf(BingoBridge.cards());
        if (cards.size() != 2) throw new IllegalStateException("追猎模式需要两张独立棋盘");
        for (Object card : cards) {
            Object options = call(card, "getOptions");
            if (BingoCards.MODERN) {
                // Native with… methods keep Inventory and Consume mutually exclusive.
                Object updated = call(options, "with" + property, next);
                BingoCards.replace(BingoBridge.state(), card, BingoCards.withOptions(card, updated));
            } else {
                if (next && this == INVENTORY) call(options, "setConsumeItemsMode", false);
                if (next && this == CONSUME) call(options, "setInventoryMode", false);
                call(options, "set" + property, next);
            }
        }
        var runtime = ManhuntRuntime.current();
        runtime.rememberRules();
        runtime.save();
        BingoBridge.refreshCards();
        BingoBridge.optionsChanged();
    }
}
