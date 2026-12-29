package dev.yksir.bingomanhunt.core;

import com.google.gson.Gson;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static dev.yksir.bingomanhunt.core.ManhuntMatch.Role.*;
import static org.junit.jupiter.api.Assertions.*;

final class InventoryModeTest {
    private final UUID hunter = UUID.randomUUID(), prey = UUID.randomUUID();
    private ManhuntMatch match() {
        var match = new ManhuntMatch(Set.of(hunter), Set.of(prey));
        match.configureSeals(2, true, true);
        return match;
    }
    private static boolean[] held(int... slots) {
        boolean[] items = new boolean[ManhuntMatch.SIZE];
        for (int i : slots) items[i] = true;
        return items;
    }
    private static int[] identity() { return IntStream.range(0, ManhuntMatch.SIZE).toArray(); }
    private static void advance(ManhuntMatch match, int ticks) {
        for (int i = 0; i < ticks; i++) match.tick();
    }

    @Test void bothTeamsLoseProgressAsSoonAsTheLastHolderDropsAnItem() {
        var match = match();
        match.syncInventory(PREY, held(0, 1, 2, 3, 4));
        match.syncInventory(HUNTER, held(5, 6, 7, 8, 9));
        assertEquals(1, match.lines());
        assertEquals(1, match.hunterLines());
        match.syncInventory(PREY, held(1, 2, 3, 4));
        match.syncInventory(HUNTER, held(6, 7, 8, 9));
        assertEquals(4, match.items(PREY));
        assertEquals(4, match.items(HUNTER));
        assertEquals(0, match.lines());
        assertEquals(0, match.hunterLines());
        match.checkBingo(1);
        assertEquals(ManhuntMatch.Winner.NONE, match.winner());
    }

    @Test void swappingItemsInOneCheckCannotAwardATransientLine() {
        var match = match();
        match.configureSeals(2, false, true);
        match.syncInventory(HUNTER, held(1, 2, 3, 4));
        match.syncInventory(HUNTER, held(0, 1, 2, 3));
        for (int i = 0; i < 5; i++) assertFalse(match.sealed(i));
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 4));
        for (int i = 0; i < 5; i++) assertEquals(40, match.remainingTicks(i));
    }

    @Test void reclaimingATileOrLineNeverExtendsOrRestartsItsSeal() {
        var match = match();
        var items = held(0, 1, 2, 3, 4, 15);
        match.syncInventory(HUNTER, items);
        advance(match, 10);
        match.syncInventory(HUNTER, held());
        assertEquals(30, match.remainingTicks(0));
        match.syncInventory(HUNTER, items);
        for (int i : new int[]{0, 1, 2, 3, 4, 15}) assertEquals(30, match.remainingTicks(i));
        advance(match, 30);
        match.syncInventory(HUNTER, held());
        match.syncInventory(HUNTER, items);
        for (int i : new int[]{0, 1, 2, 3, 4, 15}) assertFalse(match.sealed(i));
        assertEquals(1, match.hunterLines());
    }

    @Test void sealExpiryWaitsForACurrentInventoryCheckBeforeAwardingANewLine() {
        var match = match();
        match.configureSeals(2, false, true);
        match.syncInventory(HUNTER, held(0));
        match.sealTeamSlot(HUNTER, 0, 1);
        match.syncInventory(HUNTER, held(1, 2, 3, 4));
        assertTrue(match.completed(HUNTER, 0));
        assertFalse(match.effective(HUNTER, 0));
        advance(match, 20);
        match.syncInventory(HUNTER, held(1, 2, 3, 4));
        assertFalse(match.completed(HUNTER, 0));
        assertFalse(match.sealed(0));
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 4));
        assertEquals(40, match.remainingTicks(0));
    }

    @Test void droppedClaimsSurviveSaveAndShuffleUntilTheirHunterTasksAreReplaced() {
        var match = match();
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 4, 15));
        match.syncInventory(HUNTER, held());
        int[] order = identity();
        for (int i = 0; i < 5; i++) { order[i] = i + 5; order[i + 5] = i; }
        match.permute(order, identity());
        var gson = new Gson();
        var restored = match();
        restored.restore(gson.fromJson(gson.toJson(match.snapshot()), ManhuntMatch.Snapshot.class));
        advance(restored, 40);
        restored.resetSlot(PREY, 15);
        var items = held(5, 6, 7, 8, 9, 15);
        restored.syncInventory(HUNTER, items);
        for (int i = 0; i < ManhuntMatch.SIZE; i++) assertFalse(restored.sealed(i));
        restored.resetSlot(HUNTER, 5);
        restored.syncInventory(HUNTER, items);
        for (int i = 5; i < 10; i++) assertEquals(40, restored.remainingTicks(i));
        assertFalse(restored.sealed(15));
        for (int i = 0; i < ManhuntMatch.SIZE; i++) restored.resetSlot(HUNTER, i);
        restored.syncInventory(HUNTER, items);
        assertEquals(40, restored.remainingTicks(15));
    }

    @Test void aNewLineFormedByShufflingAwardsExactlyOnce() {
        var match = match();
        match.configureSeals(2, false, true);
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 5));
        int[] order = identity();
        order[4] = 5;
        order[5] = 4;
        match.permute(order, identity());
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 4));
        for (int i = 0; i < 5; i++) assertEquals(40, match.remainingTicks(i));
        advance(match, 40);
        match.permute(order, identity());
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 5));
        match.permute(order, identity());
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 4));
        for (int i = 0; i < 5; i++) assertFalse(match.sealed(i));
    }

    @Test void simultaneousShuffleAndUnlockCannotSealWithAnItemDroppedWhileLocked() {
        var match = match();
        match.configureSeals(2, false, true);
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 5));
        match.sealTeamSlot(HUNTER, 5, 1);
        match.syncInventory(HUNTER, held(0, 1, 2, 3));
        advance(match, 20);
        int[] order = identity();
        order[4] = 5;
        order[5] = 4;
        match.permute(order, identity());
        match.syncInventory(HUNTER, held(0, 1, 2, 3));
        assertEquals(0, match.hunterLines());
        for (int i = 0; i < 5; i++) assertFalse(match.sealed(i));
        match.syncInventory(HUNTER, held(0, 1, 2, 3, 4));
        for (int i = 0; i < 5; i++) assertEquals(40, match.remainingTicks(i));
    }

    @Test void savesWithoutClaimHistoryDoNotAwardOldCompletionsAgain() {
        var old = match();
        for (int i = 0; i < 5; i++) old.hunterCapture(i);
        advance(old, 40);
        old.sealTeamSlot(HUNTER, 0, 1);
        var restored = match();
        restored.restore(old.snapshot());
        restored.syncInventory(HUNTER, held());
        advance(restored, 20);
        restored.syncInventory(HUNTER, held(0, 1, 2, 3, 4, 5));
        for (int i = 0; i < 5; i++) assertFalse(restored.sealed(i));
        assertEquals(40, restored.remainingTicks(5));
    }
}
