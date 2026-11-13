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
        boolean compassSlot = index >= 0 && index < menu.slots.size() && ManhuntRuntime.isCompass(menu.slots.get(index).getItem());
        // Conservatively block hotbar-key 9 while the reserved slot holds the tracker.
        if (compassSlot || ManhuntRuntime.isCompass(menu.getCarried()) || button == 8 && ManhuntRuntime.isCompass(player.getInventory().getItem(8))) ci.cancel();
    }
}
