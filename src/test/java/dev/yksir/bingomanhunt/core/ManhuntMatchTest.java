package dev.yksir.bingomanhunt.core;

import java.util.*;
import static dev.yksir.bingomanhunt.core.ManhuntMatch.*;

/** Deliberately independent of the Fabric runtime; executable both through Gradle and test-core.sh. */
public final class ManhuntMatchTest {
    private static final UUID H = new UUID(0, 1), P = new UUID(0, 2), P2 = new UUID(0, 3), UNKNOWN = new UUID(0, 4);
    private static int tests;
    private static ManhuntMatch match() { return new ManhuntMatch(Set.of(H), Set.of(P, P2)); }
    private static void check(boolean condition, String reason) { if (!condition) throw new AssertionError(reason); }
    private static void advance(ManhuntMatch m, int ticks) { for (int i = 0; i < ticks; i++) m.tick(); }
    private static void test(String name, Runnable runnable) {
        try { runnable.run(); tests++; System.out.println("PASS " + name); }
        catch (Throwable t) { throw new AssertionError("FAIL " + name, t); }
    }
    public static void main(String[] args) {
        test("both factions required", () -> {
            try { new ManhuntMatch(Set.of(), Set.of(P)); throw new AssertionError(); } catch (IllegalArgumentException expected) {}
            try { new ManhuntMatch(Set.of(P), Set.of(P)); throw new AssertionError(); } catch (IllegalArgumentException expected) {}
        });
        test("first prey death does not end multiplayer", () -> { var m = match(); m.die(P); check(m.winner() == Winner.NONE && m.livingPrey().equals(Set.of(P2)), "remaining prey still playing"); });
        test("all prey deaths award hunters", () -> { var m = match(); m.die(P2); m.die(P); check(m.winner() == Winner.HUNTERS, "last death wins"); });
        test("hunter and nonparticipant deaths do not eliminate prey", () -> { var m = match(); check(!m.die(H) && !m.die(UNKNOWN) && m.livingPrey().size() == 2, "wrong role"); });
        test("duplicate death idempotent", () -> { var m = match(); check(m.die(P) && !m.die(P) && m.winner() == Winner.NONE, "death repeated"); });
        test("single prey has one life", () -> { var m = new ManhuntMatch(Set.of(H), Set.of(P)); m.die(P); check(m.winner() == Winner.HUNTERS, "single prey"); });
        test("disconnect has no elimination side effect", () -> { var m = match(); advance(m, 10000); check(m.livingPrey().size() == 2 && m.winner() == Winner.NONE, "offline remains alive"); });
        test("hunters choose a specific living prey", () -> { var m = match(); check(m.select(H, P2) && P2.equals(m.target(H)), "choose"); check(m.select(H, P) && P.equals(m.target(H)), "change"); });
        test("target authorization rejects wrong faction and unknown IDs", () -> { var m = match(); check(!m.select(P, P2) && !m.select(H, H) && !m.select(H, UNKNOWN), "invalid selection"); });
        test("eliminated target cleared", () -> { var m = match(); m.select(H, P); m.die(P); check(m.target(H) == null && !m.select(H, P), "dead target"); });
        test("capture seals same index", () -> { var m = match(); m.hunterCapture(1); check(m.sealed(1) && !m.sealed(0) && m.remainingTicks(1) == 12000, "index"); });
        test("sealed new objective cannot be captured", () -> { var m = match(); m.hunterCapture(1); check(!m.preyCapture(1) && !m.completed(Role.PREY, 1), "blocked completion"); });
        test("seal lasts exactly 12000 playing ticks", () -> { var m = match(); m.hunterCapture(1); advance(m, 11999); check(m.sealed(1), "expires early"); m.tick(); check(!m.sealed(1) && m.preyCapture(1), "expires late"); });
        test("previous completion retained through seal", () -> { var m = match(); m.preyCapture(1); m.hunterCapture(1); check(m.completed(Role.PREY, 1) && !m.effective(1), "retention"); advance(m, 12000); check(m.effective(1), "restore"); });
        test("sealed cell blocks its completed row and column", () -> { var m = match(); for (int i : new int[]{0,1,2,3,4,6,11,16,21}) m.preyCapture(i); check(m.lines() == 2, "two lines"); m.hunterCapture(1); check(m.lines() == 0, "intersection disables both"); advance(m, 12000); check(m.lines() == 2, "restore both"); });
        test("sealed center blocks both diagonals", () -> { var m = match(); for (int i : new int[]{0,6,12,18,24,4,8,16,20}) m.preyCapture(i); check(m.lines() == 2, "diagonals"); m.hunterCapture(12); check(m.lines() == 0, "blocked diagonals"); });
        test("unrelated completed row still wins", () -> { var m = match(); m.hunterCapture(24); for (int i = 0; i < 5; i++) m.preyCapture(i); m.checkBingo(1); check(m.winner() == Winner.PREY, "unrelated seal"); });
        test("hunter bingo never awards a victory", () -> { var m = match(); for (int i = 0; i < 25; i++) m.hunterCapture(i); check(m.hunterLines() == 12 && m.winner() == Winner.NONE, "hunters must kill all prey"); });
        test("hunter row refreshes seals of all its cells", () -> { var m = match(); for (int i = 0; i < 4; i++) m.hunterCapture(i); advance(m, 11999); m.hunterCapture(4); for (int i = 0; i < 5; i++) check(m.remainingTicks(i) == 12000, "line seal refresh"); check(!m.sealed(5), "outside line"); });
        test("hunter column seals matching prey column", () -> { var m = match(); for (int i : new int[]{1,6,11,16}) m.hunterCapture(i); advance(m, 12000); m.hunterCapture(21); for (int i : new int[]{1,6,11,16,21}) check(m.sealed(i), "column"); });
        test("hunter diagonals refresh overlapping center", () -> { var m = match(); for (int i : new int[]{0,6,18,24,4,8,16,20}) m.hunterCapture(i); advance(m, 12000); m.hunterCapture(12); check(m.hunterLines() == 2, "two new lines"); for (int i : new int[]{0,6,12,18,24,4,8,16,20}) check(m.remainingTicks(i) == 12000, "diagonal seal"); });
        test("full board seal defaults to ten minutes and respects longer seals", () -> {
            var m = match(); m.configureSeals(15, false, false);
            m.preyCapture(1); m.sealTeamSlot(Role.PREY, 0, 900); m.sealPreyBoard();
            var resumed = match(); resumed.restore(m.snapshot()); advance(resumed, 11999);
            for (int i = 1; i < 25; i++) check(resumed.remainingTicks(i) == 1, "early expiry");
            check(!resumed.effective(1) && !resumed.preyCapture(2), "blocked");
            resumed.tick();
            check(resumed.effective(1) && resumed.preyCapture(2) && resumed.remainingTicks(0) == 6000, "progress and longer seal");
        });
        test("custom full-board seals are independent of single and line switches", () -> {
            for (int seconds : new int[]{1, 300, 421, 600, 900, 1200, 3600}) {
                var m = match(); m.configureSeals(42, false, false); m.configureFullSeal(seconds);
                m.sealPreyBoard();
                for (int i = 0; i < SIZE; i++) check(m.remainingTicks(i) == seconds * 20L, "wrong full seal duration");
            }
            for (int bad : new int[]{0, 3601}) {
                try { match().configureFullSeal(bad); throw new AssertionError("out of range"); }
                catch (IllegalArgumentException expected) {}
            }
        });
        test("same hunter capture cannot refresh indefinitely", () -> { var m = match(); m.hunterCapture(0); advance(m, 20); check(!m.hunterCapture(0) && m.remainingTicks(0) == 11980, "one event per tile"); });
        test("sealed row cannot win until expiry", () -> { var m = match(); for (int i = 0; i < 5; i++) m.preyCapture(i); m.hunterCapture(2); m.checkBingo(1); check(m.winner() == Winner.NONE, "premature win"); advance(m, 12000); m.checkBingo(1); check(m.winner() == Winner.PREY, "old line reactivates"); });
        test("snapshot restores deaths, timers, targets and progress", () -> { var m = match(); m.select(H, P2); m.preyCapture(0); m.hunterCapture(1); m.die(P); advance(m, 31); var restored = match(); restored.restore(m.snapshot()); check(restored.ticks() == 31 && restored.remainingTicks(1) == 11969 && restored.completed(Role.PREY, 0) && restored.livingPrey().equals(Set.of(P2)) && P2.equals(restored.target(H)), "snapshot"); });
        test("snapshot arrays do not share live state", () -> { var m = match(); var saved = m.snapshot(); saved.prey()[0] = true; check(!m.completed(Role.PREY, 0), "snapshot isolation"); });
        test("winner terminal and clock frozen", () -> { var m = match(); m.die(P); m.die(P2); long t = m.ticks(); m.tick(); check(m.ticks() == t && !m.hunterCapture(0) && !m.preyCapture(0) && !m.select(H, P), "postgame mutation"); });
        test("reset is a fresh match", () -> { var m = match(); m.hunterCapture(0); m.die(P); var fresh = match(); check(fresh.livingPrey().size() == 2 && !fresh.sealed(0) && fresh.items(Role.HUNTER) == 0, "new round clean"); });
        System.out.println(tests + " tests passed");
    }
}
