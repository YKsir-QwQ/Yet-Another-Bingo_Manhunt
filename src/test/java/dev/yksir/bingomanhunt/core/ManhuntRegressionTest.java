package dev.yksir.bingomanhunt.core;

import org.junit.jupiter.api.Test;

/** Runs the standalone gameplay suite through Gradle's standard test/check lifecycle. */
final class ManhuntRegressionTest {
    @Test
    void gameplayRegressionSuite() {
        ManhuntMatchTest.main(new String[0]);
    }
}
