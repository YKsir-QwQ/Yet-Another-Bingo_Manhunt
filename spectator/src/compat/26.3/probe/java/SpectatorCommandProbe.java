import net.minecraft.commands.Commands;

final class SpectatorCommandProbe {
    static void check() {
        var lookup = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
        var commands = new Commands(Commands.CommandSelection.INTEGRATED, Commands.createValidationContext(lookup));
        var root = commands.getDispatcher().getRoot().getChild("bingospectator");
        if (root == null || root.getChild("mode") == null)
            throw new AssertionError("Missing /bingospectator mode in integrated server command tree");
    }
}
