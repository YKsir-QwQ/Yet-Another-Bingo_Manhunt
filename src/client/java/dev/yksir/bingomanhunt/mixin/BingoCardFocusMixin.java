package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoAccess;
import dev.yksir.bingomanhunt.client.ManhuntCardSelection;
import java.util.*;
import kotlin.collections.CollectionsKt;
import kotlin.collections.IndexedValue;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.client.common.hud.screen.BingoCardsWidget", remap = false)
public abstract class BingoCardFocusMixin {
    @Shadow private String interpolateKey;
    @Redirect(method = "viewsWithPositions", at = @At(value = "INVOKE", target =
            "Lkotlin/collections/CollectionsKt;sortedWith(Ljava/lang/Iterable;Ljava/util/Comparator;)Ljava/util/List;"))
    private List<IndexedValue<?>> manhunt$selectedInFront(Iterable<IndexedValue<?>> views, Comparator<IndexedValue<?>> original) {
        var ordered = new ArrayList<>(CollectionsKt.sortedWith(views, original));
        // Preserve each card's original slot/scroll position; only draw the chosen one last.
        if (ManhuntCardSelection.active() && interpolateKey != null)
            ordered.sort(Comparator.comparing(view -> Objects.equals(interpolateKey, BingoAccess.call(view.getValue(), "getTeamKey"))));
        return ordered;
    }
}
