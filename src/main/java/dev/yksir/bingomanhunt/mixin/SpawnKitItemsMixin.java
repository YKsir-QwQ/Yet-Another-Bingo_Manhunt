package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import me.jfenn.bingo.platform.item.IItemStack;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "me.jfenn.bingo.common.spawn.SpawnKitService", remap = false)
public abstract class SpawnKitItemsMixin {
    @Inject(method = {"getPlayerItems", "getTeamItems"}, at = @At("RETURN"))
    private void manhunt$independentKits(CallbackInfoReturnable<List<IItemStack>> cir) {
        if (ManhuntRuntime.current() != null) BingoStarterItems.mark(cir.getReturnValue());
    }
}
