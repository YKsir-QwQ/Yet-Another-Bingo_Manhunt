package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.*;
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
    private void bingospectator$noFreeFlight(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (!player.level().getServer().isSameThread()) return;
        if (ManhuntSpectating.locked(player)) ci.cancel();
    }
    @Inject(method = "handleTeleportToEntityPacket", at = @At("HEAD"), cancellable = true)
    private void bingospectator$attachInstead(ServerboundTeleportToEntityPacket packet, CallbackInfo ci) {
        var server = player.level().getServer();
        if (!server.isSameThread() || !ManhuntSpectating.active(player)) return;
        for (var level : server.getAllLevels()) {
            var target = packet.getEntity(level);
            if (target != null) { ManhuntSpectating.choose(player, target); break; }
        }
        ci.cancel();
    }
}
