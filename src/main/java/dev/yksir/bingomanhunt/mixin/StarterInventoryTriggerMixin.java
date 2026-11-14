package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoStarterItems;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Count only earned stacks when vanilla evaluates inventory-slot advancement requirements. */
@Mixin(InventoryChangeTrigger.class)
public abstract class StarterInventoryTriggerMixin {
    @Redirect(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack manhunt$earnedSlots(Inventory inventory, int slot) {
        return BingoStarterItems.advancementStack(inventory.getItem(slot));
    }
}
