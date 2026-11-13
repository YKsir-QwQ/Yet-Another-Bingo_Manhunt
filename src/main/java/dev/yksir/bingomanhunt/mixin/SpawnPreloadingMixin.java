package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.ManhuntSpawns;
import me.jfenn.bingo.platform.IServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(targets = "me.jfenn.bingo.common.spawn.SpawnPreloadingController", remap = false)
public abstract class SpawnPreloadingMixin {
    @Redirect(method = "_init_$lambda$1", at = @At(value = "INVOKE", target = "Lme/jfenn/bingo/common/spawn/SpawnService;getSpawnDimension()Lme/jfenn/bingo/platform/IServerWorld;"))
    private static IServerWorld manhunt$preload(@Coerce Object service) { return (IServerWorld) ManhuntSpawns.preloadWorld(service); }
}
