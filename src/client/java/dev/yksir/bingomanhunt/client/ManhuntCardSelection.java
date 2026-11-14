package dev.yksir.bingomanhunt.client;

import java.lang.reflect.Field;
import java.util.*;
import static dev.yksir.bingomanhunt.BingoAccess.*;

/** Keep the hunter's card browser open while choosing the card to retain on the HUD. */
public final class ManhuntCardSelection {
    private ManhuntCardSelection() {}
    public static boolean active() {
        var view = ManhuntClient.view;
        return view != null && view.enabled() && "hunter".equals(view.role()) && "PLAYING".equals(view.phase());
    }
    public static boolean select(Object screen, Object card) {
        if (!active() || field(screen, "gameOver") != null) return false;
        Object key = call(card, "getTeamKey");
        call(field(screen, "state"), "setSelectedTeam", key);
        Object widget = field(screen, "cardsWidget");
        call(widget, "setInterpolateKey", key);
        List<?> cards = new ArrayList<>((Collection<?>) call(widget, "getViews"));
        int index = -1;
        for (int i = 0; i < cards.size(); i++) if (Objects.equals(key, call(cards.get(i), "getTeamKey"))) index = i;
        if (index >= 0) try {
            Field scroll = widget.getClass().getDeclaredField("targetScrollX"); scroll.setAccessible(true);
            scroll.setFloat(widget, cards.size() <= 1 ? 0 : index / (float) (cards.size() - 1));
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported Bingo card browser", e); }
        return true;
    }
}
