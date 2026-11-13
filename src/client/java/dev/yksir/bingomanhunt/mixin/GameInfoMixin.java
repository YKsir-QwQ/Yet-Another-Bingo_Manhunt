package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.client.ManhuntClient;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(targets = "me.jfenn.bingo.client.common.hud.screen.GameInfoWidget", remap = false)
public abstract class GameInfoMixin {
    @ModifyVariable(method = "setText", at = @At("HEAD"), argsOnly = true)
    private List<?> manhunt$tracking(List<?> text) { return ManhuntClient.info(text); }
}
