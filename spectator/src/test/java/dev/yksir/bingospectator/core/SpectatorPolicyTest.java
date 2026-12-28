package dev.yksir.bingospectator.core;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpectatorPolicyTest {
    final UUID one = UUID.randomUUID(), two = UUID.randomUUID(), enemy = UUID.randomUUID(), outside = UUID.randomUUID();
    final Map<UUID, String> teams = Map.of(one, "red", two, "red", enemy, "blue");
    @Test void eliminatedPlayersAreRestrictedUntilTheirEntireTeamIsEliminated() {
        assertTrue(SpectatorPolicy.allowed(one, two, teams, Set.of(one)));
        assertFalse(SpectatorPolicy.allowed(one, enemy, teams, Set.of(one)));
        assertTrue(SpectatorPolicy.allowed(one, enemy, teams, Set.of(one, two)));
        assertFalse(SpectatorPolicy.allowed(one, two, teams, Set.of(one, two)));
    }
    @Test void outsideSpectatorsSeeLivingParticipantsAndActivePlayersCannotSpectate() {
        assertTrue(SpectatorPolicy.allowed(outside, enemy, teams, Set.of(one)));
        assertFalse(SpectatorPolicy.allowed(outside, one, teams, Set.of(one)));
        assertFalse(SpectatorPolicy.allowed(outside, UUID.randomUUID(), teams, Set.of()));
        assertFalse(SpectatorPolicy.allowed(two, enemy, teams, Set.of(one)));
        assertFalse(SpectatorPolicy.allowed(one, one, teams, Set.of(one)));
    }
    @Test void nativeSpectatorStateAllowsFinishedObserversWithoutRelaxingEliminatedTeamRules() {
        assertTrue(SpectatorPolicy.allowed(one, enemy, teams, Set.of(), true));
        assertFalse(SpectatorPolicy.allowed(one, enemy, teams, Set.of(one), true));
        assertTrue(SpectatorPolicy.allowed(one, enemy, teams, Set.of(one, two), true));
        assertFalse(SpectatorPolicy.allowed(one, one, teams, Set.of(), true));
    }
}
