package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.ManhuntRuntime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AbstractContainerMenu.class)
public abstract class CompassSlotMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void manhunt$lock(int index, int button, ContainerInput input, Player player, CallbackInfo ci) {
        var menu = (AbstractContainerMenu) (Object) this;
        if (index >= 0 && index < Math.min(27, menu.slots.size())
                && dev.yksir.bingomanhunt.ManhuntTeamChests.lockedStack(menu.slots.get(index).getItem())) { ci.cancel(); return; }
        boolean compassSlot = index >= 0 && index < menu.slots.size() && ManhuntRuntime.isCompass(menu.slots.get(index).getItem());
        // Block swapping with the configured tracker slot, without blocking ordinary mouse buttons.
        if (compassSlot || ManhuntRuntime.isCompass(menu.getCarried()) || input == ContainerInput.SWAP && button == ManhuntRuntime.compassIndex()
                && ManhuntRuntime.isCompass(player.getInventory().getItem(ManhuntRuntime.compassIndex()))) ci.cancel();
    }
}
