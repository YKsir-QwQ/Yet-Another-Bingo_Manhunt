package dev.yksir.bingomanhunt;

import java.util.List;
import me.jfenn.bingo.generated.StringKey;
import me.jfenn.bingo.common.menu.GameModesKt;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import static dev.yksir.bingomanhunt.BingoAccess.call;

/** Bingo's single-card menu cannot update both independent faction cards. */
enum HuntCardMode {
    INVENTORY("InventoryMode", GameModesKt.ICON_INVENTORY, "bingo_manhunt.lobby.inventory", StringKey.OptionsModeInventoryTooltip),
    HIDDEN("HiddenItemsMode", GameModesKt.ICON_HIDDEN, StringKey.OptionsModeHiddenItems.getKey(), StringKey.OptionsModeHiddenItemsTooltip),
    CONSUME("ConsumeItemsMode", GameModesKt.ICON_CONSUME, StringKey.OptionsModeConsumeItems.getKey(), StringKey.OptionsModeConsumeItemsTooltip);

    private final String property;
    private final String icon, label;
    final StringKey hint;

    HuntCardMode(String property, String icon, String label, StringKey hint) {
        this.icon = icon;
        this.property = property;
        this.label = label;
        this.hint = hint;
    }

    MutableComponent caption() {
        return Component.literal(icon + " ").append(Component.translatable(label));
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
        if (cards.size() != 2) throw new IllegalStateException("bingo_manhunt.error.two_cards");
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
