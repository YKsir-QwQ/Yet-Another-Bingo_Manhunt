package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.ManhuntRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LivingEntity.class)
public abstract class CompassDropMixin {
    @Inject(method = "createItemStackToDrop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void manhunt$keep(ItemStack stack, boolean random, boolean owner, CallbackInfoReturnable<ItemEntity> cir) {
        if (ManhuntRuntime.isCompass(stack)) { stack.setCount(0); cir.setReturnValue(null); }
    }
}
