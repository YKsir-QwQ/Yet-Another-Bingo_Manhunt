package dev.yksir.bingomanhunt;

import dev.yksir.bingomanhunt.core.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LobbySettingsRegressionTest {
    @Test void customTierCountsFollowTheOriginalFreeSpaceRule() {
        assertEquals(List.of(2, 3, 5, 7, 8), BingoDifficulty.validate(List.of(2, 3, 5, 7, 8)));
        assertEquals(List.of(0, 0, 0, 0, 24), BingoDifficulty.validate(List.of(0, 0, 0, 0, 24)));
        assertThrows(IllegalArgumentException.class, () -> BingoDifficulty.validate(List.of(1, 0, 0, 0, 25)));
        assertThrows(IllegalArgumentException.class, () -> BingoDifficulty.validate(List.of(-1, 0, 0, 0, 25)));
        assertThrows(IllegalArgumentException.class, () -> BingoDifficulty.validate(List.of(1, 2)));
    }
    @Test void independentCustomCountsReachRealBingoOptions() {
        var hunter = BingoBridge.newOptions("easy", List.of(2, 3, 5, 7, 8));
        var prey = BingoBridge.newOptions("hard", List.of(0, 0, 0, 5, 20));
        assertEquals(List.of(2, 3, 5, 7, 8), BingoAccess.call(hunter, "getItemDistribution"));
        assertEquals(List.of(0, 0, 0, 5, 20), BingoAccess.call(prey, "getItemDistribution"));
        assertEquals(BingoDifficulty.preset("hard"), BingoAccess.call(BingoBridge.newOptions("hard", null), "getItemDistribution"));
    }
    @Test void selectedPreyDistanceIsThreeDimensionalAndUpdatesWithMovement() {
        assertEquals(13, TrackingInfo.blocks(0, 0, 0, 3, 12, 4));
        assertEquals(5, TrackingInfo.blocks(0, 0, 0, 3, 0, 4));
        assertEquals(0, TrackingInfo.blocks(-10, 12, -3, -10, 12, -3));
        assertEquals(net.minecraft.network.chat.Component.translatable("bingo_manhunt.track.distance", "Alex", 13L),
                ManhuntTracking.describe("Alex", true, 13, 0));
        assertEquals(net.minecraft.network.chat.Component.translatable("bingo_manhunt.track.dimension", "Alex"),
                ManhuntTracking.describe("Alex", false, 13, 0));
    }
}
