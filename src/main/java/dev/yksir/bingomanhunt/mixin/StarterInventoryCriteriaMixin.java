package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.BingoStarterItems;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Both vanilla's single changed-stack fast path and its multi-item scan must ignore kits. */
@Mixin(InventoryChangeTrigger.TriggerInstance.class)
public abstract class StarterInventoryCriteriaMixin {
    @ModifyVariable(method = "matches", at = @At("HEAD"), argsOnly = true)
    private ItemStack manhunt$earnedChange(ItemStack stack) { return BingoStarterItems.advancementStack(stack); }
    @Redirect(method = "matches", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack manhunt$earnedInventory(Inventory inventory, int slot) {
        return BingoStarterItems.advancementStack(inventory.getItem(slot));
    }
}
