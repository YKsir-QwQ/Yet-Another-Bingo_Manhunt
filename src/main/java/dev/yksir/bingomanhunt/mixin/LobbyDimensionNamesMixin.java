package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import me.jfenn.bingo.common.text.TextProvider;
import me.jfenn.bingo.platform.text.IText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.common.menu.SpawnDimensionKt", remap = false)
public abstract class LobbyDimensionNamesMixin {
    @Redirect(method = "registerDimensionMenu", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/text/TextProvider;literal(Ljava/lang/String;)Lme/jfenn/bingo/platform/text/IText;"))
    private static IText manhunt$dimensionName(TextProvider text, String name) {
        return (IText) NativeLobbyUi.text(ManhuntUiText.dimension(name));
    }
}
