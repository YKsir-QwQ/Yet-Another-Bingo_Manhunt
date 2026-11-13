package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.ManhuntKeepItems;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class StartingItemDeathMixin {
    @Unique private Map<Integer, ItemStack> manhunt$kept = Map.of();
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void manhunt$keepRemaining(ServerLevel level, CallbackInfo ci) {
        manhunt$kept = Map.of();
        if ((Object) this instanceof ServerPlayer player && ManhuntKeepItems.active(player)
                && !level.getGameRules().get(GameRules.KEEP_INVENTORY))
            manhunt$kept = ManhuntKeepItems.extract(player.getInventory());
    }
    @Inject(method = "dropEquipment", at = @At("RETURN"))
    private void manhunt$restoreToDeadPlayer(ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && !manhunt$kept.isEmpty()) {
            ManhuntKeepItems.restore(player.getInventory(), manhunt$kept); manhunt$kept = Map.of();
        }
    }
}
