package dev.yksir.bingomanhunt;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import java.util.*;
import static net.minecraft.commands.Commands.*;

/** Native, serializable command permissions. Lobby controls affect the shared lobby, previews never do. */
final class ManhuntTestCommands {
    private ManhuntTestCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> tree() {
        var test = literal("test").requires(hasPermission(BingoVersion.adminPermission()))
                .executes(c -> reply(c.getSource(), Component.translatable("bingo_manhunt.test.help")));
        test.then(literal("status").executes(c -> run(c.getSource(), "status", "", false)));
        var panel = literal("panel");
        for (String name : List.of("root", "options", "hunter", "prey"))
            panel.then(literal(name).executes(c -> run(c.getSource(), "panel", name, false)));
        var mode = literal("mode");
        for (var option : HuntCardMode.values()) {
            String name = option.name().toLowerCase(Locale.ROOT);
            var node = literal(name);
            for (String state : List.of("on", "off"))
                node.then(literal(state).executes(c -> run(c.getSource(), "mode", name, state.equals("on"))));
            mode.then(node);
        }
        var seal = literal("seal");
        for (String type : List.of("single", "line", "full"))
            seal.then(literal(type).executes(c -> run(c.getSource(), "seal", type, false)));
        return test.then(panel).then(mode).then(seal);
    }

    private static int run(CommandSourceStack source, String action, String name, boolean on) throws CommandSyntaxException {
        var runtime = ManhuntRuntime.current();
        try {
            if (runtime == null || !BingoBridge.available()) throw new IllegalStateException("bingo_manhunt.error.wait");
            switch (action) {
                case "panel" -> {
                    runtime.openOptions(source.getPlayer(), name);
                    return reply(source, Component.translatable("bingo_manhunt.test.panel", name));
                }
                case "mode" -> {
                    BingoBridge.requireLobby();
                    if (!runtime.enabled()) throw new IllegalStateException("bingo_manhunt.error.test_lobby");
                    var option = HuntCardMode.valueOf(name.toUpperCase(Locale.ROOT));
                    option.set(on);
                }
                case "seal" -> { return reply(source, preview(runtime.data, name)); }
            }
            var d = runtime.data;
            Component modes = runtime.enabled()
                    ? Component.translatable("bingo_manhunt.test.modes", flag(HuntCardMode.INVENTORY.enabled()),
                            flag(HuntCardMode.HIDDEN.enabled()), flag(HuntCardMode.CONSUME.enabled()))
                    : Component.translatable("bingo_manhunt.test.regular");
            return reply(source, Component.translatable("bingo_manhunt.test.status",
                    Component.translatable(BingoBridge.lobby() ? "bingo_manhunt.test.lobby" : "bingo_manhunt.test.outside"),
                    modes, flag(d.sealSingle), flag(d.sealLines), d.sealSeconds, d.fullSealSeconds,
                    flag(d.hardcore), d.offlineDeathMinutes));
        } catch (IllegalStateException e) {
            throw new SimpleCommandExceptionType(ManhuntText.problem(e)).create();
        }
    }

    private static Component flag(boolean enabled) {
        return Component.translatable(enabled ? "options.on" : "options.off");
    }
    private static int reply(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
        return 1;
    }

    static ManhuntMatch simulate(ManhuntRuntime.Saved rules, String type) {
        var match = new ManhuntMatch(Set.of(new UUID(0, 1)), Set.of(new UUID(0, 2)));
        match.configureSeals(rules.sealSeconds, rules.sealSingle, rules.sealLines);
        match.configureFullSeal(rules.fullSealSeconds);
        switch (type) {
            case "single" -> match.hunterCapture(12);
            case "line" -> {
                // Space out the first four captures so the last one can refresh the row.
                for (int i = 0; i < 5; i++) {
                    if (i > 0) for (int t = 0; t < 20; t++) match.tick();
                    match.hunterCapture(10 + i);
                }
            }
            case "full" -> {
                for (int i = 0; i < ManhuntMatch.SIZE; i++) match.hunterCapture(i);
                match.sealPreyBoard();
            }
            default -> throw new IllegalArgumentException(type);
        }
        return match;
    }

    static Component preview(ManhuntRuntime.Saved rules, String type) {
        var match = simulate(rules, type);
        var grid = new StringBuilder();
        var durations = new TreeSet<Long>();
        int sealed = 0;
        for (int i = 0; i < ManhuntMatch.SIZE; i++) {
            if (i % 5 == 0) grid.append('\n');
            grid.append(match.sealed(i) ? "■ " : "□ ");
            if (match.sealed(i)) {
                sealed++;
                durations.add(match.remainingTicks(i) / 20);
            }
        }
        var title = Component.translatable("bingo_manhunt.test.preview",
                Component.translatable("bingo_manhunt.test." + type), sealed);
        String seconds = String.join(", ", durations.stream().map(String::valueOf).toList());
        return title.append(grid.toString()).append("\n").append(sealed == 0
                ? Component.translatable("bingo_manhunt.test.no_seal")
                : Component.translatable("bingo_manhunt.test.remaining", seconds));
    }
}
