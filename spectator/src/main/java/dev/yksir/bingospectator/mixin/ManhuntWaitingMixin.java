package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.ManhuntSpectating;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only Manhunt itself decides whether a player is out of play. Missing or older add-ons are untouched. */
@Pseudo
@Mixin(targets = "dev.yksir.bingomanhunt.ManhuntRespawn", remap = false)
public abstract class ManhuntWaitingMixin {
    @Inject(method = "waitInLobby", at = @At("HEAD"), cancellable = true, require = 0)
    private static void bingospectator$observeInstead(MinecraftServer server, ServerPlayer player, CallbackInfo ci) {
        if (ManhuntSpectating.waiting(server, player)) ci.cancel();
    }
}
