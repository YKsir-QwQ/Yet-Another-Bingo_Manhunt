package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SpectatorMovementMixin {
    @Shadow public ServerPlayer player;
    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void manhunt$noFreeFlight(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (ManhuntRuntime.current() == null || !ManhuntRuntime.current().server.isSameThread()) return;
        if (ManhuntSpectating.locked(player)) ci.cancel();
    }
    @Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
    private void manhunt$attachInstead(ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
        if (ManhuntRuntime.current() == null || !ManhuntRuntime.current().server.isSameThread()) return;
        if (!BingoBridge.phase().equals("PLAYING") || !player.isSpectator()) return;
        for (var level : ManhuntRuntime.current().server.getAllLevels()) {
            var target = packet.getEntity(level);
            if (target != null) { ManhuntSpectating.choose(player, target); break; }
        }
        ci.cancel();
    }
}
