package dev.yksir.bingomanhunt;

import net.minecraft.network.chat.Component;

/** Keep the translation key intact until the recipient renders the message. */
final class ManhuntText {
    private ManhuntText() {}

    static final class InvalidDimension extends IllegalArgumentException {
        final String id;
        InvalidDimension(String id) {
            super("bingo_manhunt.error.dimension");
            this.id = id;
        }
    }

    static Component problem(Throwable error) {
        if (error instanceof InvalidDimension bad)
            return Component.translatable("bingo_manhunt.error.dimension_id", bad.id);
        var key = error.getMessage();
        return Component.translatable(key != null && key.startsWith("bingo_manhunt.error.")
                ? key : "bingo_manhunt.error.invalid");
    }
}
