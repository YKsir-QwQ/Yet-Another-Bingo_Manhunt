package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native start/respawn callbacks can finish after the first PLAYING tick. Preserve the locked roster. */
@Mixin(targets = "me.jfenn.bingo.common.spawn.PlayerController", remap = false)
public abstract class PlayerSpectatorModeMixin {
    @Inject(method = "updateGameMode", at = @At("RETURN"))
    private void manhunt$keepSpectator(@Coerce Object player, boolean forceReset, CallbackInfo ci) {
        var runtime = ManhuntRuntime.current();
        if (runtime != null && runtime.spectator((java.util.UUID) BingoAccess.call(player, "getUuid")))
            BingoAccess.call(player, "setGameMode", BingoAccess.staticField("me.jfenn.bingo.platform.PlayerGameMode", "SPECTATOR"));
    }
}
