package dev.yksir.bingomanhunt;

import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;

/** Bundle the spiral glyph instead of relying on a system/default font covering Bamum characters. */
public final class ManhuntUiText {
    private static final FontDescription.Resource ICON_FONT = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath("bingo_manhunt", "icons"));
    private ManhuntUiText() {}
    public static MutableComponent dizzyGlyph() {
        return Component.literal("𖦹").withStyle(style -> style.withFont(ICON_FONT));
    }
    public static MutableComponent dizzyLabel() {
        return dizzyGlyph().append(Component.literal(" ").withStyle(style -> style.withFont(FontDescription.DEFAULT)))
                .append(Component.translatable("bingo_manhunt.dizzy_name").withStyle(style -> style.withFont(FontDescription.DEFAULT)));
    }
    public static MutableComponent scoreboardMode(Component original, Component normal, boolean dizzy) {
        MutableComponent result = Component.empty().withColor(0xffff55);
        if (dizzy) {
            result.append(dizzyGlyph().withColor(0xffff55));
            if (!original.getString().equals(normal.getString()))
                result.append(Component.literal(" ")).append(original.copy().withStyle(s -> s.withFont(FontDescription.DEFAULT).withColor(0xffff55)));
        } else result.append(original.copy().withColor(0xffff55));
        return result.append(Component.translatable("bingo_manhunt.mode.suffix")
                .withStyle(s -> s.withFont(FontDescription.DEFAULT).withColor(0xffff55)));
    }
}
