package dev.yksir.bingomanhunt;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.yksir.bingomanhunt.core.ManhuntMatch;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import java.util.*;
import static net.minecraft.commands.CommandPermissionLevels.LEVEL_ADMINS;
import static net.minecraft.commands.Commands.*;

/** Native, serializable command permissions. Lobby controls affect the shared lobby, previews never do. */
final class ManhuntTestCommands {
    private ManhuntTestCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> tree() {
        var test = literal("test").requires(hasPermission(LEVEL_ADMINS))
                .executes(c -> reply(c.getSource(), """
                        /manhunt test status  查看当前规则
                        /manhunt test seal single|line|full  私人封印预览
                        /manhunt test panel root|options|hunter|prey  切换共享大厅
                        /manhunt test mode inventory|hidden|consume on|off  修改赛前玩法"""));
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
            if (runtime == null || !BingoBridge.available()) throw new IllegalStateException("Bingo 尚未初始化");
            switch (action) {
                case "panel" -> {
                    runtime.openOptions(source.getPlayer(), name);
                    return reply(source, "已切换追猎模式大厅面板 · " + name);
                }
                case "mode" -> {
                    BingoBridge.requireLobby();
                    if (!runtime.enabled()) throw new IllegalStateException("请先输入 /manhunt test panel options 启用追猎模式");
                    var option = HuntCardMode.valueOf(name.toUpperCase(Locale.ROOT));
                    option.set(on);
                }
                case "seal" -> { return reply(source, preview(runtime.data, name)); }
            }
            var d = runtime.data;
            String modes = runtime.enabled() ? "追猎模式 · 物品占领" + flag(HuntCardMode.INVENTORY.enabled())
                    + "  隐藏任务" + flag(HuntCardMode.HIDDEN.enabled()) + "  消耗" + flag(HuntCardMode.CONSUME.enabled()) : "普通 Bingo";
            return reply(source, (BingoBridge.lobby() ? "大厅" : "非大厅") + " · " + modes
                    + "\n单格" + flag(d.sealSingle) + "  整线" + flag(d.sealLines) + " · " + d.sealSeconds
                    + " 秒  整盘 " + d.fullSealSeconds + " 秒\n极限" + flag(d.hardcore) + "  离线判死 " + d.offlineDeathMinutes + " 分钟");
        } catch (IllegalStateException e) {
            throw new SimpleCommandExceptionType(Component.literal(e.getMessage())).create();
        }
    }

    private static String flag(boolean enabled) { return enabled ? " 开" : " 关"; }
    private static int reply(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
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

    static String preview(ManhuntRuntime.Saved rules, String type) {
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
        String label = switch (type) { case "single" -> "单格"; case "line" -> "整线"; default -> "整盘"; };
        String seconds = String.join("、", durations.stream().map(String::valueOf).toList());
        return "猎物棋盘预览 · " + label + " · 已封印 " + sealed + "/25" + grid
                + (sealed == 0 ? "\n当前规则未触发封印" : "\n■ 剩余 " + seconds + " 秒");
    }
}
