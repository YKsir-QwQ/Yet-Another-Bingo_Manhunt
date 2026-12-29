package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.ManhuntRespawn;
import dev.yksir.bingomanhunt.ManhuntRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ObserverRespawnMixin {
    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private void manhunt$stayInRound(boolean consumeCharge, TeleportTransition.PostTeleportTransition after,
                                     CallbackInfoReturnable<TeleportTransition> cir) {
        // PlayerList only requests charge consumption on death, never on return from the End.
        var player = (ServerPlayer) (Object) this;
        if (!consumeCharge || player.isAlive()) return;
        var runtime = ManhuntRuntime.current();
        if (runtime != null && ManhuntRespawn.respawnStatus(runtime, player.getUUID()) == ManhuntRuntime.RoundStatus.ELIMINATED)
            cir.setReturnValue(ManhuntRespawn.observerSpawn(runtime.server, player, after));
    }
}
