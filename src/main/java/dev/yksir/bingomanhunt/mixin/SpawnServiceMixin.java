package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import me.jfenn.bingo.platform.IServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(targets = "me.jfenn.bingo.common.spawn.SpawnService", remap = false)
public abstract class SpawnServiceMixin {
    @Redirect(method = "teleportPlayer", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/team/BingoTeam$Player;getRandomOffset()Lorg/joml/Vector3d;"))
    private org.joml.Vector3d manhunt$exactDistance(@Coerce Object player) {
        return ManhuntSpawns.active() && ManhuntRuntime.current().data.spawnRange.equals("500")
                ? new org.joml.Vector3d() : (org.joml.Vector3d) BingoAccess.call(player, "getRandomOffset");
    }
    @Inject(method = "<init>", at = @At("RETURN"))
    private void manhunt$attach(CallbackInfo ci) { ManhuntSpawns.attach(this); }
    @Inject(method = "createSpawnpoints", at = @At("HEAD"), cancellable = true)
    private void manhunt$spawnpoints(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        if (ManhuntSpawns.active()) cir.setReturnValue(ManhuntSpawns.createSpawnpoints(this));
    }
    @Redirect(method = {"getTeamSpawnpointInternal", "getTeamSpawnpointAsync", "getTeamSpawnpoint"}, at = @At(value = "INVOKE", target = "Lme/jfenn/bingo/common/spawn/SpawnService;getSpawnDimension()Lme/jfenn/bingo/platform/IServerWorld;"))
    private IServerWorld manhunt$teamWorld(@Coerce Object service, @Coerce Object team) {
        return (IServerWorld) ManhuntSpawns.worldForTeam(service, team);
    }
    @Redirect(method = "onSpawnpointUpdated", at = @At(value = "INVOKE", target = "Lme/jfenn/bingo/common/spawn/SpawnService;getSpawnDimension()Lme/jfenn/bingo/platform/IServerWorld;"))
    private IServerWorld manhunt$ticketWorld(@Coerce Object service, @Coerce Object team, @Coerce Object position) {
        return (IServerWorld) ManhuntSpawns.worldForTeam(service, team);
    }
    @Redirect(method = "teleportPlayer", at = @At(value = "INVOKE", target = "Lme/jfenn/bingo/common/spawn/SpawnService;getSpawnDimension()Lme/jfenn/bingo/platform/IServerWorld;"))
    private IServerWorld manhunt$playerWorld(@Coerce Object service, @Coerce Object player) {
        return (IServerWorld) ManhuntSpawns.worldForPlayer(service, player);
    }
    @Inject(method = "giveSpawnEquipment", at = @At("HEAD"), cancellable = true)
    private void manhunt$kit(List<?> players, CallbackInfo ci) {
        if (ManhuntSpawns.active()) { ManhuntLoadout.give(this, players); ci.cancel(); }
    }
}
