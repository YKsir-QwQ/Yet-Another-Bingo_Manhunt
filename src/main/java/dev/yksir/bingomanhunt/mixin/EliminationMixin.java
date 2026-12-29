package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.PlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native start/respawn callbacks can finish after the first PLAYING tick. Preserve the locked roster. */
@Mixin(targets = "me.jfenn.bingo.common.spawn.PlayerController", remap = false)
public abstract class EliminationMixin {
    // A delayed team spawn must not move a free-flying observer back to their team's spawn point.
    @Inject(method = "respawnPlayer", at = @At("HEAD"), cancellable = true)
    private void manhunt$skipTeamSpawn(IPlayerHandle player, CallbackInfo ci) {
        var runtime = ManhuntRuntime.current();
        if (runtime != null && ManhuntRespawn.respawnStatus(runtime, player.getUuid()) == ManhuntRuntime.RoundStatus.ELIMINATED)
            ci.cancel();
    }
    @Inject(method = "updateGameMode", at = @At("RETURN"))
    private void manhunt$preventReentry(IPlayerHandle player, boolean forceReset, CallbackInfo ci) {
        var runtime = ManhuntRuntime.current();
        if (runtime == null) return;
        var status = ManhuntRespawn.respawnStatus(runtime, player.getUuid());
        if (status == ManhuntRuntime.RoundStatus.ELIMINATED) player.setGameMode(PlayerGameMode.SPECTATOR);
        else if (status == ManhuntRuntime.RoundStatus.UNASSIGNED) player.setGameMode(PlayerGameMode.ADVENTURE);
    }
}
