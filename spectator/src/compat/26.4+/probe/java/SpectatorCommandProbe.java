import net.minecraft.commands.Commands;

final class SpectatorCommandProbe {
    static void check() {
        var commands = Commands.createVanilla(Commands.CommandSelection.INTEGRATED, Commands.createValidationContext());
        var root = commands.suggestionBox().dumpReport().getAsJsonObject().getAsJsonObject("children");
        if (!root.has("bingospectator") || !root.getAsJsonObject("bingospectator").getAsJsonObject("children").has("mode"))
            throw new AssertionError("Missing /bingospectator mode in integrated server command tree");
    }
}
