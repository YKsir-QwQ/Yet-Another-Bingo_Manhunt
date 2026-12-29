package dev.yksir.bingomanhunt;

import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;

/** Bundle the spiral glyph instead of relying on a system/default font covering Bamum characters. */
public final class ManhuntUiText {
    public static net.minecraft.network.chat.Component goalLabel(String goal) {
        int count = ManhuntGoals.count(goal);
        return goal.equals(ManhuntGoals.HUNTER) || goal.equals("lines:12") ? net.minecraft.network.chat.Component.translatable("bingo_manhunt.goal.full_card")
                : net.minecraft.network.chat.Component.translatable("bingo_manhunt.goal." + ManhuntGoals.kind(goal), count);
    }
    private static final FontDescription.Resource ICON_FONT = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath("bingo_manhunt", "icons"));
    private ManhuntUiText() {}
    static Component duration(int seconds) {
        return seconds % 60 == 0 ? Component.translatable("bingo_manhunt.lobby.minutes", seconds / 60)
                : Component.translatable("bingo_manhunt.lobby.seconds", seconds);
    }
    public static Component dimension(String id) {
        return switch (id) {
            case "minecraft:overworld", "Overworld" -> Component.translatable("bingo_manhunt.dimension.overworld");
            case "minecraft:the_nether", "The Nether" -> Component.translatable("bingo_manhunt.dimension.nether");
            case "minecraft:the_end", "The End" -> Component.translatable("bingo_manhunt.dimension.end");
            default -> Component.literal(id);
        };
    }
    public static MutableComponent dizzyGlyph() {
        return Component.literal("𖦹").withStyle(style -> style.withFont(ICON_FONT));
    }
    public static MutableComponent hardcoreLabel() {
        return Component.literal("☠ ").append(Component.translatable("bingo_manhunt.hardcore"));
    }
    public static MutableComponent dizzyLabel() {
        return dizzyGlyph().append(Component.literal(" ").withStyle(style -> style.withFont(FontDescription.DEFAULT)))
                .append(Component.translatable("bingo_manhunt.dizzy_name").withStyle(style -> style.withFont(FontDescription.DEFAULT)));
    }
    public static MutableComponent scoreboardMode(Component original, Component normal, boolean dizzy) {
        return scoreboardMode(original, normal, dizzy, false, true);
    }
    private static MutableComponent colored(Component original, int color) {
        MutableComponent copy = original.copy().withColor(color);
        copy.getSiblings().replaceAll(child -> colored(child, color));
        return copy;
    }
    public static MutableComponent scoreboardMode(Component original, Component normal, boolean dizzy, boolean hardcore, boolean manhunt) {
        int color = hardcore ? 0xff5555 : 0xffff55;
        if (!manhunt) return colored(original, color);
        MutableComponent result = Component.empty().withColor(color);
        if (hardcore) result.append(Component.literal("☠ "));
        if (!dizzy && original.getString().equals(normal.getString()))
            return result.append(Component.translatable("bingo_manhunt.mode"));
        if (dizzy) {
            result.append(dizzyGlyph().withColor(color));
            if (!original.getString().equals(normal.getString()))
                result.append(Component.literal(" ")).append(colored(original, color).withStyle(s -> s.withFont(FontDescription.DEFAULT)));
        } else result.append(colored(original, color));
        return result.append(Component.translatable("bingo_manhunt.mode.suffix")
                .withStyle(s -> s.withFont(FontDescription.DEFAULT).withColor(color)));
    }
}
