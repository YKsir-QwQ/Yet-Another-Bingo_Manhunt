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
}
